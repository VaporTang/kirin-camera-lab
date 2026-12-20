#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Export only reviewed text paths. No Git metadata, binaries or recursive glob."""
import hashlib
import re
import subprocess
import sys
from pathlib import Path
from zipfile import ZipFile, ZipInfo

ROOT = Path(__file__).resolve().parents[1]
FILES = """
LICENSE NOTICE docs/PROVENANCE.md .gitignore .github/workflows/check.yml build.sh README.md README.zh-CN.md CONTRIBUTING.md
docs/DEVICE.md docs/DEVICE.zh-CN.md docs/RESEARCH.md docs/RESEARCH.zh-CN.md
probe/AndroidManifest.xml probe/Probe.java
dualraw/AndroidManifest.xml dualraw/DualRaw.java
smartae/AndroidManifest.xml smartae/Fix.java smartae/Receiver.java
smartae/device.sh smartae/smartae.sh
data/vendor-tags.csv data/pairs.csv
tools/tags.py tools/check_pair.py tools/extract_tags.py tools/export.py tests/test_lab.py
""".split()

# Backstop only. Review the actual archive before any distribution.
RULES = [
    r"/(?:Users|home)/[^/\s]+/", r"\b[\w.+-]+@[\w.-]+\.[a-zA-Z]{2,}\b",
    r"\b(?:[0-9]{1,3}\.){3}[0-9]{1,3}\b", r"\b(?:[0-9a-fA-F]{2}:){5}[0-9a-fA-F]{2}\b",
    r"\b\d{12,}\b", r"\b(?:gh[pousr]_|github_pat_)[A-Za-z0-9_]{12,}",
    r"-----BEGIN [A-Z ]*PRIVATE KEY", r"(?i)(?:serialno|imei|android_id|password|token)\s*[:=]\s*\S+",
    r"\b(?=[A-Z0-9]*\d)(?=[A-Z0-9]*[A-Z])[A-Z0-9]{14,20}\b"
]


def inspect(name):
    path = ROOT / name
    if path.resolve() != path or not path.is_file():
        raise ValueError("Not a regular source file: " + name)
    data = path.read_bytes()
    text = data.decode("utf-8")
    if "\x00" in text or any(re.search(pattern, text) for pattern in RULES):
        raise ValueError("Manual privacy review required: " + name)
    if name.endswith(".md"):
        for link in re.findall(r"\]\(([^)]+)\)", text):
            if not link.startswith("https://"):
                dst = (path.parent / link.split("#")[0]).resolve().relative_to(ROOT)
                if dst.as_posix() not in FILES:
                    raise ValueError("Unlisted documentation target in " + name)
    return data


def main():
    if (ROOT / ".git").exists():
        tracked = subprocess.check_output(["git", "ls-files", "-z"], cwd=ROOT).decode()
        if set(tracked.rstrip("\0").split("\0")) != set(FILES):
            raise ValueError("Tracked files differ from the reviewed public file list")
    sources = {name: inspect(name) for name in sorted(FILES)}
    subprocess.run([sys.executable, "-m", "unittest", "discover", "-s", "tests"],
                   cwd=ROOT, check=True)
    out = ROOT / "out"
    if out.is_symlink():
        raise ValueError("Refusing linked output folder")
    out.mkdir(exist_ok=True)
    archive = out / "kirin-camera-lab-source.zip"
    if archive.is_symlink():
        raise ValueError("Refusing linked output file")
    with ZipFile(archive, "w") as z:
        for name, data in sources.items():
            entry = ZipInfo("kirin-camera-lab/" + name)
            entry.create_system = 3
            entry.external_attr = (0o100755 if name in ("build.sh", "smartae/smartae.sh")
                                   else 0o100644) << 16
            z.writestr(entry, data)
    with ZipFile(archive) as z:
        if len(z.namelist()) != len(sources) or any(
                z.read("kirin-camera-lab/" + n) != b for n, b in sources.items()):
            raise ValueError("ZIP round trip failed")
    print(len(sources), "review files", hashlib.sha256(archive.read_bytes()).hexdigest())


if __name__ == "__main__":
    main()
