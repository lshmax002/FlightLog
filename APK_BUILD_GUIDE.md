# 独立 APK 打包与全机型适配引导 (给 DeepSeek Harness / Antigravity / 开发者)

本文件专门用于指导 **本地 / AI 编程工具（如 DeepSeek Harness、Antigravity、Android Studio）** 直接从源码构建 **不依赖 Google Play、可安装在任意 Android 7.0+ 手机上的独立通用 APK**。

> **重要声明**：请严格遵循「**只做构建与签名配置，不改动应用业务功能、界面逻辑与资源**」的原则。

---

## 1. 为什么直接用源码打包就能避免「强制要求从 Google Play 更新」？

- 本项目源码本身 **100% 离线、零权限、零 GMS / Firebase / Play 依赖**：
  - `app/build.gradle.kts` 中所有 `firebase-*`、`play-services-*`、`credentials-*`、`google-services` 插件均为注释停用状态。
  - `app/src/main/AndroidManifest.xml` 显式移除了 `INTERNET`、`AD_ID` 等权限。
  - 应用内没有任何 Play Core / In-App Update / Play Integrity / 联网检测更新逻辑。
- 如果通过 Google Play 分发后再从手机提取或侧载，Google Play App Signing / 分包校验可能会要求「从 Google Play 获取/更新」。
- **使用本源码在本地重新签名打包出的独立 APK（`.apk`）完全不含 Google Play 分发校验壳**，可直接在华为/HarmonyOS、小米/HyperOS、OPPO/ColorOS、vivo/OriginOS、三星、Pixel 等手机上离线安装运行（`minSdk = 24`，Android 7.0+）。

---

## 2. 项目构建环境规格（请勿随意降级/篡改版本）

| 项目 | 当前值 |
| :--- | :--- |
| Gradle Wrapper | `9.3.1`（见 `gradle/wrapper/gradle-wrapper.properties`） |
| Android Gradle Plugin (AGP) | `9.1.1`（见 `gradle/libs.versions.toml`） |
| Kotlin | `2.4.21`（内置于 AGP / Compose 插件） |
| KSP | `2.3.14` |
| `compileSdk` | `36.1` (`release(36) { minorApiLevel = 1 }`) |
| `targetSdk` | `36` |
| `minSdk` | `24`（Android 7.0+） |
| `applicationId` | `com.aistudio.flightlog.kzvqmx` |
| `versionCode` / `versionName` | `47` / `"47.0"`（见 `app/build.gradle.kts`） |
| Java 字节码目标 | Java `11`（运行 Gradle 建议安装 **JDK 17 或 JDK 21**） |
| 资源/ABI 分包 | `bundle.{language,density,abi}.enableSplit = false`，`localeFilters = ["zh", "en"]` |
| 防 testOnly 标记 | `gradle.properties` 已配置 `android.injected.testOnly=false` |

> **关键文件保护清单**
> - 不要修改 `app/src/**` 任何业务代码、界面、动画、数据库或加密逻辑。
> - 不要删除或重命名 `build.gradle.kts`、`app/build.gradle.kts`、`settings.gradle.kts`、`app/src/main/AndroidManifest.xml`。
> - 保持 `app/src/main/AndroidManifest.xml` 中全部 4 个 `<activity-alias>` 名称不变（`com.example.LauncherDark` / `LauncherLight` / `LauncherFemaleDark` / `LauncherFemaleLight`），也保持 `android:screenOrientation="portrait"` 不变。
> - 不要改动 `app/proguard-rules.pro` 中的 Room / Widget / ViewModel `-keep` 规则。
> - 不要提交 `local.properties` 或自己的 `.jks` 私钥文件到公开仓库。

---

## 3. 环境准备检查清单

1. **JDK**：确认 `java -version` 为 JDK 17 或 21。
2. **Android SDK**：确保已安装：
   - `platforms;android-36.1`（若 SDK Manager 仅显示 `36` 请按构建报错提示安装对应 36.1/minorApiLevel 组件）
   - `build-tools;36.0.0`（或最新 36.x）
   - 环境变量 `ANDROID_HOME` 或 `ANDROID_SDK_ROOT` 指向 SDK 目录（或在本地生成 `local.properties`，写入 `sdk.dir=/你的/Android/Sdk`）。
3. **签名文件（二选一）**：
   - **方式 A（推荐，正式 Release APK，体积更小、运行更快）**：生成自己的正式签名密钥（`my-upload-key.jks`），并通过环境变量传给 Gradle。
   - **方式 B（最快测试，Debug APK）**：直接使用项目自带的 `debug.keystore`（若根目录只有 `debug.keystore.base64`，先解码还原成 `debug.keystore`）。

---

## 4. 一键构建命令

### 方式 A：构建正式签名的通用 Release APK（推荐分发给其他手机）

