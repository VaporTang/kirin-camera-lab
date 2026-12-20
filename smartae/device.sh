#!/system/bin/sh
# SPDX-License-Identifier: Apache-2.0
# Device-side only. Streamed by smartae.sh or bundled as a fixed apply action.
set -eu
fail() { echo "$1" >&2; exit 1; }
case "${1:-}" in status|apply|undo) ;; *) fail "Specify status, apply or undo";; esac
[ "$(id -u)" = 0 ] || fail "Root required"
[ "$(getprop ro.boot.product.hardware.sku)" = CLT-AL00 ] || fail "Unsupported SKU"
target=/odm/etc/camera/ippalgoconfig.xml
dir=/data/local/kirin-camera-lab-ae
src=$dir/off.xml
# Public firmware file digests. Never relax this check for an untested build.
orig=9737693fa45974c14c61d9bc3ffd287ff01397707a93c5b110304c1a1abaefd7
off=fbbb7bea7d80a8060e56cebceff666f133f014753346645bc81071ec97b15e90
digest() { sha256sum "$1" | cut -d' ' -f1; }
state() {
    mount_root=$(awk -v p="$target" '$5==p{print $4}' /proc/self/mountinfo) || return 1
    if [ -z "$mount_root" ] && [ "$(digest "$target")" = "$orig" ]; then
        echo original
    elif [ "$mount_root" = "${src#/data}" ] && [ "$(digest "$target")" = "$off" ] &&
        [ "$target" -ef "$src" ]; then
        echo disabled
    else
        echo unknown
    fi
}
before=$(state)
echo "SmartAE: $before"
case "$1:$before" in
    *:unknown) fail "Unrecognized configuration or existing mount. Stopping.";;
    status:*|apply:disabled|undo:original) exit 0;;
esac
if [ "$1" = apply ]; then
    [ "$(getprop ro.lineage.version)" = 20.0-20241118-UNOFFICIAL-arm64_bvS ] || fail "Unsupported ROM"
fi
# Consume the whole dump so the service cannot write into a closed pipe.
dumpsys media.camera | awk '
    /^Active Camera Clients:/ { if (getline > 0 && $0 == "[]") idle=1 }
    END { exit !idle }
' ||
    fail "Close camera apps. Cannot confirm idle service."
old=$(pidof CameraDaemon) || fail "CameraDaemon unavailable"
if [ "$1" = apply ]; then
    [ ! -L "$dir" ] || fail "Unexpected symlink"
    if [ ! -d "$dir" ]; then mkdir -m 755 "$dir"; fi
    [ "$(stat -c %u:%a "$dir")" = 0:755 ] || fail "Unexpected directory permissions"
    [ ! -L "$src" ] || fail "Unexpected symlink"
    if [ ! -e "$src" ]; then
        (set -C; sed '/name="SmartAE"/s/switcher="1"/switcher="0"/' "$target" > "$src")
        chmod 644 "$src"
    fi
    [ -f "$src" ] && [ "$(stat -c %u:%a "$src")" = 0:644 ] &&
        [ "$(digest "$src")" = "$off" ] || fail "Copy verification failed"
    mount -o bind "$src" "$target"
    expected=disabled
else
    umount "$target"
    expected=original
fi
[ "$(state)" = "$expected" ] || fail "Mount check failed. Disable boot helper and reboot."
setprop ctl.restart CameraDaemon
for i in 1 2 3 4 5 6 7 8 9 10; do
    sleep 1
    new=$(pidof CameraDaemon || true)
    if [ -n "$new" ] && [ "$old" != "$new" ] &&
        dumpsys media.camera | grep '^Number of camera devices: 5$' >/dev/null; then
        echo "SmartAE: $expected. Five cameras enumerated."
        exit 0
    fi
done
fail "Recovery unconfirmed. Disable boot helper and reboot."
