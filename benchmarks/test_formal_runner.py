"""Protocol checks for the single-phone formal collector; no physical device needed."""
import csv
import json
import subprocess
import tempfile
import unittest
from collections import Counter
from pathlib import Path
from types import SimpleNamespace
from unittest.mock import patch

import formal_runner as fr


class SimulatedPhone:
    """Simulated on-device log generator for dispatch, ledger and failure-path integration."""
    def __init__(self, *args):
        self.calls, self.current = [], {}
        self.fail_session = None

    def stop(self, pkg):
        self.calls.append(("stop", pkg))

    def identity(self, v, out):
        return "a" * 64

    def await_cool(self, cfg):
        return 0

    def conditions(self, cfg, ssid):
        return {"ssid": "test"}

    def shell(self, *args, **kwargs):
        self.calls.append(args)
        if args[0] == "getprop":
            return {"ro.product.model": "SM-G885F", "ro.build.version.release": "10"}.get(args[1], "test")
        if args[:2] == ("am", "start"):
            value = lambda key: args[args.index(key) + 1]
            pkg, activity = value("-n").split("/")
            task = value("task")
            if task == "map_readiness":
                assert activity == fr.LAUNCHER
            if task == "alerts":
                assert value("expected_alert_id") == "sim-" + "0" * 32
            self.current = dict(session_id=value("session_id"), task=task, protocol=4, status="ok",
                                build_id="build4", fixture="evacuaid-simulation-v1", application_id=pkg,
                                variant=("unoptimized" if "unoptimized" in pkg else "optimized") + "-candidate",
                                endpoint=fr.ENDPOINTS[task], elapsed_ms=16., start_ns=1000000, mark_start_ns=2000000,
                                end_ns=17000000, start_basis="touch_down")
            if task == "map_readiness":
                self.current.update(cache_only=value("benchmark_cache_only") == "true",
                                    viewport_width_px=800, viewport_height_px=1400,
                                    start_basis="process_start_elapsed_realtime")
        if args[0] == "cat":
            assert self.current["task"] != "map_readiness"
            return ('<?xml version="1.0"?><hierarchy><node content-desc="task_' + self.current["task"] +
                    '" enabled="true" bounds="[0,0][100,100]" /></hierarchy>')
        return ""

    def call(self, *args, **kwargs):
        event = self.current.copy()
        if event["session_id"] == self.fail_session:
            event["elapsed_ms"] = 0
        return "I/EVACUAID_BENCH: " + json.dumps(event)


