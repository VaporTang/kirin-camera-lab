# 相机链路实测记录

[English](RESEARCH.md) · [首页](../README.zh-CN.md)

历史实测来自一台 CLT-AL00，Android 13 GSI 与 Android 9 vendor。后续实验除特别说明外均临时关闭了 SmartAE。公开版只保留复现所需的路径，去掉坐标点击、厂商二进制、敏感转储和失败的实验开关。

## SmartAE 与 Camera2

Aperture 开预览退出，独立 Camera2 请求有时能在 CameraDaemon 重启前收到一帧。反复出现的 SIGSEGV 位于 libSmartAE.so 的 SmartAE::Init，上层调用经过 IppAlgoSmartAE。崩溃点已经定位，配置、运行时兼容性或其他组件是否引发故障仍不确定。

通过文件绑定挂载覆盖 ippalgoconfig.xml，只将 SmartAE 的 switcher 从 1 改为 0。重启服务后，九项测试期间进程号保持不变。前后置 YUV 各收到八帧，六项 JPEG 包括后置逻辑两种尺寸、前置及三个独立后摄，黑白 RAW 收到 39,321,600 字节。仍有曝光参数回传，未验证测光精度和长期稳定性。

| 本机 ID | 路由 | 实测 JPEG 尺寸 |
| --- | --- | --- |
| 0 | 后置逻辑 | 3648 × 2736 或 7296 × 5472 |
| 1 | 前置 | 5632 × 4224 |
| 2 | 后置彩色 | 7296 × 5472 |
| 3 | 后置黑白 | 5120 × 3840 |
| 4 | 长焦 | 3264 × 2448 |

探测器检查首平面、按 1/8 抽样解码 JPEG，并在两秒后检查 ID 是否可见。服务可能已经重启并重新枚举。请在本地比较前后进程号，对外只报告是否变化。直接打开物理 ID 和通过逻辑 0 路由是两种实验。不同固件的编号可能变化。

## 标签目录怎么读

[公开 CSV](../data/vendor-tags.csv)选录 13 个实验相关键。**下表统计范围是本地观察到的全部 1,317 条定义**，仅作汇总。标记由相机 0 静态元数据及筛选结果中的键名归纳，CSV 不收录原始元数据值。详见[本地提取说明](PROVENANCE.md)。id 表示 HAL 编号，name 是 namespace 下的名称，type 是底层元素类型。表格没有提供数组长度或完整 Java 绑定。

| 标记 | 值为 1 的行数 | 含义 |
| --- | ---: | --- |
| request | 2 | 声明的请求键 hwAeRegions 和 cameraSessionSceneMode |
| session | 1 | 声明的会话键 cameraSessionSceneMode |
| result | 44 | 声明的结果键 |
| static_present | 681 | 静态元数据中出现 |
| seen_filtered | 23 | 在筛选的结果中读到过该键名 |

各列允许重复计数。0 表示该列没有记录到证据。标签存在、请求能提交、HAL 路由改变、成片出现处理效果需要分别验证。可用[离线查询工具](../tools/tags.py)按名称或十六进制编号搜索。

### 对照实验

原始 28 次试验中，未观察到相机服务进程号变化。以下请求键使用 com.huawei.capture.metadata 前缀，数值只对应本次固件。

| 输入 | 观察结果 | 边界 |
| --- | --- | --- |
| 10 MP、40 MP 或 Android 夜景 | 单摄路由 | 未见自动双摄 |
| 单独设置 multiCameraMode=6 或 dualSensorMode=1 | 路由仍为 2 | 请求可回读无法证明生效 |
| multiCameraMask=6 | 路由从 2 到 6，双摄标记、两组 ISO，JPEG 可解码 | 后处理计数为 0 且仅一个缓冲区，不能证明融合 |
| multiCameraManualMask=6 | 有双摄标记，快照仍为单路 | 不能证明融合 |
| imagePostProcessMode=1 组合 | 六次复测均得到 623,828 字节且无法解码 | 公开版未提供此开关 |
| colorMode=1 或 2 | 两张 JPEG 均可解码，1 有鲜艳模式记录 | 2 的风格未知 |
| 物理 2、3 双 YUV 加 JPEG | YUV 时间戳相同，黑白采样色度中性 | JPEG 是否融合未知 |

## 双 RAW

相机 0 和 2 的厂商流表包含格式 32、尺寸 7296 × 5472，标准能力里缺少主摄 RAW。普通彩色读取器遭拒。仅设 usage 0L 能建会话，但曝光字段为零且丢失 RAW。一次重排实验报 ISP 缓冲区溢出，请勿复试。两路显式绑定物理 ID 也曾失败。成功组合使用独立逻辑预览。

1. 打开逻辑 0，依次配置物理 3 黑白 RAW_SENSOR 5120 × 3840、无物理绑定且 usage 为 0L 的彩色 RAW_SENSOR 7296 × 5472、逻辑 YUV_420_888 640 × 480。队列深度分别为 2、2、3。
2. 预览和拍摄均设 professionalMode 为 Byte 1。只用逻辑预览，完成 15 次请求后记录可用的对焦距离。停止重复请求，等到 onReady 再延迟 200 毫秒。
3. 静态请求只包含两路 RAW。请求锁定 AE 和 AWB，尽可能沿用对焦距离。此处无需 multiCameraMask 或 rawStreamSize。
4. 比对两张图、逻辑结果和物理 3 结果的时间戳。缺失、不同步或行布局异常即判失败。[两组历史记录](../data/pairs.csv)均以彩色为基准，差值全为零，曝光 40 毫秒，回报 ISO 分别为 392 和 346。原始时间戳已去除。

原片为无头小端 16 位样本，彩色行跨度 14,592 字节，黑白 10,240 字节。没有独立取得物理 2 的结果时间戳。时间戳相同无法证明逐行同时曝光、传感器数据未处理、真实光学解析力或原厂融合。没有附带黑电平或色彩标定。参见 [Android 多摄说明](https://developer.android.com/media/camera/camera2/multi-camera)和 [Android 13 流配置源码](https://android.googlesource.com/platform/frameworks/av/+/refs/heads/android13-release/services/camera/libcameraservice/utils/SessionConfigurationUtils.cpp)。
