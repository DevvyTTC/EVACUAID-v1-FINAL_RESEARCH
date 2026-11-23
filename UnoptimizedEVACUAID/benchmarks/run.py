"""ADB diagnostic collector. No third-party dependencies; never calls emergency services.

Planning is provisional. Timing is app monotonic time, not host/ADB round-trip time.
All scheduled attempts get a CSV row, including setup errors, timeouts and cancellations.
"""
import argparse
import csv
import hashlib
import json
import os
import urllib.request
import urllib.parse
import random
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from datetime import datetime, timezone
from pathlib import Path

FIELDS = ["device_id", "session_id", "android_version", "device_model", "variant", "application_id", "task",
          "trial", "test_order", "start_mode", "compilation_mode", "elapsed_ms", "status", "build_id",
          "endpoint", "start_ns", "end_ns", "utc", "fixture", "details"]
TASKS = {"sos", "alerts", "map_readiness", "route_display", "route_overlay", "map_failure"}


def load_config(path):
    config = json.loads(Path(path).read_text(encoding="utf-8"))
    if not isinstance(config["trials_per_task"], int) or config["trials_per_task"] < 1:
        raise ValueError("trials_per_task must be positive")
    if not config["tasks"] or not set(config["tasks"]) <= TASKS:
        raise ValueError("Unknown or empty task list")
    if not 3 <= config["timeout_seconds"] <= 120:
        raise ValueError("timeout_seconds must be between 3 and 120")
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
        if node.get("content-desc") == description and node.get("enabled") == "true":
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


def validate_completion(event, task, session_id):
    """An older APK's first-frame/fixture event cannot satisfy a v3 outcome."""
    if event.get("protocol") != 3 or event.get("session_id") != session_id:
        return "instrumentation_mismatch"
    expected = {"map_readiness": "map_tiles_frame_commit",
                "route_display": "route_display_frame_commit"}
    if event.get("status") == "ok" and task in expected and event.get("endpoint") != expected[task]:
        return "endpoint_mismatch"
    return event["status"]


def prepare_research_backend(config, session_id, task):
    """Reset only synthetic research fixtures, never any real emergency service."""
    if task not in {"sos", "alerts"}:
        return
    key = os.environ.get("EVACUAID_RESET_KEY")
    base = config.get("research_backend_control_url", "").rstrip("/")
    if not key or not (base.startswith("http://127.0.0.1:") or base.startswith("http://localhost:")):
        raise RuntimeError("Test backend must run on host loopback and EVACUAID_RESET_KEY must be set")
    reset_url = base + "/api/v1/test/reset?" + urllib.parse.urlencode({"session_id": session_id})
    reset_request = urllib.request.Request(
        reset_url, data=b"", method="POST", headers={"X-Test-Reset-Key": key}
    )
    with urllib.request.urlopen(reset_request, timeout=10) as response:
        receipt = json.load(response)
    if receipt.get("seeded_alert_count") != 2 or receipt.get("session_id") != session_id:
        raise RuntimeError("Backend did not reset to exactly two test alerts")
    if task == "alerts":
        # Establish the third expected record before beginning the alert-fetch timer.
        payload = json.dumps({
            "session_id": session_id, "request_id": "preseed-" + session_id,
            "scenario": "earthquake-drill-v1", "latitude": 14.39,
            "longitude": 121.043, "location_source": "synthetic",
        }).encode("utf-8")
        create = urllib.request.Request(
            base + "/api/v1/sos", data=payload, method="POST",
            headers={"Content-Type": "application/json"},
        )
        with urllib.request.urlopen(create, timeout=10) as response:
            acknowledgement = json.load(response)
        if (acknowledgement.get("acknowledged") is not True or acknowledgement.get("dispatched") is not False
                or acknowledgement.get("session_id") != session_id):
            raise RuntimeError("Backend did not safely acknowledge seeded SOS")
        return acknowledgement["alert_id"]


