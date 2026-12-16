<p align="center">
  <img src="docs/assets/icon.png" width="112" alt="HAUT BOX">
</p>

<h1 align="center">HAUT BOX 2.0</h1>

<p align="center">
  河南工业大学校园助手 · <strong>纯原生 Kotlin + Jetpack Compose</strong> 完全重构<br>
  课表 · 实践课 · 考试 · 成绩与 GPA 趋势 · 校园网自动认证 · 桌面小组件
</p>

<p align="center">
  <a href="LICENSE"><img alt="License" src="https://img.shields.io/badge/license-MIT-2563EB.svg"></a>
  <img alt="Platform" src="https://img.shields.io/badge/platform-Android%208.0%2B-3DDC84.svg">
  <img alt="Tech" src="https://img.shields.io/badge/Kotlin%202.1-Jetpack%20Compose-7F52FF.svg">
  <img alt="APK Size" src="https://img.shields.io/badge/universal%20APK-1.11%20MB-059669.svg">
</p>

<p align="center">
  <img src="docs/assets/preview.png" width="100%" alt="HAUT BOX 界面预览">
</p>

---

## v2.0 重构亮点：极简 · 极美 · 极轻

| 对比项 | v1.x（Flutter + Kotlin 混合） | v2.0（100% 原生 Kotlin + Compose） |
|---|---|---|
| **安装包体积（全架构通用）** | 49 MB（单架构 17 MB） | **1.11 MB**（全架构通用，体积直降 **97.7%**） |
| **视觉体验** | 早期极光毛玻璃 | **Luminous Prism Box** 品牌识别 + **极光玻璃 / 清风极简**双模设计系统 |
| **课表体验** | 基础网格 | 今日下节课实时倒计时条 + **实践环节（`sjkList`）** + 自定义增删课程 + 周次/学期切换 |
| **成绩分析** | 列表 + 总 GPA | `BigDecimal` 精确加权 + **重修自动取高去重** + 多学期 **GPA 趋势折线图** |
| **考试隔离** | 列表展示 | **严格按学期隔离** + 最近一场大卡片倒计时 + 醒目考场座位号 |
| **底层依赖** | Flutter Engine + MethodChannel | 零三方网络/加密/图标重库，全量 Android 原生 SDK + R8 深度裁剪 |

---

## 核心功能

- **课表**：一屏展示整天、左右滑动切周、下拉回本周、单双周 / 连堂 / 撞课并排、今日列高亮、下一节课实时距上课/下课倒计时；完整解析正方 `sjkList` 集中实践与线上课程，支持本地添加自定义课程。
- **考试**：严格按当前选中学期拉取并隔离，绝不混入往期考试；顶部置顶最近一场考试的倒计时与考场座位。
- **成绩**：支持按单学期或「全部学期」查看，`BigDecimal` 精确加权平均绩点，重修课程自动去重保留最高成绩；全部学期视图附带 GPA 变化趋势图与必修/选修筛选。
- **校园网自动认证**：内置原生深澜 Srun3k 前台守护服务（事件驱动，仅在连上校园 WiFi 但未联网时静默认证，平时零轮询），三级自动识别不同校区/楼栋网关并显式绑定 WiFi 网卡防止 5G 抢路由。
- **桌面小组件与课前提醒**：2×2「下一节课」+ 4×2「今日课表」原生小组件（只读本地快照，毫秒级刷新），支持提前 12 分钟本地课前提醒与出分通知，作息时间与开学周次均可自定义校准。
- **隐私与离线**：账号密码仅在本机直连学校教务（`jwglxt.haut.edu.cn`），不经过任何第三方服务器；会话 Cookie 与校园网密码由 `AndroidKeyStore` AES-256-GCM 加密存储；原始报文带时间戳缓存，断网秒开。

---

## 从源码构建与测试

环境要求：**JDK 17** · **Android SDK 36**（无需 NDK）。

```bash
git clone https://github.com/Daynight2U/haut-box.git
cd haut-box

# 运行全部单元测试与协议/解析/UI 回归测试
./gradlew testDebugUnitTest

# 构建全架构通用 Release APK（R8 压缩后约 1.11 MB）
./gradlew assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk
```

品牌图标与预览图由 [`tools/generate_brand_assets.py`](tools/generate_brand_assets.py) 与原生自适应矢量资源（`ic_launcher_background.xml` / `ic_launcher_foreground.xml` / `ic_launcher_monochrome.xml`）共同构建。

---

## 致谢与参考

- 教务接口与校园网协议延续并完善自原 [Daynight2U/haut-box](https://github.com/Daynight2U/haut-box) 实测经验。
- 界面设计系统与学期隔离、实践课、高精度 GPA 思路参考自 [yellowpeachxgp/day-in-school](https://github.com/yellowpeachxgp/day-in-school) 与 [cloud-in-school](https://github.com/yellowpeachxgp/cloud-in-school)。

## 免责声明与许可

本项目为个人开源学习作品，**与河南工业大学无任何隶属关系**。数据均来自本机直连学校公开教务接口，请勿用于商业用途或高频爬取他人数据。

[MIT License](LICENSE) © 2026 Daynight2U
