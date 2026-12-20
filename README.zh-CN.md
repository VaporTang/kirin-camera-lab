# Kirin Camera Lab · 麒麟相机实验室

[English](README.md) · [研究记录](docs/RESEARCH.zh-CN.md) · [设备操作](docs/DEVICE.zh-CN.md) · [参与测试](CONTRIBUTING.md)

面向华为 P20 Pro 的 Camera2 研究工具集。我们分别验证相机服务能否持续工作、Camera2 声明哪些输出、哪些私有请求能改变处理流程，以及一次请求能否取得时间戳相同的两张 RAW。

**适用范围**　P20 Pro CLT-AL00、麒麟 970、LineageOS 20 GSI、Android 9 vendor、Linux 4.9.200 Miku Snow。0.1.0 已在一台设备上测试手动修复、相机探测及双 RAW。开机自动应用未在此发布版重启验证。其他固件的行为未知。

| 模块 | 用途 | 权限和存储 |
| --- | --- | --- |
| [Camera2 探测器](probe/Probe.java) | 枚举相机，试拍 YUV、JPEG 和黑白 RAW。长按后置 10M 测试部分私有请求 | 仅相机，不存图 |
| [私有标签目录](data/vendor-tags.csv) | 13 个实验相关键、五类证据标记及[本地提取工具](tools/extract_tags.py) | 离线查询 |
| [双 RAW](dualraw/DualRaw.java) | 7296 × 5472 彩色与 5120 × 3840 黑白，核对四路时间戳后可选保存 | 仅相机，可选保存 |
| [SmartAE 临时修复](smartae/device.sh) | 针对特定固件的 CameraDaemon 崩溃，提供可逆处理 | 独立可选组件，需要 Root |

建议先从离线数据开始。[两次试验](data/pairs.csv)的时间戳差值均为零。没有证据表明原厂 ColorFusion 处理过这两组照片。试拍前请阅读[失败条件和证据边界](docs/RESEARCH.zh-CN.md)。

## 快速开始

离线测试需要 Python 3.9 或更高版本及 Bash。在仓库根目录执行以下命令。

```sh
python3 tools/tags.py professionalMode
python3 tools/tags.py --flag request
python3 -m unittest discover -s tests -v
```

使用 macOS 或 Linux 构建时，将 JAVA_HOME 指向 JDK 17 或更高版本，ANDROID_HOME 指向 Android SDK。安装 android-35 平台、Build Tools 36.0.0 和 zip。只有连接设备时才需要 Platform Tools。

```sh
bash build.sh
```

out/ 下会生成三个可分别安装的 APK，共用本地生成的调试签名和通用调试密码。请勿分享目录或签名密钥，尤其不要给来源不明的 APK 授予 Root。构建不会安装应用。最低要求 Android API 30。请按[设备操作](docs/DEVICE.zh-CN.md)只测试需要的组件。

## 发布包

[GitHub Releases](https://github.com/VaporTang/kirin-camera-lab/releases) 提供三个可独立安装的 APK和 SHA256SUMS。请先核对校验值和签名证书。三个应用使用同一专用发布签名。自行构建的调试签名不能覆盖发布版。发布构建请将 KCL_KEY 和 KCL_PASS_FILE 指向仓库外的独立密钥库和受保护密码文件，然后执行 `bash build.sh release`。切勿提交这些文件。

## 分享之前

不要上传图片、RAW、完整日志、相机转储、固件 XML、二进制库、签名材料或设备标识。请使用[反馈模板](CONTRIBUTING.md)。运行 `python3 tools/export.py` 可按明确的文件清单生成源码审阅包，输出到 out/。

## 许可证

[Apache License 2.0](LICENSE) · [声明](NOTICE) · [来源、数据范围与本地提取](docs/PROVENANCE.md)。本项目独立维护，与厂商无隶属关系。
