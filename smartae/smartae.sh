#!/usr/bin/env bash
# SPDX-License-Identifier: Apache-2.0
set -euo pipefail
cd "$(dirname "$0")"
case "${1:-}" in status|apply|undo) ;; *) echo "Usage: bash smartae.sh status|apply|undo" >&2; exit 2;; esac
[[ "$(adb devices | awk 'NR>1 && NF>=2 {count++; if ($2=="device") ok++} END {print count+0,ok+0}')" = "1 1" ]] ||
    { echo "Connect exactly one authorized device." >&2; exit 1; }
adb shell -T "su -c 'sh -s $1'" <device.sh
