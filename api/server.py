from __future__ import annotations

import datetime as dt
import json
import logging
import os
import re
import threading
import time
import uuid
from decimal import Decimal
from http import HTTPStatus
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from typing import Any
from urllib.parse import parse_qs, urlparse
from zoneinfo import ZoneInfo

import pymysql
from pymysql.cursors import DictCursor

from mercadopago import (
    MercadoPagoError,
    PaymentConfig,
    create_checkout_pro,
    create_pix_payment,
    fetch_payment,
    is_payment_approved_for_order,
    load_payment_config,
    search_payments_by_reference,
    verify_webhook_signature,
)

logging.basicConfig(level=logging.INFO, format="%(asctime)s [%(levelname)s] %(message)s")
LOGGER = logging.getLogger("nemeton-live-api")

BELEM_TZ = ZoneInfo(os.environ.get("TZ", "America/Belem"))
CACHE_TTL_SECONDS = max(5.0, float(os.environ.get("API_CACHE_TTL_SECONDS", "15")))
SUPPLY_DROP_TIMES: tuple[str, ...] = ("14:00", "20:00", "23:00")
MAX_JSON_BODY_BYTES = 16 * 1024

NICK_PATTERN = re.compile(r"^[A-Za-z0-9_.]{3,20}$")
EMAIL_PATTERN = re.compile(r"^[^@\s]+@[^@\s]+\.[^@\s]+$")
ORDER_ID_PATTERN = re.compile(r"^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

SUPPORTER_PERKS: tuple[str, ...] = (
    "Cargo ✨ Apoiador no Discord + cor/gradiente RGB de nick + selo pré-aprovado",
    "/fly exclusivo na Clareira e no próprio Santuário com proteção anti-queda",
    "Cor personalizada das bordas em poeira + partículas sutis e efeito de entrada",
    "/hat cosmético + edição de poses de Suportes de Armadura (/armorstand)",
    "Bancadas portáteis /craft, /loom e /stonecutter fora de combate (sem /ec)",
    "Nome fixado no Mural de Apoiadores da Clareira e aqui no painel ao vivo",
)

BOSS_CATALOG: tuple[dict[str, Any], ...] = (
    {
        "key": "WITHER",
        "name": "Wither",
        "relic": "Machado do Guardião",
        "trophy": "Troféu Abissal",
        "accentHex": "#ef4444",
    },
    {
        "key": "ENDER_DRAGON",
        "name": "Dragão do End",
        "relic": "Peitoral Sentinela",
        "trophy": "Troféu do Fim",
        "accentHex": "#a872ff",
    },
    {
        "key": "ELDER_GUARDIAN",
        "name": "Elder Guardian",
        "relic": "Tridente das Marés",
        "trophy": "Troféu das Marés",
        "accentHex": "#52e5ff",
    },
    {
        "key": "WARDEN",
        "name": "Warden",
        "relic": "Botas do Eco Silencioso",
        "trophy": "Troféu do Eco",
        "accentHex": "#4ade80",
    },
)

BOSS_BY_KEY: dict[str, dict[str, Any]] = {item["key"]: item for item in BOSS_CATALOG}

NICK_COLORS: dict[str, dict[str, str]] = {
    "EMERALD": {"label": "Esmeralda", "startHex": "#4ade80", "endHex": "#4ade80"},
    "GOLD": {"label": "Âmbar Solar", "startHex": "#f5b349", "endHex": "#f5b349"},
    "AQUA": {"label": "Cristal Celeste", "startHex": "#38bdf8", "endHex": "#38bdf8"},
    "AMETHYST": {"label": "Ametista", "startHex": "#c084fc", "endHex": "#c084fc"},
    "ROSE": {"label": "Pétala Rosa", "startHex": "#fb7185", "endHex": "#fb7185"},
    "GRADIENT_FOREST": {"label": "Gradiente Floresta", "startHex": "#4ade80", "endHex": "#2dd4bf"},
    "GRADIENT_SUNSET": {"label": "Gradiente Crepúsculo", "startHex": "#f5b349", "endHex": "#f472b6"},
    "GRADIENT_CRYSTAL": {"label": "Gradiente Cristal", "startHex": "#38bdf8", "endHex": "#c084fc"},
}

TITLE_LABELS: dict[str, str] = {
    "NONE": "",
    "APOIADOR": "Apoiador",
    "GUARDIAO": "Guardião da Clareira",
    "PATRONO": "Patrono da Árvore",
    "EXPLORADOR": "Explorador Ancestral",
    "ARTESAO": "Mestre Artesão",
    "ESTRELA": "Estrela do Nemeton",
}


def current_season_key(now: dt.datetime | None = None) -> str:
    local = (now or dt.datetime.now(BELEM_TZ)).astimezone(BELEM_TZ)
    return f"{local.year:04d}-{local.month:02d}"


def weekly_highlight_boss(now: dt.datetime | None = None) -> dict[str, Any]:
    local = (now or dt.datetime.now(BELEM_TZ)).astimezone(BELEM_TZ)
    iso = local.isocalendar()
    index = (iso.year * 53 + iso.week) % len(BOSS_CATALOG)
    return dict(BOSS_CATALOG[index])


def format_iso(value: Any) -> str | None:
    if value is None:
        return None
    if isinstance(value, dt.datetime):
        if value.tzinfo is None:
            value = value.replace(tzinfo=dt.timezone.utc)
        return value.astimezone(BELEM_TZ).isoformat()
    return str(value)


def split_csv_names(raw: str | None) -> list[str]:
    if not raw:
        return []
    return [part.strip() for part in raw.split(",") if part.strip()]


def build_db_config() -> dict[str, Any]:
    password = os.environ.get("DB_PASSWORD", "").strip()
    if not password or password == "change-me":
        raise RuntimeError("DB_PASSWORD ausente ou inseguro")
    return {
        "host": os.environ.get("DB_HOST", "database"),
        "port": int(os.environ.get("DB_PORT", "3306")),
        "user": os.environ.get("DB_USER", "nemeton"),
        "password": password,
        "database": os.environ.get("DB_NAME", "nemeton"),
        "charset": "utf8mb4",
        "connect_timeout": 4,
        "read_timeout": 6,
        "write_timeout": 6,
        "cursorclass": DictCursor,
        "autocommit": True,
    }


def query_live_snapshot(db_config: dict[str, Any]) -> dict[str, Any]:
    now = dt.datetime.now(BELEM_TZ)
    season_key = current_season_key(now)
    weekly_boss = weekly_highlight_boss(now)

    conn = pymysql.connect(**db_config)
    try:
        with conn.cursor() as cur:
            cur.execute("SET SESSION TRANSACTION READ ONLY")

            cur.execute(
                """
                SELECT
                  s.clan_id,
                  c.name AS clan_name,
                  c.tag AS clan_tag,
                  c.war_state,
                  s.trophy_points,
                  s.boss_points,
                  s.siege_points,
                  s.defense_points,
                  s.total_points,
                  (SELECT COUNT(*) FROM clan_members m WHERE m.clan_id = c.id) AS member_count,
                  (SELECT COUNT(*) FROM clan_trophies t WHERE t.clan_id = c.id) AS trophy_count
                FROM season_scores s
                JOIN clans c ON c.id = s.clan_id
                WHERE s.season_key = %s AND s.total_points > 0
                ORDER BY
                  s.total_points DESC,
                  s.trophy_points DESC,
                  s.boss_points DESC,
                  s.siege_points DESC,
                  s.clan_id ASC
                LIMIT 10
                """,
                (season_key,),
            )
            leaderboard_rows = cur.fetchall()

            cur.execute(
                """
                SELECT season_key, clan_name, clan_tag, total_points, member_names, crowned_at
                FROM season_champions
                ORDER BY season_key DESC
                LIMIT 1
                """
            )
            champion_row = cur.fetchone()

            cur.execute(
                """
                SELECT
                  b.boss_type,
                  b.killer_name,
                  b.participants,
                  b.killed_at,
                  c.name AS clan_name,
                  c.tag AS clan_tag
                FROM boss_kills b
                LEFT JOIN clans c ON c.id = b.clan_id
                ORDER BY b.killed_at DESC
                LIMIT 8
                """
            )
            boss_rows = cur.fetchall()

            cur.execute(
                """
                SELECT
                  player_name,
                  tier,
                  title_text,
                  nick_color,
                  started_at
                FROM supporters
                WHERE status = 'ACTIVE'
                  AND (expires_at IS NULL OR expires_at > UTC_TIMESTAMP(3))
                ORDER BY (tier = 'LIFETIME') DESC, started_at ASC
                LIMIT 24
                """
            )
            supporter_rows = cur.fetchall()

            cur.execute(
                """
                SELECT
                  (SELECT COUNT(*) FROM clans) AS active_clans,
                  (SELECT COUNT(*) FROM clan_trophies) AS active_trophies,
                  (SELECT COUNT(*) FROM boss_kills) AS total_boss_kills,
                  (SELECT COUNT(*) FROM market_listings WHERE status = 'ACTIVE') AS active_market_listings,
                  (SELECT COUNT(*) FROM supporters WHERE status = 'ACTIVE' AND (expires_at IS NULL OR expires_at > UTC_TIMESTAMP(3))) AS active_supporters,
                  (SELECT COUNT(*) FROM clan_sieges WHERE state IN ('PREP', 'ACTIVE')) AS active_sieges
                """
            )
            summary_row = cur.fetchone() or {}
    finally:
        conn.close()

    leaderboard = [
        {
            "rank": idx,
            "clanName": str(row["clan_name"]),
            "clanTag": str(row["clan_tag"]),
            "warState": str(row["war_state"]),
            "members": int(row["member_count"] or 0),
            "activeTrophies": int(row["trophy_count"] or 0),
            "trophyPoints": int(row["trophy_points"] or 0),
            "bossPoints": int(row["boss_points"] or 0),
            "siegePoints": int(row["siege_points"] or 0),
            "defensePoints": int(row["defense_points"] or 0),
            "totalPoints": int(row["total_points"] or 0),
        }
        for idx, row in enumerate(leaderboard_rows, start=1)
    ]

    reigning_champion: dict[str, Any] | None = None
    if champion_row:
        reigning_champion = {
            "seasonKey": str(champion_row["season_key"]),
            "clanName": str(champion_row["clan_name"]),
            "clanTag": str(champion_row["clan_tag"]),
            "totalPoints": int(champion_row["total_points"] or 0),
            "members": split_csv_names(champion_row.get("member_names")),
            "crownedAt": format_iso(champion_row.get("crowned_at")),
        }

    boss_kills = []
    for row in boss_rows:
        boss_key = str(row["boss_type"] or "").upper()
        meta = BOSS_BY_KEY.get(
            boss_key,
            {"key": boss_key, "name": boss_key, "relic": "", "trophy": "", "accentHex": "#a872ff"},
        )
        participants = split_csv_names(row.get("participants"))
        boss_kills.append(
            {
                "bossKey": meta["key"],
                "bossName": meta["name"],
                "trophyName": meta["trophy"],
                "accentHex": meta["accentHex"],
                "killerName": str(row["killer_name"]),
                "clanName": str(row["clan_name"]) if row.get("clan_name") else None,
                "clanTag": str(row["clan_tag"]) if row.get("clan_tag") else None,
                "participantsCount": max(1, len(participants)),
                "killedAt": format_iso(row.get("killed_at")),
            }
        )

    supporters = []
    for row in supporter_rows:
        color_key = str(row.get("nick_color") or "EMERALD").upper()
        color_spec = NICK_COLORS.get(color_key, NICK_COLORS["EMERALD"])
        title_key = str(row.get("title_text") or "APOIADOR").upper()
        supporters.append(
            {
                "playerName": str(row["player_name"]),
                "tier": str(row.get("tier") or "MONTHLY").upper(),
                "titleLabel": TITLE_LABELS.get(title_key, "Apoiador"),
                "startHex": color_spec["startHex"],
                "endHex": color_spec["endHex"],
                "startedAt": format_iso(row.get("started_at")),
            }
        )

    return {
        "generatedAt": now.isoformat(),
        "timezone": str(BELEM_TZ),
        "season": {
            "key": season_key,
            "weeklyBoss": {
                **weekly_boss,
                "bonusPoints": 150,
            },
            "supplyDropTimes": list(SUPPLY_DROP_TIMES),
        },
        "summary": {
            "activeClans": int(summary_row.get("active_clans") or 0),
            "activeTrophies": int(summary_row.get("active_trophies") or 0),
            "totalBossKills": int(summary_row.get("total_boss_kills") or 0),
            "activeMarketListings": int(summary_row.get("active_market_listings") or 0),
            "activeSupporters": int(summary_row.get("active_supporters") or 0),
            "activeSieges": int(summary_row.get("active_sieges") or 0),
        },
        "reigningChampion": reigning_champion,
        "leaderboard": leaderboard,
        "bossKills": boss_kills,
        "supporters": supporters,
    }


def lookup_known_player(db_config: dict[str, Any], raw_nick: str) -> dict[str, Any] | None:
    nick = raw_nick.strip()
    if not NICK_PATTERN.match(nick):
        return None
    lower = nick.lower()
    conn = pymysql.connect(**db_config)
    try:
        with conn.cursor() as cur:
            cur.execute("SET SESSION TRANSACTION READ ONLY")
            cur.execute(
                """
                SELECT player_uuid, player_name
                FROM known_players
                WHERE player_name_lower = %s
                LIMIT 1
                """,
                (lower,),
            )
            row = cur.fetchone()
            if not row:
                cur.execute(
                    """
                    SELECT player_uuid, player_name
                    FROM supporters
                    WHERE LOWER(player_name) = %s
                    LIMIT 1
                    """,
                    (lower,),
                )
                row = cur.fetchone()
            if not row:
                return None

            player_uuid = str(row["player_uuid"])
            cur.execute(
                """
                SELECT tier, status, expires_at
                FROM supporters
                WHERE player_uuid = %s
                  AND status = 'ACTIVE'
                  AND (expires_at IS NULL OR expires_at > UTC_TIMESTAMP(3))
                LIMIT 1
                """,
                (player_uuid,),
            )
            active = cur.fetchone()
            return {
                "player_uuid": player_uuid,
                "player_name": str(row["player_name"]),
                "active_tier": str(active["tier"]).upper() if active else None,
                "active_expires_at": format_iso(active.get("expires_at")) if active else None,
            }
    finally:
        conn.close()


def serialize_order_public(row: dict[str, Any]) -> dict[str, Any]:
    status = str(row.get("status") or "PENDING").upper()
    is_pending = status == "PENDING"
    return {
        "orderId": str(row["order_id"]),
        "playerName": str(row["player_name"]),
        "tier": str(row["tier"]).upper(),
        "paymentMethod": str(row["payment_method"]).upper(),
        "amountBrl": float(Decimal(str(row["amount_brl"]))),
        "status": status,
        "pixQrCode": str(row["pix_qr_code"]) if is_pending and row.get("pix_qr_code") else None,
        "pixQrBase64": str(row["pix_qr_base64"]) if is_pending and row.get("pix_qr_base64") else None,
        "checkoutUrl": str(row["checkout_url"]) if is_pending and row.get("checkout_url") else None,
        "createdAt": format_iso(row.get("created_at")),
        "expiresAt": format_iso(row.get("expires_at")),
        "approvedAt": format_iso(row.get("approved_at")),
        "fulfilledAt": format_iso(row.get("fulfilled_at")),
    }


class RateLimiter:
    def __init__(self, max_hits: int, window_seconds: float) -> None:
        self._max_hits = max_hits
        self._window = window_seconds
        self._lock = threading.Lock()
        self._buckets: dict[str, list[float]] = {}

    def allow(self, key: str) -> bool:
        now = time.monotonic()
        cutoff = now - self._window
        with self._lock:
            hits = [ts for ts in self._buckets.get(key, []) if ts > cutoff]
            if len(hits) >= self._max_hits:
                self._buckets[key] = hits
                return False
            hits.append(now)
            self._buckets[key] = hits
            return True


class LiveCache:
    def __init__(self, db_config: dict[str, Any], ttl_seconds: float) -> None:
        self._db_config = db_config
        self._ttl = ttl_seconds
        self._lock = threading.Lock()
        self._cached_payload: bytes | None = None
        self._cached_at: float = 0.0

    def invalidate(self) -> None:
        with self._lock:
            self._cached_payload = None
            self._cached_at = 0.0

    def get_payload(self) -> bytes:
        now = time.monotonic()
        with self._lock:
            if self._cached_payload is not None and (now - self._cached_at) < self._ttl:
                return self._cached_payload

        data = query_live_snapshot(self._db_config)
        encoded = json.dumps(data, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
        with self._lock:
            self._cached_payload = encoded
            self._cached_at = time.monotonic()
        return encoded

    def check_health(self) -> bool:
        conn = pymysql.connect(**self._db_config)
        try:
            with conn.cursor() as cur:
                cur.execute("SELECT 1")
                return cur.fetchone() is not None
        finally:
            conn.close()


class CheckoutService:
    def __init__(self, db_config: dict[str, Any], mp_config: PaymentConfig, live_cache: LiveCache) -> None:
        self._db_config = db_config
        self._mp = mp_config
        self._cache = live_cache
        self._sync_lock = threading.Lock()
        self._last_sync_by_order: dict[str, float] = {}

    def plans_payload(self) -> dict[str, Any]:
        return {
            "enabled": self._mp.enabled,
            "currency": "BRL",
            "monthlyDays": self._mp.monthly_days,
            "plans": [
                {
                    "tier": "MONTHLY",
                    "name": f"Passe Mensal ({self._mp.monthly_days} dias)",
                    "badge": "RENOVÁVEL",
                    "amountBrl": float(self._mp.monthly_price_brl),
                    "description": "30 dias acumulam se você renovar antes de expirar.",
                },
                {
                    "tier": "LIFETIME",
                    "name": "Apoiador Vitalício",
                    "badge": "PAGAMENTO ÚNICO",
                    "amountBrl": float(self._mp.lifetime_price_brl),
                    "description": "Permanente na Clareira, sem mensalidade e 0% Pay-to-Win.",
                },
            ],
            "perks": list(SUPPORTER_PERKS),
        }

    def create_order(self, nick: str, email: str, tier: str, method: str) -> tuple[HTTPStatus, dict[str, Any]]:
        if not self._mp.enabled:
            return HTTPStatus.SERVICE_UNAVAILABLE, {"error": "Checkout Mercado Pago ainda não está habilitado."}

        clean_nick = nick.strip()
        clean_email = email.strip().lower()
        clean_tier = tier.strip().upper()
        clean_method = method.strip().upper()

        if not NICK_PATTERN.match(clean_nick):
            return HTTPStatus.BAD_REQUEST, {
                "error": "Informe um nick válido do Minecraft (3 a 20 caracteres; no Bedrock inclua o ponto, ex.: .SeuNick)."
            }
        if not EMAIL_PATTERN.match(clean_email) or len(clean_email) > 120:
            return HTTPStatus.BAD_REQUEST, {"error": "Informe um e-mail válido para o comprovante do Mercado Pago."}
        if clean_tier not in {"MONTHLY", "LIFETIME"}:
            return HTTPStatus.BAD_REQUEST, {"error": "Plano inválido. Escolha MONTHLY ou LIFETIME."}
        if clean_method not in {"PIX", "CARD"}:
            return HTTPStatus.BAD_REQUEST, {"error": "Método inválido. Escolha PIX ou CARD."}

        player = lookup_known_player(self._db_config, clean_nick)
        if not player:
            return HTTPStatus.NOT_FOUND, {
                "error": (
                    f"Nick '{clean_nick}' ainda não entrou no Nemeton. Entre uma vez na Clareira "
                    "(nemeton.olua.me ou b.nemeton.olua.me:59460) antes de apoiar para evitar erro de digitação."
                )
            }

        if player["active_tier"] == "LIFETIME":
            return HTTPStatus.CONFLICT, {
                "error": f"{player['player_name']} já possui Apoiador Vitalício ativo na Clareira!"
            }

        order_id = str(uuid.uuid4())
        amount_brl = self._mp.price_for_tier(clean_tier)
        plan_title = (
            f"Nemeton Apoiador Vitalício ({player['player_name']})"
            if clean_tier == "LIFETIME"
            else f"Nemeton Apoiador {self._mp.monthly_days}d ({player['player_name']})"
        )
        db_method = "PIX" if clean_method == "PIX" else "CHECKOUT_PRO"

        mp_payment_id: str | None = None
        mp_preference_id: str | None = None
        pix_qr_code: str | None = None
        pix_qr_base64: str | None = None
        checkout_url: str | None = None
        expires_at: dt.datetime | None = None

        if clean_method == "PIX":
            res = create_pix_payment(self._mp, order_id, amount_brl, plan_title, clean_email)
            mp_payment_id = res["mp_payment_id"]
            pix_qr_code = res["pix_qr_code"]
            pix_qr_base64 = res["pix_qr_base64"]
            expires_at = res["expires_at"].replace(tzinfo=None)
        else:
            res = create_checkout_pro(self._mp, order_id, plan_title, amount_brl, clean_email)
            mp_preference_id = res["mp_preference_id"]
            checkout_url = res["checkout_url"]
            expires_at = (dt.datetime.now(dt.timezone.utc) + dt.timedelta(hours=2)).replace(tzinfo=None)

        conn = pymysql.connect(**self._db_config)
        try:
            with conn.cursor() as cur:
                cur.execute(
                    """
                    INSERT INTO supporter_orders(
                      order_id, player_uuid, player_name, tier, payment_method, amount_brl,
                      status, mp_payment_id, mp_preference_id, payer_email,
                      pix_qr_code, pix_qr_base64, checkout_url, expires_at
                    )
                    VALUES (%s, %s, %s, %s, %s, %s, 'PENDING', %s, %s, %s, %s, %s, %s, %s)
                    """,
                    (
                        order_id,
                        player["player_uuid"],
                        player["player_name"],
                        clean_tier,
                        db_method,
                        str(amount_brl),
                        mp_payment_id,
                        mp_preference_id,
                        clean_email,
                        pix_qr_code,
                        pix_qr_base64,
                        checkout_url,
                        expires_at,
                    ),
                )
                cur.execute("SELECT * FROM supporter_orders WHERE order_id = %s", (order_id,))
                row = cur.fetchone()
        finally:
            conn.close()

        if not row:
            raise RuntimeError("Pedido criado mas nao encontrado no banco.")
        return HTTPStatus.CREATED, serialize_order_public(row)

    def get_order(self, order_id: str, allow_sync: bool) -> dict[str, Any] | None:
        if not ORDER_ID_PATTERN.match(order_id):
            return None
        row = self._fetch_order_row(order_id)
        if not row:
            return None
        if allow_sync and str(row.get("status")).upper() == "PENDING" and self._mp.enabled:
            if self._can_sync_now(order_id):
                self._sync_pending_order(row)
                refreshed = self._fetch_order_row(order_id)
                if refreshed:
                    row = refreshed
        return serialize_order_public(row)

    def process_webhook_payment(self, mp_payment_id: str) -> bool:
        if not self._mp.enabled or not mp_payment_id.strip():
            return False
        payment = fetch_payment(self._mp, mp_payment_id.strip())
        order_id = str(payment.get("external_reference") or "").strip()
        if not ORDER_ID_PATTERN.match(order_id):
            return False
        row = self._fetch_order_row(order_id)
        if not row:
            return False
        return self._apply_mp_payment_to_order(row, payment)

    def _can_sync_now(self, order_id: str) -> bool:
        now = time.monotonic()
        with self._sync_lock:
            last = self._last_sync_by_order.get(order_id, 0.0)
            if (now - last) < 4.0:
                return False
            self._last_sync_by_order[order_id] = now
            return True

    def _sync_pending_order(self, row: dict[str, Any]) -> None:
        order_id = str(row["order_id"])
        try:
            mp_payment_id = str(row.get("mp_payment_id") or "").strip()
            if mp_payment_id:
                payment = fetch_payment(self._mp, mp_payment_id)
                self._apply_mp_payment_to_order(row, payment)
                return
            candidates = search_payments_by_reference(self._mp, order_id)
            for candidate in candidates:
                if self._apply_mp_payment_to_order(row, candidate):
                    return
        except MercadoPagoError as exc:
            LOGGER.warning("Falha leve ao sincronizar pedido %s com Mercado Pago: %s", order_id, exc)

    def _apply_mp_payment_to_order(self, row: dict[str, Any], payment: dict[str, Any]) -> bool:
        order_id = str(row["order_id"])
        expected_amount = Decimal(str(row["amount_brl"]))
        payment_id = str(payment.get("id") or "").strip()
        mp_status = str(payment.get("status") or "").strip().lower()

        if is_payment_approved_for_order(payment, order_id, expected_amount):
            conn = pymysql.connect(**self._db_config)
            try:
                with conn.cursor() as cur:
                    cur.execute(
                        """
                        UPDATE supporter_orders
                        SET status = 'APPROVED',
                            mp_payment_id = COALESCE(mp_payment_id, %s),
                            approved_at = COALESCE(approved_at, UTC_TIMESTAMP(3))
                        WHERE order_id = %s AND status = 'PENDING'
                        """,
                        (payment_id or None, order_id),
                    )
                    updated = cur.rowcount > 0
            finally:
                conn.close()
            if updated:
                self._cache.invalidate()
                LOGGER.info("Pedido %s aprovado via Mercado Pago (payment_id=%s).", order_id, payment_id)
            return True

        if mp_status in {"rejected", "cancelled", "refunded", "charged_back"}:
            next_status = "EXPIRED" if mp_status == "cancelled" else "REJECTED"
            conn = pymysql.connect(**self._db_config)
            try:
                with conn.cursor() as cur:
                    cur.execute(
                        """
                        UPDATE supporter_orders
                        SET status = %s,
                            mp_payment_id = COALESCE(mp_payment_id, %s)
                        WHERE order_id = %s AND status = 'PENDING'
                        """,
                        (next_status, payment_id or None, order_id),
                    )
            finally:
                conn.close()
        return False

    def _fetch_order_row(self, order_id: str) -> dict[str, Any] | None:
        conn = pymysql.connect(**self._db_config)
        try:
            with conn.cursor() as cur:
                cur.execute("SELECT * FROM supporter_orders WHERE order_id = %s LIMIT 1", (order_id,))
                return cur.fetchone()
        finally:
            conn.close()


def make_handler(
    cache: LiveCache,
    checkout: CheckoutService,
    mp_config: PaymentConfig,
) -> type[BaseHTTPRequestHandler]:
    checkout_limiter = RateLimiter(max_hits=8, window_seconds=300.0)
    lookup_limiter = RateLimiter(max_hits=40, window_seconds=60.0)

    class Handler(BaseHTTPRequestHandler):
        def log_message(self, format: str, *args: object) -> None:
            LOGGER.info("%s - %s", self.address_string(), format % args)

        def _client_ip(self) -> str:
            forwarded = self.headers.get("X-Real-IP") or self.headers.get("X-Forwarded-For") or ""
            first = forwarded.split(",")[0].strip()
            return first or self.client_address[0]

        def _send_json(self, status: HTTPStatus, payload: bytes | dict[str, Any]) -> None:
            encoded = (
                payload
                if isinstance(payload, bytes)
                else json.dumps(payload, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
            )
            self.send_response(status.value)
            self.send_header("Content-Type", "application/json; charset=utf-8")
            self.send_header("Cache-Control", "no-store")
            self.send_header("X-Content-Type-Options", "nosniff")
            self.send_header("Content-Length", str(len(encoded)))
            self.end_headers()
            self.wfile.write(encoded)

        def _read_json_body(self) -> dict[str, Any] | None:
            raw_len = self.headers.get("Content-Length", "0").strip()
            try:
                length = int(raw_len)
            except ValueError:
                return None
            if length < 0 or length > MAX_JSON_BODY_BYTES:
                return None
            if length == 0:
                return {}
            body = self.rfile.read(length)
            try:
                parsed = json.loads(body.decode("utf-8"))
                return parsed if isinstance(parsed, dict) else None
            except (UnicodeDecodeError, json.JSONDecodeError):
                return None

        def do_GET(self) -> None:
            parsed = urlparse(self.path)
            path = parsed.path.rstrip("/")
            query = parse_qs(parsed.query)

            if path == "/api/health":
                try:
                    ok = cache.check_health()
                    status = HTTPStatus.OK if ok else HTTPStatus.SERVICE_UNAVAILABLE
                    self._send_json(status, {"ok": ok})
                except Exception:
                    LOGGER.exception("Falha no healthcheck da API")
                    self._send_json(HTTPStatus.SERVICE_UNAVAILABLE, {"ok": False})
                return

            if path == "/api/live":
                try:
                    self._send_json(HTTPStatus.OK, cache.get_payload())
                except Exception:
                    LOGGER.exception("Falha ao consultar snapshot ao vivo no MariaDB")
                    self._send_json(
                        HTTPStatus.SERVICE_UNAVAILABLE,
                        {"error": "Dados ao vivo temporariamente indisponíveis."},
                    )
                return

            if path == "/api/supporter/plans":
                self._send_json(HTTPStatus.OK, checkout.plans_payload())
                return

            if path == "/api/supporter/player":
                if not lookup_limiter.allow(self._client_ip()):
                    self._send_json(HTTPStatus.TOO_MANY_REQUESTS, {"error": "Muitas consultas. Aguarde alguns segundos."})
                    return
                raw_nick = (query.get("nick") or [""])[0]
                try:
                    found = lookup_known_player(cache._db_config, raw_nick)
                except Exception:
                    LOGGER.exception("Falha ao buscar jogador conhecido")
                    self._send_json(HTTPStatus.SERVICE_UNAVAILABLE, {"error": "Não foi possível validar o nick agora."})
                    return
                if not found:
                    self._send_json(
                        HTTPStatus.NOT_FOUND,
                        {
                            "found": False,
                            "error": "Nick ainda não registrado na Clareira. Entre uma vez no servidor antes de apoiar.",
                        },
                    )
                    return
                self._send_json(
                    HTTPStatus.OK,
                    {
                        "found": True,
                        "playerName": found["player_name"],
                        "activeTier": found["active_tier"],
                        "activeExpiresAt": found["active_expires_at"],
                    },
                )
                return

            if path.startswith("/api/supporter/orders/"):
                if not lookup_limiter.allow(self._client_ip()):
                    self._send_json(HTTPStatus.TOO_MANY_REQUESTS, {"error": "Muitas consultas. Aguarde alguns segundos."})
                    return
                order_id = path.split("/")[-1]
                allow_sync = (query.get("sync") or ["0"])[0] in {"1", "true", "yes"}
                try:
                    order = checkout.get_order(order_id, allow_sync=allow_sync)
                except Exception:
                    LOGGER.exception("Falha ao consultar pedido %s", order_id)
                    self._send_json(HTTPStatus.SERVICE_UNAVAILABLE, {"error": "Erro ao consultar pedido."})
                    return
                if not order:
                    self._send_json(HTTPStatus.NOT_FOUND, {"error": "Pedido não encontrado."})
                    return
                self._send_json(HTTPStatus.OK, order)
                return

            self._send_json(HTTPStatus.NOT_FOUND, {"error": "Rota não encontrada."})

        def do_POST(self) -> None:
            parsed = urlparse(self.path)
            path = parsed.path.rstrip("/")
            query = parse_qs(parsed.query)

            if path == "/api/supporter/checkout":
                if not checkout_limiter.allow(self._client_ip()):
                    self._send_json(
                        HTTPStatus.TOO_MANY_REQUESTS,
                        {"error": "Muitas tentativas de checkout. Aguarde alguns minutos e tente novamente."},
                    )
                    return
                body = self._read_json_body()
                if body is None:
                    self._send_json(HTTPStatus.BAD_REQUEST, {"error": "JSON inválido."})
                    return
                try:
                    status, payload = checkout.create_order(
                        nick=str(body.get("nick") or ""),
                        email=str(body.get("email") or ""),
                        tier=str(body.get("tier") or ""),
                        method=str(body.get("method") or "PIX"),
                    )
                    self._send_json(status, payload)
                except MercadoPagoError as exc:
                    LOGGER.warning("Erro Mercado Pago ao criar checkout: %s", exc)
                    self._send_json(
                        HTTPStatus(exc.status_code) if exc.status_code in {400, 502, 503} else HTTPStatus.BAD_GATEWAY,
                        {"error": str(exc)},
                    )
                except Exception:
                    LOGGER.exception("Erro interno ao criar checkout de apoiador")
                    self._send_json(
                        HTTPStatus.INTERNAL_SERVER_ERROR,
                        {"error": "Não foi possível iniciar o pagamento agora."},
                    )
                return

            if path == "/api/webhooks/mercadopago":
                body = self._read_json_body() or {}
                data_obj = body.get("data") if isinstance(body.get("data"), dict) else {}
                payment_id = (
                    (query.get("data.id") or [""])[0].strip()
                    or (query.get("id") or [""])[0].strip()
                    or str(data_obj.get("id") or "").strip()
                    or str(body.get("id") or "").strip()
                )
                event_type = (
                    (query.get("type") or [""])[0].strip().lower()
                    or (query.get("topic") or [""])[0].strip().lower()
                    or str(body.get("type") or body.get("topic") or "").strip().lower()
                )

                if mp_config.has_webhook_secret:
                    valid_sig = verify_webhook_signature(
                        self.headers.get("x-signature"),
                        self.headers.get("x-request-id"),
                        payment_id,
                        mp_config.webhook_secret,
                    )
                    if not valid_sig:
                        LOGGER.warning("Webhook Mercado Pago rejeitado por assinatura HMAC inválida.")
                        self._send_json(HTTPStatus.UNAUTHORIZED, {"error": "Assinatura inválida."})
                        return

                if not payment_id or (event_type and event_type not in {"payment", "payment.updated", "payment.created"}):
                    self._send_json(HTTPStatus.OK, {"received": True, "ignored": True})
                    return

                try:
                    checkout.process_webhook_payment(payment_id)
                except MercadoPagoError as exc:
                    LOGGER.warning("Webhook Mercado Pago falhou ao consultar pagamento %s: %s", payment_id, exc)
                    self._send_json(HTTPStatus.BAD_GATEWAY, {"error": "Falha ao validar pagamento no Mercado Pago."})
                    return
                except Exception:
                    LOGGER.exception("Erro ao processar webhook Mercado Pago payment_id=%s", payment_id)
                    self._send_json(HTTPStatus.INTERNAL_SERVER_ERROR, {"error": "Erro interno no webhook."})
                    return

                self._send_json(HTTPStatus.OK, {"received": True})
                return

            self._send_json(HTTPStatus.NOT_FOUND, {"error": "Rota não encontrada."})

    return Handler


def main() -> None:
    db_config = build_db_config()
    mp_config = load_payment_config()
    cache = LiveCache(db_config, CACHE_TTL_SECONDS)
    checkout = CheckoutService(db_config, mp_config, cache)
    port = int(os.environ.get("API_PORT", "8090"))
    server = ThreadingHTTPServer(("0.0.0.0", port), make_handler(cache, checkout, mp_config))
    LOGGER.info(
        "Nemeton API ouvindo na porta %d (cache=%.0fs, mercadopago=%s, webhook_hmac=%s)",
        port,
        CACHE_TTL_SECONDS,
        "enabled" if mp_config.enabled else "disabled",
        "strict" if mp_config.has_webhook_secret else "authoritative-api-verify",
    )
    server.serve_forever()


if __name__ == "__main__":
    main()
