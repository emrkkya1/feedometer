#!/usr/bin/env python3
"""Detect a publishable main version; no automatic bumping or tag replacement."""
import argparse
import os
from pathlib import Path
import re
import subprocess


def parse_version(value):
    if not re.fullmatch(r"(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)", value):
        raise ValueError("Version must be stable major.minor.patch without leading zeros")
    parts = tuple(map(int, value.split(".")))
    if not (0 <= parts[0] <= 1999 and 0 <= parts[1] <= 999 and 0 <= parts[2] <= 999) or parts == (0, 0, 0):
        raise ValueError("Version is outside Android versionCode bounds")
    return parts


def version_code(value):
    major, minor, patch = parse_version(value)
    return major * 1_000_000 + minor * 1_000 + patch


def read_version(text):
    matches = re.findall(r"^feedometerVersion=(\S+)\s*$", text, re.MULTILINE)
    if len(matches) != 1:
        raise ValueError("Expected exactly one feedometerVersion in gradle.properties")
    parse_version(matches[0])
    return matches[0]


def should_release(current, previous, tagged, manual=False):
    current_parts = parse_version(current)
    if previous is not None and current_parts < parse_version(previous):
        raise ValueError("Product version cannot decrease")
    return not tagged and (manual or previous is None or current_parts > parse_version(previous))


def detect(root, before, manual=False):
    current = read_version((root / "gradle.properties").read_text())
    previous = None
    if before and before != "0" * 40:
        if not re.fullmatch(r"[0-9a-fA-F]{40}", before):
            raise ValueError("BEFORE_SHA must be a full commit SHA")
        content = subprocess.check_output(["git", "show", f"{before}:gradle.properties"], cwd=root, text=True)
        previous = read_version(content)
    tagged = subprocess.run(["git", "rev-parse", "--verify", "--quiet", f"refs/tags/v{current}"], cwd=root, capture_output=True).returncode == 0
    return current, should_release(current, previous, tagged, manual)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--print-version", action="store_true")
    args = parser.parse_args()
    root = Path(__file__).resolve().parents[2]
    if args.print_version:
        print(read_version((root / "gradle.properties").read_text()))
        return
    current, release = detect(root, os.environ.get("BEFORE_SHA", ""), os.environ.get("GITHUB_EVENT_NAME") == "workflow_dispatch")
    output = f"version={current}\nversion_code={version_code(current)}\nrelease={str(release).lower()}\n"
    if os.environ.get("GITHUB_OUTPUT"):
        with open(os.environ["GITHUB_OUTPUT"], "a") as handle:
            handle.write(output)
    print(output, end="")


if __name__ == "__main__":
    main()
