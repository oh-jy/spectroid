# 诊断采集与报告验证

## 验证环境

- 日期：2026-12-03（Asia/Shanghai）
- 设备：USB ADB `XPL0220313006250`
- 包：`org.intoorbit.spectrum.reconstruction.debug`
- 构建：`testDebugUnitTest assembleDebug` 通过，12 个 JVM 单测通过

## 已验证

- 右上角菜单显示“开始诊断采集”和“诊断记录”。
- 中文采集弹窗显示：问题类型预设、通俗引导、20/30 秒选项、位置/窗户/设备状态/备注字段。
- 20 秒采集完成，产生 `frames=190, invalid=0` 的筛查结果，显示事实、依据、缺失信息和下一步建议。
- 结果页提供分享文本报告和分享 JSON 报告。
- 本地生成一条诊断记录，`adb run-as ... ls cache/diagnostic-sessions` 可见 JSON 文件。
- “诊断记录”列表可以读取并展示已有记录。
- 中英文新增字符串数量一致（各 51 个 `diagnostic_` key）。
- 后续 Release 版本改用包名 `org.intoorbit.spectrum.reconstruction`，USB 设备安装成功。
- 诊断报告底部按钮一行显示：`长图分享` / `压缩包分享` / `文本分享`。
- 诊断历史改为每行右侧删除按钮，点击后弹出二次确认；不再依赖滑动手势。
- 诊断历史整行点击可重新打开报告；此前因列表项点击事件被移除导致的无法查看已修复。
- 报告内频谱图和瀑布图改为按宽度完整显示，可滚动查看；点击图片可调用系统分享查看原图。
- 分享链路先落到 `cacheDir/spectrum-exports` 再经 `SpectrumExportProvider` 分享；旧记录缺长图时打开报告会补生成。
- 压缩包分享包含 `report.txt`、`report.json`、`README.txt`、`report.png`、`spectrum.png`、`waterfall.png`、`spectrum.csv`、`audio.wav`（附件存在时）。
- 验证截图：`screenshots/verification/verify-report-full-image-fit-v4.png`、`screenshots/verification/verify-report-full-image-scroll.png`。
- 诊断分类已从“宽带兜底”改为多形态：数据不足、背景平稳、稳定窄带、带谐波窄带、宽带/结构传播、信号不稳定、周期事件。
- 新增经验候选：鱼缸泵/电风扇 50/100 Hz、空调外机经验频率组、60/120 Hz 设备、100/199/299 Hz 电力设备、1 kHz 以上电磁噪声、150-500 Hz 管道进气等。
- 候选仅作为“候选 + 依据 + 反证”，不作为确定设备结论。
- `DiagnosticAnalysisTest` 覆盖静音稳定、不稳定信号、50 Hz 候选、空调频率组候选；`testDebugUnitTest assembleRelease` 通过。

## 证据边界

- 本次 20 秒采集使用设备当前环境输入，未使用固定内置信号；结果属于真实环境筛查，不作声学结论。
- 未验证 30 秒完整流程、英文界面切换后的完整采集、分享 chooser 的实际接收端，以及长时间/后台采集。
- 长图分享和压缩包分享已生成并拉起分享链路，但未在接收端落盘逐项校验 ZIP 内容。
- 新分类尚未完成真机场景验收：电梯、静音、50/100 Hz 信号源、空调频率组仍需现场采集确认。
- UI hierarchy 仅用于结构验证，未作为截图证据；如需截图，按 `AGENTS.md` 放入 `screenshots/verification/` 并使用 `verify-` 前缀。
