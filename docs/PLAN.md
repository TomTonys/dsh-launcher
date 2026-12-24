# 方案与计划

## 目标

给 Mate50 Pro（HarmonyOS 4.2 / Android 12）做一个专门的 DSH 启动器 App：

1. 打开 App 直接进 DSH 网页，不经过浏览器。
2. 地址可配置；内网、外网各一个地址。
3. 只有两个地址都填了，才允许切换；否则不显示切换入口。
4. 有管理页面，默认是「主地址 + /admin」，可改；没设置时不显示管理入口。
5. 构建在 GitHub Actions 上做，本地不装 Android 构建环境。

## 技术选型

| 项 | 选择 | 理由 |
|---|---|---|
| 语言 | Java | 不引 Kotlin 插件，构建链最短，Actions 上不容易出幺蛾子 |
| UI | AppCompat + XML 布局 | 原生，无 Compose 依赖，体积小 |
| 网页 | 系统 WebView | 鸿蒙自带，支持 JS/Cookie/文件上传 |
| minSdk | 26 | Mate50 Pro 是 Android 12（API 31），26 起都兼容 |
| compileSdk / targetSdk | 34 | 当前稳定，Actions 的 SDK 镜像自带 |
| 构建 | Gradle 8.7 + AGP 8.5.2 | 与 compileSdk 34 匹配 |

## 配置规则（Prefs.java）

```
lan_url    内网地址
wan_url    外网地址
admin_url  管理地址（空 = 未设置）
net_mode   lan | wan
```

- `canSwitch()` = `lan_url` 非空 **且** `wan_url` 非空。
- `setMode()` 里也再校验一次 `canSwitch()`，防止绕过 UI 改状态。
- `hasAdmin()` = `admin_url` 非空。首次启动时 `ensureAdminDefault()` 把 `admin_url` 默认设成「当前主地址 + /admin」；用户在设置里清空它，就视为未设置，主页菜单不显示管理入口。
- 地址规范化：去首尾空白、无协议补 `http://`、去末尾 `/`。

## 界面

### 主页面 MainActivity
- 全屏 WebView + 下拉刷新 + 顶部进度条。
- 菜单（右上角）：
  - 「切到外网 / 切到内网」——`canSwitch()` 为 false 时整个菜单项隐藏。
  - 「管理页面」——`hasAdmin()` 为 false 时隐藏。
  - 「刷新」「设置」。
- 首次启动没地址 → 显示提示并自动跳设置页。
- 从设置页返回时，如果当前地址变了就重新加载。

### 设置页 SettingsActivity
- 内网地址、外网地址、当前使用（内网/外网 单选）、管理地址。
- 两个地址没填齐时，单选按钮禁用 + 灰色提示；填齐后恢复。
- 管理地址下面的说明：「默认是主地址后面加 /admin；清空后主页不显示管理入口」。

### 管理页 AdminActivity
- 独立 WebView，加载 `admin_url`。
- 有返回、刷新。

## 构建流程

`.github/workflows/build.yml`：

- 触发：push main、push tag `v*`、PR、手动 workflow_dispatch。
- 步骤：checkout → JDK 17 → Android SDK → `./gradlew assembleDebug` → 上传 artifact `dsh-launcher-debug`。
- tag 构建额外创建 Release 并附 APK。

## 已知取舍

- 明文 HTTP 开着：内网地址多半是 `http://192.168.x.x:3079`。
- 没做证书固定、没做登录拦截：就是个壳，Cookie 由 WebView 保存。
- 没做「自动判断内外网」：需求是手动切换，不做网络嗅探，避免误判。
- 管理页默认值只在**首次**写入；之后用户清空就是真的「未设置」。
