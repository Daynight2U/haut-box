<p align="center">
  <img src="docs/assets/icon.png" width="112" alt="HAUT BOX">
</p>

<h1 align="center">HAUT BOX</h1>

<p align="center">
  <strong>河南工业大学新一代轻量原生校园助手 · 仅 1.42 MB 的全能掌上工具箱</strong><br>
  今日时间线 · 持久自动续登 · 调休补课与高清课表/成绩单海报 · 室友/情侣共同空课 · 出分雷达与毕业学分进度 · 4 款桌面小组件 · 4 场景立体声专注声场 · Material You · 国内直连检查更新
</p>

<p align="center">
  <a href="LICENSE"><img alt="License" src="https://img.shields.io/badge/license-MIT-2563EB.svg"></a>
  <img alt="Platform" src="https://img.shields.io/badge/platform-Android%208.0%2B-3DDC84.svg">
  <img alt="Tech" src="https://img.shields.io/badge/Kotlin%202.1-Jetpack%20Compose-7F52FF.svg">
  <img alt="APK Size" src="https://img.shields.io/badge/universal%20APK-1.42%20MB-059669.svg">
  <img alt="Tests" src="https://img.shields.io/badge/tests-65%20passed-2563EB.svg">
  <img alt="Privacy" src="https://img.shields.io/badge/privacy-Local--First-0EA5E9.svg">
</p>

<p align="center">
  <a href="#为什么选择-haut-box">核心优势</a> ·
  <a href="#界面预览">界面预览</a> ·
  <a href="#核心功能全景">功能全景</a> ·
  <a href="#常见问题-faq">常见问题</a> ·
  <a href="#从源码构建">源码构建</a>
</p>

<br>

## 界面预览

**四大核心视图 · 极光玻璃 / 清风极简双模 · 深浅色自适应**

<p align="center">
  <img src="docs/assets/preview.png" width="100%" alt="HAUT BOX 主界面预览：今天 / 课表 / 学业 / 校园">
</p>

**校园效率工具箱 · 馆藏离线书单 / 宿舍水电趋势 / 抗杀后台番茄钟 / DDL 倒计时**

<p align="center">
  <img src="docs/assets/preview_tools.png" width="100%" alt="HAUT BOX 校园工具预览：图书馆 / 水电 / 专注 / DDL">
</p>

---

## 为什么选择 HAUT BOX？

- **🪶 极轻体积，全架构通用**：彻底告别数十 MB 的跨平台引擎与重型依赖，纯原生 Kotlin + Jetpack Compose + R8 深度裁剪，单包全架构通用仅 **1.42 MB**（相比 v1.x 49 MB 直降 **97.1%**）。
- **🔒 本地优先，零中转服务器**：无广告、无会员、无强制云账号。教务、图书馆与水电接口全部由手机直连官方服务；Cookie 与校园网密码经 `AndroidKeyStore` AES-256-GCM 硬件级加密保存。
- **🛡️ 抗维护、抗误触、不丢数据**：借鉴头部开源校园 App 的工程实践，内置**课表保活**（教务返回空报文时不覆写本地课表）、**单日停课同步桌面小组件与 12 分钟闹钟**、**全场景破坏性操作一键撤销**以及**换机无损 JSON 备份恢复**。
- **⚡ 秒开直达，全链路打通**：长按桌面图标直达「今日课表 / 馆藏检索 / 宿舍水电 / 自习专注」；首页课表可一键以当前课程开启专注计时，GPA 模拟可一键导入本学期在修课程。

---

## 版本演进对比

