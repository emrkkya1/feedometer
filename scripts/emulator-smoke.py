#!/usr/bin/env python3
"""Runs only on Feedometer's dedicated AVD. No user device or existing AVD is modified."""
import argparse
import json
import shlex
import subprocess
import time
from pathlib import Path

parser = argparse.ArgumentParser()
parser.add_argument("--serial", default="emulator-5554")
parser.add_argument("--output", default="/tmp/opencode/feedometer-qa")
args = parser.parse_args()
output = Path(args.output)
output.mkdir(parents=True, exist_ok=True)
adb = ["adb", "-s", args.serial]


def command(*parts, binary=False):
    arguments = ["shell", shlex.join(parts[1:])] if parts and parts[0] == "shell" else list(parts)
    result = subprocess.run(adb + arguments, capture_output=True, timeout=45)
    if result.returncode:
        raise RuntimeError(result.stderr.decode(errors="replace"))
    return result.stdout if binary else result.stdout.decode(errors="replace")


name = command("emu", "avd", "name").splitlines()[0].strip()
if name != "Feedometer_API35":
    raise SystemExit("Refusing to modify a device other than the dedicated Feedometer_API35 AVD.")

component = "app.feedometer/.accessibility.FeedometerService"
existing = command("shell", "settings", "get", "secure", "enabled_accessibility_services").strip()
existing_services = [] if existing == "null" else existing.split(":")
existing_flag = command("shell", "settings", "get", "secure", "accessibility_enabled").strip()
results = []


def enable(on):
    current = command("shell", "settings", "get", "secure", "enabled_accessibility_services").strip()
    services = [] if current == "null" else current.split(":")
    services = [s for s in services if not s.startswith("app.feedometer/")]
    if on:
        services.append(component)
    command("shell", "settings", "put", "secure", "enabled_accessibility_services", ":".join(services))
    command("shell", "settings", "put", "secure", "accessibility_enabled", "1" if services else "0")


def seed(mode="BLOCK", limit=0, action="seed"):
    enable(False)
    result = command("shell", "am", "instrument", "-w", "-e", "class", "app.feedometer.EnforcementSeedTest", "-e", "seedFixture", "true", "-e", "mode", mode, "-e", "limit", str(limit), "-e", "qaAction", action, "app.feedometer.test/androidx.test.runner.AndroidJUnitRunner")
    if "OK (1 test)" not in result:
        raise RuntimeError("QA seed failed: " + result)
    command("shell", "am", "start", "-W", "-n", "app.feedometer/.MainActivity")
    enable(True)


def await_overlay(expected, timeout=8):
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        windows = command("shell", "dumpsys", "window", "windows")
        present = "ty=ACCESSIBILITY_OVERLAY" in windows or "ty=2032" in windows
        if present == expected:
            return
        # Bounded UI-condition wait, not a background build/emulator progress poll.
        time.sleep(0.2)
    raise AssertionError(f"Overlay did not become {expected}")


def fixture():
    command("shell", "am", "start", "-W", "-n", "app.feedometer.test/app.feedometer.qa.FixtureActivity")


def capture(name):
    time.sleep(0.5)  # Let the native splash/transition finish before visual evidence.
    (output / (name + ".png")).write_bytes(command("exec-out", "screencap", "-p", binary=True))


try:
    seed()
    fixture()
    await_overlay(True)
    capture("whole-app-block")
    results.append({"scenario": "complete app block", "result": "PASS"})
    command("shell", "input", "keyevent", "KEYCODE_BACK")
    await_overlay(False, 3)
    results.append({"scenario": "Back remains usable", "result": "PASS"})
    fixture()
    await_overlay(True)
    command("shell", "input", "keyevent", "KEYCODE_HOME")
    await_overlay(False, 3)
    capture("home-is-usable")
    results.append({"scenario": "overlay removed on Home", "result": "PASS"})
    command("shell", "am", "start", "-W", "-n", "com.android.settings/.Settings")
    await_overlay(False, 3)
    results.append({"scenario": "Android settings remain usable", "result": "PASS"})
    seed("OPEN_DELAY", 3500)
    fixture()
    await_overlay(True)
    capture("opening-delay")
    await_overlay(False, 8)
    results.append({"scenario": "opening delay expires without leaving target", "result": "PASS"})
    seed("SESSION_TIME", 2500)
    fixture()
    await_overlay(True, 8)
    # It must remain blocked across later evaluations, not reset its own session clock.
    time.sleep(2)
    await_overlay(True, 2)
    capture("session-limit")
    results.append({"scenario": "continuous-session limit stays enforced", "result": "PASS"})
    command("shell", "input", "keyevent", "KEYCODE_HOME")
    await_overlay(False, 3)
    seed(action="pause")
    fixture()
    await_overlay(False, 3)
    capture("paused-rule")
    results.append({"scenario": "persisted same-boot rule pause", "result": "PASS"})
    seed(action="focus")
    fixture()
    await_overlay(True, 8)
    capture("focus-block")
    results.append({"scenario": "focus blocks selected target", "result": "PASS"})
finally:
    try:
        try:
            seed(action="delete")
        except Exception as error:
            results.append({"scenario": "QA rule cleanup", "result": "FAIL", "error": str(error)})
        enable(False)
        restored = [s for s in existing_services if s]
        command("shell", "settings", "put", "secure", "enabled_accessibility_services", ":".join(restored))
        command("shell", "settings", "put", "secure", "accessibility_enabled", "0" if existing_flag == "null" else existing_flag)
        command("shell", "am", "start", "-W", "-n", "app.feedometer/.MainActivity")
        capture("today")
    finally:
        (output / "results.json").write_text(json.dumps(results, indent=2))
print(json.dumps(results, indent=2))
