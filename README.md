# NOtifyIcon

在 HyperOS 4 上隐藏指定常驻通知的状态栏图标，同时保留下拉通知卡片。使用 LSPosed Modern API 102 和 miuix Compose。

## 使用

1. 安装 NOtifyIcon，在支持 API 102 的 LSPosed 中启用模块，作用域选择「系统界面」（`com.android.systemui`）。
2. 首次安装或升级模块后，重启系统界面或手机。
3. 打开 NOtifyIcon，开启对应通知的开关即可隐藏图标，关闭即可恢复。切换即时生效。已保存的规则在通知停止后可从「暂未运行」中移除。

从 0.2.0 或更早版本升级时，请先停用旧模块，再在新应用中重新选择规则。自 0.2.1 起包名为 `com.lsy223622.NOtifyIcon`。

## 适用范围

- 仅处理主用户的独立常驻通知及前台服务通知。相同包名、渠道和通知编号的通知共用规则。
- 管理界面在前台时每 5 秒刷新一次列表，最多展示 200 项。应用名称和图标由系统界面按活动通知提供，查询接口受签名权限保护。规则保存在 LSPosed Remote Preferences 中。
- 已在 HyperOS 4 和 LSPosed 2.2.3 上测试。其他固件的 SystemUI 私有接口可能不同。如系统界面异常，请停用模块后重启。

## 构建

使用 JDK 21、Android SDK Platform 37.2 和项目自带的 Gradle Wrapper。

```sh
./gradlew testDebugUnitTest assembleRelease
```

Windows 下使用 `gradlew.bat`。精简版 APK 位于 `build/outputs/apk/release/`。发布前请使用自己的发行密钥签名。

## 发布

在仓库的 Actions Secrets 中配置 `NOTIFYICON_KEYSTORE_BASE64`（PKCS#12 文件的 Base64）和 `NOTIFYICON_KEYSTORE_PASSWORD`（密钥库和私钥共用密码）。密钥别名为 `notifyicon-release`。

发布前递增 `versionCode`，将 `versionName` 设为三段式版本号。推送对应的 `vX.Y.Z` 标签后，GitHub Actions 会运行测试、构建 APK、核对版本、签名并验签，随后发布 APK 和 SHA-256 校验文件。
