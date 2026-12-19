#!/usr/bin/env python3
"""Validate release metadata, create an unambiguous filename and SHA-256 sidecar."""
import argparse
import hashlib
from pathlib import Path
import re
import shutil
import subprocess
from release_version import version_code


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("apk", type=Path)
    parser.add_argument("--version", required=True)
    parser.add_argument("--aapt", required=True)
    parser.add_argument("--debug", action="store_true")
    parser.add_argument("--output", type=Path, default=Path("dist/release"))
    args = parser.parse_args()
    expected_code = version_code(args.version)
    metadata = subprocess.check_output([args.aapt, "dump", "badging", str(args.apk)], text=True)
    first = metadata.splitlines()[0]
    for name, value in [("name", "app.feedometer"), ("versionName", args.version), ("versionCode", str(expected_code))]:
        match = re.search(rf"\b{name}='([^']*)'", first)
        if match is None or match[1] != value: raise SystemExit(f"APK {name} does not match the product version/package")
    if ("application-debuggable" in metadata) != args.debug:
        raise SystemExit("APK debuggable flag does not match the requested artifact type")
    args.output.mkdir(parents=True, exist_ok=True)
    output = args.output / f"feedometer-v{args.version}{'-debug' if args.debug else ''}.apk"
    shutil.copyfile(args.apk, output)
    digest = hashlib.sha256(output.read_bytes()).hexdigest()
    output.with_name(output.name + ".sha256").write_text(f"{digest}  {output.name}\n")
    print(output)


if __name__ == "__main__": main()
