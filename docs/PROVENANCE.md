# Sources and distribution scope · 来源与分发范围

[English overview](../README.md) · [中文首页](../README.zh-CN.md)

The [Apache License 2.0](../LICENSE) covers the contributors’ original code, documentation and protectable contributions to the research tables. The grant extends only to rights contributors hold. It does not relicense third-party interfaces, trademarks, firmware or tools. See [NOTICE](../NOTICE).

- The Camera2 probe, dual capture sample and SmartAE helper were adapted from this project's own device experiments with AI assistance. They call platform APIs and host tools. No Android SDK files, proprietary implementation, binary library or firmware configuration is bundled. The CI workflow references an external checkout action.
- [Pairs](../data/pairs.csv) contains two measurements with relative timestamp differences. [Tags](../data/vendor-tags.csv) contains 13 selected interface identifiers and empirical flags for the documented experiments. The complete vendor inventory, parameter values, original traces and imagery are excluded.
- Research links are for context. The project does not distribute the linked upstream source. Product names are used for identification only.
- For local analysis of a dump you are authorized to inspect, run the commands below. The extractor recognizes two Huawei namespaces and outputs declarations only. It does not reconstruct the five evidence flags. Keep output private. A matching field name is not proof that a request works.

本项目原创源码、文档及研究表格中贡献者有权许可的内容按 [Apache License 2.0](../LICENSE) 提供。授权不涵盖第三方接口本身、商标、固件或工具，另见 [NOTICE](../NOTICE)。

- 探测器、双摄示例和 SmartAE 助手由本项目早期设备实验整理而来，开发过程使用了 AI 辅助。公开包调用平台 API 和外部构建工具，不附带 Android SDK 文件、厂商实现、二进制库或固件配置。自动检查仅引用外部检出动作。
- [双 RAW 表](../data/pairs.csv)仅列出两次测量及相对时间差。[标签表](../data/vendor-tags.csv)仅列出 13 个实验相关接口标识和实测标记。完整厂商目录、元数据原值、原始运行记录与图像均不公开。
- 文档中的外部链接供复核，未打包关联的上游源码。产品名称仅用于识别兼容性。
- 如需在本地分析有权查看的转储，请使用下列命令。提取器只识别两个华为命名空间的定义行，不生成五类实验标记。请勿上传输入和输出。识别到键名不代表请求能生效。

```sh
umask 077
mkdir -p private
python3 tools/extract_tags.py < private/camera-dump.txt > private/definitions.csv
```
