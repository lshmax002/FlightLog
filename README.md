<p align="center">
  <img src="./src/assets/images/hangji_cover_v2_1798117265722.jpg" alt="航迹 V47 横版封面 · 潇洒行书 × FLIGHTLOG 英文双语" width="100%" />
</p>

<h1 align="center">✈️ 航迹 (FlightLog) · V47</h1>

<p align="center">
  <b>🌌 100% 离线私密的个人节律与频率记录 Android 原生应用 ヾ(≧▽≦*)o</b><br/>
  不联网 📵 · 零危险权限 🛡️ · 零谷歌服务 🚫 · 硬件级双层加密 🔐 · 液态玻璃质感 💎 · 纯程序化 3D 动效 ✈️
</p>

<p align="center">
  <img src="https://img.shields.io/badge/版本-V47_(v47.0)-5B8DEF?style=flat-square" alt="Version V47" />
  <img src="https://img.shields.io/badge/Android-7.0%2B_(API_24–36)-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 7.0+" />
  <img src="https://img.shields.io/badge/离线运行-100%25_零网络-FF8A65?style=flat-square" alt="100% Offline" />
  <img src="https://img.shields.io/badge/安全加密-PIN派生双层AEAD-26A69A?style=flat-square" alt="Dual-Layer AEAD" />
  <img src="https://img.shields.io/badge/UI-Material_3_·_液态玻璃-7E57C2?style=flat-square" alt="Material 3 Liquid Glass" />
  <img src="https://img.shields.io/badge/License-MITNC--1.0-E53935?style=flat-square" alt="License MITNC-1.0" />
</p>

---

## 🧭 目录导航