def collect(args, config):
    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=False)  # Never overwrite another run.
    attempts = schedule(config, args.device)
    (out / "config.json").write_text(json.dumps(config, indent=2), encoding="utf-8")
    (out / "schedule.json").write_text(json.dumps(attempts, indent=2), encoding="utf-8")

    def adb(*parts, timeout=30, check=True):
        result = subprocess.run([args.adb, "-s", args.device, *parts], capture_output=True,
                                text=True, timeout=timeout, encoding="utf-8", errors="replace")
        if check and result.returncode:
            raise RuntimeError(result.stderr.strip() or result.stdout.strip() or "ADB failed")
        return result.stdout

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
            session_id = "D" + hashlib.sha256(args.device.encode()).hexdigest()[:10] + "-T" + str(attempt["trial"]) + "-" + task + "-" + str(time.time_ns())
            row = dict.fromkeys(FIELDS, "")
            row.update(metadata)
            row.update(device_id=args.device, session_id=session_id, variant=variant["name"], application_id=variant["application_id"],
                       task=task, trial=attempt["trial"], test_order=attempt["test_order"],
                       start_mode=config["start_mode"], compilation_mode=config["compilation_mode"],
                       utc=datetime.now(timezone.utc).isoformat(), status="setup_error", fixture=config["fixture_version"])
            prefix = f'{attempt["test_order"]:03d}-{variant["name"]}-{task}'
            try:
                if "all" in setup_errors or variant["name"] in setup_errors:
                    raise RuntimeError(setup_errors.get("all", setup_errors.get(variant["name"])))
                pkg = variant["application_id"]
                prepare_research_backend(config, session_id, task)
                if config["start_mode"] == "cold_process":
                    adb("shell", "am", "force-stop", pkg)
                elif not adb("shell", "pidof", pkg, check=False).strip():
                    # Explicit unmeasured warmup, kept alive when relaunching the activity.
                    adb("shell", "am", "start", "-W", "-n", pkg + "/" + variant["activity"], "--es", "task", task, "--es", "session_id", session_id)
                adb("logcat", "-c")
                launch = adb("shell", "am", "start", "-W", "-n", pkg + "/" + variant["activity"],
                             "--activity-clear-top", "--es", "task", task, "--es", "session_id", session_id,
                             "--el", "timeout_ms", str(int((config["timeout_seconds"] - 2) * 1000)))
                (out / (prefix + "-launch.txt")).write_text(launch, encoding="utf-8")
                if "Error" in launch:
                    raise RuntimeError(launch)
                deadline = time.monotonic() + config["timeout_seconds"]
                position = None
                while time.monotonic() < deadline:
                    adb("shell", "uiautomator", "dump", "/data/local/tmp/evacuaid-window.xml")
                    xml = adb("shell", "cat", "/data/local/tmp/evacuaid-window.xml")
                    position = button_center(xml, "task_" + task)
                    if position:
                        break
                    time.sleep(0.2)
                if position is None:
                    raise TimeoutError("Task button not ready")
                row["status"] = "timeout"
                adb("shell", "input", "tap", str(position[0]), str(position[1]))
                deadline = time.monotonic() + config["timeout_seconds"]
                events, log = [], ""
                expected = task
                while time.monotonic() < deadline:
                    log = adb("logcat", "-d", "-v", "brief", "EVACUAID_BENCH:I", "*:S")
                    events = [e for e in parse_events(log) if e["task"] == expected and e.get("application_id") == pkg]
                    # Ignore events explicitly belonging to an earlier attempt. Legacy APKs are
                    # retained below as instrumentation_mismatch, never counted as successes.
                    events = [e for e in events if e.get("session_id") in (None, session_id)]
                    if events:
                        break
                    time.sleep(0.1)
                (out / (prefix + ".log")).write_text(log, encoding="utf-8")
                (out / (prefix + "-events.json")).write_text(json.dumps(parse_events(log), indent=2), encoding="utf-8")
                if len(events) == 1:
                    event = events[0]
                    for field in ("elapsed_ms", "status", "build_id", "endpoint", "start_ns", "end_ns", "fixture"):
                        row[field] = event.get(field, "")
                    row["status"] = validate_completion(event, task, session_id)
                    if row["status"] in {"instrumentation_mismatch", "endpoint_mismatch"}:
                        row["details"] = "Rebuild/reinstall the v3 benchmark APK; this event cannot satisfy the configured outcome"
                    elif event.get("variant") != variant["name"]:
                        row["status"] = "variant_mismatch"
                    elif event.get("build_id") == "local-unversioned":
                        row["status"] = "unversioned_build"
                elif len(events) > 1:
                    row["status"] = "ambiguous_events"
                else:
                    row["details"] = "No matching completion event; do not discard this trial"
            except Exception as exc:
                row["details"] = f"{type(exc).__name__}: {exc}"
            if row["status"] != "ok":
                # Keep app/system diagnostics even if setup or the task button failed.
                try:
                    (out / (prefix + "-failure.log")).write_text(
                        adb("logcat", "-d", "-t", "1000"), encoding="utf-8")
                    remote = "/data/local/tmp/evacuaid-failure.png"
                    adb("shell", "screencap", "-p", remote)
                    adb("pull", remote, str(out / (prefix + "-failure.png")))
                except Exception:
                    pass  # Evidence capture must never drop the scheduled CSV row.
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
    # The v4 config delegates to the shared paired collector, including its extra CLI arguments.
    import sys
    config_parser = argparse.ArgumentParser(add_help=False)
    config_parser.add_argument("--config")
    selected, _ = config_parser.parse_known_args()
    if selected.config and Path(selected.config).is_file():
        source = json.loads(Path(selected.config).read_text(encoding="utf-8"))
        if source.get("protocol_version") == "evacuaid-launch-pairs-v4":
            sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "benchmarks"))
            from formal_runner import main as formal_main
            return formal_main()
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
