import copy
import unittest
import tempfile
import csv
import json
from types import SimpleNamespace
from unittest.mock import patch
from pathlib import Path
from run import (load_config, schedule, parse_events, button_center, collect, preparation_buttons,
                 event_contract, matching_events, validate_event)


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

    def event(self, task="sos", attempt="attempt-1"):
        return dict(task=task, application_id=self.config["variants"][0]["application_id"],
                    variant="remediated", build_id="058149c-feature-sourcehash", attempt_id=attempt,
                    start_ns=1_000_000, end_ns=3_500_000, elapsed_ms=2.5, status="ok",
                    endpoint={"sos": "sos_local_result_frame_commit_v2",
                              "alerts": "alerts_populated_viewport_frame_commit_v2"}.get(task, "request_complete"),
                    **event_contract(self.config, task))

    def test_sos_requires_preparation_while_lists_time_destination_activation(self):
        self.assertEqual(["open_sos"], preparation_buttons("sos"))
        self.assertEqual([], preparation_buttons("alerts"))
        self.assertEqual("destination_activation", event_contract(self.config, "contacts")["trigger"])
        self.assertEqual("sos_submit", event_contract(self.config, "sos")["trigger"])

    def test_live_event_is_not_labeled_as_a_local_fixture(self):
        contract = event_contract(self.config, "live_routing")
        self.assertEqual("osrm-live", contract["data_source"])
        self.assertEqual("live-unversioned", contract["data_version"])
        self.assertNotEqual(contract["scenario"], event_contract(self.config, "sos")["scenario"])

    def test_previous_activity_completion_cannot_complete_this_attempt(self):
        older, fresh = self.event(attempt="old"), self.event(attempt="new")
        events = matching_events([older, fresh], "sos", fresh["application_id"], "new")
        self.assertEqual([fresh], events)

    def test_v2_accepts_matching_metadata_and_rejects_relabeling(self):
        event = self.event()
        validate = lambda e: validate_event(e, self.config, "sos", self.config["variants"][0], "attempt-1")
        self.assertEqual(("ok", ""), validate(event))
        for field in ["contract_version", "scenario", "data_source", "data_version", "input_boundary", "trigger", "attempt_id"]:
            changed = event | {field: "wrong"}
            self.assertEqual("contract_mismatch", validate(changed)[0], field)
        self.assertEqual("contract_mismatch", validate(event | {"endpoint": "spinner_drawn"})[0])

    def test_mixed_or_inconsistent_clocks_are_not_accepted(self):
        for change in [{"end_ns": 0}, {"elapsed_ms": float("nan")}, {"elapsed_ms": 99}, {"start_ns": "100"}]:
            event = self.event() | change
            self.assertEqual("invalid_timing", validate_event(event, self.config, "sos",
                             self.config["variants"][0], "attempt-1")[0])

    def test_empty_error_and_cancellation_are_retained_as_distinct_outcomes(self):
        for status in ["empty", "error", "cancelled"]:
            event = self.event("alerts") | {"status": status, "endpoint": f"alerts_{status}_frame_commit_v2"}
            self.assertEqual(status, validate_event(event, self.config, "alerts",
                             self.config["variants"][0], "attempt-1")[0])

    def test_candidate_and_unversioned_build_validation_remains_enforced(self):
        for change, expected in [({"variant": "invented-optimized"}, "variant_mismatch"),
                                 ({"build_id": "local-unversioned"}, "unversioned_build")]:
            self.assertEqual(expected, validate_event(self.event() | change, self.config, "sos",
                             self.config["variants"][0], "attempt-1")[0])

    def test_complete_collection_prepares_sos_and_uses_app_time(self):
        self.config["tasks"] = ["sos"]
        self.config["trials_per_task"] = 1
        calls, active = [], {}
        def adb_response(command, **kwargs):
            args = command[3:]
            calls.append(args)
            if args[:3] == ["shell", "am", "start"] and "attempt_id" in args:
                active["id"] = args[args.index("attempt_id")+1]
            if args[:3] == ["shell", "getprop", "ro.build.version.release"]:
                out = "16"
            elif args[:3] == ["shell", "dumpsys", "package"]:
                out = "versionCode=1"
            elif args[:4] == ["shell", "cmd", "package", "compile"]:
                out = "Success"
            elif args[:2] == ["shell", "cat"]:
                out = ('<?xml version="1.0"?><hierarchy>'
                       '<node content-desc="open_sos" enabled="true" bounds="[0,0][20,20]"/>'
                       '<node content-desc="task_sos" enabled="true" bounds="[20,20][40,40]"/></hierarchy>')
            elif args[:2] == ["logcat", "-d"]:
                import json
                out = "I/EVACUAID_BENCH: " + json.dumps(self.event(attempt=active["id"]))
            else:
                out = ""
            return SimpleNamespace(returncode=0, stdout=out, stderr="")
        with tempfile.TemporaryDirectory() as tmp:
            args = SimpleNamespace(out=str(Path(tmp)/"run"), device="test", adb="adb")
            with patch("run.subprocess.run", side_effect=adb_response):
                collect(args, self.config)
            with (Path(args.out)/"trials.csv").open(encoding="utf-8") as handle:
                row = next(csv.DictReader(handle))
            self.assertEqual("ok", row["status"])
            self.assertEqual("2.5", row["elapsed_ms"])
            self.assertEqual("evacuaid-diagnostics-v2", row["contract_version"])
            self.assertEqual([["shell", "input", "tap", "10", "10"], ["shell", "input", "tap", "30", "30"]],
                             [c for c in calls if c[:3] == ["shell", "input", "tap"]])

    def test_feature_resource_tags_preserve_human_accessibility_labels(self):
        xml = ('<?xml version="1.0"?><hierarchy><node resource-id="task_sos" text="Simulate SOS" '
               'content-desc="" enabled="true" bounds="[10,20][30,60]" /></hierarchy>')
        self.assertEqual((20, 40), button_center(xml, "task_sos"))
        self.assertIsNone(button_center(xml.replace('enabled="true"', 'enabled="false"'), "task_sos"))

    def test_legacy_config_and_mixed_live_feature_collection_are_rejected(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp)/"config.json"
            for changed in [self.config | {"protocol_version": "evacuaid-diagnostics-v1"},
                            self.config | {"tasks": ["alerts", "live_routing"]}]:
                path.write_text(json.dumps(changed), encoding="utf-8")
                with self.assertRaises(ValueError):
                    load_config(path)


if __name__ == "__main__":
    unittest.main()
