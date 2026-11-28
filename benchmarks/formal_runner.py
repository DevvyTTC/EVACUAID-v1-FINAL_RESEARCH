"""Collect four benchmark outcomes in five paired repetitions on the study Galaxy A8 Star."""
import argparse
import csv
import hashlib
import json
import math
import random
import re
import subprocess
import sys
import time
import uuid
import urllib.request
from collections import defaultdict
from datetime import datetime, timezone
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent / "UnoptimizedEVACUAID" / "benchmarks"))
from run import button_center, parse_events, prepare_research_backend

BUILDS = ("optimized-candidate", "unoptimized-candidate")
ENDPOINTS = {"sos": "sos_confirmation_frame_commit", "alerts": "alerts_result_frame_commit",
             "route_display": "route_display_frame_commit", "map_readiness": "map_tiles_frame_commit"}
LAUNCHER = "com.application.optimizedevacuaid.MainActivity"
FIELDS = ("collection_run_id pair_id trial pair_order test_order actual_order phase attempt_id original_attempt_id diagnostic_reason "
          "session_id task variant application_id device_id device_model android_version utc triggered status "
          "elapsed_ms start_ns end_ns mark_start_ns start_basis endpoint build_id installed_apk_sha256 fixture "
          "cache_only viewport_width_px viewport_height_px details").split()
PAIR_FIELDS = ("collection_run_id pair_id task trial optimized_attempt_id unoptimized_attempt_id "
               "optimized_ms unoptimized_ms difference_ms").split()


def load_formal(path):
    cfg = json.loads(Path(path).read_text(encoding="utf-8"))
    if (cfg["protocol_version"] != "evacuaid-launch-pairs-v4" or cfg["planning_device_count"] != 1
            or cfg["trials_per_task"] != 5 or len(cfg["tasks"]) != 4 or set(cfg["tasks"]) != set(ENDPOINTS)
            or len(cfg["variants"]) != 2 or {v["name"] for v in cfg["variants"]} != set(BUILDS)
            or cfg["start_mode"] != "cold_process" or cfg["compilation_mode"] != "speed"):
        raise ValueError("Expected v4, one phone, five pairs, four tasks, both builds and cold process")
    for v in cfg["variants"]:
        pkg = "com.application." + v["name"].split("-")[0] + "evacuaid"
        if v["application_id"] != pkg or v["activity"] != "com.application.optimizedevacuaid.BenchmarkActivity":
            raise ValueError("Unexpected EVACUAID component")
    if not 0 < cfg["task_timeout_ms"] < 1000 * cfg["timeout_seconds"]:
        raise ValueError("Host evidence window must exceed app deadline")
    if type(cfg.get("map_cache_preflight", False)) is not bool:
        raise ValueError("map_cache_preflight must be a boolean")
    return cfg


def schedule(cfg, device, run_id, phase="formal"):
    n = cfg["warmups_per_task_per_build"] if phase == "warmup" else cfg["trials_per_task"]
    seed = int.from_bytes(hashlib.sha256((device + phase).encode()).digest()[:8], "big") + cfg["seed"]
    rng = random.Random(seed)
    plan = []
    for trial in range(1, n + 1):
        for task in rng.sample(cfg["tasks"], len(cfg["tasks"])):
            pair_id = f"{run_id}-{phase}-{task}-{trial:02d}"
            for order, variant in enumerate(rng.sample(cfg["variants"], 2), start=1):
                aid = f"{pair_id}-{order}"
                plan.append(dict(collection_run_id=run_id, pair_id=pair_id, phase=phase, trial=trial, task=task,
                                 variant=variant, pair_order=order, test_order=len(plan) + 1, attempt_id=aid,
                                 session_id="D" + hashlib.sha256(aid.encode()).hexdigest()[:40]))
    return plan


