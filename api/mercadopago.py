from __future__ import annotations

import datetime as dt
import hashlib
import hmac
import json
import os
import time
import urllib.error
import urllib.parse
import urllib.request
from dataclasses import dataclass
from decimal import Decimal, InvalidOperation, ROUND_HALF_UP
from typing import Any

API_BASE_URL = "https://api.mercadopago.com"
WEBHOOK_MAX_AGE_SECONDS = 600
PIX_EXPIRATION_MINUTES = 30
REQUEST_TIMEOUT_SECONDS = 12


class MercadoPagoError(RuntimeError):
    def __init__(self, message: str, status_code: int = 502) -> None:
        super().__init__(message)
        self.status_code = status_code


@dataclass(frozen=True)
class PaymentConfig:
    access_token: str
    webhook_secret: str
    public_base_url: str
    monthly_price_brl: Decimal
    lifetime_price_brl: Decimal
    monthly_days: int

    @property
    def enabled(self) -> bool:
        return bool(self.access_token) and not self.access_token.lower().startswith("replace-with-")

    @property
    def has_webhook_secret(self) -> bool:
        secret = self.webhook_secret.strip()
        if len(secret) < 16:
            return False
        return secret.lower() not in {"change-me", "changeme", "replace-with-secret"}

    def price_for_tier(self, tier: str) -> Decimal:
        if tier == "MONTHLY":
            return self.monthly_price_brl
        if tier == "LIFETIME":
            return self.lifetime_price_brl
        raise ValueError(f"Tier invalido: {tier}")

    def notification_url(self) -> str:
        return f"{self.public_base_url.rstrip('/')}/api/webhooks/mercadopago"


def _parse_brl(raw: str, fallback: str) -> Decimal:
    candidate = (raw or fallback).strip().replace(",", ".")
    try:
        value = Decimal(candidate).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)
        if value <= Decimal("0.00"):
            raise ValueError("Preco deve ser positivo")
        return value
    except (InvalidOperation, ValueError):
        return Decimal(fallback)


def load_payment_config() -> PaymentConfig:
    return PaymentConfig(
        access_token=os.environ.get("MP_ACCESS_TOKEN", "").strip(),
        webhook_secret=os.environ.get("MP_WEBHOOK_SECRET", "").strip(),
        public_base_url=os.environ.get("PUBLIC_BASE_URL", "https://nemeton.olua.me").strip() or "https://nemeton.olua.me",
        monthly_price_brl=_parse_brl(os.environ.get("SUPPORTER_MONTHLY_PRICE_BRL", "9.90"), "9.90"),
        lifetime_price_brl=_parse_brl(os.environ.get("SUPPORTER_LIFETIME_PRICE_BRL", "39.90"), "39.90"),
        monthly_days=max(1, int(os.environ.get("SUPPORTER_MONTHLY_DAYS", "30"))),
    )


def verify_webhook_signature(
    x_signature: str | None,
    x_request_id: str | None,
    data_id: str | None,
    webhook_secret: str,
    now_ts: int | None = None,
) -> bool:
    secret = webhook_secret.strip()
    if not secret or not x_signature or not x_request_id or not data_id:
        return False

    ts_raw: str | None = None
    v1_raw: str | None = None
    for part in x_signature.split(","):
        if "=" not in part:
            continue
        k, v = part.split("=", 1)
        key = k.strip().lower()
        val = v.strip()
        if key == "ts":
            ts_raw = val
        elif key == "v1":
            v1_raw = val

    if not ts_raw or not v1_raw:
        return False

    try:
        ts_val = int(ts_raw)
    except ValueError:
        return False

    if ts_val > 10_000_000_000:
        ts_val //= 1000
    current = int(time.time()) if now_ts is None else now_ts
    if abs(current - ts_val) > WEBHOOK_MAX_AGE_SECONDS:
        return False

    manifest = f"id:{data_id.strip()};request-id:{x_request_id.strip()};ts:{ts_raw};"
    expected = hmac.new(secret.encode("utf-8"), manifest.encode("utf-8"), hashlib.sha256).hexdigest()
    return hmac.compare_digest(expected.lower(), v1_raw.lower())


def _mp_request(
    method: str,
    path: str,
    access_token: str,
    body: dict[str, Any] | None = None,
    idempotency_key: str | None = None,
) -> dict[str, Any]:
    headers: dict[str, str] = {
        "Authorization": f"Bearer {access_token}",
        "Accept": "application/json",
    }
    encoded: bytes | None = None
    if body is not None:
        headers["Content-Type"] = "application/json"
        encoded = json.dumps(body, ensure_ascii=False).encode("utf-8")
    if idempotency_key:
        headers["X-Idempotency-Key"] = idempotency_key

    req = urllib.request.Request(f"{API_BASE_URL}{path}", data=encoded, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=REQUEST_TIMEOUT_SECONDS) as response:
            raw = response.read().decode("utf-8")
            parsed = json.loads(raw)
            if not isinstance(parsed, dict):
                raise MercadoPagoError("Resposta inesperada do Mercado Pago.")
            return parsed
    except urllib.error.HTTPError as exc:
        detail = ""
        try:
            err_body = exc.read().decode("utf-8", errors="ignore")
            err_json = json.loads(err_body)
            detail = str(err_json.get("message") or "")
        except Exception:
            detail = ""
        msg = f"Mercado Pago recusou a operacao (HTTP {exc.code})"
        if detail:
            msg = f"{msg}: {detail}"
        raise MercadoPagoError(msg, status_code=502 if exc.code >= 500 else 400) from exc
    except urllib.error.URLError as exc:
        raise MercadoPagoError("Nao foi possivel conectar ao Mercado Pago agora.", status_code=503) from exc


