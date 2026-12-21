# DigiLedger Android APK 发布包

本目录收录 DigiLedger 移动端（`com.sonic.digiledger`）**1.x 终版归档**与 **2.x 最新改版**两个可直接安装的 Android APK。

## 安装包清单

| 文件名 | 版本系列 | `versionName` | `versionCode` | 大小 (bytes) | SHA-256 | 说明 |
| --- | --- | --- | --- | --- | --- | --- |
| [`digiLedger.v2.0.0.apk`](digiLedger.v2.0.0.apk) | 2.x（最新推荐） | `2.0.0` | `2000000` | `5,625,446` | `AAA9DA350A0C753668BC0C53AFB07CA8A2D564D6B1543E66EB1342A3714C879B` | 按 Figma 新原型重构全部核心页面与 5 槽深色底栏，沿用 1.x 图片代理与原生 Cookie 会话方案 |
| [`digiLedger.v1.0.17.apk`](digiLedger.v1.0.17.apk) | 1.x（终版归档） | `1.0.17` | `1000017` | `5,614,751` | `4477AAE8976C47ECDB38149D8DCC02457C8C8CACB5E324D6C956117F849E0AE7` | 旧原型终版归档，完整修复页面导入、图片代理与返回导航 |

## 校验与覆盖升级说明

- **包名（`applicationId`）**：`com.sonic.digiledger`（两个版本一致）
- **签名证书 SHA-256 指纹**：`5F:BA:1D:B1:9E:45:81:D6:52:0E:FB:4A:2F:4D:33:C1:C7:B5:83:01:E7:3D:69:C1:00:78:9E:A3:E3:13:F7:82`
- **完整性校验**：`digiLedger.v2.0.0.apk` 已通过 `zipalign` 与 `apksigner`（v2 签名）校验。
- **升级路径**：两包签名证书一致且 `versionCode` 递增（`1000017` → `2000000`），已安装 `v1.0.17` 的设备可**直接覆盖升级**到 `v2.0.0`，保留本地配置与服务器节点。
- **回退提示**：Android 默认不允许从高 `versionCode` 降级覆盖安装，如需回到 `v1.0.17` 请先卸载 `v2.0.0` 再安装。

## 对应原型与源码归档

| 版本系列 | Figma 原型 | Git 分支 / 标签 | 仓库内归档位置 |
| --- | --- | --- | --- |
| **2.x（`v2.0.0`）** | [移动端 2.x 原型 (`1DI2gMTe0vFGbwzRnScggc`)](https://www.figma.com/design/1DI2gMTe0vFGbwzRnScggc/%E7%A7%BB%E5%8A%A8%E7%AB%AF) | `main`（原开发分支 `sonicmingit/移动端`） | `uniapp/` |
| **1.x（`v1.0.17`）** | [移动端 1.x 原型 (`0l4BbT07ZRmYxgNjL89pkz`)](https://www.figma.com/design/0l4BbT07ZRmYxgNjL89pkz) | `archive/mobile-v1.x` / Tag `mobile-v1.0.17` | `uniapp/archive/v1.x/` |

## 安装与登录配置

APK 启动后需配置后端完整 API 地址（例如 `https://ledger.example.com/api`）及环境变量 `DL_AUTH_PASSWORD` 对应的登录密码。因 APK 页面来源为 `https://localhost`，与远程服务属于跨站访问，后端 `deploy/config.env` 需开启以下配置（保留其他已有 CORS 来源）：

```env
DL_AUTH_COOKIE_SAME_SITE=none
DL_AUTH_COOKIE_SECURE=true
DL_CORS_ALLOWED_ORIGIN_PATTERNS=https://localhost
```

更多开发与发版说明见 [`uniapp/README.md`](../uniapp/README.md) 与 [`uniapp/CHANGELOG.md`](../uniapp/CHANGELOG.md)。

> 注：当前 `v1.0.17` 与 `v2.0.0` 均为项目构建脚本产出的 debug 签名安装包，后续若切换正式 release 签名 keystore 需先卸载旧签名安装包。
