# DeepSeek 余额

一个个人自用的 Android 应用：在桌面 2×2 小组件上查看 DeepSeek 账户余额、今日 Token 用量、今日消费和本月概览，并可选显示月/周热力图或周 Token 柱状图；应用内提供登录、主页、设置与外观自定义。

> **非官方项目**：本项目与 DeepSeek 官方无关，也不是 DeepSeek 发布的应用。它通过网页端接口和自己账号的登录凭据读取用量，仅供个人学习与自用；接口和登录方式可能随官方更新而变化，使用前请自行评估风险。

![2×2 小组件外观预览](app/src/main/res/drawable-nodpi/widget_preview.png)

- 应用名：DeepSeek 余额
- 包名：com.overwater.deepseekwidget
- 最低系统：Android 8.0（API 26）；在鸿蒙 4.3 的 Android 兼容环境中测试使用
- 当前版本：1.4.0（debug 签名，供个人侧载；下载见仓库 Releases 页面）
- 更新记录：[CHANGELOG.md](CHANGELOG.md)
- 许可证：[MIT](LICENSE)（第三方素材与 DeepSeek 标识的许可见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)）

## 功能

- **2×2 固定桌面小组件**：余额大数字、今日 tokens / 今日消费、本月 tokens / 本月消费、相对更新时间、手动刷新按钮、状态徽标；使用整张画布绘制，桌面与预览一致。卡片始终按 1:1 正方形绘制并在桌面槽位中居中，华为桌面 2×2 槽位偏竖长时也不会拉伸文字、按钮或画布。
- **可选内容**：标准、仅余额、月热力图、周热力图、周柱状图；余额始终保留，图表需要平台登录凭证。提供 7 套热力图/柱状图配色（DeepSeek 蓝、冰川青、极光、薄荷、琥珀、紫罗兰、玫瑰），颜色分档更明显。
- **逐段自定义**：标题、余额、今日用量、本月用量、图表、更新时间可分别设置对齐方式（左/中/右）、字体（默认/无衬线/中等/细体/特粗/窄体/等宽/衬线/手写，共 9 种）、字号和 X/Y 偏移；选中段落可直接在预览里拖动。每个段落还能单独开关“文字背景框”，颜色与不透明度在“背景框”分区统一设置。
- **外观自定义**：默认是 DeepSeek 蓝渐变 + 像素鲸鱼娘；可改背景颜色、背景不透明度、内置鲸鱼娘 / 自选图片 / 无背景图、图片不透明度、文字颜色（自动 / 浅 / 深 / 自定义预设色或 HEX）、文字背景框（按段开关、颜色、不透明度）、背景图片大小（30%–250%）与水平/垂直位置。外观统一在应用内“设置 → 小组件外观”修改，全局生效。
- **分区折叠的外观页**：小组件内容（第一栏）、逐段样式、背景、文字、背景框各自成卡，默认折叠，点击标题才展开；展开“逐段样式”后可在二级下拉“文字背景框（按段）”里给部分段落单独加底框。
- **背景图片裁剪**：自选图片会先进入正方形裁剪页，可拖动、双指缩放、滑杆缩放和重置，适配 2×2 小组件比例；保存后还可在背景分区继续调整图片大小和位置。
- **主页卡片与自定义**：主页余额卡片默认纯色（不再固定显示鲸鱼插画），提供“自定义主页卡片”和“自定义小组件”两个入口；主页自定义可选背景色、添加/移除图片（按长方形裁剪），并单独调整该图片的不透明度、大小和位置，选项比小组件外观更精简。
- **多种状态**：正常、余额偏低、数据过期、登录过期、未配置、加载中、获取失败；失败时保留上次快照，绝不以 0 冒充最新数据。
- **应用内主页**：余额总览、今日与本月统计、7 日用量柱状图、按模型用量明细。
- **登录**：通过官方 platform.deepseek.com 登录页获取网页登录凭证（userToken），也支持手动粘贴；API Key 为选填，用于从官方接口读取余额。
- **添加小组件引导**：应用内提供华为桌面的添加步骤。

## 快速开始

