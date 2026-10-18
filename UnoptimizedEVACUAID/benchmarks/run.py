"""ADB diagnostic collector. No third-party dependencies; never calls emergency services.

Planning is provisional. Timing is app monotonic time, not host/ADB round-trip time.
All scheduled attempts get a CSV row, including setup errors, timeouts and cancellations.
"""
import argparse
import csv
import hashlib
import json
import math
import random
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from datetime import datetime, timezone
from pathlib import Path
from uuid import uuid4

FIELDS = ["device_id", "android_version", "device_model", "variant", "application_id", "task",
          "trial", "test_order", "start_mode", "compilation_mode", "elapsed_ms", "status", "build_id",
          "endpoint", "start_ns", "end_ns", "utc", "contract_version", "planned_scenario",
          "scenario", "data_source", "data_version", "input_boundary", "trigger", "attempt_id", "details"]
TASKS = {"sos", "alerts", "contacts", "map_readiness", "route_overlay", "map_failure", "live_routing"}
FEATURES = {"sos", "alerts", "contacts"}
PROTOCOL = "evacuaid-diagnostics-v2"


def load_config(path):
    config = json.loads(Path(path).read_text(encoding="utf-8"))
    if config["protocol_version"] != PROTOCOL:
        raise ValueError("This collector requires v2 contracts; do not relabel historical v1 data")
    if config["feature_scenario"] not in {"populated", "empty", "error"}:
        raise ValueError("Unknown local feature scenario")
    if not isinstance(config["trials_per_task"], int) or config["trials_per_task"] < 1:
        raise ValueError("trials_per_task must be positive")
    if not config["tasks"] or not set(config["tasks"]) <= TASKS:
        raise ValueError("Unknown or empty task list")
    if "live_routing" in config["tasks"] and set(config["tasks"]) & FEATURES:
        raise ValueError("Collect live routing separately from controlled feature diagnostics")
    if config["start_mode"] not in {"cold_process", "warm_process"}:
        raise ValueError("Use cold_process or warm_process")
    if config["compilation_mode"] not in {"speed", "verify"}:
        raise ValueError("Use an explicit compilation mode: speed or verify")
    for variant in config["variants"]:
        for field in ("application_id", "activity"):
            if not re.fullmatch(r"[A-Za-z][A-Za-z0-9_.]+", variant[field]):
                raise ValueError("Invalid Android component")
        if not variant["activity"].endswith(".BenchmarkActivity"):
            raise ValueError("Only EVACUAID's simulation activity is automated; iRespond is manual")
    return config


def preparation_buttons(task):
    # Opening SOS is unmeasured setup; the submit button remains the measured action.
    return ["open_sos"] if task == "sos" else []


def event_contract(config, task):
    if task in FEATURES:
        scenario = {"populated": "feature-fixtures-v2", "empty": "feature-fixtures-empty-v2",
                    "error": "feature-fixtures-error-v2"}[config["feature_scenario"]]
        return dict(contract_version=PROTOCOL, scenario=scenario, data_source="local-fixtures",
                    data_version=config["fixture_version"], input_boundary="activation_callback_elapsed_realtime_ns",
                    trigger="sos_submit" if task == "sos" else "destination_activation")
    live = task == "live_routing"
    return dict(contract_version=PROTOCOL, scenario="live-routing-test-v1" if live else "map-fixtures-v1",
                data_source="osrm-live" if live else "synthetic-map",
                data_version="live-unversioned" if live else config["fixture_version"],
                input_boundary="pointer_observer_elapsed_realtime_ns", trigger="diagnostic_action")


def matching_events(events, task, application_id, attempt_id):
    return [e for e in events if e.get("task") == task and e.get("application_id") == application_id
            and e.get("attempt_id") == attempt_id]


def validate_event(event, config, task, variant, attempt_id):
    """Return a failure status/details without discarding raw evidence or inventing latency."""
    expected = event_contract(config, task) | {"attempt_id": attempt_id}
    for key, value in expected.items():
        if event.get(key) != value:
            return "contract_mismatch", f"{key}: expected {value!r}, observed {event.get(key)!r}"
    if event.get("variant") != variant["name"]:
        return "variant_mismatch", "Observed candidate label differs from configuration"
    if not event.get("build_id") or event["build_id"] == "local-unversioned":
        return "unversioned_build", "Rebuild with an identifiable source/working-tree ID"
    try:
        start, end, elapsed = event["start_ns"], event["end_ns"], event["elapsed_ms"]
        if type(start) is not int or type(end) is not int or type(elapsed) not in (int, float):
            raise ValueError("Timestamp/duration types are invalid")
        if end < start or not math.isfinite(elapsed) or not math.isclose(elapsed, (end-start)/1_000_000, abs_tol=1e-6):
            raise ValueError("Inconsistent monotonic timestamps/duration")
    except (KeyError, ValueError, TypeError) as exc:
        return "invalid_timing", str(exc)
    endpoints = {"sos": "sos_local_result_frame_commit_v2", "alerts": "alerts_populated_viewport_frame_commit_v2",
                 "contacts": "contacts_populated_viewport_frame_commit_v2", "map_readiness": "map_ui_frame_commit",
                 "route_overlay": "fixture_overlay_frame_commit", "live_routing": "request_complete"}
    if event.get("status") == "ok" and event.get("endpoint") != endpoints.get(task):
        return "contract_mismatch", "Successful event has the wrong result endpoint"
    return event.get("status", "invalid_event"), ""


