<p align="center">
  <img src="docs/assets/icon.png" width="112" alt="HAUT BOX">
</p>

<h1 align="center">HAUT BOX 2.1</h1>

<p align="center">
  河南工业大学校园助手 · <strong>纯原生 Kotlin + Jetpack Compose</strong> 全功能重构版<br>
  今日聚合 · 三视图课表与 .ics 导出 · 成绩与 GPA 测算 · 图书馆 OPAC · 宿舍水电 · 自习专注 · 校园网自动认证
</p>

<p align="center">
  <a href="LICENSE"><img alt="License" src="https://img.shields.io/badge/license-MIT-2563EB.svg"></a>
  <img alt="Platform" src="https://img.shields.io/badge/platform-Android%208.0%2B-3DDC84.svg">
  <img alt="Tech" src="https://img.shields.io/badge/Kotlin%202.1-Jetpack%20Compose-7F52FF.svg">
  <img alt="APK Size" src="https://img.shields.io/badge/universal%20APK-1.26%20MB-059669.svg">
  <img alt="Tests" src="https://img.shields.io/badge/unit%20%26%20UI%20tests-43%20passed-2563EB.svg">
</p>

<p align="center">
  <img src="docs/assets/preview.png" width="100%" alt="HAUT BOX 2.1 界面预览">
</p>

---

## v2.1 重构与功能跃迁

| 对比项 | v1.x（Flutter + Kotlin 混合） | v2.1（100% 原生 Kotlin + Compose 全功能版） |
|---|---|---|
| **安装包体积（全架构通用）** | 49 MB（单架构 17 MB） | **1.26 MB**（全架构通用，体积直降 **97.4%**） |
| **导航与信息架构** | 传统标签页 | 极简高信息密度 **四标签浮岛（今天 · 课表 · 学业 · 校园）** |
| **今日聚合首页** | 无 | 14 天横向日期带 + 下一节实时进度卡 + **跨教学楼换楼提醒** + 单日停课/恢复（可撤销）+ 2×2 校园 Bento 磁贴 |
| **课表体验与编辑** | 基础网格 | **周网格 / 周清单 / 课程与实践** 三视图 + 实时红色时间指示线 + 教务课程本地覆盖编辑（重同步保留）+ **集中实践排入课表** + 文本分享与 **RFC 5545 `.ics` 日历导出** |
| **学业与 GPA 测算** | 成绩与考试分离 | 成绩 GPA（`BigDecimal` 加权 + 重修去重 + 趋势折线）+ 学期隔离考试页 + **交互式 GPA 模拟器与目标反推** |
| **校园生活全工具** | 无 | **HAUT 图书馆 OPAC 零登录馆藏检索** · **宿舍智能水电（完美校园 `customerCode=43` 联查 + 趋势折线 + 耗电预测）** · **番茄自习专注计时器（7 日柱状图）** · **莲花街/嵩山路空课自习指南与一键拨号热线** |
| **底层依赖** | Flutter Engine + MethodChannel | 零三方网络/加密/图标重库，全量 Android 原生 SDK + R8 深度裁剪 |

---

## 核心功能一览

- **今天（Today）**：打开即见当天上下文——14 天滑动日期带与圆点课程密度指示、正在上课/下节课实时倒计时进度条、相邻课程跨教学楼自动预警（如 `莲4号楼 -> 莲32号楼`）、单日「停课 / 恢复」快捷开关（Snackbar 一键撤销）、水电/馆藏/专注/指南 2×2 Bento 磁贴及近期考试/WiFi 速览。
- **课表（Schedule）**：支持「周网格」「周清单」「课程与实践」三种视图；周网格带当前时刻指示红线与撞课并排；支持直接修改任意教务课程的时间/教室并本地持久化（重新同步教务不丢失）；完整解析正方 `sjkList` 并支持一键排入课表；一键生成周课表纯文本分享与标准 `.ics` 学期日历导出。
- **学业（Academic）**：合并「成绩与 GPA」与「考试安排」；支持单学期/全学期切换与重修自动取高去重；内置 **GPA 测算模拟器**（规划多门新课程学分与预期分数，实时计算投影 GPA 与目标反推所需均分）；考试列表严格按当前选中学期隔离，置顶倒计时大卡与考场座位。
- **校园（Campus Hub）**：
  - **图书馆 OPAC (`libspace.haut.edu.cn`)**：零登录直连馆藏检索（全部/书名/作者/ISBN/索书号）、热搜词条、实时可借数与弹窗复本分布明细。
  - **宿舍水电 (`xqh5.17wanxiao.com`)**：支持完美校园 `customerCode=43` HTTPS POST 表单在线查询，同时支持手工抄表记录、Canvas 电量走势曲线、日均耗电与预计可用天数推算及低电量预警。
  - **自习专注**：Canvas 环形番茄钟计时（15/25/45/60 分钟预设 + 课程绑定）、触觉反馈与近 7 日专注时长柱状图。
  - **双校区指南**：莲花街 / 嵩山路校区切换，结合个人课表实时高亮今日 5 个大节的空课自习时段、开放教学楼、在营食堂营业时间及一键复制/拨号校内热线。
  - **校园网守护 & 桌面组件**：原生深澜 Srun3k 事件驱动前台守护 + 2×2/4×2 桌面小组件 + 提前 12 分钟本地课前提醒。
- **隐私与离线**：所有教务与水电接口均在本机直连官方服务，不经由任何第三方中转；凭据与会话 Cookie 经 `AndroidKeyStore` AES-256-GCM 加密存储，本地 JSON 缓存保障断网秒开。

---

## 从源码构建与测试

环境要求：**JDK 17** · **Android SDK 36**（无需 NDK）。

```bash
git clone https://github.com/Daynight2U/haut-box.git
cd haut-box

# 运行全部 43 项单元测试与 Roborazzi 视觉回归测试
./gradlew testDebugUnitTest

# 构建全架构通用 Release APK（R8 压缩后实测 1.26 MB）
./gradlew assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk
```

预编译安装包位于 [`release/haut-box-v2.1.0-universal.apk`](release/haut-box-v2.1.0-universal.apk)。

---

## 致谢与参考

- 教务接口与校园网协议延续并完善自原 [Daynight2U/haut-box](https://github.com/Daynight2U/haut-box) 实测经验。
- 界面设计系统与学期隔离、实践课、高精度 GPA 思路参考自 [yellowpeachxgp/day-in-school](https://github.com/yellowpeachxgp/day-in-school) 与 [cloud-in-school](https://github.com/yellowpeachxgp/cloud-in-school)。

## 免责声明与许可

本项目为个人开源学习作品，**与河南工业大学无任何隶属关系**。数据均来自本机直连学校公开教务/馆藏/校园生活接口，请勿用于商业用途或高频爬取他人数据。

[MIT License](LICENSE) © 2026 Daynight2U
