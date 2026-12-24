# DSH Launcher（DSH 启动器）

一个把 DeepSeek Harness（DSH）网页装进独立 App 的安卓壳子。不用浏览器，桌面点开就是 DSH。

适用：华为 Mate50 Pro / HarmonyOS 4.2（本质是 Android 12，minSdk 26 起都能装）。

## 功能

- **主页面**：全屏 WebView 打开 DSH，支持下拉刷新、返回键回退、JS / Cookie / 文件上传。
- **内网 / 外网切换**：设置里有两个地址——内网地址、外网地址。**两个都填了**，主页右上角菜单才会出现「切到外网 / 切到内网」；只填一个时不显示切换入口。
- **管理页面**：默认地址是「当前 DSH 地址 + `/admin`」，可在设置里改。**管理地址留空 = 未设置，主页不显示管理入口。**
- **默认地址**：首次安装后进设置，内网地址留了个示例占位（`http://192.168.31.69:3079`），你改成自己的就行。

## 怎么装

1. 去仓库的 **Actions** 页面，等 `Build APK` 跑完（push 会自动跑，也可以手动点 Run workflow）。
2. 在 Actions 的 Artifacts 里下载 `dsh-launcher-debug`（zip，里面是 `app-debug.apk`）。
3. 把 APK 传到手机，点开安装。鸿蒙会提示「未知来源应用」，允许即可。
4. 首次打开会让你填地址，填完保存。

> 也可以用 tag 触发：`git tag v1.0.0 && git push origin v1.0.0`，会在 Releases 里生成一个带 APK 的发布。

## 开发

纯 Java + AndroidX，没有 Kotlin、没有 Compose，依赖就四个：

```
androidx.appcompat:appcompat:1.7.0
androidx.core:core:1.13.1
androidx.webkit:webkit:1.11.0
androidx.swiperefreshlayout:swiperefreshlayout:1.1.0
```

本地构建需要 JDK 17 + Android SDK（本项目作者环境没有，所以走 GitHub Actions）。

## 目录

```
app/src/main/java/com/dsh/launcher/
  MainActivity.java     主页面（WebView + 菜单：切换/管理/刷新/设置）
  AdminActivity.java    管理页面
  SettingsActivity.java 设置页
  Prefs.java            配置存储与规则
```

## 注意

- 明文 HTTP 是开着的（`usesCleartextTraffic=true`），因为内网地址通常是 `http://192.168.x.x:3079`。外网如果走 HTTPS 也没问题。
- 没做证书固定、没做登录拦截——这就是个壳，登录态靠 WebView 的 Cookie 存着。