def validate(event, attempt, cfg, build, cache_only, viewport=None):
    task, v = attempt["task"], attempt["variant"]
    expected = dict(session_id=attempt["session_id"], task=task, protocol=4, variant=v["name"],
                    application_id=v["application_id"], build_id=build, fixture=cfg["fixture_version"])
    if any(event.get(k) != value for k, value in expected.items()):
        return "instrumentation_mismatch"
    status = event.get("status")
    if status != "ok":
        return status if isinstance(status, str) and status.strip() else "missing_status"
    if event.get("endpoint") != ENDPOINTS[task]:
        return "endpoint_mismatch"
    if event.get("start_basis") != ("process_start_elapsed_realtime" if task == "map_readiness" else "touch_down"):
        return "start_basis_mismatch"
    start, end, elapsed = (event.get(k) for k in ("start_ns", "end_ns", "elapsed_ms"))
    if (type(start) is not int or type(end) is not int or not 0 < start <= end or
            type(elapsed) not in (float, int) or not math.isfinite(elapsed) or elapsed < 0 or
            not math.isclose(elapsed, (end - start) / 1e6, rel_tol=0, abs_tol=1e-6)):
        return "invalid_timing"
    mark = event.get("mark_start_ns")
    if type(mark) is not int or not start <= mark <= end:
        return "invalid_mark_time"
    if end - start > cfg["task_timeout_ms"] * 1_000_000:
        return "timeout"
    if task == "map_readiness":
        size = (event.get("viewport_width_px"), event.get("viewport_height_px"))
        if event.get("cache_only") is not cache_only or any(type(x) is not int or x <= 0 for x in size):
            return "map_conditions_missing"
        if viewport and size != tuple(viewport):
            return "viewport_mismatch"
    return "ok"


def write_json(path, value):
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def save_csv(path, fields, rows):
    temp = path.with_suffix(".tmp")
    with temp.open("w", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, fields, extrasaction="ignore")
        w.writeheader()
        w.writerows(rows)
    temp.replace(path)


def ledger(plan, device):
    return [dict(a, variant=a["variant"]["name"], application_id=a["variant"]["application_id"],
                 device_id=device, triggered=False, status="not_attempted") for a in plan]


def complete_pairs(rows):
    groups = defaultdict(list)
    for row in rows:
        if row["phase"] == "formal":
            groups[row["pair_id"]].append(row)
    for group in groups.values():
        versions = {r["variant"]: r for r in group}
        if len(group) != 2 or set(versions) != set(BUILDS) or any(r["status"] != "ok" for r in group):
            continue
        opt, base = (versions[n] for n in BUILDS)
        yield dict(collection_run_id=opt["collection_run_id"], pair_id=opt["pair_id"], task=opt["task"],
                   trial=opt["trial"], optimized_attempt_id=opt["attempt_id"], unoptimized_attempt_id=base["attempt_id"],
                   optimized_ms=opt["elapsed_ms"], unoptimized_ms=base["elapsed_ms"],
                   difference_ms=float(opt["elapsed_ms"]) - float(base["elapsed_ms"]))


