import copy
import unittest
import tempfile
import csv
from types import SimpleNamespace
from unittest.mock import patch
from pathlib import Path
from run import load_config, schedule, parse_events, button_center, collect


class RunnerTests(unittest.TestCase):
    def setUp(self):
        self.config = load_config(Path(__file__).with_name("config.json"))

    def test_provisional_adjustable_counts_and_reproducibility(self):
        self.assertEqual(5, self.config["planning_device_count"])
        self.assertIn("provisional", self.config["approval_status"])
        rows = schedule(self.config, "A")
        self.assertEqual(30, len(rows))
        self.assertEqual(rows, schedule(self.config, "A"))
        changed = copy.deepcopy(self.config)
        changed["trials_per_task"] = 2
        self.assertEqual(12, len(schedule(changed, "A")))

    def test_each_task_variant_is_repeated_equally(self):
        self.config["variants"] *= 2
        rows = schedule(self.config, "B")
        self.assertEqual(list(range(1, 61)), [r["test_order"] for r in rows])
        for task in self.config["tasks"]:
            self.assertEqual(10, sum(r["task"] == task for r in rows))

    def test_missing_and_malformed_log_does_not_invent_measurements(self):
        self.assertEqual([], parse_events("EVACUAID_BENCH: {broken"))
        event = parse_events('I/EVACUAID_BENCH(10): {"task":"sos","status":"cancelled"}')
        self.assertEqual("cancelled", event[0]["status"])

    def test_button_lookup_uses_semantics_not_fixed_pixel_coordinates(self):
        xml = '<?xml version="1.0"?><hierarchy><node content-desc="task_sos" enabled="true" bounds="[10,20][30,60]" /></hierarchy>'
        self.assertEqual((20, 40), button_center(xml, "task_sos"))
        self.assertIsNone(button_center(xml, "task_contacts"))

    def test_disconnected_device_retains_every_scheduled_failure(self):
        with tempfile.TemporaryDirectory() as tmp:
            args = SimpleNamespace(out=str(Path(tmp) / "run"), device="missing", adb="adb")
            with patch("run.subprocess.run", side_effect=FileNotFoundError("no adb")):
                collect(args, self.config)
            with (Path(args.out) / "trials.csv").open(encoding="utf-8") as handle:
                rows = list(csv.DictReader(handle))
            self.assertEqual(30, len(rows))
            self.assertTrue(all(r["status"] == "setup_error" and r["elapsed_ms"] == "" for r in rows))

    def test_phase3_pilot_has_four_provisional_tasks_and_eight_attempts(self):
        pilot = load_config(Path(__file__).with_name("phase3-pilot.json"))
        self.assertEqual(["sos", "alerts", "route_overlay", "map_readiness"], pilot["tasks"])
        self.assertEqual(1, pilot["planning_device_count"])
        self.assertEqual(2, pilot["trials_per_task"])
        self.assertIn("PILOT ONLY", pilot["approval_status"])
        self.assertIn("NOT VALIDATED", pilot["primary_map_outcome"])
        self.assertNotIn("contacts", pilot["tasks"])
        self.assertIn("NOT VALIDATED", pilot["primary_route_outcome"])
        self.assertEqual("evacuaid-phase3-pilot-v2", pilot["protocol_version"])
        self.assertNotIn("map_failure", pilot["tasks"])
        attempts = schedule(pilot, "temporary-phone-1")
        self.assertEqual(8, len(attempts))
        self.assertEqual(attempts, schedule(pilot, "temporary-phone-1"))
        for task in pilot["tasks"]:
            self.assertEqual(2, sum(row["task"] == task for row in attempts))
        self.assertTrue(all(row["variant"]["name"] == "unoptimized-candidate" for row in attempts))



if __name__ == "__main__":
    unittest.main()