| 维度 | v1.x（Flutter + Kotlin 混合） | v2.6（100% 原生 Kotlin + Compose） |
|---|---|---|
| **通用安装包体积** | 49 MB（单架构 17 MB） | **1.42 MB**（直降 **97.1%**，零冗余 `.so` 与音频资源） |
| **导航与视觉体验** | 传统标签页 | 四标签浮岛（**今天 · 课表 · 学业 · 校园**）+ **Android 12+ Material You 动态取色** + 长按桌面快捷方式 |
| **课表与提醒协同** | 基础周网格 | 三视图 + 点空白格加课 + **室友/情侣离线共同空课矩阵** + 节假日调休补课 + 上课自动勿扰 + 单日停课同步 + 课表保活 |
| **桌面小组件** | 2 款基础卡片 | **4 款零耗电小组件**：`2×2 下一节课` · `4×2 今日课表` · **`2×2 DDL 倒计时`** · **`2×2 宿舍电费余量`** |
| **分享与导出** | 无 | **1080P 高清周课表海报 & 成绩单长图 (`.png`)** + 纯文本清单 + RFC 5545 标准 `.ics`（课程 + 考试 + DDL + `VALARM`） |
| **学业与隐私** | 列表 + 总 GPA | `BigDecimal` 加权 + **成绩出分雷达（「新出」高亮）** + **毕业学分进度条** + 分数段与学分分析 + 5.0/4.0 切换 + 一键隐私遮罩 + GPA 模拟 |
| **校园生活工具** | 仅教务与校园网 | **DDL 倒计时** · **图书馆 OPAC（离线书单）** · **完美校园水电直查** · **抗杀后台番茄钟（含 0 KB 实时合成白噪音）** · **双校区指南** |
| **备份与更新** | 无 | **本地无损 JSON 备份 + WebDAV（坚果云 / Alist）云端同步** + **应用内 GitHub Release 检查更新（内置 `ghfast` / `gh-proxy` 国内直连镜像下载）** |

---

## 核心功能全景

### 1. 今天（Today 聚合时间线）
- 14 天横向日期条（自动定位居中「今」），圆点显示每日课程密度；
- 实时分钟级对齐时钟驱动的下节课进度条，自动识别**跨教学楼赶课换楼预警**（如 `莲4号楼 -> 莲32号楼`）；
- 首页置顶展示**近期 DDL 紧迫提醒**，一键勾选完成或查看全部；
- 点击课程行弹窗支持**以此课程直接开启专注计时**或**标记当日停课一次**（Snackbar 可撤销，并立即同步至桌面小组件与 12 分钟闹钟）。

### 2. 课表（Schedule 三视图与本地编辑）
- 「**周网格 / 周清单 / 课程与实践**」一键切换，周网格含实时红色时间指示线与撞课并排；
- **轻点网格空白处**自动预填对应星期与节次，快速添加自定义课程；
- 支持覆盖编辑任意教务课程的时间/教室/教师（重同步不丢失），集中实践环节（`sjkList`）一键排入课表，支持课程/实践搜索；
- 一键生成 **1080P 高清周课表海报（`.png`）**存相册或发微信，或分享纯文本课表与导出含 `VALARM` 的标准 `.ics` 学期日历；
- 支持配置国家法定节假日「**调休与补课规则**」（放假全天停课 / 周日补周三课），并联动「今天」、小组件与 12 分钟闹钟。

### 3. 学业（Academic 成绩、隐私遮罩与 GPA 模拟）
- 合并「成绩与 GPA」与「考试安排」；考试列表严格按学期隔离，置顶倒计时大卡与考场座位；
- **一键隐私遮罩（Eye 图标）**瞬间隐藏总 GPA、均分与各科分数，方便向他人展示课表或页面；
- 点击 `/ 5.0` 徽章即时切换 **5.0 / 4.0 换算制式**；支持关键词搜索与「按学期 / 成绩↓ / 学分↓」循环排序；
- **分数段、学分结构与毕业进度**：直观展示 `90+ / 80-89 / 70-79 / 60-69 / <60` 柱状分布、优秀率、必修/选修/实践学分构成与**可调毕业目标学分进度条（150/160/170/180 学分）**；
- **出分雷达与 1080P 成绩单长图**：刷新成绩时自动对比缓存并给新出分课程打上**「新出」**徽章；点击顶部分享按钮一键生成 **1080P 成绩单长图 (`.png`)**（支持隐私遮罩模式）；
- **GPA 测算模拟器**支持一键「**导入本学期在修课**」，实时投影总绩点增量，并可按目标 GPA 反推所需均分。

