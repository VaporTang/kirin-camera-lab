#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Verify private headerless RAW layout offline. Never print paths or pixels."""
from pathlib import Path
import sys

SHAPES = {"color.raw": (7296, 5472), "mono.raw": (5120, 3840)}


def verify(directory):
    for name, (width, height) in SHAPES.items():
        path = directory / name
        if path.is_symlink() or not path.is_file() or path.stat().st_size != width * height * 2:
            raise ValueError(name + " missing or wrong length")
        # Reject flat buffers. Length and sample variation do not prove image quality.
        with path.open("rb") as f:
            f.seek(width * (height // 2) * 2)
            row = f.read(width * 2)
            if len(set(zip(row[::2], row[1::2]))) < 2:
                raise ValueError(name + " has a flat center row")


if __name__ == "__main__":
    try:
        verify(Path(sys.argv[1]) if len(sys.argv) == 2 else Path("private"))
    except OSError:
        sys.exit("Cannot read private pair")
    except ValueError as error:
        sys.exit(str(error))
    print("Both lengths and center-row variation passed. Timing requires capture metadata.")
