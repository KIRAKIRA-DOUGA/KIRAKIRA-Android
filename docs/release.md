# 发版

[返回项目首页](../README.md) · [开发指南](development.md) · [贡献规范](../CONTRIBUTING.md)

[Android distribution](../.github/workflows/android-distribution.yml) 使用同一套 Release 构建和签名流程。每次 `main` 推送触发的构建成功后，Releases 中的 [CI build](https://github.com/KIRAKIRA-DOUGA/KIRAKIRA-Android/releases/tag/ci) 预发行会更新到最新成功构建。CI 的 APK 文件名包含版本号、运行序号和提交 SHA 的前 7 位，例如 `KIRAKIRA-0.4-ci-12-a659b8b.apk`。每次运行的 APK 和同次生成的 `mapping.txt` 可从 Actions 的 **Artifacts** 下载，保留 90 天。

工作流通过 [setup-android-sdk](../.github/actions/setup-android-sdk/action.yml) 从 Google 下载固定版本的 Android SDK 命令行工具，校验 SHA-256 后把 SDK Platform 和 Build Tools 安装到 runner 的临时目录。Release 构建与签名使用同一 SDK，不依赖 runner 预装的 `sdkmanager`。

[Android check](../.github/workflows/android-check.yml) 在每个 PR 上用同一 SDK 执行不签名的 Release 构建，不接触签名 Environment，也可在 Actions 中手动运行。它让未提交的源码、R8 或资源压缩的问题在合并前暴露。

正式版与 CI 版共享应用 ID 和签名。分发包使用 `3 + GITHUB_RUN_NUMBER` 作为 `versionCode`，其中 3 是已发布的 `0.3` APK 的版本号。正式版的版本名取自 tag，工作流通过 `kirakira.releaseVersionName` 传给 Gradle；[应用构建配置](../app/build.gradle.kts)中的 `appVersionName` 表示开发中的下一个版本，只用于 CI 和本地构建。CI 的版本名为 `appVersionName` 加运行序号，例如 `0.4-ci.12`。如果手机已安装构建序号更高的 CI，需要等序号更高的正式版才能覆盖更新。两个渠道使用同一个工作流计数。迁移工作流前应确保新计数生成的版本号高于已分发的 APK。

## 应用内更新

分发包内置更新检查，原理见[应用更新](implementation/update.md)。构建任务为每个 APK 生成 `update.json`，发布任务把它和 APK 一起附加到 Release：

| 字段 | 含义 |
| --- | --- |
| `schema` | 清单格式版本，当前为 `1` |
| `channel` | `stable` 或 `ci` |
| `versionCode`、`versionName` | 与 APK 的 `aapt2 dump badging` 一致 |
| `apk`、`size`、`sha256` | 同一 Release 中 APK 附件的文件名、字节数和 SHA-256 |
| `commit` | 构建所用的提交 |

- 客户端只读取已发布的 Release：正式版取 GitHub 的 latest release，草稿和预发行不参与。**点击 Publish release 即向所有正式版用户推送更新**，发布前先核对 APK。
- 附件与本次构建的 SHA-256 不一致时，发布任务删除并重新上传；APK 先于 `update.json` 上传，客户端不会读到指向尚未上传的 APK 的清单。CI 预发行的 `update.json` 每次替换，旧 APK 在新清单上传后才删除。
- 修改清单字段或附件命名时，同时修改客户端的校验，并提升 `schema`；已分发的客户端只接受它认识的格式。
- 不允许自更新的商店（如 Google Play）的构建传入 `-Pkirakira.selfUpdate=false`，构建中不包含安装权限，也不显示更新设置。

## 首次配置

1. 保护 `main`，要求通过审核的 PR 才能合并。在仓库 **Settings → Rules → Rulesets** 启用独立的 tag 规则集，匹配 `[0-9]*.[0-9]*`，限制创建、更新和删除，仅允许发布维护者绕过。`ci` 不属于正式版本规则；不要给发布工作流绕过正式版本规则的权限。
2. 在仓库 **Settings → Environments** 新建 `android-signing`。选择 **Selected branches and tags**，仅允许 `main` 分支和 `[0-9]*.[0-9]*` 标签。tag 规则集必须覆盖环境允许的全部标签，而不只是当前工作流匹配的两段或三段数字版本。工作流从触发它的 tag 读取，仅限制名称不能阻止未经审核的工作流访问签名密钥。
3. 确认前两项已生效，并核对所有已存在的匹配 tag 都指向经审核进入 `main` 的提交。然后使用发布 `0.3` 的原密钥，仅在该 Environment 中设置以下 Secrets，不要设为仓库级 Secrets。Base64 编码应为一行。

   | Secret | 值 |
   | --- | --- |
   | `ANDROID_KEYSTORE_BASE64` | 原 keystore 文件的 Base64 |
   | `ANDROID_KEYSTORE_PASSWORD` | keystore 密码 |
   | `ANDROID_KEY_ALIAS` | 签名密钥别名 |
   | `ANDROID_KEY_PASSWORD` | 签名密钥密码 |

4. 下载 [0.3 APK](https://github.com/KIRAKIRA-DOUGA/KIRAKIRA-Android/releases/tag/0.3)，用 `apksigner verify --print-certs` 核对证书指纹，用 `aapt2 dump badging` 核对应用 ID 和版本号。工作流已固定该 APK 的公开证书 SHA-256 指纹，签名不匹配时该次构建会失败。
5. 确认仓库与组织的 Release 设置允许替换 `ci` 附件，tag 规则允许工作流移动 `ci` tag。发布任务使用内置 `GITHUB_TOKEN`。首次推送 `main` 后，核对 Actions 产物和 CI 预发行中的 APK，再确认预发行记录的提交与 `ci` tag 一致。

## 发布正式版

1. 在要发布的 `main` 提交上创建并推送 tag，tag 名即版本名。无需先修改 `appVersionName`。

   ```sh
   git tag -a 0.4 -m "0.4"
   git push origin refs/tags/0.4
   ```

   直接为发版推送到 `main` 的提交，如果不需要另出一个内容相同的 CI 包，可以在最后一个提交的 trailer 中写 `CI-Build: skip`：这次分支推送不构建，也不更新 CI 预发行，tag 推送照常构建正式版。CI 渠道的用户会经由正式版收到这次更新。不能用 GitHub 自带的 `[skip ci]`：它同样会跳过指向该提交的 tag 推送。

2. 在 Releases 打开生成的草稿，核对 `KIRAKIRA-0.4-release.apk`，补充中文说明并点击 **Publish release**。从对应 Actions 产物长期保存同一 APK 的 `mapping.txt`，可用 APK 的 SHA-256 对照 Release 附件和构建产物。重跑会补齐缺失的草稿附件，替换与本次构建不一致的 APK 和 `update.json`，保留说明；替换后以最近一次运行的 `mapping.txt` 为准。
3. 把 `appVersionName` 改为下一个计划版本，例如 `0.5`，让之后的 CI 包不沿用已发布的版本名。这一步不影响已发布的版本，可以随下一个 PR 合入。