class Device:
    def __init__(self, adb, serial):
        self.prefix = [adb, "-s", serial]

    def call(self, *args, timeout=15, empty_pid=False):
        p = subprocess.run(self.prefix + list(args), capture_output=True, text=True, errors="replace", timeout=timeout)
        if p.returncode and not (empty_pid and p.returncode == 1 and not (p.stdout + p.stderr).strip()):
            raise RuntimeError((p.stderr or p.stdout or "ADB error").strip())
        return p.stdout.strip()

    def shell(self, *args, **kwargs):
        return self.call("shell", *args, **kwargs)

    def stop(self, pkg):
        self.shell("am", "force-stop", pkg)
        if self.shell("pidof", pkg, empty_pid=True):
            raise RuntimeError("Force-stop did not terminate the previous process")

    def identity(self, v, out):
        pkg = v["application_id"]
        paths = self.shell("pm", "path", pkg).splitlines()
        if len(paths) != 1 or not paths[0].startswith("package:") or not re.fullmatch(r"/[a-zA-Z0-9_./+=~-]+", paths[0][8:]):
            raise RuntimeError("Expected one installed benchmark APK")
        checksum = self.shell("sha256sum", paths[0][8:]).split()[0]
        if not re.fullmatch("[0-9a-fA-F]{64}", checksum):
            raise RuntimeError("Could not hash installed APK")
        (out / (pkg + "-package.txt")).write_text(self.shell("dumpsys", "package", pkg), encoding="utf-8")
        # The study phone blocks shell profile clearing. Use the non-profile speed filter for both builds.
        command = ("cmd", "package", "compile", "-f", "-m", "speed", pkg)
        result = self.shell(*command, timeout=120)
        if result != "Success":
            raise RuntimeError("Compilation preparation failed: " + result)
        (out / (pkg + "-compilation.txt")).write_text(
            " ".join(command) + "\n" + result + "\n", encoding="utf-8")
        return checksum

    def conditions(self, cfg, network):
        battery = self.shell("dumpsys", "battery")
        def battery_value(field):
            m = re.search(r"(?im)^\s*" + field + r":\s*(\S+)", battery)
            if not m:
                raise RuntimeError("Missing battery field " + field)
            return m[1]
        if int(battery_value("level")) * 100 / int(battery_value("scale")) < cfg["minimum_battery_percent"]:
            raise RuntimeError("Battery below protocol minimum")
        if battery_value("USB powered").lower() != "true":
            raise RuntimeError("USB power required")
        settings = {"power_saver": ("global", "low_power"), "adaptive": ("system", "screen_brightness_mode"),
                    "brightness": ("system", "screen_brightness"), "rotation": ("system", "accelerometer_rotation"),
                    "orientation": ("system", "user_rotation")}
        state = {k: self.shell("settings", "get", *v) for k, v in settings.items()}
        if (state["power_saver"] not in ("0", "null") or state["adaptive"] != "0"
                or state["brightness"] not in ("127", "128") or state["rotation"] != "0" or state["orientation"] != "0"):
            raise RuntimeError("Require power saver off, manual 50% brightness, locked portrait: " + str(state))
        wifi = self.shell("dumpsys", "wifi")
        # Android 10 and OEM builds may print the SSID quoted or bare.
        m = re.search(r'(?im)^\s*mWifiInfo\b[^\n]*?\bSSID:\s*(.*?)\s*,\s*BSSID:', wifi)
        ssid = m[1].strip().strip('"') if m else ""
        if not ssid or ssid.lower() in ("<unknown ssid>", "unknown ssid", "null") or (network and ssid != network):
            raise RuntimeError("Cannot verify the same connected Wi-Fi SSID")
        state.update(ssid=ssid, battery_level=battery_value("level"), battery_scale=battery_value("scale"),
                     battery_temperature_tenths_c=battery_value("temperature"), usb_powered=True)
        return state

    def await_cool(self, cfg):
        deadline = time.monotonic() + cfg["thermal_wait_limit_seconds"]
        while True:
            raw = self.shell("dumpsys", "thermalservice")
            m = re.search(r"(?im)^\s*Thermal Status:\s*(\d+)\s*$", raw)
            if (not m or re.search(r"(?im)^\s*HAL Ready:\s*false", raw)
                    or re.search(r"(?im)^\s*IsStatusOverride:\s*true", raw)):
                raise RuntimeError("Framework thermal status unavailable or overridden")
            level = int(m[1])
            if level <= cfg["maximum_thermal_status"]:
                return level
            if time.monotonic() >= deadline:
                raise RuntimeError("Thermal status exceeded the collection limit")
            time.sleep(min(10, max(0, deadline - time.monotonic())))


def remaining(deadline):
    seconds = deadline - time.monotonic()
    if seconds <= 0:
        raise TimeoutError("Host evidence window expired")
    return seconds


