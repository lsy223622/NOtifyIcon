# NOtifyIcon

在 HyperOS 4 上隐藏指定常驻通知的状态栏图标，同时保留下拉通知卡片。使用 LSPosed Modern API 102 和 miuix Compose。

## 使用

1. 安装 NOtifyIcon，在支持 API 102 的 LSPosed 中启用模块，作用域选择「系统界面」（`com.android.systemui`）。
2. 启用模块后，重启系统界面或手机。
3. 打开 NOtifyIcon，开启对应通知的开关即可隐藏图标，关闭即可恢复。切换即时生效。已保存的规则在通知停止后可从「暂未运行」中移除。

## 验证发行签名

从 [GitHub Releases](https://github.com/lsy223622/NOtifyIcon/releases) 下载 APK。正式版包名为 `com.lsy223622.NOtifyIcon`，签名证书的 SHA-256 指纹为

```text
e0d2c7c9a3a49c54838b6cb0f4a631a04efffc2127814a20a1e82655a6ff50ac
```

使用 Android SDK Build Tools 中的 `apksigner` 验证签名，并将输出中的 `Signer #1 certificate SHA-256 digest` 与上方指纹比对。请将命令中的文件名替换为实际下载的 APK 文件名。

```sh
apksigner verify --print-certs NOtifyIcon-v0.2.2.apk
```

Release 附带的 `.sha256` 文件用于校验对应版本的 APK 文件内容。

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