### 4. 校园百宝箱与工具生态
- **DDL 倒计时**：记录实验报告、课程作业与待办，红/橙/蓝紧迫色阶分级，支持快捷截止预设、关联课程与撤销删除，导出 `.ics` 时自动附带提前 2 小时提醒；
- **图书馆 OPAC (`libspace.haut.edu.cn`)**：支持原生检索与学校移动馆藏网页，可带关键词和检索字段切换，自动复用馆藏会话，需要统一认证时登录后继续原查询，支持**最近搜索历史**、热搜词与**离线书单收藏**（无网时在书架边也能查看索书号）；
- **宿舍智能水电 (`xqh5.17wanxiao.com`)**：完美校园 `customerCode=43` HTTPS POST 表单在线查询 + 手工抄表 + Canvas 走势折线 + 日均耗电与预计可用天数推算及低电量预警；
- **抗杀后台番茄专注钟（内置 0 KB 合成环境白噪音）**：基于**挂钟结束时间戳**驱动（无漂移，进程被回收重启仍可恢复进度），切到其他页面时底部浮现实时进度胶囊，内置纯数学 `AudioTrack` 实时合成的**「雨夜窗边 / 图书馆 / 林间溪流 / 夜读钢琴」**（0 KB 音频资源），按真实专注分钟入库，附近 7 日柱状图；
- **双校区指南**：莲花街 / 嵩山路校区切换，结合课表高亮今日 5 大节空课自习时段、开放教学楼、食堂营业时间及一键复制/拨号校内热线；
- **室友 / 情侣离线共同空课对比**：零服务器中转，一键导出脱敏课表代码发给对方，粘贴即可在 5 大节 × 周一至周五(日) 矩阵中一眼定位两人共同空闲时段与推荐约饭/自习时间；
- **校园网自动认证、自动勿扰、4 款桌面小组件与云备份**：深澜 Srun3k 事件驱动守护 + 上课自动勿扰（下课自动恢复） + `2×2 下一节课` / `4×2 今日课表` / `2×2 DDL 倒计时` / `2×2 宿舍电费` 四款桌面小组件 + Android 12+ Material You 动态取色 + 本地 `.json` / WebDAV 云备份 + **应用内 GitHub Release 检查更新（内置 `ghfast` / `gh-proxy` 国内直连加速下载）**。

---

## 常见问题 (FAQ)

<details>
<summary><b>账号密码会上传到第三方服务器吗？</b></summary>
<p>不会。本项目为纯客户端开源工具，无任何自建后端。教务登录、图书馆检索与水电查询均从你的手机直连官方服务器；勾选「记住账号密码」后，教务密码用 AndroidKeyStore 在本机加密保存，供会话过期时自动续登。退出登录会清除教务密码和 Cookie，保留学号供预填。</p>
</details>

<details>
<summary><b>换新手机时如何迁移自定义课程、DDL、水电记录和书单收藏？</b></summary>
<p>前往「校园 → 数据与关于 → 导出本地备份 (.json)」，将备份文件发送到新手机后点击「从备份文件恢复」即可无损还原。备份文件不包含任何账号密码或会话 Cookie，可放心保存。</p>
</details>

<details>
<summary><b>教务系统寒暑假维护返回空数据时，我的课表会被清空吗？</b></summary>
<p>不会。v2.2 内置了课表保活机制：同步时如果教务返回空课程列表而本地已有该学期非空课表，会自动保留本地快照，避免课表变空白。</p>
</details>

<details>
<summary><b>当日标记「停课」后，桌面小组件和课前 12 分钟提醒还会响吗？</b></summary>
<p>不会。停课状态已实时同步至桌面小组件快照与本地闹钟调度器，标记停课或恢复上课后会立刻刷新。</p>
</details>

---

## 从源码构建

环境要求：**JDK 17** · **Android SDK 36**（无需 NDK）。

```bash
git clone https://github.com/Daynight2U/haut-box.git
cd haut-box

# 运行全部 65 项单元测试与 Roborazzi 视觉回归测试
./gradlew testDebugUnitTest

# 构建全架构通用 Release APK（R8 压缩后实测 1.42 MB）
./gradlew assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk
```

[下载 v2.6.2 通用安装包](https://github.com/Daynight2U/haut-box/releases/download/v2.6.2/haut-box-v2.6.2-universal.apk)（已配置 `.github/workflows/ci.yml` 与 `release.yml` 自动测试与发版）。

---

## 致谢与参考

- 教务接口与校园网协议延续并完善自原 [Daynight2U/haut-box](https://github.com/Daynight2U/haut-box) 实测经验。
- 界面设计与工程理念借鉴自 [yellowpeachxgp/cloud-in-school](https://github.com/yellowpeachxgp/cloud-in-school)、[Celechron](https://github.com/Celechron/Celechron)、[Dawn-Course](https://github.com/HF-CYGG/Dawn-Course)、[DanXi](https://github.com/DanXi-Dev/DanXi)、[Sleepy](https://github.com/lingion/sleepy) 与 [WakeUpSchedule](https://github.com/YZune/WakeUpSchedule) 等优秀开源校园项目。

## 免责声明与许可

本项目为个人开源学习作品，**与河南工业大学无任何隶属关系**。数据均来自本机直连学校公开教务/馆藏/校园生活接口，请勿用于商业用途或高频请求。

[MIT License](LICENSE) © 2026 Daynight2U
