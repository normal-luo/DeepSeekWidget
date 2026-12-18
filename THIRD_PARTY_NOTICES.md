# 第三方声明 / Third-Party Notices

本项目在实现过程中参考了以下开源项目和公开文档。下列声明仅针对参考/借鉴或使用的部分；本项目其余代码为原创，卡片素材与预览图由 `tools/generate_assets.py` 生成。

## DeepSeekMeter（MIT License）

- 仓库：https://github.com/CWNU-Open-Source-Community/DeepSeekMeter
- 许可：MIT License，Copyright (c) 2026 pppolf
- 借鉴部分：应用内打开官方登录页并从 localStorage 读取 userToken 的登录流程（移植/改写了参考项目 `LoginScreen.kt` 的思路与部分校验逻辑）；平台私有接口的请求头、端点与响应字段定义参考（`PlatformService.kt`、`Models.kt`、`MonthUsage.kt`）；Keystore 加密存储与用量汇总口径参考（`KeystoreTokenStore.kt`）。
- 本项目对这些部分做了面向本应用功能和 Android 版本的重写与简化。

```
MIT License

Copyright (c) 2026 pppolf

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

## SeekFlow（Apache License 2.0）

- 仓库：https://github.com/DavidBlon/SeekFlow
- 许可：Apache License 2.0（以其仓库 LICENSE 文件为准）
- 借鉴部分：仅作为桌面小组件视觉样式、信息层级与交互流程的参考，未复制其源码；本项目未使用其 Hilt/Room 架构。

## CodexBar 文档（DeepSeek）

- 文档：https://github.com/steipete/CodexBar/blob/main/docs/deepseek.md
- 用途：核对 DeepSeek 平台私有接口端点、字段及登录过期错误码等资料，未复制代码。

## DeepSeek Whale Pet（MIT License）

- 仓库：https://github.com/chenthreegold/deepseek-whale-pet
- 许可：MIT License，Copyright (c) 2026 DeepSeek Whale Pet Contributors
- 使用部分：小组件/应用内的像素鲸鱼娘表情素材（`app/src/main/res/drawable-nodpi/mascot_happy.png`、`mascot_sleepy.png`、`mascot_dizzy.png`），分别取自其 `whale_happy.png`、`whale_sleep.png` 的第 1 帧以及 `spritesheet.webp` 中“失败”行第 1 帧；仅做裁剪、缩放与合成，未修改角色设计。原始素材保存在 `tools/assets/`。
- 该项目 README 说明鲸鱼娘像素形象由 DeepSeek 以代码手绘，属于非官方形象。本应用同样为非官方个人项目。

```
MIT License

Copyright (c) 2026 DeepSeek Whale Pet Contributors

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

## DeepSeek 官方鲸鱼标识

- 来源：https://www.deepseek.com 与 https://fe-static.deepseek.com/chat/icon-180.png、favicon.svg 等公开品牌资源。
- 用途：启动器图标前景、应用内蓝鲸图案与小组件预览图识别元素；商标与版权归 DeepSeek 所有。本应用为非官方第三方工具，标识的使用不代表 DeepSeek 认可或授权。
- 原始文件保存在 `tools/assets/`（`deepseek-whale.svg`、`deepseek_whale_white.png`、`deepseek_whale_blue.png`）。

## 运行时依赖

应用使用 AndroidX / Jetpack Compose（Apache License 2.0）、OkHttp（Apache License 2.0）、Kotlin 与 kotlinx.coroutines（Apache License 2.0）等开源库；测试使用 JUnit 4（Eclipse Public License 1.0）与 org.json（JSON License / 见其制品声明）。各依赖的完整许可随对应 Maven 制品分发。

## 美术素材

- `mascot_*.png` 来自 DeepSeek Whale Pet（MIT，见上）；`widget_preview.png`、`deepseek_logo.png`、各密度启动图标与自适应图标前景由本项目的 `tools/generate_assets.py`（Pillow）基于上述素材合成。
- 卡片渐变、点阵、光晕与星点等预览元素由脚本绘制；应用内字体使用系统默认字体，未打包第三方字体文件。
