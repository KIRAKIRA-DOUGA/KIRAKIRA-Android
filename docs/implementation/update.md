# 应用更新

[实现索引](../implementation.md) · [功能现状](../features.md#关于与开源组件) · [发版](../release.md#应用内更新) · [贡献规范](../../CONTRIBUTING.md)

本文记录应用内更新的渠道判定、版本比较、发布清单的校验和系统安装的取舍。用户可见的行为见[关于与开源组件](../features.md#关于与开源组件)，清单字段与发布顺序见[发版](../release.md#应用内更新)。

- [渠道与启用条件](#渠道与启用条件)
- [版本比较](#版本比较)
- [发布清单与校验](#发布清单与校验)
- [安装](#安装)
- [状态归属](#状态归属)

## 渠道与启用条件

`BuildConfig.UPDATE_CHANNEL` 在 [app/build.gradle.kts](../../app/build.gradle.kts) 的 `onVariants` 中按构建参数确定：传入 `kirakira.releaseVersionName` 为 `stable`，传入 `kirakira.ciRunNumber` 为 `ci`，其余构建（本地 Release、Debug、`performance`）以及 `kirakira.selfUpdate=false` 时为 `none`。

- 只有发布工作流签名的包才能覆盖安装同一应用 ID 的分发包；Debug 签名的包即使检查到更新也装不上，所以 `none` 隐藏整组设置。
- 安装权限 `REQUEST_INSTALL_PACKAGES` 和安装回执 `PackageInstallReceiver` 声明在 [app/src/updater/AndroidManifest.xml](../../app/src/updater/AndroidManifest.xml)，只在渠道不为 `none` 时通过 `sources.manifests.addStaticManifestFile` 合入。Google Play 限制这项权限并禁止自更新，因此商店构建应完全不含它，而不只是隐藏界面。
- 用户选择的渠道存于 `kirakira_settings` 的 `update_channel`；没有选择时跟随安装包的渠道。

## 版本比较

只比较 `versionCode`。两个渠道共用 `3 + GITHUB_RUN_NUMBER`，正式版的 tag 推送比之前所有 CI 运行晚，序号也更大，所以跨渠道比较成立。

- 正式版渠道直接请求 `releases/latest/download/update.json`，GitHub 会自动重定向到最新已发布（非草稿、非预发行）正式版的清单，并从重定向路径解析实际 tag（解析不到时回退为清单里的 `versionName`）。
- CI 渠道同时查询 `releases/latest/download/update.json` 与 `releases/download/ci/update.json`，取 `versionCode` 较大的一个；只装 CI 的用户也能收到更晚的正式版。
- 只有大于已安装 `versionCode` 的版本算作更新。从 CI 切回正式版时，已安装的 CI 序号可能高于最新正式版，此时不提示：Android 不允许降级覆盖安装，强行提示只会得到安装失败。
- `versionName` 只用于显示。`0.5-ci.12` 这类名称没有可靠的大小顺序。

## 发布清单与校验

Release 的 REST JSON 里没有 `versionCode`，且未认证的 `api.github.com` 按 IP 限制每小时 60 次（在共享出口代理或 CGNAT 网络下极易耗尽），因此检查更新直接下载发布任务附加的 `update.json`，不在版本判定阶段请求 REST API 也不预检附件列表。客户端按以下顺序校验，拒绝异常的 Release 时统一报告为“无法验证更新包”：

1. 清单和 APK 的请求以及重定向的每一跳由网络拦截器限制在 HTTPS 的 GitHub 主机上；拼出的 APK 地址必须是 `https://github.com/KIRAKIRA-DOUGA/KIRAKIRA-Android/releases/download/…`。
2. `schema` 为 `1`，`channel` 与查询的渠道一致，解析出的 tag、APK 名称、SHA-256 格式和大小合法。
3. 下载时边写边算 SHA-256，超过声明大小立即中止；结束后核对大小和摘要。
4. 用 `getPackageArchiveInfo` 读取 APK：包名、`versionCode` 与清单一致，签名证书谱系包含已安装应用的当前签名者。系统安装时同样会校验签名，这一步让不匹配的包在请求用户确认之前就被拒绝。

返回 404，或 `releases/latest/download/update.json` 被 GitHub 重定向到非清单页面（尚无已发布正式版、旧版未附带 `update.json` 或 CI 正在发布）时，视为没有更新，而不是错误。

只有在确认存在更新的正式版之后，客户端才通过 `api.github.com` 尽力获取该 tag 的 Release 说明；若此时触发 403/429 限流或接口失败，静默降级为无更新说明，不影响提示、下载和安装。仅当直接请求下载端点仍返回 403/429 时才报告为限流。

## 安装

使用 `PackageInstaller` 会话，而不是把 APK 交给 `ACTION_VIEW`：

- 会话由应用自己写入，不需要 `FileProvider` 暴露缓存文件；安装结果通过显式、仅本应用可接收的 `PendingIntent` 回到 `PackageInstallReceiver`。`PendingIntent` 必须可变，安装器才能填入状态字段。
- `STATUS_PENDING_USER_ACTION` 时 Receiver 启动系统附带的确认界面。安装总由用户在前台点击触发，应用此时可见，不受后台启动 Activity 的限制。
- Android 12 及以上请求 `USER_ACTION_NOT_REQUIRED`：应用成为安装来源之后，后续更新可以不再弹出确认；首次从浏览器或文件管理器安装的包仍需确认。
- 成功时进程被替换，应用收不到结果；取消回到“可更新”，其他失败报告为“无法安装更新”。
- 没有“安装未知应用”权限时先打开对应的系统设置，`ON_RESUME` 时若已获准则继续安装，否则回到“可更新”。
- APK 存放在 `cacheDir/updates`，每次启动和下载前清空，安装成功后的残留在下次启动时删除。

## 状态归属

`UpdateViewModel` 在 `AppNavHost` 中以 Activity 为作用域创建，启动弹窗和关于页共用同一次检查和同一个下载任务；关闭弹窗或离开关于页不会中断下载。检查、下载与安装同一时间只运行一个，切换渠道会取消正在进行的任务。启动时的自动检查以 `kirakira_settings` 的 `update_last_check_at` 记录冷却时间（24 小时内检查过则跳过，系统时间回拨时视为已到期，切换渠道时清除）。检查失败同样开始冷却，否则被限流时每次启动都会再请求一次，加重限流。自动检查失败保持静默；手动检查不受冷却限制并显示失败原因。

尚未在真机上验证的行为：Android 12 及以上作为安装来源后的免确认更新，以及在画中画中点击更新时确认界面的启动。