def run_attempt(device, cfg, a, row, out, build, network, viewport):
    task, pkg = a["task"], row["application_id"]
    proof = out / "evidence" / a["attempt_id"]
    proof.mkdir(parents=True)
    row["utc"] = datetime.now(timezone.utc).isoformat()
    log = ""
    is_map = task == "map_readiness"
    cache = is_map and a["phase"] != "cache_preflight" and (a["phase"] != "warmup" or a["trial"] == cfg["warmups_per_task_per_build"])
    try:
        device.stop(pkg)
        if a["phase"] not in {"warmup", "cache_preflight"}:
            time.sleep(cfg["cooldown_seconds"])
        thermal = device.await_cool(cfg)
        write_json(proof / "conditions.json", dict(device.conditions(cfg, network), thermal_status=thermal))
        if cfg.get("map_cache_preflight") and a["phase"] in {"formal", "warmup"}:
            # Fail before trigger if the host backend has shut down. No automatic restart or retry.
            base = cfg["research_backend_control_url"].rstrip("/")
            if not base.startswith(("http://127.0.0.1:", "http://localhost:")):
                raise RuntimeError("Research backend must be on host loopback")
            with urllib.request.urlopen(base + "/health", timeout=5) as response:
                if response.status != 200:
                    raise RuntimeError("Research backend health check failed")
        alert_id = prepare_research_backend(cfg, a["session_id"], task)
        activity = LAUNCHER if is_map else a["variant"]["activity"]
        cmd = ["am", "start", "-n", pkg + "/" + activity, "--es", "task", task,
               "--es", "session_id", a["session_id"], "--el", "timeout_ms", str(cfg["task_timeout_ms"])]
        if task == "alerts":
            if not isinstance(alert_id, str) or not re.fullmatch(r"sim-[a-f0-9]{32}", alert_id):
                raise RuntimeError("Missing seeded alert identity")
            cmd.extend(["--es", "expected_alert_id", alert_id])
        if is_map:
            cmd.extend(["--ez", "benchmark_cache_only", str(cache).lower()])
        # Distinct session IDs isolate events while keeping the global Apptim logs intact.
        deadline = time.monotonic() + (cfg["timeout_seconds"] if is_map else cfg["setup_timeout_seconds"])
        row["triggered"] = is_map
        response = device.shell(*cmd, timeout=remaining(deadline))
        (proof / "launch.txt").write_text(response, encoding="utf-8")
        if re.search(r"error|exception|warning: activity not started", response, re.I):
            row["triggered"] = False
            raise RuntimeError(response)
        if not is_map:
            while True:
                device.shell("uiautomator", "dump", "/data/local/tmp/evacuaid-window.xml", timeout=remaining(deadline))
                xml = device.shell("cat", "/data/local/tmp/evacuaid-window.xml", timeout=remaining(deadline))
                try:
                    pos = button_center(xml, "task_" + task)
                except (ValueError, SyntaxError):
                    pos = None
                if pos:
                    break
                time.sleep(min(0.2, remaining(deadline)))
            deadline = time.monotonic() + cfg["timeout_seconds"]
            row["triggered"] = True
            device.shell("input", "tap", str(pos[0]), str(pos[1]), timeout=remaining(deadline))
        logcat = ("logcat", "-d", "-v", "brief", "EVACUAID_BENCH:I", "*:S")

        def matching_events(raw):
            return [e for e in parse_events(raw) if e.get("session_id") == a["session_id"]
                    and e.get("task") == task and e.get("application_id") == pkg]

        try:
            while True:
                log = device.call(*logcat, timeout=remaining(deadline))
                events = matching_events(log)
                if events:
                    break
                time.sleep(min(0.5, remaining(deadline)))
        except (TimeoutError, subprocess.TimeoutExpired):
            # An expiring poll can miss a result already in the Android log buffer.
            # This retry only retrieves evidence. validate() still applies the device timing limit.
            log = device.call(*logcat, timeout=15)
            events = matching_events(log)
            if not events:
                raise
        write_json(proof / "events.json", events)
        if len(events) != 1:
            row["status"] = "ambiguous_events"
            return
        event = events[0]
        row["status"] = validate(event, a, cfg, build, cache, viewport)
        for field in ("build_id", "endpoint", "start_basis", "mark_start_ns", "fixture", "cache_only", "viewport_width_px", "viewport_height_px"):
            row[field] = event.get(field, "")
        if row["status"] == "ok":
            for field in ("start_ns", "end_ns", "elapsed_ms"):
                row[field] = event[field]
    except (TimeoutError, subprocess.TimeoutExpired) as err:
        row.update(status="missing_record" if row["triggered"] else "setup_error", details=str(err))
    except (OSError, ValueError, RuntimeError, IndexError, KeyError) as err:
        row.update(status="collection_error" if row["triggered"] else "setup_error", details=str(err))
    finally:
        if log:
            (proof / "events.log").write_text("\n".join(line for line in log.splitlines()
                                                       if a["session_id"] in line), encoding="utf-8")


