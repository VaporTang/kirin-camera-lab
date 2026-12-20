# Field reports · 设备反馈

[English guide](docs/DEVICE.md) · [中文指南](docs/DEVICE.zh-CN.md)

Use this short form. Share only public model and software families. Prefer a negative result to repeated attempts after a camera error. Do not attach camera dumps, tombstones, screenshots, full build fingerprints, serials, timestamps, paths, face/location data, credentials or media. Review changes manually. Keep privileged code isolated from capture and network access.

只填写公开机型与系统系列。遇到相机异常请记录失败并停止。不要附相机转储、崩溃原文、截图、完整构建指纹、序列号、绝对时间戳、个人路径、人脸、位置、凭据或媒体。提交前人工检查，不要把特权代码与拍摄、网络访问合并。

| Field / 字段 | Example / 示例 |
| --- | --- |
| Model / 机型 | CLT-AL00 |
| Android and vendor / 系统与底包 | Android 13 GSI, Android 9 vendor |
| Public code revision / 代码版本 | reviewed source revision / 已审阅版本 |
| Request / 请求 | camera 0, 10 MP, default |
| SmartAE | original / disabled / unknown |
| Outcome / 结果 | decoded / rejected / missing buffer |
| Daemon restarted / 服务重启 | yes / no / unknown |
| Four timestamp differences / 四路相对时间差 | match / mismatch / missing / N/A |
| Repetitions / 次数 | 1 |

## Before a public release · 发布前

- Submit only contributions you can license under [Apache 2.0](LICENSE). Identify sources, preserve notices and exclude firmware files and complete vendor dumps. See [distribution scope](docs/PROVENANCE.md).
- Rebuild from the review ZIP. Check permissions and the rollback path on a dedicated device before issuing APKs. Use a separate release signing process.
- 仅提交有权按 [Apache 2.0](LICENSE) 授权的内容，标明来源，保留署名。请勿提交厂商固件或完整转储。参见[分发范围](docs/PROVENANCE.md)。
- 从审阅 ZIP 重新构建，在专用测试机验证权限和撤销路径后再考虑发布 APK，正式签名单独管理。
