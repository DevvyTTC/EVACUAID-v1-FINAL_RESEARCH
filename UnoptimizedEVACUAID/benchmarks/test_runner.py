import copy
import unittest
import tempfile
import csv
from types import SimpleNamespace
from unittest.mock import patch
from pathlib import Path
from run import load_config, schedule, parse_events, button_center, collect, validate_completion


class RunnerTests(unittest.TestCase):
    def setUp(self):
        self.config = load_config(Path(__file__).with_name("config.json"))

    def test_provisional_adjustable_counts_and_reproducibility(self):
        self.assertEqual(5, self.config["planning_device_count"])
        self.assertIn("provisional", self.config["approval_status"])
        rows = schedule(self.config, "A")
        self.assertEqual(20, len(rows))
        self.assertEqual(rows, schedule(self.config, "A"))
        changed = copy.deepcopy(self.config)
        changed["trials_per_task"] = 2
        self.assertEqual(8, len(schedule(changed, "A")))

    def test_each_task_variant_is_repeated_equally(self):
        self.config["variants"] *= 2
        rows = schedule(self.config, "B")
        self.assertEqual(list(range(1, 41)), [r["test_order"] for r in rows])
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
            self.assertEqual(20, len(rows))
            self.assertTrue(all(r["status"] == "setup_error" and r["elapsed_ms"] == "" for r in rows))

    def test_phase3_pilot_has_four_provisional_tasks_and_eight_attempts(self):
        pilot = load_config(Path(__file__).with_name("phase3-pilot.json"))
        self.assertEqual(["sos", "alerts", "route_display", "map_readiness"], pilot["tasks"])
        self.assertEqual(1, pilot["planning_device_count"])
        self.assertEqual(2, pilot["trials_per_task"])
        self.assertIn("PILOT ONLY", pilot["approval_status"])
        self.assertIn("NOT VALIDATED", pilot["primary_map_outcome"])
        self.assertNotIn("contacts", pilot["tasks"])
        self.assertIn("NOT VALIDATED", pilot["primary_route_outcome"])
        self.assertEqual("evacuaid-visible-tasks-v3", pilot["protocol_version"])
        self.assertNotIn("map_failure", pilot["tasks"])
        attempts = schedule(pilot, "temporary-phone-1")
        self.assertEqual(8, len(attempts))
        self.assertEqual(attempts, schedule(pilot, "temporary-phone-1"))
        for task in pilot["tasks"]:
            self.assertEqual(2, sum(row["task"] == task for row in attempts))
        self.assertTrue(all(row["variant"]["name"] == "unoptimized-candidate" for row in attempts))


    def test_old_apk_and_wrong_endpoint_cannot_pass(self):
        e = {"task": "map_readiness", "status": "ok", "endpoint": "map_ui_frame_commit"}
        self.assertEqual("instrumentation_mismatch", validate_completion(e, "map_readiness", "new"))
        e.update(protocol=3, session_id="new")
        self.assertEqual("endpoint_mismatch", validate_completion(e, "map_readiness", "new"))
        e["endpoint"] = "map_tiles_frame_commit"
        self.assertEqual("ok", validate_completion(e, "map_readiness", "new"))
        self.assertEqual("instrumentation_mismatch", validate_completion(e, "map_readiness", "other"))
        e.update(status="timeout_blank_map", endpoint="map_tiles_timeout")
        self.assertEqual("timeout_blank_map", validate_completion(e, "map_readiness", "new"))

    def test_route_must_include_display_not_just_request(self):
        e = dict(protocol=3, session_id="trial", status="ok", endpoint="request_complete")
        self.assertEqual("endpoint_mismatch", validate_completion(e, "route_display", "trial"))
        e["endpoint"] = "route_display_frame_commit"
        self.assertEqual("ok", validate_completion(e, "route_display", "trial"))
        e.update(status="unavailable", endpoint="route_unavailable")
        self.assertEqual("unavailable", validate_completion(e, "route_display", "trial"))

    def test_contacts_config_is_rejected(self):
        import json
        invalid = copy.deepcopy(self.config)
        invalid["tasks"] = ["contacts"]
        with tempfile.TemporaryDirectory() as tmp:
            p = Path(tmp) / "old.json"
            p.write_text(json.dumps(invalid))
            with self.assertRaises(ValueError):
                load_config(p)

    def test_map_and_route_collect_matching_attempts(self):
        import json
        config = copy.deepcopy(self.config)
        config.update(tasks=["route_display", "map_readiness"], trials_per_task=1)
        state = {}
        def fake_adb(command, **kwargs):
            args = command[3:]
            output = ""
            if args[:3] == ["shell", "dumpsys", "package"]: output = "versionCode=1"
            elif args[:4] == ["shell", "cmd", "package", "compile"]: output = "Success"
            elif args[:3] == ["shell", "am", "start"]:
                state["task"] = args[args.index("task") + 1]
                state["session"] = args[args.index("session_id") + 1]
                self.assertIn("--el", args)
            elif args[:2] == ["shell", "cat"]:
                output = '<?xml version="1.0"?><hierarchy><node content-desc="task_' + state["task"] + '" enabled="true" bounds="[0,0][100,100]" /></hierarchy>'
            elif args[:2] == ["logcat", "-d"]:
                v = config["variants"][0]
                e = dict(task=state["task"], session_id=state["session"], protocol=3, status="ok",
                         application_id=v["application_id"], variant=v["name"], build_id="test-v3",
                         endpoint="map_tiles_frame_commit" if state["task"] == "map_readiness" else "route_display_frame_commit",
                         elapsed_ms=12.0, start_ns=1000000, end_ns=13000000)
                output = "I/EVACUAID_BENCH: " + json.dumps(e)
            return SimpleNamespace(stdout=output, stderr="", returncode=0)
        with tempfile.TemporaryDirectory() as tmp:
            args = SimpleNamespace(out=str(Path(tmp) / "run"), device="test", adb="adb")
            with patch("run.subprocess.run", side_effect=fake_adb):
                collect(args, config)
            with (Path(args.out) / "trials.csv").open() as f: rows = list(csv.DictReader(f))
            self.assertEqual(2, len(rows))
            self.assertTrue(all(r["status"] == "ok" and r["elapsed_ms"] == "12.0" for r in rows))
            self.assertEqual(2, len({r["session_id"] for r in rows}))


if __name__ == "__main__":
    unittest.main()