1. 从仓库 Releases 页面下载并安装 APK（v1.4.0 为 debug 签名测试包，仅供个人侧载；也可以按下方“构建”一节自行编译）。
2. 打开应用，在引导页点击“连接 DeepSeek”。
3. 在官方登录页完成登录，应用会从官方页面读取凭证；如果登录页结构变化导致无法自动读取，可手动粘贴 userToken。
4. （选填）在设置中填写 DeepSeek API Key，以官方接口的余额为准；API Key 不能读取 Token 用量。
5. 回到桌面，长按空白处 → 服务卡片 / 窗口小工具 → 找到“DeepSeek 余额”，拖到桌面（或在应用内“添加桌面小组件”页点“一键添加到桌面”）。添加后不再弹出配置页。
6. 想改外观或内容：打开应用 → 主页的“自定义小组件”（或“设置 → 小组件外观”），按折叠卡片依次调整小组件内容、逐段样式、背景、文字和背景框；所有小组件共用同一套外观，固定 2×2。主页余额卡片的外观则用主页的“自定义主页卡片”单独设置。
7. 如果余额或用量长时间不更新：打开应用或在小组件上点刷新按钮；华为省电策略可能会延迟后台刷新。

## 数据口径

- **余额**：有 API Key 时以官方接口 GET https://api.deepseek.com/user/balance 为准（balanceSource = OFFICIAL）；只有平台登录凭证时，从平台用户摘要的 normal_wallets / bonus_wallets 汇总。
- **Token 用量**：来自平台用量接口，按日统计；总 tokens = RESPONSE_TOKEN + PROMPT_CACHE_HIT_TOKEN + PROMPT_CACHE_MISS_TOKEN，不重复计入 PROMPT_TOKEN。
- **今日 / 本月**：使用 Asia/Shanghai 时区；近 7 天柱状图/周热力图使用滚动 7 日窗口，跨月时自动回溯；月热力图使用本月 1 日到今天的每日用量，均按日汇总并零填充无数据日期。
- **“剩余”**：DeepSeek 没有固定的“剩余 Token 额度”，因此小组件显示的是余额；不使用金额自行估算可用 tokens。
- 平台接口是网页端私有接口，不是公开稳定 API，字段或路径可能随官方更新而变化；若解析失败或登录过期，小组件会明确显示状态并保留旧数据。

## 刷新机制

- AppWidget 的 updatePeriodMillis = 0，不使用系统小组件定时刷新。
- 使用 WorkManager 唯一周期任务，默认 15 分钟，可在应用内改为 30 / 60 分钟；带网络约束。Android 和华为系统对后台任务有调度限制，**不能保证准时**。
- 小组件底部的手动刷新按钮（↻）触发一次性刷新；打开应用时若距上次刷新超过 60 秒也会刷新。
- 系统会合并重复的周期任务；小组件被移除且没有剩余小组件时取消周期任务。
- 凭证不会传入 WorkManager 的 inputData，Worker 在运行时从加密存储读取。

## 凭证与隐私

- 应用自身只声明 INTERNET、ACCESS_NETWORK_STATE 权限；WorkManager 依赖会在合并后的清单中加入 WAKE_LOCK、RECEIVE_BOOT_COMPLETED、FOREGROUND_SERVICE 等用于后台调度的系统权限。禁止明文 HTTP。
- 只访问 api.deepseek.com 与 platform.deepseek.com；没有自建后端，不接入统计或广告 SDK，不上传任何数据。
- platform userToken 与 API Key 使用 Android Keystore 的 AES/GCM 加密后保存在本机；不写入日志、不放入小组件快照、不写进 WorkManager 输入。
- 小组件只读取非敏感快照（余额、用量、时间、状态、外观设置），不直接读取凭证。
- 自定义背景图片保存在应用私有目录，不保留外部 URI 访问权限。
- 退出登录会清除凭证、快照并停止刷新；桌面小组件仍保留但显示“未配置”。
- 允许备份已关闭。
- 注意：userToken 等同于你的 DeepSeek 网页登录会话，请勿分享设备或明文凭证；本应用不是 DeepSeek 官方应用。

## 鸿蒙 4.3 说明

- HarmonyOS 4.x 仍保留 AOSP 兼容层，因此可以安装和运行标准 Android APK；HarmonyOS 5 / NEXT 起不再内置 AOSP，只能安装 HAP，本 APK 不适用于 NEXT。
- 公开资料通常把鸿蒙 4.3 对应到 Android 12 / EMUI 15 一类的兼容基线；实际行为以你的手机为准。
- 小组件由华为桌面承载，使用的是标准 Android AppWidget/RemoteViews，不依赖 Google 服务；华为的省电管理和桌面实现可能与原生 Android 有差异，需要真机验证。
- 若小组件刷新延迟：在系统设置中允许本应用后台活动/自启动（路径因机型而异），或在最近任务中锁定应用。

## 构建

环境：JDK 17 或更高（本项目在 JDK 21 上构建）、Android SDK Platform 37、Build Tools 36.0.0。项目使用 Gradle Wrapper 8.14.9、AGP 8.13.2、Kotlin 2.4.10 和 Compose BOM 2026.06.01（这是仍兼容 AGP 8.x 的最新一组版本）。

