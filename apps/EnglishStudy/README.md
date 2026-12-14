# 英语小冒险 Android 学生端

适合小学低年级，课程以传统英式 IPA 为基准。版本 **v1.1.0**。本应用目前属于整个 Primary School English 六年项目的 S01（字母、初始语音与音标启蒙）学习工具，不是完整的六年课程，也不代表学生已达到 S01 全部验收标准。详细计划见 [S01–S10 阶段路线](../../materials/00-roadmap/stage-plan.md)、[六年总纲](../../materials/00-roadmap/primary-school-roadmap.md)。本轮仅更新项目规划，不修改应用功能与安装包。

## 功能

- 字母：26 个字母大小写、字母名称、点读和大小写/听音闯关。
- 发音：按字母看基础与其他常见读音、带 IPA 和中文释义的英文单词；44 个传统英式音标查阅。
- 左滑下一课、右滑上一课，竖滑仍用于滚动；首尾不循环，翻页停止上一课音频。
- 基础与拓展发音测试，每局 10 题；本地保存自主完成与曾答对的进度。
- 无网络、账号、广告或麦克风权限。205 段离线 WAV。

## 发音说明

使用 eSpeak NG 1.52.0 本地合成，不是词典真人录音。旧通用英式声线的 TRAP 元音使用较开放的 [a]，新版采用 RP 主要音色 /æ/，新增 cat/cart 对比。为保持课程 IPA 与实际合成音值一致，少量 /ə/、/ʊə/、/i/ 及相关单词用通用英式声线；happy 的英美宽式 IPA 相同，使用能够给出 /ˈhæpi/ 的兼容声线。W 的字母名指定首音节重读，unique 的 IPA 采用 /juːˈniːk/。/b/、/d/、/ɡ/、/dʒ/ 在明确标注的例词语境中示范，不人为添加元音。

- 逐条音素与主重音核对：[pronunciation-audit.csv](docs/pronunciation-audit.csv)（205/205，通过允许 eSpeak 的 [ɛ]/[ɹ]/[iə] 与教材宽式符号 /e/、/r/、/ɪə/ 的对应）。
- 合成音可用于听辨和复习；初学者需搭配 [Cambridge Dictionary UK 真人发音](https://dictionary.cambridge.org/pronunciation/english/)；引擎转写校验和音频非静音检查不等同语言教师对每段真人听评。
- eSpeak NG 引擎为 GPL-3.0-or-later，源码和许可见 [官方仓库](https://github.com/espeak-ng/espeak-ng)。这里只分发生成的 WAV、课程和 app 源代码，不打包 eSpeak 引擎、DLL、SDK 或安装器。

## 构建

需要 JDK 17、Android API 35、Build Tools 35.0.0、Python 3（仅打包验证和音频重建）。可以用 Android Studio 打开 Gradle 项目；本版本验证的入口是 PowerShell：

```powershell
.\build.ps1 -SdkRoot "<Android SDK目录>" -Jdk "<JDK 17目录>" -Python python
```

若设置 ANDROID_HOME / ANDROID_SDK_ROOT 和 JAVA_HOME，也可直接使用 build.ps1。构建生成 dist/EnglishStudy-v1.1.0.apk。本地测试版签名自动创建并保留在 signing/，公版仓库不提供私钥。更新安装需要相同包名与签名；自行新建签名无法覆盖已有不同签名的 APK。

修改课程或音频映射后重新生成：

```powershell
python scripts/generate_audio.py --espeak "<espeak-ng.exe路径>"
python tests/check_assets.py
```

## 测试

- Java 原生源码编译，APK v1/v2/v3 签名、ZIP alignment 校验。
- 26 字母、44 音素、205 段非静音 WAV 和 APK 资源字节一致性验证；205 条引擎 IPA/主重音检查。
- JVM `QuizEngineTest`（500 组随机种子）与 `LessonSwipeTest` 测试。
- v1.0.0 已完成实机使用反馈；v1.1.0 的手势和听感仍需设备端体验确认。
