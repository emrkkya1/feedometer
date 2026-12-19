#!/usr/bin/env python3
"""Request a text-free snapshot from the debug build; never enable accessibility or change rules."""
import argparse
import json
from pathlib import Path
import re
import shlex
import subprocess
import time

parser = argparse.ArgumentParser()
parser.add_argument("--tag", required=True)
parser.add_argument("--package", required=True, choices=["com.instagram.android", "com.google.android.youtube"])
parser.add_argument("--serial", help="Omit to use the single USB-connected device")
parser.add_argument("--output", default="/tmp/opencode/feedometer-physical")
args = parser.parse_args()
if not re.fullmatch(r"[a-z0-9_-]{1,48}", args.tag):
    parser.error("tag must contain only lowercase letters, numbers, hyphens and underscores")
adb = ["adb", "-s", args.serial] if args.serial else ["adb", "-d"]


def shell(*parts):
    return subprocess.run(adb + ["shell", shlex.join(parts)], capture_output=True, text=True, timeout=15)


result = shell("am", "broadcast", "-a", "app.feedometer.DEBUG_CAPTURE", "-p", "app.feedometer", "--es", "tag", args.tag)
if result.returncode or "Permission Denial" in result.stdout + result.stderr:
    raise SystemExit("Capture request rejected; ensure the debug build and its accessibility service are active.")
deadline = time.monotonic() + 10
while time.monotonic() < deadline:
    result = shell("run-as", "app.feedometer", "cat", "cache/structural-diagnostics/latest.json")
    try:
        capture = json.loads(result.stdout)
    except (ValueError, TypeError):
        capture = {}
    if capture.get("tag") == args.tag:
        if capture.get("status") != "captured" or capture.get("package") != args.package:
            raise SystemExit("The requested app is not the observed foreground application. No fixture saved.")
        output = Path(args.output)
        output.mkdir(parents=True, exist_ok=True)
        path = output / (args.tag + ".json")
        path.write_text(json.dumps(capture, indent=2), encoding="utf-8")
        print(json.dumps({"path": str(path), "screen": capture["screen"], "features": capture["features"], "decision": capture["decision"], "appVersion": capture["appVersion"]}, indent=2))
        break
    # Bounded wait for this explicit diagnostic request, not an emulator/build progress poll.
    time.sleep(0.2)
else:
    raise SystemExit("No structural capture received. Check that Feedometer protection is actually connected.")
