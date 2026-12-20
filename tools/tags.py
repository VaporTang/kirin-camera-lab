#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Search the metadata-only reference table. No device access."""
import argparse
import csv
from pathlib import Path

TABLE = Path(__file__).resolve().parents[1] / "data" / "vendor-tags.csv"
FLAGS = ("request", "session", "result", "static_present", "seen_filtered")


def search(term="", flag=None):
    with TABLE.open(encoding="utf-8", newline="") as f:
        for row in csv.DictReader(f):
            full = row["namespace"] + "." + row["name"]
            if term.casefold() not in (row["id"] + " " + full).casefold():
                continue
            if not flag or row[flag] == "1":
                yield row


if __name__ == "__main__":
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("keyword", nargs="?", default="")
    p.add_argument("--flag", choices=FLAGS)
    args = p.parse_args()
    for item in search(args.keyword, args.flag):
        print(item["id"], item["type"], item["namespace"] + "." + item["name"],
              ",".join(k for k in FLAGS if item[k] == "1") or "-")
