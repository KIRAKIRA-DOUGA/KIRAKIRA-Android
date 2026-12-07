# Android 下拉刷新指示器

共享实现位于 [ContentPullToRefresh.kt](../../app/src/main/kotlin/moe/kirakira/ui/components/status/ContentPullToRefresh.kt)，其余加载场景继续复用官方 Material 2 不确定进度组件。

## 官方来源

- 行为依据：[Material 2 Android swipe-to-refresh](https://m2.material.io/design/platform-guidance/android-swipe-to-refresh.html)。
- 拉动圆弧、阈值透明度、超拉张力及切换时长依据：[AndroidX Material PullRefreshIndicator.kt](https://github.com/androidx/androidx/blob/androidx-main/compose/material/material/src/commonMain/kotlin/androidx/compose/material/pullrefresh/PullRefreshIndicator.kt)。上游按 Apache 2.0 发布，许可证全文见 [Apache 2.0](../material-symbols/LICENSE)。

## 本地适配

- 保留 Material 3 `PullToRefreshBox` 作为手势与状态宿主，不使用 Android View，也不切换全局主题。白色容器复制 material3 1.5.0 `IndicatorBox` 的尺寸、顶部裁剪与位移；阴影改用共享 `elevationShadow` 和官方 `PullToRefreshDefaults.Elevation` 高度，随容器位移，并在未拉动且不刷新时关闭投影。不在外层额外添加阴影 Modifier，避免容器隐藏后仍留下顶部圆形阴影。
- 保留官方拉动计算：前 40% 为圆弧增长前的空段，最大圆弧为 80%，超拉张力有上限；阈值前后透明度以线性补间在 30% 与 100% 之间变化，拉动与旋转图形以 100ms 淡入淡出切换。
- 拉动圆弧与箭头先以不透明颜色绘制到同一 `Canvas.saveLayer`，合成后统一应用阈值透明度，避免交叠处重复混合变深。局部图层边界向外扩展，为圆弧外的箭头保留空间；白色容器与阴影不进入该图层。
- 指示器采用 Material 2 原始刷新比例：40dp 白色容器、20dp 圆弧外径与 2.5dp 线宽，拉动与旋转阶段保持一致；拉动箭头采用上游的 10 × 5dp 实心三角比例，三个角使用二次曲线圆化。箭头随拉动进度等比缩放，底边与圆角圆弧末端轻微重叠。指示器固定为顺时针方向。
- 刷新完成后保留旋转图形到容器隐藏，用回收距离驱动缩小淡出，避免退场闪回拉动箭头；退场层使用 `CompositingStrategy.ModulateAlpha`，避免透明度变化触发离屏裁剪，截断已位移的容器或外侧阴影。不改变业务刷新状态或重复触发请求。
