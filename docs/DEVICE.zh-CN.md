# 设备操作与撤销

[English](DEVICE.md) · [先构建应用](../README.zh-CN.md) · [研究证据](RESEARCH.zh-CN.md)

请用有可恢复备份的测试设备。执行 ADB 命令时只连接一台已授权设备。不要同时运行其他相机、定时拍摄或第二套 SmartAE 自动修复。公开版包名与内部原型不同。本工具不刷写固件。

## 1. 先用普通权限探测

```sh
adb install -r out/probe.apk
adb shell pidof CameraDaemon
```

打开 Kirin · Camera2 Probe，授予相机权限后再次点击。先测后置 YUV，等待八帧。随后试后置 10M 和单独的物理路由。单项超时 10 秒，结束后冷却八秒。长按后置 10M 可一次选择一个私有请求。应用不保存照片。界面只报告提交和成像回调。每次拍摄后在本地比较服务进程号。如发生重启或服务报错，停止连续测试。

## 2. 仅处理匹配的 SmartAE 崩溃

相机稳定时请跳过。只有本地崩溃堆栈反复指向 libSmartAE.so 的 SmartAE::Init 时，才考虑这个临时处理。不要分享堆栈。脚本只面向 CLT-AL00、Lineage 构建 `20.0-20241118-UNOFFICIAL-arm64_bvS`、PHH su，以及有特定摘要的固件 XML。这里保留的是公共 ROM 版本号。

授予 Root 前请阅读[固定设备脚本](../smartae/device.sh)。命令行工具把它送入 su，查询状态也需要 Root。先查状态，只有返回 original 才考虑应用。撤销命令请另行执行。

```sh
bash smartae/smartae.sh status
bash smartae/smartae.sh apply
```

工具检查相机是否空闲，修改本机配置的副本，核验摘要后临时绑定挂载，再请求重启 CameraDaemon。副本放在 /data/local/kirin-camera-lab-ae。不同 Root 环境的挂载可见性和权限可能不同。若服务未恢复，停止测试。不要改 SELinux 或放宽摘要校验。其他修复工具已有挂载时会拒绝操作。关闭增强测光可能影响曝光表现。

```sh
bash smartae/smartae.sh undo
```

仅当手动应用和撤销均在自己的设备上通过后，再考虑可选的开机助手。

```sh
adb install -r out/smartae.apk
```

助手默认不开启。点击应用按钮后，通过 /system/xbin/su 执行同一个固定脚本，成功后允许开机再次尝试。它没有相机或网络权限，但 Root 权限作用于整个系统。个别环境可能需要解锁后手动重试。恢复时先关闭自启，再运行 undo 或重启。没有其他组件重新应用时，重启会移除挂载。未生效的副本可能仍在。停用后撤销助手的 Root 授权。机型或固件不匹配时不要强行修改校验。

## 3. 单次双 RAW

```sh
adb install -r out/dualraw.apk
```

仅建议在已验证的机型上试验。对准有纹理且不涉及隐私的场景。打开 Kirin · Dual RAW，授权相机后再点一次，保持前台。默认不存图。成功需要两张布局正确的原片和两个结果时间戳，四路均一致。实验可能中断相机服务。失败时请不要自动循环重试。

**私下导出。** 主动勾选后会在应用专用外部目录保存约 114 MiB，要求至少剩余 160 MiB。发布包关闭了调试。已授权的 ADB 主机在本次系统上可以读取该目录，请保护 USB 访问权限。已有样本时拒绝覆盖。下例使用被忽略的 private/ 目录，若已存在则退出。

```sh
(
  set -eu
  umask 077
  mkdir private
  for name in color.raw mono.raw; do
    adb exec-out cat "/sdcard/Android/data/lab.kirincamera.dualraw/files/pair/$name" > "private/$name"
  done
  python3 tools/check_pair.py private
)
```

工具只检查长度和中心行像素变化，无法重新核验时间戳。私下确认导出成功后才考虑在 Android 设置中清除应用存储，清除会删除全部样本和未完成文件。崩溃可能在私有目录留下临时文件。请勿在反馈中附带 RAW、预览图或原始元数据。