def create_pix_payment(
    config: PaymentConfig,
    order_id: str,
    amount_brl: Decimal,
    description: str,
    payer_email: str,
) -> dict[str, Any]:
    expires_utc = dt.datetime.now(dt.timezone.utc) + dt.timedelta(minutes=PIX_EXPIRATION_MINUTES)
    expires_iso = expires_utc.strftime("%Y-%m-%dT%H:%M:%S.000+00:00")
    payload = {
        "transaction_amount": float(amount_brl),
        "description": description,
        "payment_method_id": "pix",
        "external_reference": order_id,
        "notification_url": config.notification_url(),
        "date_of_expiration": expires_iso,
        "payer": {"email": payer_email},
    }
    data = _mp_request(
        "POST",
        "/v1/payments",
        config.access_token,
        body=payload,
        idempotency_key=f"nemeton-pix-{order_id}",
    )
    tx_data = data.get("point_of_interaction", {}).get("transaction_data", {})
    qr_code = str(tx_data.get("qr_code") or "").strip()
    qr_base64 = str(tx_data.get("qr_code_base64") or "").strip()
    payment_id = str(data.get("id") or "").strip()
    if not payment_id or not qr_code or not qr_base64:
        raise MercadoPagoError("Mercado Pago nao retornou o QR Code Pix.")
    return {
        "mp_payment_id": payment_id,
        "status": str(data.get("status") or "pending").lower(),
        "pix_qr_code": qr_code,
        "pix_qr_base64": f"data:image/png;base64,{qr_base64}",
        "expires_at": expires_utc,
    }


def create_checkout_pro(
    config: PaymentConfig,
    order_id: str,
    title: str,
    amount_brl: Decimal,
    payer_email: str,
) -> dict[str, Any]:
    base = config.public_base_url.rstrip("/")
    payload = {
        "items": [
            {
                "id": order_id,
                "title": title,
                "quantity": 1,
                "currency_id": "BRL",
                "unit_price": float(amount_brl),
            }
        ],
        "payer": {"email": payer_email},
        "external_reference": order_id,
        "notification_url": config.notification_url(),
        "statement_descriptor": "NEMETON",
        "auto_return": "approved",
        "back_urls": {
            "success": f"{base}/?pedido={order_id}&retorno=sucesso#ao-vivo",
            "pending": f"{base}/?pedido={order_id}&retorno=pendente#ao-vivo",
            "failure": f"{base}/?pedido={order_id}&retorno=falha#ao-vivo",
        },
    }
    data = _mp_request(
        "POST",
        "/checkout/preferences",
        config.access_token,
        body=payload,
        idempotency_key=f"nemeton-pref-{order_id}",
    )
    pref_id = str(data.get("id") or "").strip()
    init_point = str(data.get("init_point") or "").strip()
    if not pref_id or not init_point:
        raise MercadoPagoError("Mercado Pago nao retornou o link do Checkout Pro.")
    return {
        "mp_preference_id": pref_id,
        "checkout_url": init_point,
    }


def fetch_payment(config: PaymentConfig, payment_id: str) -> dict[str, Any]:
    safe_id = urllib.parse.quote(payment_id.strip(), safe="")
    return _mp_request("GET", f"/v1/payments/{safe_id}", config.access_token)


def search_payments_by_reference(config: PaymentConfig, order_id: str) -> list[dict[str, Any]]:
    qs = urllib.parse.urlencode(
        {
            "external_reference": order_id,
            "sort": "date_created",
            "criteria": "desc",
            "limit": "5",
        }
    )
    data = _mp_request("GET", f"/v1/payments/search?{qs}", config.access_token)
    results = data.get("results")
    if not isinstance(results, list):
        return []
    return [item for item in results if isinstance(item, dict)]


def is_payment_approved_for_order(payment: dict[str, Any], order_id: str, expected_amount_brl: Decimal) -> bool:
    status = str(payment.get("status") or "").strip().lower()
    if status != "approved":
        return False
    currency = str(payment.get("currency_id") or "").strip().upper()
    if currency != "BRL":
        return False
    ext_ref = str(payment.get("external_reference") or "").strip()
    if ext_ref != order_id:
        return False
    try:
        paid = Decimal(str(payment.get("transaction_amount"))).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)
    except (InvalidOperation, ValueError):
        return False
    return paid >= expected_amount_brl
