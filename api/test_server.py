from __future__ import annotations

import datetime as dt
import sys
import types
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
if "pymysql" not in sys.modules:
    fake_pymysql = types.ModuleType("pymysql")
    fake_cursors = types.ModuleType("pymysql.cursors")
    fake_cursors.DictCursor = object  # type: ignore[attr-defined]
    fake_pymysql.cursors = fake_cursors  # type: ignore[attr-defined]
    sys.modules["pymysql"] = fake_pymysql
    sys.modules["pymysql.cursors"] = fake_cursors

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


if __name__ == "__main__":
    unittest.main()
