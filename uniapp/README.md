# DigiLedger uni-app client

Figma-driven Vue 3 + uni-app client for H5 and Android. Configure API nodes in Settings before connecting a physical device.

```bash
npm install
npm run dev:h5
npm run build:h5
npm run build:app-android
```

## 打包 APK

每次发布请带上语义化版本号。脚本会同步 Web、uni-app 与 Android 的版本信息，生成
`dist/apk/digiLedger.vx.x.x.apk`：

```powershell
.\scripts\build-apk.ps1 -Version 1.0.1 -Notes "修复物品编辑"
# 或 npm run build:apk:version -- 1.0.1 "修复物品编辑"
```

`-Notes` 为必填项；每次成功打包后，内容会自动追加到 `CHANGELOG.md`。

Android release signing, final application id and production icons are intentionally left for the release pipeline.

## APK 密码登录

APK 启动后先进入登录页，填写服务器的完整 API 地址（例如 `https://ledger.example.com/api`）和服务器设置的 `DL_AUTH_PASSWORD`，不需要用户名。会话有效时自动进入物品库；设置页可退出登录，密码不会保存到设备。

APK 的本地页面来源为 `https://localhost`，与远程服务器属于跨站访问。后端 `config.env` 需要设置以下变量后重新部署（已有的其他 CORS 来源请保留）：

```env
DL_AUTH_COOKIE_SAME_SITE=none
DL_AUTH_COOKIE_SECURE=true
DL_CORS_ALLOWED_ORIGIN_PATTERNS=https://localhost
```

服务器 API 必须使用 HTTPS，以便 Android WebView 接收和发送跨站登录 Cookie。WebView 已允许第三方 Cookie，并在应用进入后台时将会话 Cookie 写入持久存储；会话过期、退出或后端重启后需要重新登录。
