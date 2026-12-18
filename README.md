# 频谱仪（Spectroid 复刻）

Android 实时频谱分析应用，复刻 Spectroid 1.1.2 的频谱图、瀑布图、标记、最大保持、测试信号、设置与音频诊断报告等功能。

当前版本：`1.1.3`（`versionCode 32`）。

## 构建

需要 JDK 21 与 Android SDK（compileSdk 34）。

- 调试包：`gradle assembleDebug`
- 单元测试：`gradle testDebugUnitTest`
- 发布包：`gradle assembleRelease`（需本地签名 keystore 与 `SPATIAL8D_KEYSTORE_PASSWORD` 环境变量，配置见 `build.gradle`）

## 目录

- `src/main/`：Android 源码、资源与开源许可声明。
- `libs/JTransforms-3.0.jar`、`libs/JLargeArrays-1.2.jar`：FFT 依赖。
- `NOTICE`：JTransforms 与 JLargeArrays 的许可归属说明。
- `docs/`：功能清单、迭代计划与验证记录。

反编译对照资料、设备验证截图、bugreport、本地工具与签名材料未纳入仓库。

JTransforms 3.0 is distributed under the BSD 2-Clause license. JLargeArrays 1.2
is distributed under the FreeBSD license. Both notices are included in `NOTICE`
and `src/main/assets/open_source_licenses.html`. Keep those notices when
redistributing source or binaries.