def select_diagnostic(cfg, args, run_id):
    with (Path(args.original_dir) / "trials.csv").open(encoding="utf-8", newline="") as f:
        originals = [r for r in csv.DictReader(f) if r["attempt_id"] == args.attempt_id and r["phase"] == "formal"]
    if len(originals) != 1 or originals[0]["device_id"] != args.device:
        raise ValueError("A diagnostic must link to one original formal attempt on this device")
    original = originals[0]
    if original["status"] == "ok":
        raise ValueError("Only an unsuccessful original can have a diagnostic follow-up")
    v = next(v for v in cfg["variants"] if v["name"] == original["variant"])
    return [dict(collection_run_id=run_id, pair_id=original["pair_id"], phase="diagnostic",
                 original_attempt_id=original["attempt_id"], diagnostic_reason=args.reason.strip(), trial=int(original["trial"]), task=original["task"],
                 test_order=1, variant=v, pair_order=int(original["pair_order"]), attempt_id=run_id + "-diagnostic",
                 session_id="D" + uuid.uuid4().hex)]


def collect_formal(args, cfg):
    out, run_id = Path(args.out), uuid.uuid4().hex
    diag = args.action == "diagnose"
    plan = select_diagnostic(cfg, args, run_id) if diag else schedule(cfg, args.device, run_id)
    warmups = [] if diag else schedule(cfg, args.device, run_id, "warmup")
    out.mkdir(parents=True, exist_ok=False)
    write_json(out / "config.json", cfg)
    write_json(out / "schedule.json", plan)
    write_json(out / "warmup-schedule.json", warmups)
    rows, warm_rows = ledger(plan, args.device), ledger(warmups, args.device)
    file = out / ("diagnostics.csv" if diag else "trials.csv")
    save_csv(file, FIELDS, rows)
    if not diag:
        save_csv(out / "official_pairs.csv", PAIR_FIELDS, [])
        save_csv(out / "warmups.csv", FIELDS, warm_rows)
    device, viewport = Device(args.adb, args.device), None
    try:
        model, android = device.shell("getprop", "ro.product.model"), device.shell("getprop", "ro.build.version.release")
        if not re.fullmatch(cfg["device_model_regex"], model, re.I) or android != cfg["android_version"]:
            raise RuntimeError(f"Expected Galaxy A8 Star on Android 10; found {model} / {android}")
        initial = device.conditions(cfg, None)
        thermal = device.await_cool(cfg)
        write_json(out / "device.json", dict(initial, thermal_status=thermal, model=model, android_version=android,
                                             android_build=device.shell("getprop", "ro.build.display.id")))
        hashes = {v["name"]: device.identity(v, out) for v in cfg["variants"]}
        write_json(out / "apk-hashes.json", hashes)
        if diag and hashes != json.loads((Path(args.original_dir) / "apk-hashes.json").read_text()):
            raise RuntimeError("Installed APKs differ from the original study run")
        for row in rows + warm_rows:
            row.update(device_model=model, android_version=android, installed_apk_sha256=hashes[row["variant"]])
        warm_order = 0
        for a, row in zip(warmups, warm_rows):
            run_attempt(device, cfg, a, row, out, args.build_id, initial["ssid"], viewport)
            if row["triggered"]:
                warm_order += 1
                row["actual_order"] = warm_order
            save_csv(out / "warmups.csv", FIELDS, warm_rows)
            if row["status"] != "ok":
                raise RuntimeError(f"Warm-up {a['attempt_id']} failed: {row['status']} {row.get('details','')}")
            if a["task"] == "map_readiness" and viewport is None:
                viewport = (row["viewport_width_px"], row["viewport_height_px"])
        if not diag:
            write_json(out / "viewport.json", viewport)
        elif plan[0]["task"] == "map_readiness":
            viewport = tuple(json.loads((Path(args.original_dir) / "viewport.json").read_text()))
        actual_order = 0
        preflight_rows = []
        for a, row in zip(plan, rows):
            if not diag and cfg.get("map_cache_preflight") and a["task"] == "map_readiness":
                # One fixed online preparation per planned map attempt, outside the measured window.
                # The formal launch still force-stops, cools for 60 seconds and runs cache-only.
                prep = dict(a, phase="cache_preflight", original_attempt_id=a["attempt_id"],
                            attempt_id=a["attempt_id"] + "-cache-preflight",
                            session_id="D" + hashlib.sha256((a["session_id"] + "-cache-preflight").encode()).hexdigest()[:40])
                prep_row = ledger([prep], args.device)[0]
                prep_row.update(device_model=model, android_version=android, installed_apk_sha256=hashes[row["variant"]])
                preflight_rows.append(prep_row)
                try:
                    run_attempt(device, cfg, prep, prep_row, out, args.build_id, initial["ssid"], viewport)
                finally:
                    save_csv(out / "cache-preflights.csv", FIELDS, preflight_rows)
                if prep_row["status"] != "ok":
                    row.update(status="setup_error", details="Online cache preflight failed: " + prep_row["status"])
                    raise RuntimeError(row["details"])
            run_attempt(device, cfg, a, row, out, args.build_id, initial["ssid"], viewport)
            if row["triggered"]:
                actual_order += 1
                row["actual_order"] = actual_order
            save_csv(file, FIELDS, rows)
            if not diag:
                save_csv(out / "official_pairs.csv", PAIR_FIELDS, complete_pairs(rows))
            if not diag and cfg.get("map_cache_preflight") and row["status"] == "setup_error":
                raise RuntimeError(f"Setup failed: {row['attempt_id']}: {row.get('details', '')}")
    except (KeyboardInterrupt, OSError, ValueError, RuntimeError, subprocess.TimeoutExpired) as err:
        for r in rows + warm_rows:
            if r.get("status") == "not_attempted":
                r["details"] = str(err) or type(err).__name__
                if r.get("triggered"):
                    r["status"] = "missing_record"
        if not diag:
            save_csv(out / "warmups.csv", FIELDS, warm_rows)
        raise
    finally:
        save_csv(file, FIELDS, rows)
        if not diag:
            save_csv(out / "official_pairs.csv", PAIR_FIELDS, complete_pairs(rows))
    print(file)


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("action", choices=["plan", "run", "diagnose"])
    p.add_argument("--config", default=str(HERE / "formal.json"))
    p.add_argument("--device", required=True, help="ADB serial of the study phone, or placeholder for plan")
    p.add_argument("--adb", default="adb")
    p.add_argument("--build-id", help="buildId used in both installed benchmark APKs")
    p.add_argument("--out", help="New directory for this collection")
    p.add_argument("--original-dir", help="Original collection directory for a diagnostic follow-up")
    p.add_argument("--reason", help="Documented reason for a supplemental diagnostic")
    p.add_argument("--attempt-id", help="Original attempt ID for a diagnostic")
    args = p.parse_args()
    cfg = load_formal(args.config)
    if args.action == "plan":
        print(json.dumps(schedule(cfg, args.device, "preview"), indent=2))
        return
    if not args.out or not args.build_id or args.build_id == "local-unversioned":
        p.error("Collection requires --out and explicit --build-id used for both APKs")
    if args.action == "diagnose" and not (args.original_dir and args.attempt_id and args.reason and args.reason.strip()):
        p.error("diagnose requires --original-dir, --attempt-id and --reason")
    try:
        collect_formal(args, cfg)
    except (ValueError, RuntimeError, OSError, subprocess.TimeoutExpired) as err:
        p.exit(1, f"Collection stopped: {err}\n")


if __name__ == "__main__":
    main()