在项目根目录执行（Windows PowerShell 示例）：

```powershell
$env:JAVA_HOME = "C:\path\to\jdk-21"
$env:ANDROID_HOME = "C:\path\to\Android\Sdk"
.\gradlew.bat assembleDebug testDebugUnitTest
```

Linux / macOS 使用 `./gradlew assembleDebug testDebugUnitTest`。首次运行 Wrapper 会下载 Gradle 8.14.9。

> Wrapper 的 `distributionUrl` 指向腾讯云 Gradle 镜像（当前网络环境访问 `services.gradle.org` 不稳定），并用 `distributionSha256Sum` 固定了 Gradle 8.14.9 官方发行包的 SHA-256。如果你的网络可以直接访问官方源，可把 `gradle/wrapper/gradle-wrapper.properties` 中的地址改为 `https://services.gradle.org/distributions/gradle-8.14.9-bin.zip`（校验和不用改）。

说明：

- 项目固定使用 buildToolsVersion = 36.0.0，避免 AGP 8.13 自动请求 35.0.0；若本机 SDK 目录结构不同，请按实际安装的 Build Tools 调整，并先同意 Android SDK 许可。
- 签名密钥没有提交到仓库。工程根目录的 `debug.keystore` 已被 `.gitignore` 忽略，仅作者本地构建时使用（alias: androiddebugkey，store/key password: android）。在新克隆的仓库里构建时，Gradle 会自动使用本机默认的 debug keystore，因此自己编译出的 APK 与 Releases 中的 APK 签名不同，不能直接覆盖安装，需要先卸载旧版；也请不要用 debug 密钥向应用商店分发。
- Releases 里的 APK 是 debug 签名的测试包，适合个人侧载；正式上架需要 release 签名、隐私政策与商店所需材料。
- debug APK 输出：`app/build/outputs/apk/debug/app-debug.apk`。
- 单元测试：JUnit 4，覆盖金额/单位格式化、外观亮度、token 候选提取、平台与官方余额解析、错误码映射、用量聚合、快照序列化、小组件状态优先级。

## 已知限制

- 平台接口变更可能需要更新解析逻辑；无法在接口不可用时凭空恢复数据。
- API Key 只能获取余额，不能获取 Token 用量；只有 API Key 时小组件会提示平台未登录。
- 后台刷新受系统限制，无法保证实时。
- 只支持一个平台登录凭证与一个 API Key；多币种时使用接口返回的主要币种进行展示（阈值与格式化按币种处理）。
- 手动粘贴 userToken 需要用户自行从浏览器开发者工具等可信来源获取，应用只校验其有效性。
- 自选图片会压缩后保存在本机，透明背景会透出桌面壁纸。
- 小组件不支持在桌面长按重新配置外观，请在应用内“设置 → 小组件外观”或主页“自定义小组件”统一修改；小组件固定为 2×2（resizeMode=none），不可拖拽改变大小。
- 部分桌面在通过“一键添加到桌面”添加时可能因厂商桌面实现差异而失败，此时请按应用内的手动添加步骤从桌面小组件列表添加。
- 公开仓库中的素材与标识：DeepSeek 鲸鱼标识和名称仅用于识别本项目，商标归 DeepSeek 所有；本项目为非官方项目。

## 致谢与许可

- 参考了 DeepSeekMeter（MIT，Copyright (c) 2026 pppolf）的登录凭证捕获、Keystore 加密与平台接口模型思路；其许可证全文与第三方声明见 THIRD_PARTY_NOTICES.md。
- 视觉与交互参考了 SeekFlow（Apache-2.0），未复制其源码。
- 平台接口字段参考了 CodexBar 的 DeepSeek 文档。
- 小组件与主页的像素鲸鱼娘素材来自 DeepSeek Whale Pet（MIT，Copyright (c) 2026 DeepSeek Whale Pet Contributors，https://github.com/chenthreegold/deepseek-whale-pet）；其项目说明该形象为 DeepSeek 代码手绘、非官方形象，许可全文见 THIRD_PARTY_NOTICES.md。
- 应用图标、预览与蓝鲸图案使用 DeepSeek 官方公开的鲸鱼标识（来源 deepseek.com / fe-static.deepseek.com），仅用于识别本应用，商标归 DeepSeek 所有。
- 卡片渐变、点阵、光晕与预览合成由本项目 tools/generate_assets.py 生成。

本项目仅用于个人学习与自用，与 DeepSeek 官方无关。