- [👋 关于「航迹」V47](#-关于航迹v47)
- [🎨 视觉海报、封面与多表情包合集](#-视觉海报封面与多表情包合集)
- [🆕 版本更新亮点（V47 / V46）](#-版本更新亮点)
- [✨ 核心功能全景详解](#-核心功能全景详解)
  - [1. 极致离线隐私与硬件级双层加密架构](#1--极致离线隐私与硬件级双层加密架构)
  - [2. 双身份 × 双主题四象限宇宙体验](#2--双身份--双主题四象限宇宙体验)
  - [3. 纯程序化 3D 纸飞机、精密计时与精细补录](#3--纯程序化-3d-纸飞机精密计时与精细补录)
  - [4. 首页「最近记录」、多维筛选与批量管理](#4--首页最近记录多维筛选与批量管理)
  - [5. 趋势规律分析与可视化图表](#5--趋势规律分析与可视化图表)
  - [6. 4 种尺寸桌面小组件与国产桌面适配](#6--4-种尺寸桌面小组件与国产桌面适配)
  - [7. 液态玻璃美学、原子图标切换与性能工程](#7--液态玻璃美学原子图标切换与性能工程)
  - [8. 应用内独立 APK 导出与分享](#8--应用内独立-apk-导出与分享)
- [📱 Android 全版本与国产 ROM 兼容矩阵](#-android-全版本与国产-rom-兼容矩阵)
- [📦 安装、本地打包与校验](#-安装本地打包与校验)
- [🛠️ 技术栈与仓库结构](#️-技术栈与仓库结构)
- [❓ 常见问题 (FAQ)](#-常见问题-faq)
- [🙏 开源鸣谢](#-开源鸣谢-acknowledgements)
- [⚖️ 防侵权与知识产权声明](#️-防侵权与知识产权声明)
- [📄 本项目开源协议](#-本项目开源协议)

---

## 👋 关于「航迹」V47

哈喽，欢迎来到 **航迹 (FlightLog) · V47** 的代码仓库！(｡･ω･｡)ﾉ♡

**航迹 (FlightLog)** 是一款专为重视 **数据主权、离线安全与交互仪式感** 的用户打造的 **100% 离线 Android 原生应用**，采用 Kotlin + Jetpack Compose + Material 3 构建，并融合 `kyant.backdrop` 液态玻璃视觉与纯矢量程序化 3D 动效。

我们坚持四条产品底线：

| 理念 | 具体实现 |
| :--- | :--- |
| 📵 **绝对离线** | 在 Manifest 中显式剔除 `INTERNET`、`ACCESS_NETWORK_STATE`、`AD_ID` 等权限，应用物理上无法发起任何网络请求。 |
| 🔐 **零万能密钥** | 全部记录、备注、偏好与小组件快照采用「**用户 6 位 PIN 派生密钥 + 硬件安全芯片二次封装**」双层 AEAD 加密，无任何开发者后门。 |
| 🚫 **零追踪零依赖** | 不接入 Firebase、Google Play Services、第三方统计/广告 SDK，强制禁用系统自动云备份（`allowBackup=false`）与换机迁移。 |
| ✨ **有温度的仪式感** | 拒绝冰冷表格——提供双身份宇宙（机长版 / 矿工版）、纯代码 3D 纸飞机、多圈钟表表盘、秘密视差徽章、定制合成音效与 3 套贴纸表情包。 |

> 🧑‍💻 本项目是一个由 AI 辅助持续打磨、从想法到动效与加密架构一步步成长起来的独立作品。如果你喜欢它的设计、动效或表情包，欢迎点个 **Star ⭐** 鼓励一下～(๑•̀ㅂ•́)و✧  
> 🐛 遇到问题或有新点子，欢迎在 **[Issues](../../issues)** 留言交流！(ง •̀_•́)ง

---

## 🎨 视觉海报、封面与多表情包合集

基于应用核心视觉（**夜航 3D 银白蓝边纸飞机** 与 **双主题樱粉金黄小挖机**）创作的品牌海报、新版双语书法横版封面与 **3 套共 27 枚 Q 版贴纸表情包**，欢迎自取收藏～(ﾉ>ω<)ﾉ💖

### 🖼️ 竖版主海报（3:4） & 横版主封面（16:9）

<table>
  <tr>
    <td align="center" width="42%">
      <img src="./src/assets/images/hangji_poster_v3_1798015810065.jpg" alt="航迹 V47 竖版主海报" width="100%" />
      <br/><sub><b>竖版主海报（3:4）</b> · 潇洒行书 × 英文双语 · 流光星轨云海 ✨</sub>
    </td>
    <td align="center" width="58%">
      <img src="./src/assets/images/hangji_cover_v2_1798117265722.jpg" alt="航迹 V47 横版主封面 · 潇洒行书 × FLIGHTLOG 英文双语" width="100%" />
      <br/><sub><b>横版主封面（16:9）</b> · 潇洒行书 × 英文双语 · 冰蓝星轨云海 🌌</sub>
      <br/><br/>
      <table>
        <tr>
          <td align="center">
            <img src="./app/src/main/res/drawable-nodpi/img_launcher_male_dark.png" alt="夜航深色图标" width="72" /><br/>
            <sub>🌙 夜航深色</sub>
          </td>
          <td align="center">
            <img src="./app/src/main/res/drawable-nodpi/img_launcher_male_light.png" alt="晨雾浅色图标" width="72" /><br/>
            <sub>☀️ 晨雾浅色</sub>
          </td>
        </tr>
      </table>
      <sub>应用原生 3D 图标素材 · 支持 4 套动态桌面图标原子切换 🎨</sub>
    </td>
  </tr>
</table>

### 😄 多表情包合集（3 套 · 共 27 枚 · 纯白底粗白边可直接裁剪导入聊天软件）

| ✈️ 纸飞机 · 日常情绪（9 枚） | 🚀 纸飞机 · 飞行与隐私互动（9 枚） | 🌸 樱粉小挖机 · 双主题彩蛋（9 枚） |
| :---: | :---: | :---: |
| <img src="./src/assets/images/hangji_stickers_daily_1797951770277.jpg" alt="纸飞机日常情绪表情包" width="260" /> | <img src="./src/assets/images/hangji_stickers_flight_1797951792112.jpg" alt="纸飞机飞行与隐私互动表情包" width="260" /> | <img src="./src/assets/images/hangji_stickers_sakura_1797951790804.jpg" alt="樱粉小挖机表情包" width="260" /> |
| 开心起飞 🎉 · 害羞比心 🥰 · 墨镜点赞 😎<br/>震惊哇哦 😲 · 抱云晚安 😴 · 调皮眨眼 😜<br/>生气鼓腮 😤 · 委屈掉泪 😭 · 星星眼欢呼 🤩 | 火箭加速 🚀 · 隐私护盾 🛡️ · 发射爱心 💖<br/>放大镜探索 🔍 · 戴耳机听歌 🎧 · 捧热咖啡 ☕<br/>敬礼收到 🫡 · 眩晕转圈 😵 · 撒花庆祝 🎊 | 铲星星 ⭐ · 害羞冒心 💕 · 挥手致意 👋<br/>墨镜点赞 😎 · 月亮晚安 🌙 · 惊讶问号 ❗<br/>努力冒烟 💨 · 委屈落泪 😢 · 樱花欢呼 🌸 |

> 💡 **小贴士**：高清原图位于仓库 `src/assets/images/` 目录，均为纯白背景 + 粗白贴纸描边 + 独立留白，可直接裁切导入微信、QQ、Telegram 等表情包库使用 ✨

---

## 🆕 版本更新亮点

### V47（当前版本 · `versionCode = 47` / `versionName = "47.0"`）

- **新版 16:9 双语行书横版封面** 🖼️：重绘仓库主封面，与竖版海报视觉风格完全统一——融合 **飞白行书「航迹」**、金属衬线 **`FLIGHTLOG`** 与 `OFFLINE · ENCRYPTED · PRIVATE` 英文标识，搭配冰蓝星轨 S 型丝带尾迹与 3D 银白蓝边纸飞机。
- **女性模式双外观精细重构** 🌸：
  - **深色模式**：完整保留经典 **梦幻紫（Twilight Iris）** 夜航星云质感；
  - **浅色模式**：全新焕新为 **柔雾淡粉（Pale Blush Pink）**（`#FFF8FA` 柔白粉画布 + `#BE4B76` 玫瑰粉主色 + 暖李炭黑高对比文字），同步覆盖 **主界面、月度热力图、日间天空与云层、迎宾动画、矿车空状态、保存粒子消散特效及 4 种尺寸桌面小组件**（全部 6 个浅粉小组件 drawable 同步重调）。

### 历史更新 · V46

- **纯程序化 3D 纸飞机模型全面重塑** ✈️：零位图实时 3D 贝塞尔矢量绘制，双三角对称翼面（白色哑光瓷感外翼呈流畅凹口箭头形 + 钢蓝色拉丝内翼），机头更修长尖锐；中央折脊升级为越靠上越收束的亮蓝拉丝金属棱脊，深蓝凹缝内侧新增亮蓝色高光描边，完整保留双频悬浮晃动与点击/长按起飞动画。
- **全组件绘制与运行效率优化** ⚡：3D 纸飞机模型、液态玻璃按钮 / 开关 / 分段滑块以及节律分布时间轴全面引入绘制期对象、描边与画刷缓存，消除每帧重复数组与画刷分配，高光幂运算改为快速连乘，滚动与交互更轻盈跟手。
- **Android 9.0（API 28）兼容性加固** 🛡️：3D 模型全纯矢量硬件加速并加强渐变非有限值与零向量防护，避免老版本 Skia 渲染异常；实时模糊与折射效果仅在 Android 12+ 开启，低版本自动平滑降级为轻量磨砂渐变。

---

## ✨ 核心功能全景详解

### 1. 🔐 极致离线隐私与硬件级双层加密架构

#### 权限与联网零妥协
- 在 `AndroidManifest.xml` 中主动移除 `INTERNET`、`ACCESS_NETWORK_STATE`、`ACCESS_WIFI_STATE`、`READ_PHONE_STATE`、定位、相机、麦克风、存储、联系人与 `AD_ID` 等全部敏感/联网权限。
- 仅保留 **`android.permission.VIBRATE`** 一项安装时普通权限，专门用于起飞/挖掘/火箭倒计时触感震动反馈。
- 不包含任何 Firebase、Google Play Services、崩溃上报、统计或联网更新逻辑；强制关闭系统自动云备份（`allowBackup="false"`）与跨设备迁移。

#### PIN 派生双层本地 AEAD 加密流程

```text
  用户自定义 6 位数字 PIN
            │
            ▼  PBKDF2WithHmacSHA512 (210,000 次迭代) + 随机 256-bit 盐 + 硬件唯一椒盐
            │  ──▶ HKDF-SHA512 密钥派生（零硬编码/万能后门密钥）
            ▼
  ┌──────────────────────────────────────────────────────────┐
  │  Layer 1 · 主层加密（长度隐藏填充后的业务载荷）            │
  │  • Android 9+ (API 28+)：ChaCha20-Poly1305               │
  │  • Android 7–8 (API 24–27)：自动回落 AES-256-GCM          │
  └──────────────────────────┬───────────────────────────────┘
                             ▼
  ┌──────────────────────────────────────────────────────────┐
  │  Layer 2 · 外层硬件封装（记录 / 偏好 / 小组件快照）         │
  │  • 算法：AES-256-GCM（设备独立随机密钥）                   │
  │  • 密钥托管：StrongBox 独立安全芯片（不支持时降级 TEE）     │
  └──────────────────────────┬───────────────────────────────┘
                             ▼
                 Room 本地数据库 / DataStore 密文落盘
```

- **改密全量轮换（附三阶段加密封存动画）** 🔄：修改 6 位密码时立即派生新密钥、全量重加密所有本地历史记录与偏好，并安全弃用旧密钥；即使关闭应用锁入口，底层仍沿用原密码派生密钥继续加密，**安全性绝不降级**。
- **日常防窥三重防护** 👀：
  - **6 位数字应用锁**：解锁页动态呼号问候、输错阶梯式暂时锁定防爆破，支持设置页随时「立即锁定应用」。
  - **防截屏与最近任务遮罩**：可选开关（**默认关闭**，尊重自由截图习惯），开启后设置 `FLAG_SECURE` 阻止截屏/录屏并隐藏后台缩略图。
  - **一键全屏防窥待机遮罩**：顶部栏快捷触发沉浸式待机屏，**长按屏幕**带圆形进度反馈方可解除，避免旁人误窥。

---

### 2. 🎭 双身份 × 双主题四象限宇宙体验

首次启动通过引导向导选择，也可随时在「设置 → 身份与参考版本」中无缝切换。切换后，**界面文案、仪表盘主体、背景天空、动效彩蛋、合成音效、简评库、秘密徽章与桌面图标** 全部联动切换：

#### 双身份对比

| 维度 | 👨‍✈️ 男性 · 机长版（默认） | 👷‍♀️ 女性 · 矿工版 |
| :--- | :--- | :--- |
| **主题动作与术语** | ✈️ 起飞 `+1` · 飞行计时 · 航程记录 | ⛏️ 挖掘 `+1` · 矿脉作业 · 勘探记录 |
| **主表盘视觉** | 纯程序化 3D 银白蓝边纸飞机（实时悬浮 & 起飞） | 金黄挖机主题徽章与动态作业反馈 |
| **欢迎 / 空状态动画** | 🌌 星河汇聚迎宾动画 + 纸飞机绕飞 | 🚚 矿石运输卡车星轨赶路动画 |
| **长按 / 连续彩蛋** | 🚀 **火箭发射彩蛋**（T-3 倒计时 + 震动 + 5 星收藏） | 💧 **星光晶泉彩蛋**（3m 探测 → 涌泉 + 5 星收藏） |
| **专属合成音效** | 🔊 起飞 / 着陆 / 火箭音效（随媒体音量，可试听） | 🔊 挖掘 / 收工 / 晶泉音效（随媒体音量，可试听） |
| **趣味简评引擎** | 🎙️ 塔台航程简评 | 📻 矿井调度简评 |
| **秘密徽章（长按桌面图标）** | 🌠 **夜间星轨徽章**（6 阶位 · 拖动 + 低灵敏度陀螺仪视差） | 💎 **地下星泉徽章**（6 阶位 · 拖动 + 低灵敏度陀螺仪视差） |
| **专属桌面图标** | 🌙 夜航纸飞机 / ☀️ 晨雾纸飞机 | 🌸 樱粉夜色小挖机 / 🌼 樱粉浅色小挖机 |

#### 四象限外观配色（深浅随系统或手动指定）

| 身份 \ 外观 | 🌙 深色模式 | ☀️ 浅色模式 |
| :--- | :--- | :--- |
| **男性 · 机长版** | **午夜航电（Nocturne Avionics）** · 纯黑 `#000000` + 航空冰蓝 `#60A5FA` | **晨雾画报（Daylight Editorial）** · 纯白 `#FFFFFF` + 湛蓝 `#1D4ED8` |
| **女性 · 矿工版** | **梦幻紫（Twilight Iris）** · 深空暮紫 `#07050E` + 薰衣草紫 `#C4B5FD` + 樱粉点缀 | **柔雾淡粉（Pale Blush Pink）** *(V47 新)* · 柔粉白 `#FFF8FA` + 玫瑰粉 `#BE4B76` |

---

### 3. ⏱️ 纯程序化 3D 纸飞机、精密计时与精细补录

- **中央轨道仪表盘（`TakeoffDial` + `PaperPlane3D`）** 🎛️：
  - 内置 100% 实时 Kotlin Canvas 贝塞尔绘制的 **3D 纸飞机模型**（零图片、零 OpenGL 依赖、Android 9.0+ 原生丝滑）：双三角对称翼面（哑光瓷白凹口箭头外翼 + 钢蓝拉丝内翼）、收束型亮蓝拉丝金属折脊、深蓝凹缝亮蓝高光描边。
  - 具备双频微幅悬浮晃动，轻点 `+1` 立即触发起飞/挖掘动画、触感震动与即时「添加备注 / 撤销」气泡，长按可触发隐藏彩蛋（火箭发射 / 星光晶泉）。
- **单调时钟高精度秒表** ⏲️：采用单调时钟计测毫秒级持续时长，支持 **暂停 / 继续 / 结束**；计时进行中自动锁定防误触并实时同步至桌面小组件。
- **补录与精细编辑抽屉（`EntryEditorSheet`）** 📝：
  - **模拟钟表多圈表盘**：支持轻点与连续拖动指针选时、跨 12 点多圈累计（最高 **`1440` 分钟 / 24 小时**），与数字输入框及快捷时长标签弹簧联动。
  - **时间锚点偏好**：可在设置中决定修改时长时默认「开始时间不变」或「结束时间不变」。
  - **5 星感受强度条**：支持轻点或横向滑动连续打分 ✨
  - **6 种情绪/状态标签**（支持多选）：**放松（Relaxed）**、**平静（Calm）**、**减压（Relief）**、**疲惫（Tired）**、**冲动（Impulsive）**、**专注（Focused）**，搭配自由备注与收藏标记 ⭐
  - **防误关三选一保护**：当计时结束、新建或编辑页存在未保存改动时，点击关闭 / 下滑 / 返回系统手势会弹出二次确认框（保存 / 继续修改 / 放弃）。
- **参考人群区间与节律分布时间轴（`RhythmTimelineCard`）** 🌍：内置 6 组参考区间（全球综合 / 亚洲 / 欧美 / 非洲 / 拉美 / 中东与南亚），详情页通过平滑分布曲线标定单次记录的相对位置；计时结束后弹出对应身份的趣味简评卡片（支持刷新换一句）。*(注：纯娱乐参考，不具医学依据)*

---

### 4. 🗂️ 首页「最近记录」、多维筛选与批量管理

- **克制的首页「最近记录」** 🏠：首页默认仅呈现 **最近 24 小时内的最新 3 条记录**，支持将单条记录临时从首页隐藏（完整历史与统计分析不受任何影响）。
- **「恢复最近显示」液态玻璃多选弹窗** 🪟：点击恢复入口弹出液态玻璃材质多选对话框，精确列出 **最近 24 小时内被隐藏的记录**，最多可一次勾选 **3 条** 恢复至首页。
- **多维历史筛选与月历视图（`HistoryScreen`）** 📅：
  - 范围切换：「全部 / 本周 / 本月」；
  - 可折叠月历视图，按具体日期点选高亮查看当日记录；
  - 6 种状态标签多选筛选 + 收藏筛选（附实时数量统计）。
- **高效手势与批量操作** ✋：
  - **左滑删除**（附删除动效与一键撤销恢复）、**右滑快捷收藏 / 取消收藏**；
  - **长按任意记录或点击右上角进入多选模式**：底部配备 **液态玻璃材质批量编辑与删除按钮**，支持批量修改收藏状态、状态标签、感受强度及覆盖备注，并带安全二次确认删除。

---

### 5. 📊 趋势规律分析与可视化图表

- **周视图 / 月视图自由切换** 🔄：支持左右翻阅历史周期与一键「回到当前周期」。
- **核心 KPI 概览卡片** 📈：本周期总计（含较上周期增减趋势）、日均频率、平均间隔、最长间隔与最短间隔。
- **多维度交互式图表（`TrendCharts`）** 🎨：
  - **每日频率柱状图**：点击任意柱体可快速跳转查看当日记录列表；
  - **月度活跃热力图**：随身份与深浅色主题切换专属渐变色阶（航空蓝 / 梦幻紫 / 柔雾淡粉）；
  - **5 段时段分布**：午夜 / 凌晨 / 上午 / 下午 / 夜晚；
  - **星期分布规律** 与 **状态标签占比分布**。

---

### 6. 🧩 4 种尺寸桌面小组件与国产桌面适配

- **全尺寸矩阵覆盖**：提供 **`2×1` 精简**、**`4×1` 横条**、**`2×2` 方形仪表盘**、**`4×2` 近 7 天趋势面板** 四种桌面小组件。
- **桌面直连交互**：在桌面即可一键 `+1` 并播放起飞/挖掘反馈、实时同步计时 / 暂停 / 恢复状态以及冷却锁定提醒。
- **隐私隐藏与独立主题控制**：
  - 支持将小组件上的具体数字与柱状图高度替换为 `••` 隐私占位；
  - 主题支持 **跟随系统 / 跟随 APP（默认）/ 强制浅色 / 强制深色** 四档独立设定，并与男女双身份主题实时同步。
- **国产桌面手动添加指引**：内置针对 **vivo / OriginOS、小米 / HyperOS、华为 / HarmonyOS、荣耀 / MagicOS** 及通用安卓桌面的分步图文弹窗引导（自动识别 ROM 厂商并直达对应指引）。

---

### 7. 💎 液态玻璃美学、原子图标切换与性能工程

- **液态玻璃设计系统** 🫧：基于 `Kyant0/AndroidLiquidGlass`（`io.github.kyant0:backdrop` `1.0.6`）打造，覆盖液态玻璃开关（`LiquidGlassSwitch`）、深浅双模式精调滑动分段选择条（`LiquidGlassSegmentedSlider`）、多选底栏操作按钮、恢复弹窗与本地保存 APK 图标按钮。
- **原子级动态桌面图标切换（`AppIconSwitcher`）** 🎨：支持 4 套 `<activity-alias>` 桌面图标自由切换；在 Android 13+ 上优先调用官方原子批量 API `PackageManager.setComponentEnabledSettings`，彻底避免逐个开关组件导致的桌面图标重新排列。
- **绘制期缓存与高帧率优化** ⚡：
  - `PaperPlane3D`：预分配 `PaperPlane3DScratch` 复写数组、按量化半径缓存 4 组 `Stroke`、移除冗余顶点投影、以连乘代替 `.pow(16f)`、加强渐变非有限值/零向量安全防护；
  - `LiquidGlassButton` / `LiquidGlassSwitch` / `LiquidGlassSegmentedSlider` / `RhythmTimelineCard`：全面迁入 `drawWithCache`，预缓存静态画刷、描边、`CornerRadius` 与像素度量，避免每帧堆分配；
  - 设置页采用 `LazyColumn` 惰性列表与状态记忆化，全应用锁定竖屏使用（兼容 Android 16 大屏/方向限制策略）。

---

### 8. 📦 应用内独立 APK 导出与分享

- 设置页内置 **「分享安装包」** 与液态玻璃 **「保存到本地」** 功能（`ApkShareHelper`）：可直接从当前已安装应用导出**不含任何个人数据库与密钥的干净独立单文件 `.apk`**，无需依赖 Google Play，方便离线传给另一台设备直接安装。

---

## 📱 Android 全版本与国产 ROM 兼容矩阵

| 系统版本 / 环境 | 加密层策略 | 图形与液态玻璃策略 | 桌面图标切换 |
| :--- | :--- | :--- | :--- |
| **Android 7.0–8.1（API 24–27）** | Layer 1 自动回落 `AES-256-GCM` + Layer 2 `TEE/KeyStore` | 自动关闭实时 `RenderEffect`，平滑降级轻量磨砂渐变 | 逐组件切换兼容模式 |
| **Android 9.0–11（API 28–30）** | **完整 `ChaCha20-Poly1305` 主层 + StrongBox/TEE 二次封装** | 纯矢量硬件加速（3D 纸飞机满血丝滑），渐变零向量/NaN 安全防护，轻量磨砂替代实时模糊 | 逐组件切换兼容模式 |
| **Android 12–12L（API 31–32）** | 完整双层 AEAD + StrongBox/TEE | 开启 `RenderEffect` 实时背景模糊与玻璃高光（*HarmonyOS 4.x 与低内存设备自动安全降级防止 RenderThread 卡顿*） | 逐组件切换兼容模式 |
| **Android 13–16（API 33–36）** | 完整双层 AEAD + StrongBox/TEE | **满血 `RenderEffect` + AGSL `RuntimeShader` 光学折射透镜效果** | **`setComponentEnabledSettings` 原子批量切换（不乱序）** |

> 另通过 `OemCompat` 自动识别 **vivo / OriginOS、小米 / MIUI / HyperOS、华为 / HarmonyOS、荣耀 / MagicOS**，对桌面添加小组件弹窗拦截与权限详情页跳转做了专属兼容处理。

---

## 📦 安装、本地打包与校验

- **系统要求**：最低支持 **Android 7.0（API 24）**，已适配至 **Android 16（API 36）**，纯 Kotlin/Compose 实现（无私有 `.so` 原生库），天然兼容 `arm64-v8a`、`armeabi-v7a`、`x86_64` 全架构。
- **快速打包命令**（详见 **[`APK_BUILD_GUIDE.md`](./APK_BUILD_GUIDE.md)**）：

```bash
# 运行本地 JVM / Robolectric 单元测试
./gradlew :app:testDebugUnitTest

# 构建可侧载 Debug APK（已禁用 testOnly 标记）
./gradlew :app:assembleDebug

# 构建正式签名通用 Release APK（需先配置 KEYSTORE_PATH / STORE_PASSWORD / KEY_PASSWORD）
./gradlew :app:assembleRelease
```

- **完整打包与验签指引**：仓库内置 **[`APK_BUILD_GUIDE.md`](./APK_BUILD_GUIDE.md)**，包含环境规格、签名密钥生成、`apksigner` / `aapt2` 权限与零 Play 依赖校验命令、AI 编程工具配合规范及常见报错排查。

> ⚠️ **数据安全提醒**：本应用采用纯本地硬件密钥加密且**强制禁用系统云备份**，卸载应用、清除应用数据或用不同签名的 APK 覆盖重装都会清空本地历史记录，请在操作前务必确认。

---

## 🛠️ 技术栈与仓库结构

| 类别 | 技术选型 |
| :--- | :--- |
| **语言与 UI** | Kotlin `2.4.21` · Jetpack Compose · Material 3 · `kyant.backdrop` `1.0.6` 液态玻璃 |
| **架构与并发** | MVVM · Navigation Compose · Kotlin Coroutines & `StateFlow` |
| **本地存储** | Room（密文载荷存储）· DataStore Preferences |
| **加密安全** | AndroidKeyStore（StrongBox / TEE）· PBKDF2-SHA512 (210K) · HKDF-SHA512 · ChaCha20-Poly1305 · AES-256-GCM |
| **构建工具** | Gradle `9.3.1` · AGP `9.1.1` · KSP `2.3.14` · `compileSdk 36.1` · `minSdk 24` · `targetSdk 36` |
| **测试框架** | JUnit 4 · Robolectric · Compose UI Test |

```text
app/src/main/java/com/example/
├── data/
│   ├── CryptoKeyVault.kt / CryptoManager.kt  # PIN 派生密钥库与双层 AEAD 加解密引擎
│   ├── FlightDatabase.kt / FlightEntryRepository.kt  # Room 加密存储层
│   ├── PreferencesRepository.kt              # DataStore 加密偏好
│   └── ApkShareHelper.kt                     # 独立 APK 导出与系统分享
├── domain/
│   ├── FlightStatsCalculator.kt / DateTimeUtils.kt   # 频次、间隔、热力图与日期运算
│   └── FlightDebriefEngine.kt / *Catalog.kt          # 双身份趣味简评引擎与文案库
├── model/
│   └── FlightEntry.kt                        # 核心实体、状态标签、主题/小组件模式与参考区间枚举
├── ui/
│   ├── components/
│   │   ├── PaperPlane3D.kt / TakeoffDial.kt / FlyingPaperPlane.kt  # 纯程序化 3D 纸飞机与轨道表盘
│   │   ├── LiquidGlass.kt / LiquidGlassSwitch.kt / LiquidGlassSegmentedSlider.kt  # 液态玻璃控件族
│   │   ├── AtmosphericBackground.kt / ProgressiveBlurTopBar.kt     # 昼夜天空与渐进模糊顶栏
│   │   ├── GalaxyWelcomeOverlay.kt / OreTruckJourneyAnimation.kt   # 双身份迎宾与矿车空状态动画
│   │   ├── RocketLaunchOverlay.kt / CrystalGeyserOverlay.kt        # 火箭发射与星光晶泉彩蛋
│   │   ├── ParticleDissolveEffect.kt / DiscardDissolveEffect.kt    # 保存粒子消散与放弃特效
│   │   ├── EncryptionOverlay.kt / PinLockComponents.kt / PrivacyShieldOverlay.kt  # 加密与防窥锁屏
│   │   ├── AppLogoEasterEgg.kt / RhythmTimelineCard.kt / TrendCharts.kt  # 秘密徽章、节律曲线与图表
│   │   └── EntryEditorSheet.kt / EditorPickers.kt / BatchEditSheet.kt / RestoreRecentSelectionDialog.kt
│   ├── screens/     # Counter / History / EntryDetail / Trends / Settings / WelcomeOnboarding
│   └── theme/       # Color / Type / Theme（含男性夜航与晨雾、女性梦幻紫与柔雾淡粉）
├── util/
│   ├── AppIconSwitcher.kt   # 原子批量桌面图标切换
│   ├── FlightSoundEffects.kt / RocketHaptics.kt  # 合成音效与触感震动编排
│   └── OemCompat.kt         # 国产 ROM / HarmonyOS / Android 版本图形与兼容性探测
├── viewmodel/       # 主状态与设置 ViewModel
└── widget/
    ├── FlightWidgetProviders.kt  # 2×1 / 4×1 / 2×2 / 4×2 四种桌面小组件
    └── WidgetThemeHelper.kt      # 双身份 × 深浅主题同步与隐私遮罩渲染
```

---

## ❓ 常见问题 (FAQ)

<details>
<summary><b>1. 为什么在应用内看不到「云同步」或「账号登录」？</b></summary>
<p>这是有意为之的设计原则。「航迹」从架构上移除了全部联网权限，没有任何服务器或账号体系，确保所有私密记录永远只存在于你的手机本地硬件加密区。</p>
</details>

<details>
<summary><b>2. Android 9.0 老手机能流畅运行 3D 纸飞机和液态玻璃吗？</b></summary>
<p>可以。3D 纸飞机采用 100% 纯 Canvas 矢量原语与硬件加速绘制，并做了绘制期缓存及 Skia 渐变安全防护，在 Android 9.0（API 28）上可原生流畅运行；重型实时模糊与 AGSL 折射仅在 Android 12+ / 13+ 设备上开启，低版本自动降级为轻量磨砂渐变，不卡顿不闪退。</p>
</details>

<details>
<summary><b>3. 忘记 6 位数字应用锁密码怎么办？</b></summary>
<p>由于数据主密钥直接由你的 6 位 PIN 经 PBKDF2-SHA512 派生且不存明文密码、无任何万能后门，忘记密码后无法解密历史数据，只能清除应用数据后重新初始化。</p>
</details>

<details>
<summary><b>4. 切换男性 / 女性身份或修改主题会影响已有记录吗？</b></summary>
<p>完全不会。所有记录数据结构保持统一，切换身份仅改变 UI 文案、动画、音效、主题色与桌面图标（女性深色保持梦幻紫，女性浅色为柔雾淡粉），随时可自由切回。</p>
</details>

<details>
<summary><b>5. 桌面小组件为什么无法通过弹窗自动添加到桌面？</b></summary>
<p>部分国产定制桌面（如 OriginOS、HyperOS、HarmonyOS、MagicOS）会拦截应用发起的静默/弹窗固定小组件请求。可在应用内打开「小组件添加指引」，按对应机型步骤从桌面编辑菜单手动拖入即可。</p>
</details>

---

## 🙏 开源鸣谢 (Acknowledgements)

向以下为本项目提供灵感与核心底层能力的开源仓库与团队致谢 💐✨：

| 项目 / 仓库 | 用途说明 | 开源协议 |
| :--- | :--- | :---: |
| **[`Kyant0/AndroidLiquidGlass`](https://github.com/Kyant0/AndroidLiquidGlass)** (`io.github.kyant0:backdrop` `1.0.6`) | 本应用实时液态玻璃模糊、折射、高光与阴影效果的核心底层库，支撑液态玻璃开关、滑动分段选择条、弹窗与操作按钮 | Apache-2.0 |
| **[Android Jetpack / AndroidX](https://github.com/androidx/androidx)** | Compose、Material 3、Navigation Compose、Room、DataStore、Lifecycle、Core KTX、Activity Compose 等原生框架能力 | Apache-2.0 |
| **[Kotlin](https://github.com/JetBrains/kotlin)** & **[`kotlinx.coroutines`](https://github.com/Kotlin/kotlinx.coroutines)** | 开发语言、Compose 编译器插件与协程/Flow 异步架构 | Apache-2.0 |
| **[Google KSP](https://github.com/google/ksp)** & **[AGP](https://developer.android.com/build)** | Room 注解编译与 Android Gradle 构建工具链 | Apache-2.0 |
| **[Robolectric](https://github.com/robolectric/robolectric)** & **[JUnit 4](https://github.com/junit-team/junit4)** | 本地 JVM 单元测试与 Compose UI 自动化验证框架 | MIT / EPL-1.0 |

> 💡 项目中的液态玻璃视觉灵感参考了 `Kyant0/AndroidLiquidGlass` 与现代 Material 3 设计语言，所有具体业务代码、动画编排、加密封装与界面布局均在合规前提下独立编写整合。

---

## ⚖️ 防侵权与知识产权声明

1. **第三方开源协议严格遵守** 📜  
   本仓库引用的全部第三方依赖均通过 Google / Maven Central 官方仓库引入，其著作权与商标权均归原权利人所有。本项目严格遵守各组件原有的开源许可协议（Apache-2.0 / MIT / EPL-1.0），并在仓库中保留对应署名；**上述第三方库不受本仓库 `MITNC-1.0` 附加条款的限制，仍按其各自原始许可证授权**。
2. **独立实现 & 无商业隶属声明** 🚫  
   「航迹 (FlightLog)」为独立个人学习与生活记录项目，**不复制任何闭源应用源码或商业美术素材**，亦与任何同名商业产品、航空工具或厂商系统（包括但不限于 Apple、Google、vivo、小米、华为、荣耀等）不存在隶属、合作、授权或背书关系。文档中提及上述品牌或系统名称，仅用于说明平台兼容性与小组件手动添加指引。
3. **素材与表情包使用边界** 🎨  
   本仓库展示的应用图标、竖版海报、新版横版封面及 3 套 Q 版贴纸表情包仅用于本项目介绍与个人非商业交流分享；请勿用于冒充官方身份、商业盗卖、恶意二改或任何违法违规用途。
4. **免责与健康提示** 🩺  
   本应用完全离线运行，不收集、不上传、不共享任何个人数据 🔒；应用内的节律目标、参考人群区间与趣味简评纯属日常记录与娱乐互动，**不构成任何医学建议或诊断**。
5. **侵权反馈与快速处理** 📮  
   若任何个人、团队或组织认为本仓库中的代码、文案、图片、署名方式或链接存在疏漏或涉嫌侵犯您的合法权益，请通过本仓库 **[Issues](../../issues)** 留言并提供相关权利说明与具体位置，核实后将在第一时间予以修正、补署名或移除处理。

---

## 📄 本项目开源协议

- 本项目原创部分采用 **[MIT + NO CLAUDE License (MITNC-1.0)](./LICENSE)**（SPDX: `LicenseRef-MITNC-1.0`）开放源码：在遵循标准 MIT 条款的前提下，明确禁止 Anthropic 及其关联方与 Claude 系列模型/爬虫访问、爬取、训练或使用本仓库原创内容。

---

<p align="center">
  ✈️ <b>愿每一次起落都被星轨温柔珍藏，离线独行亦是远航</b> 🌌<br/>
  (ﾉ◕ヮ◕)ﾉ*:･ﾟ✧ Star ⭐ 一下一起起飞吧～
</p>