def schedule(config, device):
    seed = config["seed"] + int.from_bytes(hashlib.sha256(device.encode()).digest()[:4], "big")
    rng = random.Random(seed)
    result = []
    for trial in range(1, config["trials_per_task"] + 1):
        tasks = list(config["tasks"])
        rng.shuffle(tasks)
        for task in tasks:
            variants = list(config["variants"])
            rng.shuffle(variants)
            for variant in variants:
                result.append(dict(variant=variant, task=task, trial=trial, test_order=len(result) + 1))
    return result


def button_center(xml, description):
    root = ET.fromstring(xml[xml.index("<?xml"):])
    for node in root.iter("node"):
        if (node.get("resource-id") == description or node.get("content-desc") == description) and node.get("enabled") == "true":
            match = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
            if match:
                x1, y1, x2, y2 = map(int, match.groups())
                return (x1 + x2) // 2, (y1 + y2) // 2
    return None


def parse_events(log):
    result = []
    for line in log.splitlines():
        if "EVACUAID_BENCH" not in line or "{" not in line:
            continue
        try:
            event = json.loads(line[line.index("{"):])
            if "task" in event and "status" in event:
                result.append(event)
        except (ValueError, TypeError):
            continue
    return result


def collect(args, config):
    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=False)  # Never overwrite another run.
    attempts = schedule(config, args.device)
    session_id = uuid4().hex
    (out / "config.json").write_text(json.dumps(config, indent=2), encoding="utf-8")
    (out / "schedule.json").write_text(json.dumps(attempts, indent=2), encoding="utf-8")

    def adb(*parts, timeout=30, check=True):
        result = subprocess.run([args.adb, "-s", args.device, *parts], capture_output=True,
                                text=True, timeout=timeout, encoding="utf-8", errors="replace")
        if check and result.returncode:
            raise RuntimeError(result.stderr.strip() or result.stdout.strip() or "ADB failed")
        return result.stdout

    def tap_button(description):
        deadline = time.monotonic() + config["timeout_seconds"]
        while time.monotonic() < deadline:
            adb("shell", "uiautomator", "dump", "/data/local/tmp/evacuaid-window.xml")
            xml = adb("shell", "cat", "/data/local/tmp/evacuaid-window.xml")
            position = button_center(xml, description)
            if position:
                adb("shell", "input", "tap", str(position[0]), str(position[1]))
                return
            time.sleep(0.2)
        raise TimeoutError("Button not ready: " + description)

    metadata = {}
    setup_errors = {}
    try:
        metadata = {"android_version": adb("shell", "getprop", "ro.build.version.release").strip(),
                    "device_model": adb("shell", "getprop", "ro.product.model").strip()}
        (out / "device.txt").write_text(adb("shell", "getprop") + "\n" + adb("shell", "dumpsys", "battery"), encoding="utf-8")
    except Exception as exc:
        setup_errors["all"] = str(exc)
    for variant in config["variants"]:
        try:
            pkg = variant["application_id"]
            package = adb("shell", "dumpsys", "package", pkg)
            (out / (variant["name"] + "-package.txt")).write_text(package, encoding="utf-8")
            if "versionCode=" not in package:
                raise RuntimeError("Package not installed")
            reset = adb("shell", "cmd", "package", "compile", "--reset", pkg)
            result = adb("shell", "cmd", "package", "compile", "-f", "-m", config["compilation_mode"], pkg)
            (out / (variant["name"] + "-compilation.txt")).write_text(reset + "\n" + result, encoding="utf-8")
            if "Success" not in result:
                raise RuntimeError("Compilation command did not report Success: " + result)
        except Exception as exc:
            setup_errors[variant["name"]] = str(exc)

    with (out / "trials.csv").open("w", newline="", encoding="utf-8") as handle:
        writer = csv.DictWriter(handle, fieldnames=FIELDS)
        writer.writeheader()
        for attempt in attempts:
            variant, task = attempt["variant"], attempt["task"]
            row = dict.fromkeys(FIELDS, "")
            row.update(metadata)
            row.update(device_id=args.device, variant=variant["name"], application_id=variant["application_id"],
                       task=task, trial=attempt["trial"], test_order=attempt["test_order"],
                       start_mode=config["start_mode"], compilation_mode=config["compilation_mode"],
                       utc=datetime.now(timezone.utc).isoformat(), status="setup_error",
                       planned_scenario=event_contract(config, task)["scenario"])
            prefix = f'{attempt["test_order"]:03d}-{variant["name"]}-{task}'
            attempt_id = session_id + "-" + str(attempt["test_order"])
            row["attempt_id"] = attempt_id
            try:
                if "all" in setup_errors or variant["name"] in setup_errors:
                    raise RuntimeError(setup_errors.get("all", setup_errors.get(variant["name"])))
                pkg = variant["application_id"]
                if config["start_mode"] == "cold_process":
                    adb("shell", "am", "force-stop", pkg)
                elif not adb("shell", "pidof", pkg, check=False).strip():
                    # Explicit unmeasured warmup, kept alive when relaunching the activity.
                    adb("shell", "am", "start", "-W", "-n", pkg + "/" + variant["activity"], "--es", "task", task)
                adb("logcat", "-c")
                launch = adb("shell", "am", "start", "-W", "-n", pkg + "/" + variant["activity"],
                             "--activity-clear-top", "--es", "task", task,
                             "--es", "scenario", config["feature_scenario"], "--es", "attempt_id", attempt_id)
                (out / (prefix + "-launch.txt")).write_text(launch, encoding="utf-8")
                if "Error" in launch:
                    raise RuntimeError(launch)
                for description in preparation_buttons(task):
                    tap_button(description)
                row["status"] = "timeout"
                tap_button("task_" + task)
                deadline = time.monotonic() + config["timeout_seconds"]
                events, log = [], ""
                expected = "live_request" if task == "live_routing" else task
                while time.monotonic() < deadline:
                    log = adb("logcat", "-d", "-v", "brief", "EVACUAID_BENCH:I", "*:S")
                    raw_events = parse_events(log)
                    events = matching_events(raw_events, expected, pkg, attempt_id)
                    legacy = [e for e in raw_events if e.get("task") == expected and e.get("application_id") == pkg
                              and not e.get("attempt_id")]
                    overlay_complete = bool(matching_events(raw_events, "live_route_overlay", pkg, attempt_id))
                    if (events or legacy) and (task != "live_routing" or overlay_complete or legacy):
                        break
                    time.sleep(0.1)
                (out / (prefix + ".log")).write_text(log, encoding="utf-8")
                (out / (prefix + "-events.json")).write_text(json.dumps(parse_events(log), indent=2), encoding="utf-8")
                if len(events) == 1:
                    event = events[0]
                    for field in ("elapsed_ms", "status", "build_id", "endpoint", "start_ns", "end_ns",
                                  "contract_version", "scenario", "data_source", "data_version", "input_boundary", "trigger"):
                        row[field] = event.get(field, "")
                    row["status"], row["details"] = validate_event(event, config, task, variant, attempt_id)
                    if task == "live_routing" and not matching_events(parse_events(log), "live_route_overlay", pkg, attempt_id):
                        row["details"] = "Request completed, overlay event missing; inspect saved events"
                elif len(events) > 1:
                    row["status"] = "ambiguous_events"
                elif any(e.get("task") == expected and e.get("application_id") == pkg and not e.get("attempt_id")
                         for e in parse_events(log)):
                    row["status"] = "contract_mismatch"
                    row["details"] = "Legacy/unidentified event retained; v1 data cannot be relabeled as v2"
                else:
                    row["details"] = "No matching completion event; do not discard this trial"
            except Exception as exc:
                row["details"] = f"{type(exc).__name__}: {exc}"
            writer.writerow(row)
            handle.flush()
    print(out / "trials.csv")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices=["plan", "run"])
    parser.add_argument("--config", default=str(Path(__file__).with_name("config.json")))
    parser.add_argument("--device", default="planning-device-1")
    parser.add_argument("--adb", default="adb")
    parser.add_argument("--out", default="benchmark-results/" + datetime.now().strftime("%Y%m%d-%H%M%S"))
    args = parser.parse_args()
    config = load_config(args.config)
    if args.action == "plan":
        print(json.dumps({"approval_status": config["approval_status"], "schedule": schedule(config, args.device)}, indent=2))
    else:
        if args.device.startswith("planning-"):
            parser.error("run requires --device with an actual ADB serial")
        collect(args, config)


if __name__ == "__main__":
    main()
