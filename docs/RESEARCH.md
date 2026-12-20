# Camera pipeline evidence

[中文](RESEARCH.zh-CN.md) · [Home](../README.md)

Historical results on one CLT-AL00 with Android 13 GSI and Android 9 vendor. Unless marked otherwise, the later experiments had SmartAE temporarily disabled. The public code is a smaller reproduction kit. It omits coordinate automation, vendor binaries, sensitive dumps and failed experimental switches.

## SmartAE and Camera2

Aperture closed on preview. Independent Camera2 requests sometimes received one image before CameraDaemon restarted. The repeated failure was SIGSEGV in SmartAE::Init in libSmartAE.so through IppAlgoSmartAE. This locates a failure point. The underlying cause could still involve configuration, runtime compatibility or another component.

A bind-mounted copy of ippalgoconfig.xml changed only the SmartAE switcher from 1 to 0. After a daemon restart, nine tests completed without a PID change. Front and rear YUV returned eight frames each. Six JPEG tests included logical rear at two sizes, front and three direct rear sensors. The mono RAW buffer contained 39,321,600 bytes. Exposure metadata remained available. Metering accuracy and long-term stability were not established.

| Camera ID on this build | Route | Observed JPEG dimensions |
| --- | --- | --- |
| 0 | Logical rear | 3648 × 2736 or 7296 × 5472 |
| 1 | Front | 5632 × 4224 |
| 2 | Rear color | 7296 × 5472 |
| 3 | Rear monochrome | 5120 × 3840 |
| 4 | Telephoto | 3264 × 2448 |

Probe checks the first plane, decodes JPEG at 1/8 scale and checks whether the ID is visible two seconds later. A re-enumerated ID can hide a restart. Compare daemon identity locally before and after, publishing only changed or unchanged. Direct access and physical routing through logical 0 are different tests. IDs can vary across builds.

## Reading the tag table

The [public CSV](../data/vendor-tags.csv) lists 13 selected keys. **Counts below refer to the full 1,317 definitions observed locally**, not the public subset. Flags were derived from camera 0 static metadata and selected result names. No original metadata values are included in the CSV. See [local extraction](PROVENANCE.md). id is the HAL identifier, name is relative to namespace, and type is the native element type. The table does not specify array lengths or complete Java bindings.

| Flag | Rows marked 1 | Interpretation |
| --- | ---: | --- |
| request | 2 | Advertised request keys, hwAeRegions and cameraSessionSceneMode |
| session | 1 | Advertised session key, cameraSessionSceneMode |
| result | 44 | Advertised result keys |
| static_present | 681 | Key present in static metadata |
| seen_filtered | 23 | Name appeared in selected capture results |

Flags overlap. A zero means no evidence in that column. The presence of a definition, acceptance of a request, a HAL route change and visible image processing are separate claims. The [lookup tool](../tools/tags.py) searches names or hex IDs locally.

### Controlled observations

Across 28 original trials no daemon PID change was observed. Below, keys use the prefix com.huawei.capture.metadata. Numeric values describe this firmware only.

| Input | Observation | Limit |
| --- | --- | --- |
| 10 MP, 40 MP or Android night scene | Single-camera route | No automatic dual capture observed |
| multiCameraMode=6 or dualSensorMode=1 alone | Route stayed at 2 | Request readback was insufficient |
| multiCameraMask=6 | Route 2 to 6, dual flag, two ISO reports, JPEG decoded | Postprocess count 0 and one buffer. No fusion proof |
| multiCameraManualMask=6 | Dual flag with single snapshot route | No fusion proof |
| imagePostProcessMode=1 combinations | Six decode retries failed with 623,828-byte buffers | Omitted from the public controls |
| colorMode=1 or 2 | Both JPEGs decoded. Vivid mode was logged for 1 | Style 2 unidentified |
| Physical YUV 2 and 3 plus JPEG | Equal YUV timestamps, neutral sampled mono chroma | JPEG fusion unknown |

## Dual RAW

The camera 0/2 vendor stream table included format 32 at 7296 × 5472 despite missing standard RAW capability. The normal color reader was rejected. With usage 0L alone, sessions could start but lost RAW buffers with zero exposure metadata. One remosaic experiment reported ISP buffer overflow. Do not repeat it. Binding both physical IDs explicitly failed. The successful path uses a separate logical preview.

1. Open logical camera 0. Configure mono RAW_SENSOR 5120 × 3840 on physical 3, color RAW_SENSOR 7296 × 5472 with usage 0L and no physical binding, then logical YUV_420_888 640 × 480. Queue depths are 2, 2 and 3.
2. Set professionalMode as Byte 1 on both request types. Use the logical preview alone for 15 completed requests. Retain the last focus distance if available, stop repeating, wait for onReady and delay 200 ms.
3. Request only the two RAW outputs. Request AE and AWB locks, reuse focus when available. No multiCameraMask or rawStreamSize is required here.
4. Check both image timestamps, the logical result and the physical 3 result. Reject a missing result, mismatch or unexpected row layout. [Two historical pairs](../data/pairs.csv) had zero differences relative to color, 40 ms exposure and reported ISO 392 and 346. Original timestamps were discarded.

The streams were headerless little-endian 16-bit samples, color stride 14,592 and mono stride 10,240 bytes. Sensor 2 had no independent result timestamp in this test. Matching timestamps cannot establish row-level simultaneity, unprocessed sensor output, true optical resolution, or stock fusion. No black level or color calibration is supplied. See [Android multi-camera concepts](https://developer.android.com/media/camera/camera2/multi-camera) and [Android 13 stream configuration source](https://android.googlesource.com/platform/frameworks/av/+/refs/heads/android13-release/services/camera/libcameraservice/utils/SessionConfigurationUtils.cpp).