class FormalTests(unittest.TestCase):
    def setUp(self):
        self.cfg = fr.load_formal(fr.HERE / "formal.json")
        self.plan = fr.schedule(self.cfg, "A8", "origin")

    def test_schedule_adjacent_unique(self):
        self.assertEqual(len(self.plan), 40)
        self.assertEqual(len({a["session_id"] for a in self.plan}), 40)
        self.assertEqual(len({a["attempt_id"] for a in self.plan}), 40)
        self.assertEqual(set(Counter(a["pair_id"] for a in self.plan).values()), {2})
        for i in range(0, 40, 2):
            a, b = self.plan[i:i+2]
            self.assertEqual((a["pair_id"],a["task"],a["trial"]), (b["pair_id"],b["task"],b["trial"]))
            self.assertNotEqual(a["variant"], b["variant"])

    def test_disconnected_device_keeps_40_unattempted(self):
        with tempfile.TemporaryDirectory() as d:
            args=SimpleNamespace(out=Path(d)/"run",device="A8",action="run",build_id="build4",adb="adb")
            with patch("formal_runner.subprocess.run", side_effect=FileNotFoundError()), self.assertRaises(OSError):
                fr.collect_formal(args, self.cfg)
            with (args.out / "trials.csv").open() as f:
                rows=list(csv.DictReader(f))
            self.assertEqual(len(rows),40)
            self.assertEqual({r["status"] for r in rows},{"not_attempted"})
            self.assertTrue(all(not r["elapsed_ms"] for r in rows))

    def test_warmups_formal_pair_failure_and_supplement(self):
        cfg, phone = self.cfg, SimulatedPhone()
        uid = "1"*32
        problem=fr.schedule(cfg, "A8", uid)[0]
        phone.fail_session = problem["session_id"]
        def backend(cfg, session, task):
            if task == "alerts":
                return "sim-"+"0"*32
        with tempfile.TemporaryDirectory() as d, patch.object(fr,"Device",return_value=phone), \
                patch.object(fr,"prepare_research_backend",side_effect=backend),patch.object(fr.time,"sleep"):
            args=SimpleNamespace(out=Path(d)/"run",device="A8",action="run",build_id="build4",adb="adb")
            with patch.object(fr.uuid,"uuid4",return_value=SimpleNamespace(hex=uid)):
                fr.collect_formal(args,cfg)
            def read(p):
                with p.open() as f:
                    return list(csv.DictReader(f))
            rows=read(args.out/"trials.csv")
            pairs=read(args.out/"official_pairs.csv")
            self.assertEqual((len(rows),len(pairs),len(read(args.out/"warmups.csv"))),(40,19,24))
            self.assertEqual(rows[0]["status"],"invalid_timing")
            self.assertFalse(rows[0]["elapsed_ms"])
            self.assertNotIn(rows[0]["pair_id"], {p["pair_id"] for p in pairs})
            map_launches=[c for c in phone.calls if c[:2]==("am","start") and "benchmark_cache_only" in c]
            self.assertEqual(sum(c[-1]=="false" for c in map_launches),4)
            self.assertEqual(sum(c[-1]=="true" for c in map_launches),12)
            self.assertEqual(sum(c[:2]==("input","tap") for c in phone.calls),48)
            self.assertEqual([int(r["actual_order"]) for r in rows], list(range(1,41)))
            args.reason = "Investigate inconsistent timing fields"
            source=args.out
            args.original_dir, args.attempt_id, args.action, args.out=source,rows[0]["attempt_id"],"diagnose",Path(d)/"diagnostic"
            fr.collect_formal(args,cfg)
            self.assertEqual(read(args.out/"diagnostics.csv")[0]["original_attempt_id"],rows[0]["attempt_id"])
            self.assertFalse((args.out/"official_pairs.csv").exists())
            self.assertEqual(pairs,read(source/"official_pairs.csv"))

    def test_map_logcat_timeout_recovers_matching_result_and_keeps_app_deadline(self):
        attempt = next(a for a in fr.schedule(self.cfg, "A8", "run", "warmup")
                       if a["task"] == "map_readiness")

        class SlowLogcatPhone(SimulatedPhone):
            def __init__(self, result):
                super().__init__()
                self.result = result
                self.read_timeouts = []

            def call(self, *args, timeout):
                self.read_timeouts.append(timeout)
                if len(self.read_timeouts) == 1:
                    raise subprocess.TimeoutExpired(args, timeout)
                self.current.update(self.result)
                matching = super().call(*args)
                self.current["session_id"] = "wrong-session"
                return matching + "\n" + super().call(*args)

        late_timing = dict(elapsed_ms=28004.0, end_ns=28_005_000_000)
        cases = [
            (dict(late_timing, status="timeout_frame_commit", endpoint="map_tiles_timeout"),
             "timeout_frame_commit"),
            (late_timing, "timeout"),
            ({}, "ok"),
        ]
        for result, expected in cases:
            with self.subTest(status=expected), tempfile.TemporaryDirectory() as d:
                phone = SlowLogcatPhone(result)
                row = fr.ledger([attempt], "A8")[0]
                with patch.object(fr, "prepare_research_backend"):
                    fr.run_attempt(phone, self.cfg, attempt, row, Path(d), "build4", "test", None)
                self.assertEqual(row["status"], expected)
                self.assertEqual(len(phone.read_timeouts), 2)
                self.assertEqual(phone.read_timeouts[-1], 15)
                evidence = Path(d) / "evidence" / attempt["attempt_id"]
                events = json.loads((evidence / "events.json").read_text())
                self.assertEqual([e["session_id"] for e in events], [attempt["session_id"]])
                self.assertNotIn("wrong-session", (evidence / "events.log").read_text())
                self.assertEqual("elapsed_ms" in row, expected == "ok")

    def test_cache_preflight_separate_from_formal_rows(self):
        cfg = fr.load_formal(fr.HERE / "formal-cache-preflight.json")
        phone = SimulatedPhone()
        def backend(cfg, session, task):
            if task == "alerts":
                return "sim-" + "0" * 32
        with tempfile.TemporaryDirectory() as d, patch.object(fr, "Device", return_value=phone), \
                patch.object(fr, "prepare_research_backend", side_effect=backend), \
                patch.object(fr.time, "sleep"), patch.object(fr.urllib.request, "urlopen") as health:
            health.return_value.__enter__.return_value.status = 200
            args = SimpleNamespace(out=Path(d)/"run", device="A8", action="run", build_id="build4", adb="adb")
            fr.collect_formal(args, cfg)
            def read(name):
                with (args.out/name).open() as f:
                    return list(csv.DictReader(f))
            rows, prep = read("trials.csv"), read("cache-preflights.csv")
            self.assertEqual((len(rows), len(prep), len(read("official_pairs.csv"))), (40, 10, 20))
            self.assertTrue(all(r["phase"] == "cache_preflight" and r["cache_only"] == "False" for r in prep))
            self.assertEqual({r["original_attempt_id"] for r in prep},
                             {r["attempt_id"] for r in rows if r["task"] == "map_readiness"})
            self.assertTrue(all(r["cache_only"] == "True" for r in rows if r["task"] == "map_readiness"))

    def test_malformed_timestamps_and_wrong_endpoint_fail(self):
        a=next(a for a in self.plan if a["task"]=="route_display")
        v=a["variant"]
        event=dict(protocol=4,task=a["task"],variant=v["name"],application_id=v["application_id"],
                   session_id=a["session_id"],fixture=self.cfg["fixture_version"],build_id="fixed",
                   endpoint=fr.ENDPOINTS[a["task"]],status="ok",start_basis="touch_down",
                   start_ns=1_000_000,mark_start_ns=1_100_000,end_ns=1_500_000,elapsed_ms=.5)
        for key,val in dict(start_ns=0,end_ns=1,elapsed_ms=float("nan"),mark_start_ns=100,
                            build_id="",endpoint="wrong",start_basis="fallback").items():
            with self.subTest(field=key):
                self.assertNotEqual(fr.validate(dict(event,**{key:val}),a,self.cfg,"fixed",False),"ok")
        self.assertEqual(fr.validate(event,a,self.cfg,"fixed",False),"ok")
