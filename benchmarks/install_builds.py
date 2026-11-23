"""Build both benchmark APKs for the test LAN and verify their installed SHA-256 hashes."""
import argparse
import hashlib
import ipaddress
import json
import os
from pathlib import Path
import re
import subprocess
from urllib.parse import urlsplit

ROOT = Path(__file__).resolve().parents[1]
PROJECTS = {
    "UnoptimizedEVACUAID": "com.application.unoptimizedevacuaid",
    "OptimizedEVACUAID": "com.application.optimizedevacuaid",
}


def sha256(path):
    with path.open("rb") as source:
        return hashlib.file_digest(source, "sha256").hexdigest()


def validate_server(url):
    parts = urlsplit(url)
    try:
        address = ipaddress.IPv4Address(parts.hostname or "")
        port = parts.port
    except ValueError as exc:
        raise argparse.ArgumentTypeError("Use the laptop's private IPv4 LAN address and port.") from exc
    local = any(address in ipaddress.IPv4Network(net) for net in
                ("10.0.0.0/8", "172.16.0.0/12", "192.168.0.0/16"))
    if (not local or not port or parts.scheme != "http" or parts.path or
            parts.query or parts.fragment or parts.username or parts.password):
        raise argparse.ArgumentTypeError("Use an origin such as http://192.168.1.10:8000.")
    return url


def install(args):
    out = args.out.resolve()
    out.mkdir(parents=True, exist_ok=False)
    manifest = {"build_id": args.build_id, "server_url": args.server_url,
                "device": args.device, "artifacts": [], "verified": False}

    def write_manifest():
        (out / "manifest.json").write_text(json.dumps(manifest, indent=2), encoding="utf-8")

    adb = [args.adb, "-s", args.device]
    write_manifest()
    for project, package in PROJECTS.items():
        directory = ROOT / project
        wrapper = directory / ("gradlew.bat" if os.name == "nt" else "gradlew")
        subprocess.run([str(wrapper), "testDebugUnitTest", "assembleBenchmark",
                        "-PbuildId=" + args.build_id, "-PresearchServerUrl=" + args.server_url],
                       cwd=directory, check=True)
        apks = list((directory / "app/build/outputs/apk/benchmark").glob("*.apk"))
        if len(apks) != 1:
            raise RuntimeError(f"{project}: expected one benchmark APK, found {apks}")
        apk = out / (project + "-benchmark.apk")
        apk.write_bytes(apks[0].read_bytes())
        digest = sha256(apk)
        subprocess.run(adb + ["install", "-r", str(apk)], check=True)
        locations = subprocess.check_output(adb + ["shell", "pm", "path", package], text=True)
        paths = [p.removeprefix("package:").strip() for p in locations.splitlines() if p.startswith("package:")]
        if len(paths) != 1:
            raise RuntimeError(f"{package}: expected one installed APK path, found {paths}")
        readback = out / (project + "-readback.apk")
        subprocess.run(adb + ["pull", paths[0], str(readback)], check=True)
        installed = sha256(readback)
        manifest["artifacts"].append({"package": package, "apk": apk.name,
                                      "sha256": digest, "installed_sha256": installed})
        write_manifest()
        if digest != installed:
            raise RuntimeError(f"{package}: installed bytes differ from the archived APK")
        readback.unlink()
    manifest["verified"] = True
    write_manifest()
    print(out / "manifest.json")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--server-url", required=True, type=validate_server)
    parser.add_argument("--device", required=True)
    parser.add_argument("--build-id", required=True, help="Full source SHA used for both APKs")
    parser.add_argument("--out", required=True, type=Path, help="New directory for APKs and manifest")
    parser.add_argument("--adb", default="adb")
    args = parser.parse_args()
    if not re.fullmatch(r"[0-9a-f]{40}", args.build_id):
        parser.error("--build-id must be a full source commit SHA")
    install(args)