1. **首次生成自己的签名密钥**（只需一次，**务必妥善备份 `.jks` 和密码**，后续更新版本必须用同一个密钥，否则覆盖安装会提示签名冲突）：
   ```bash
   keytool -genkeypair -v \
     -keystore my-upload-key.jks \
     -keyalg RSA -keysize 2048 -validity 10000 \
     -alias upload
   ```
   （注意：`app/build.gradle.kts` 中 `release` 配置的 `keyAlias` 固定为 `"upload"`，默认路径为 `${rootDir}/my-upload-key.jks`。）

2. **设置环境变量并打包**：
   - **Linux / macOS**：
     ```bash
     export KEYSTORE_PATH="$(pwd)/my-upload-key.jks"
     export STORE_PASSWORD="你的keystore密码"
     export KEY_PASSWORD="你的key密码"
     chmod +x ./gradlew
     ./gradlew :app:assembleRelease
     ```
   - **Windows PowerShell**：
     ```powershell
     $env:KEYSTORE_PATH="$PWD\my-upload-key.jks"
     $env:STORE_PASSWORD="你的keystore密码"
     $env:KEY_PASSWORD="你的key密码"
     .\gradlew.bat :app:assembleRelease
     ```

3. **输出产物路径**：
   ```
   app/build/outputs/apk/release/app-release.apk
   ```

> 若 Release 构建提示混淆（R8）相关错误，请先检查报错类并仅在 `app/proguard-rules.pro` 补充最小 `-keep` 规则，不要关闭 `isMinifyEnabled` 除非用户明确要求。

### 方式 B：快速构建可侧载的 Debug APK

1. 若根目录存在 `debug.keystore.base64` 但缺失 `debug.keystore`，先还原：
   - **Linux / macOS**：
     ```bash
     base64 -d debug.keystore.base64 > debug.keystore
     ```
   - **Windows PowerShell**：
     ```powershell
     [IO.File]::WriteAllBytes("debug.keystore", [Convert]::FromBase64String((Get-Content debug.keystore.base64 -Raw).Trim()))
     ```
2. 执行打包（`gradle.properties` 已设置 `android.injected.testOnly=false`，可正常在任意手机侧载安装）：
   ```bash
   ./gradlew :app:assembleDebug
   ```
3. **输出产物路径**：
   ```
   app/build/outputs/apk/debug/app-debug.apk
   ```

---

## 5. 打包后必做校验（确保无 Google Play 依赖且全机型可装）

使用 Android SDK 自带的 `build-tools` 工具校验生成的 APK：

```bash
# 1) 检查签名有效性与 v1/v2/v3 签名方案（兼容 Android 7.0 ~ 16）
apksigner verify --verbose --print-certs app/build/outputs/apk/release/app-release.apk

# 2) 检查包名、版本号、minSdk/targetSdk、权限与原生架构
aapt2 dump badging app/build/outputs/apk/release/app-release.apk | grep -E "package:|sdkVersion:|targetSdkVersion:|uses-permission:|native-code:"
```

期望结果：
- `apksigner verify` 通过（至少包含 v2 签名；建议同时兼容 v1+v2）。
- `sdkVersion:'24'`，`targetSdkVersion:'36'`。
- **权限仅包含 `android.permission.VIBRATE`**（或系统自动注入的零危险权限），没有 `INTERNET`、`AD_ID` 等。
- 本项目无私有 `.so` 原生库（纯 Kotlin/Compose），因此天然兼容 `arm64-v8a`、`armeabi-v7a`、`x86_64` 等所有 CPU 架构。

---

## 6. 常见报错快速排查

| 现象 | 原因与解决方法 |
| :--- | :--- |
| `SDK location not found` | 设置 `ANDROID_HOME` / `ANDROID_SDK_ROOT` 环境变量，或在根目录临时创建 `local.properties` 写入 `sdk.dir=...`（勿提交）。 |
| `Failed to find Platform SDK 36.1` | 通过 `sdkmanager` 安装 `platforms;android-36.1`（或用 Android Studio SDK Manager 勾选 Android 16 minor 1 SDK）。 |
| `Keystore file not found` / `STORE_PASSWORD` 为空 | 检查 `KEYSTORE_PATH`、`STORE_PASSWORD`、`KEY_PASSWORD` 环境变量是否正确，且 `keyAlias` 为 `upload`。 |
| 手机提示「应用未安装 / 签名冲突」 | 旧版（如 Google Play 版或不同密钥版）与新 APK 签名不同。**注意**：本应用禁用云备份且使用本地硬件加密，卸载旧版会清空历史记录，请先确认后再卸载重装。 |
| 华为/小米/OPPO/vivo 安装拦截提示 | 属于厂商「未知来源 / 纯净模式」常规提醒，关闭该次安装拦截并继续安装即可；以后统一使用同一 `.jks` 签名即可平滑覆盖升级。 |
| 如需保留与旧版不同的安装并存 | **仅在用户明确要求共存时**，修改 `applicationId`（例如加 `.local` 后缀）及 `FileProvider` authority（已使用 `${applicationId}.fileprovider`，会自动跟随）。 |
