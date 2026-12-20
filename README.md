# Kirin Camera Lab

[简体中文](README.zh-CN.md) · [Research notes](docs/RESEARCH.md) · [Device guide](docs/DEVICE.md) · [Contributing](CONTRIBUTING.md)

A Camera2 research kit for the Huawei P20 Pro. It separates four questions. Can the camera service stay alive? Which outputs does Camera2 advertise? Which vendor requests change the pipeline? Can one request return two RAW images with matching timestamps?

**Scope.** P20 Pro CLT-AL00, Kirin 970, LineageOS 20 GSI, Android 9 vendor, Linux 4.9.200 Miku Snow. Version 0.1.0 was tested on one device for manual SmartAE application, probing and dual RAW. Boot reapplication was not retested with these binaries. Other firmware remains unverified.

| Start here | What you get | Access |
| --- | --- | --- |
| [Camera2 Probe](probe/Probe.java) | Enumerate cameras, test YUV, JPEG and mono RAW. Hold Rear 10M for selected vendor requests. | Camera only, no saved images |
| [Vendor tag table](data/vendor-tags.csv) | 13 selected keys, five evidence flags and a [local parser](tools/extract_tags.py) | Offline |
| [Dual RAW](dualraw/DualRaw.java) | 7296 × 5472 color and 5120 × 3840 mono. Compare four timestamps before optional storage. | Camera only, opt-in storage |
| [SmartAE workaround](smartae/device.sh) | Reversible, firmware-specific workaround for a CameraDaemon crash | Root, separate and optional |

Start with the offline data. The [two trials](data/pairs.csv) showed zero timestamp differences. We have no evidence that the stock ColorFusion algorithm processed either pair. See the [failed controls](docs/RESEARCH.md#dual-raw) before experimenting.

## Quick start

Python 3.9+ and Bash suffice for the offline checks. Run from the repository root.

```sh
python3 tools/tags.py professionalMode
python3 tools/tags.py --flag request
python3 -m unittest discover -s tests -v
```

For a local build on Linux or macOS, set JAVA_HOME to a JDK 17 or newer and ANDROID_HOME to the Android SDK. Install platform android-35, Build Tools 36.0.0 and zip. Platform Tools are only needed for device work.

```sh
bash build.sh
```

Three independently installable APKs are generated under out/. They share a **local debug signing key** with the conventional debug password. Keep that directory private. Never distribute the key or trust someone else's privileged APK. The build does not install anything. Android API 30 is the minimum. Follow the [device guide](docs/DEVICE.md) to test only the component you need.

## Release APKs

[GitHub Releases](https://github.com/VaporTang/kirin-camera-lab/releases) provides separate APKs and SHA256SUMS. Verify the checksums and signer certificate. All three use the same dedicated release signer. Debug-signed builds cannot update release installs. To build with your own signer, set KCL_KEY and KCL_PASS_FILE to a dedicated keystore and protected password file outside the repository, then run `bash build.sh release`. Never commit those files.

## Before sharing

Do not post images, RAW files, full logs, camera dumps, firmware XML, binaries, developer keys or device identifiers. Use the [report template](CONTRIBUTING.md). The source exporter uses an explicit file list. Run `python3 tools/export.py` to create a review archive under out/.

## License

[Apache License 2.0](LICENSE) · [Notice](NOTICE) · [Sources, data scope and local extraction](docs/PROVENANCE.md). This independent project has no manufacturer affiliation.
