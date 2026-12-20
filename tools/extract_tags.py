#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Read HAL tag declarations on stdin. Never copy values or unparsed lines."""
import csv
import re
import sys

DECLARATION = re.compile(
    r"\s*(0x[0-9a-fA-F]{8}) \(([A-Za-z0-9][A-Za-z0-9_.-]*)\) "
    r"with type [0-9]+ \((byte|int32|float|int64|double|rational)\) "
    r"defined in section (com\.huawei\.(?:capture\.metadata|device\.capabilities))\s*"
)


def definitions(lines):
    seen = set()
    for line in lines:
        match = DECLARATION.fullmatch(line)
        if match and match.groups() not in seen:
            seen.add(match.groups())
            yield match.groups()


if __name__ == "__main__":
    rows = list(definitions(sys.stdin))
    if not rows:
        sys.exit("No recognized definitions. Check the local dump format.")
    writer = csv.writer(sys.stdout, lineterminator="\n")
    writer.writerow(["id", "name", "type", "namespace"])
    writer.writerows(rows)
