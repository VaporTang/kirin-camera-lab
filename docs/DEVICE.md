# Device guide

[中文](DEVICE.zh-CN.md) · [Build first](../README.md) · [Evidence](RESEARCH.md)

Use a test device with a recoverable backup. Connect one authorized device for ADB commands. Do not run a second camera, automation or a second SmartAE helper at the same time. The new application IDs are separate from the original private prototypes. This kit does not flash firmware.

## 1. Start without Root

```sh
adb install -r out/probe.apk
adb shell pidof CameraDaemon
```

Open Kirin · Camera2 Probe. Grant camera permission, then tap the test again. Start with Rear YUV and wait for eight frames. Try Rear 10M, then the separate sensor routes. A test times out after 10 seconds and has an eight-second cooldown. Hold Rear 10M to try one optional private request at a time. No files are saved. These controls report submission and image callbacks only. Compare the daemon PID locally after each test. Stop after a restart or service error.

## 2. Only for the matching SmartAE crash

Skip this section if the camera is stable. Only consider the workaround if a local crash trace repeatedly points to SmartAE::Init in libSmartAE.so. Do not share the trace. This targets CLT-AL00, Lineage build `20.0-20241118-UNOFFICIAL-arm64_bvS`, PHH su and one exact firmware XML digest. The build identifier describes the ROM, not an individual device.

Read [the fixed device script](../smartae/device.sh) before granting Root. The CLI streams it to su. Even status needs Root. Check status first, then apply only from original. Run undo separately to revert.

```sh
bash smartae/smartae.sh status
bash smartae/smartae.sh apply
```

The tool requires idle camera clients, changes a copy of the local configuration, verifies its hash, bind-mounts it and requests a CameraDaemon restart. The companion copy is under /data/local/kirin-camera-lab-ae. Root mount namespaces and permissions vary. If the service fails to return, stop testing. Do not change SELinux or relax digest checks. An existing mount from another helper is rejected. This changes metering behavior and may affect exposure.

```sh
bash smartae/smartae.sh undo
```

Optional boot helper, only after verifying the manual workaround and rollback on your own device:

```sh
adb install -r out/smartae.apk
```

The boot option starts off. The Apply button runs the same fixed script via /system/xbin/su and enables later boot attempts on success. The helper has no camera or Internet permission, but Root is system-wide. It can require an unlocked phone or another manual attempt. To revert, disable at boot first, then run undo or reboot. A reboot without reapplication removes the mount. The inactive copy may remain. Revoke the helper's Root grant when finished. If the device does not match, do not edit the checks to force it.

## 3. One dual RAW pair

```sh
adb install -r out/dualraw.apk
```

Use only the tested device family. Point at a non-sensitive, textured scene. Open Kirin · Dual RAW. Grant camera access, then tap again. Stay in the foreground. Storage is off by default. A matching result requires two full buffers and two matching result timestamps. This test can disrupt the camera service. A failure is a result. Avoid retry loops.

**Private export.** The optional checkbox stores around 114 MiB in app-private storage. At least 160 MiB must be free. The APK is debuggable to allow run-as on an authorized host. Protect USB access. An existing pair is never intentionally replaced. Use an empty local folder outside the public source archive. The following example uses the ignored private/ folder and refuses to overwrite it.

```sh
(
  set -eu
  umask 077
  mkdir private
  for name in color.raw mono.raw; do
    adb exec-out run-as lab.kirincamera.dualraw cat "files/pair/$name" > "private/$name"
  done
  python3 tools/check_pair.py private
)
```

The check only verifies length and center-row variation. It cannot recheck timing. Verify the export privately before clearing the app's storage via Android Settings. That action removes all samples including incomplete files. A crash can leave private pending files. Never attach any RAW, preview or original metadata to an issue.
