from __future__ import annotations

import datetime as dt
import json
import logging
import os
import threading
import time
from http import HTTPStatus
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from typing import Any
from urllib.parse import urlparse
from zoneinfo import ZoneInfo

import pymysql
from pymysql.cursors import DictCursor

logging.basicConfig(level=logging.INFO, format="%(asctime)s [%(levelname)s] %(message)s")
LOGGER = logging.getLogger("nemeton-live-api")

BELEM_TZ = ZoneInfo(os.environ.get("TZ", "America/Belem"))
CACHE_TTL_SECONDS = max(5.0, float(os.environ.get("API_CACHE_TTL_SECONDS", "15")))
SUPPLY_DROP_TIMES: tuple[str, ...] = ("14:00", "20:00", "23:00")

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
        "read_timeout": 4,
        "write_timeout": 4,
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


class LiveCache:
    def __init__(self, db_config: dict[str, Any], ttl_seconds: float) -> None:
        self._db_config = db_config
        self._ttl = ttl_seconds
        self._lock = threading.Lock()
        self._cached_payload: bytes | None = None
        self._cached_at: float = 0.0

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


def make_handler(cache: LiveCache) -> type[BaseHTTPRequestHandler]:
    class Handler(BaseHTTPRequestHandler):
        def log_message(self, format: str, *args: object) -> None:
            LOGGER.info("%s - %s", self.address_string(), format % args)

        def _send_json(self, status: HTTPStatus, payload: bytes) -> None:
            self.send_response(status.value)
            self.send_header("Content-Type", "application/json; charset=utf-8")
            self.send_header("Cache-Control", "no-store")
            self.send_header("X-Content-Type-Options", "nosniff")
            self.send_header("Content-Length", str(len(payload)))
            self.end_headers()
            self.wfile.write(payload)

        def do_GET(self) -> None:
            path = urlparse(self.path).path.rstrip("/")
            if path == "/api/health":
                try:
                    ok = cache.check_health()
                    status = HTTPStatus.OK if ok else HTTPStatus.SERVICE_UNAVAILABLE
                    body = json.dumps({"ok": ok}).encode("utf-8")
                    self._send_json(status, body)
                except Exception:
                    LOGGER.exception("Falha no healthcheck da API")
                    self._send_json(HTTPStatus.SERVICE_UNAVAILABLE, b'{"ok":false}')
                return

            if path == "/api/live":
                try:
                    payload = cache.get_payload()
                    self._send_json(HTTPStatus.OK, payload)
                except Exception:
                    LOGGER.exception("Falha ao consultar snapshot ao vivo no MariaDB")
                    self._send_json(
                        HTTPStatus.SERVICE_UNAVAILABLE,
                        b'{"error":"Dados ao vivo temporariamente indisponiveis."}',
                    )
                return

            self._send_json(HTTPStatus.NOT_FOUND, b'{"error":"Rota nao encontrada."}')

    return Handler


def main() -> None:
    db_config = build_db_config()
    cache = LiveCache(db_config, CACHE_TTL_SECONDS)
    port = int(os.environ.get("API_PORT", "8090"))
    server = ThreadingHTTPServer(("0.0.0.0", port), make_handler(cache))
    LOGGER.info("Nemeton Live API (read-only) ouvindo na porta %d (cache=%.0fs)", port, CACHE_TTL_SECONDS)
    server.serve_forever()


if __name__ == "__main__":
    main()
