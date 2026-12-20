# SPDX-License-Identifier: Apache-2.0
import csv
import hashlib
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import tags
import check_pair
import extract_tags


class PublicData(unittest.TestCase):
    def test_index(self):
        rows = list(tags.search())
        self.assertEqual(len(rows), 13)
        self.assertEqual(len({row["id"] for row in rows}), 13)
        self.assertEqual(list(rows[0]), ["id", "name", "type", "namespace", *tags.FLAGS])
        for r in rows:
            self.assertRegex(r["id"], r"^0x[0-9a-f]{8}$")
            self.assertRegex(r["name"], r"^[A-Za-z0-9][A-Za-z0-9._-]*$")
            self.assertIn(r["namespace"], ("com.huawei.capture.metadata", "com.huawei.device.capabilities"))
            self.assertIn(r["type"], ("byte", "int32", "int64", "float", "rational"))
            for name in tags.FLAGS:
                self.assertIn(r[name], ("0", "1"))
        self.assertEqual([len(list(tags.search(flag=k))) for k in tags.FLAGS], [2, 1, 1, 2, 2])
        self.assertEqual(next(tags.search("0x8000012d"))["name"], "professionalMode")

    def test_filter(self):
        line = "0x8000012d (professionalMode) with type 0 (byte) defined in section com.huawei.capture.metadata"
        inputs = [line, line, line + " = sample", "other log entry",
                  line.replace("professionalMode", "=formula")]
        self.assertEqual(list(extract_tags.definitions(inputs)),
                         [("0x8000012d", "professionalMode", "byte", "com.huawei.capture.metadata")])

    def test_pairs(self):
        with (ROOT / "data/pairs.csv").open() as f:
            rows = list(csv.reader(f))[1:]
        self.assertEqual(rows, [[label, iso, "40000000", "7296", "5472", "14592",
                                 "5120", "3840", "10240", "0", "0", "0"]
                                for label, iso in [("A", "392"), ("B", "346")]])

    def test_raw_checker(self):
        with tempfile.TemporaryDirectory() as d:
            p = Path(d)
            for name, (w, h) in check_pair.SHAPES.items():
                with (p / name).open("wb") as f:
                    f.truncate(w * h * 2)
                    f.seek(w * h)
                    f.write(b"\x01\x00")
            check_pair.verify(p)
            (p / "mono.raw").write_bytes(b"short")
            with self.assertRaises(ValueError):
                check_pair.verify(p)

    def test_permissions(self):
        for app in ("probe", "dualraw", "smartae"):
            xml = ET.parse(ROOT / app / "AndroidManifest.xml")
            key = "{http://schemas.android.com/apk/res/android}"
            perm = "RECEIVE_BOOT_COMPLETED" if app == "smartae" else "CAMERA"
            self.assertEqual([n.get(key + "name") for n in xml.findall("uses-permission")],
                             ["android.permission." + perm])
            self.assertEqual(xml.find("application").get(key + "allowBackup"), "false")
            self.assertEqual(xml.find("application").get(key + "debuggable", "false"),
                             "true" if app == "dualraw" else "false")


class MountSimulation(unittest.TestCase):
    """Exercise the device script on synthetic XML with no adb, su or real mounts."""

    def test_transitions(self):
        with tempfile.TemporaryDirectory() as d:
            p = Path(d)
            target = p / "target"
            base = b'<item name="SmartAE" switcher="1"/>\n'
            off = base.replace(b"1", b"0")
            (p / "orig").write_bytes(base)
            target.write_bytes(base)
            (p / "mounts").touch()
            script = (ROOT / "smartae/device.sh").read_text()
            script = re.sub("^orig=.*$", "orig=" + hashlib.sha256(base).hexdigest(), script, flags=re.M)
            script = re.sub("^off=.*$", "off=" + hashlib.sha256(off).hexdigest(), script, flags=re.M)
            script = script.replace("/odm/etc/camera/ippalgoconfig.xml", "./target")
            script = script.replace("/data/local/kirin-camera-lab-ae", "./stage")
            script = script.replace("/proc/self/mountinfo", "mounts")
            stubs = """
id(){ echo 0; }
if ! command -v sha256sum >/dev/null; then sha256sum(){ shasum -a 256 "$@"; }; fi
getprop(){ case "$1" in *sku) echo "$SKU";; *) echo "$ROM";; esac; }
stat(){ case "$3" in *.xml) echo 0:644;; *) echo 0:755;; esac; }
dumpsys(){ printf 'Active Camera Clients:\\n%s\\nNumber of camera devices: 5\\n' "$CLIENTS"; }
pidof(){ if test -e restart; then echo 2; else echo 1; fi; }
mount(){ ln -f "$3" "$4"; echo "1 2 3 $3 $4" >mounts; }
umount(){ unlink "$1"; cp orig "$1"; : >mounts; }
setprop(){ touch restart; }
sleep(){ :; }
"""
            def run(action, sku="CLT-AL00", rom="20.0-20241118-UNOFFICIAL-arm64_bvS",
                    clients="[]", ok=True):
                (p / "restart").unlink(missing_ok=True)
                proc = subprocess.run(["bash", "-s", "--", action], input=stubs + script,
                                      env={"SKU": sku, "ROM": rom, "CLIENTS": clients,
                                           "PATH": "/bin:/usr/bin"}, cwd=d, text=True,
                                      capture_output=True)
                self.assertEqual(proc.returncode == 0, ok, proc.stdout + proc.stderr)
                return (p / "restart").exists()
            self.assertFalse(run("status"))
            self.assertFalse(run("apply", sku="other", ok=False))
            self.assertFalse(run("apply", rom="other", ok=False))
            self.assertFalse(run("apply", clients="[busy]", ok=False))
            target.write_bytes(b"unknown")
            self.assertFalse(run("apply", ok=False))
            target.write_bytes(base)
            self.assertTrue(run("apply"))
            self.assertEqual(target.read_bytes(), off)
            self.assertFalse(run("apply"))
            self.assertTrue(run("undo"))
            self.assertEqual(target.read_bytes(), base)
            self.assertFalse(run("undo"))
