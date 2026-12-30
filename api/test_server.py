from __future__ import annotations

import datetime as dt
import hashlib
import hmac
import sys
import types
import unittest
from decimal import Decimal
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
if "pymysql" not in sys.modules:
    fake_pymysql = types.ModuleType("pymysql")
    fake_cursors = types.ModuleType("pymysql.cursors")
    fake_cursors.DictCursor = object  # type: ignore[attr-defined]
    fake_pymysql.cursors = fake_cursors  # type: ignore[attr-defined]
    sys.modules["pymysql"] = fake_pymysql
    sys.modules["pymysql.cursors"] = fake_cursors

import mercadopago
import server


class LiveApiUnitTest(unittest.TestCase):
    def test_season_key_formats_belem_year_month(self) -> None:
        sample = dt.datetime(2026, 12, 30, 1, 30, tzinfo=dt.timezone.utc)
        self.assertEqual(server.current_season_key(sample), "2026-12")

    def test_weekly_highlight_boss_matches_crown_rules_modulo(self) -> None:
        sample = dt.datetime(2026, 12, 29, 18, 0, tzinfo=server.BELEM_TZ)
        iso = sample.isocalendar()
        expected_index = (iso.year * 53 + iso.week) % len(server.BOSS_CATALOG)
        self.assertEqual(server.weekly_highlight_boss(sample)["key"], server.BOSS_CATALOG[expected_index]["key"])

    def test_split_csv_names_cleans_whitespace(self) -> None:
        self.assertEqual(server.split_csv_names(" oLuaLascado ,  Ana , "), ["oLuaLascado", "Ana"])
        self.assertEqual(server.split_csv_names(None), [])

    def test_format_iso_handles_naive_and_none(self) -> None:
        self.assertIsNone(server.format_iso(None))
        formatted = server.format_iso(dt.datetime(2026, 12, 29, 20, 0, 0))
        self.assertIsNotNone(formatted)
        assert formatted is not None
        self.assertTrue(formatted.startswith("2026-12-29T17:00:00"))

    def test_webhook_hmac_validates_and_rejects_stale_or_tampered(self) -> None:
        secret = "super-secret-webhook-key-2026"
        data_id = "987654321"
        req_id = "req-abc-123"
        now = 1_767_060_000
        manifest = f"id:{data_id};request-id:{req_id};ts:{now};"
        sig = hmac.new(secret.encode(), manifest.encode(), hashlib.sha256).hexdigest()

        self.assertTrue(
            mercadopago.verify_webhook_signature(f"ts={now},v1={sig}", req_id, data_id, secret, now_ts=now + 10)
        )
        self.assertFalse(
            mercadopago.verify_webhook_signature(f"ts={now},v1={sig}", req_id, data_id, secret, now_ts=now + 900)
        )
        self.assertFalse(
            mercadopago.verify_webhook_signature(f"ts={now},v1=deadbeef", req_id, data_id, secret, now_ts=now)
        )

    def test_payment_approval_validates_status_currency_reference_and_amount(self) -> None:
        order_id = "11111111-2222-3333-4444-555555555555"
        good = {
            "status": "approved",
            "currency_id": "BRL",
            "external_reference": order_id,
            "transaction_amount": 9.90,
        }
        self.assertTrue(mercadopago.is_payment_approved_for_order(good, order_id, Decimal("9.90")))
        self.assertFalse(mercadopago.is_payment_approved_for_order({**good, "status": "pending"}, order_id, Decimal("9.90")))
        self.assertFalse(mercadopago.is_payment_approved_for_order({**good, "transaction_amount": 9.89}, order_id, Decimal("9.90")))
        self.assertFalse(mercadopago.is_payment_approved_for_order({**good, "currency_id": "USD"}, order_id, Decimal("9.90")))
        self.assertFalse(mercadopago.is_payment_approved_for_order({**good, "external_reference": "other"}, order_id, Decimal("9.90")))

    def test_rate_limiter_enforces_window_cap(self) -> None:
        limiter = server.RateLimiter(max_hits=2, window_seconds=60.0)
        self.assertTrue(limiter.allow("10.0.0.1"))
        self.assertTrue(limiter.allow("10.0.0.1"))
        self.assertFalse(limiter.allow("10.0.0.1"))
        self.assertTrue(limiter.allow("10.0.0.2"))

    def test_payment_config_price_lookup_and_placeholder_detection(self) -> None:
        cfg = mercadopago.PaymentConfig(
            access_token="APP_USR-demo",
            webhook_secret="change-me",
            public_base_url="https://nemeton.olua.me/",
            monthly_price_brl=Decimal("9.90"),
            lifetime_price_brl=Decimal("39.90"),
            monthly_days=30,
        )
        self.assertTrue(cfg.enabled)
        self.assertFalse(cfg.has_webhook_secret)
        self.assertEqual(cfg.price_for_tier("MONTHLY"), Decimal("9.90"))
        self.assertEqual(cfg.price_for_tier("LIFETIME"), Decimal("39.90"))
        self.assertEqual(cfg.notification_url(), "https://nemeton.olua.me/api/webhooks/mercadopago")


if __name__ == "__main__":
    unittest.main()
