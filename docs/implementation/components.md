# 共享 UI 组件

[实现索引](../implementation.md) · [功能现状](../features.md) · [开发指南](../development.md) · [贡献规范](../../CONTRIBUTING.md)

本文说明 `ui/components/` 下共享组件的接入方式，以及它们背后不容易从代码看出来的设计原因和平台限制。必须遵守的规则在[界面规范](../ui-guidelines.md)，这里不重复；组件按族分包，包的划分见[开发指南](../development.md#目录结构)。

- [参数与 Modifier 约定](#参数与-modifier-约定)
- [内容状态与刷新](#内容状态与刷新)
- [列表、菜单与对话框](#列表菜单与对话框)
- [按钮](#按钮)
- [选择控件](#选择控件)
- [页面骨架](#页面骨架)
- [搜索](#搜索)
- [账号流程布局](#账号流程布局)
- [文字、数字与图标](#文字数字与图标)
- [插画](#插画)
- [系统状态栏回顶](#系统状态栏回顶)
- [开发者组件库](#开发者组件库)

## 参数与 Modifier 约定

### 可复用 UI 参数示例

状态与事件分离，第一个可选参数是 `modifier`。完整约束见[组件、状态与副作用](../ui-guidelines.md#组件状态与副作用)。

```kotlin
@Composable
fun FavoriteButton(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 根据 selected 渲染，点击时调用 onClick；modifier 应用于根节点。
}
```

### Modifier 工厂示例

只在可用时添加语义的工厂：

```kotlin
internal fun Modifier.contentDescriptionWhenEnabled(enabled: Boolean, description: String): Modifier {
    if (!enabled) return this
    return semantics { contentDescription = description }
}
```

调用 `Modifier.padding(16.dp).contentDescriptionWhenEnabled(enabled, description)` 时，两条分支都保留已有的 padding。

## 内容状态与刷新

### 统一内容状态

[ContentStatus](../../app/src/main/kotlin/moe/kirakira/ui/components/status/ContentStatus.kt) 接收共享的 [ContentState](../../app/src/main/kotlin/moe/kirakira/ui/content/ContentState.kt)，把加载、错误、空三种状态映射到 `ContentLoading` 或 [ContentUnavailable](../../app/src/main/kotlin/moe/kirakira/ui/components/status/ContentUnavailable.kt)。错误说明经 `ApiFailure.messageRes()` 本地化，重试由调用方的回调执行。

`ContentLoading` 进入组合 300ms 后才显示加载器，300ms 内完成的读取不会闪出加载器；预览中直接显示。延迟期间用同尺寸的占位保住区域，行内状态不会在加载器出现时变高。加载器和替换它的内容都不做过渡。

**读取失败是否保留内容**集中在 `ApiFailure.retainsContent`：网络、超时、限流、解析异常和通用业务拒绝保留已确认的数据，只有 `CONTENT_UNAVAILABLE` 与 `SESSION_EXPIRED` 撤下旧内容。`ContentState.readFailed` 和管理列表的 `SettingsLoad.readFailed` 都用这一条规则。账号或查询变化时的重置仍由各状态的所有者负责。

三种呈现模式：

| 模式 | 用途 | 注意 |
| --- | --- | --- |
| `PAGE` | 有界的页面空间，内容居中，不足时可滚动 | 纵向留白放在滚动内容内，滚到末尾时按钮的投影才完整可见 |
| `INLINE` | 由宿主滚动的内容 | 调用方要为“无内容”状态预留剩余的视口高度，用下面的 `ContentStatusViewport` |
| `MEDIA` | 黑底的图片与视频区域 | 极短的视口会隐藏状态图标；宿主要预留关闭、返回与全屏的操作区域 |

- `ContentUnavailableAction` 只接收解析后的文案、回调和启用状态；页面不传按钮样式。`onRetry` 会生成统一文案的主操作，与 `primaryAction` 互斥。
- `emptyIcon` 是可选的空态图形插槽，只传给空状态分支；`emptyDescription` 可以传 `null` 省略辅助说明。
- 资料和统计读取失败时，在内容附近显示组件，不再重复弹 Snackbar。
- 播放器提供独立的 `onRetry` 并绑定 `PlaybackViewModel.play()`，这样失败后的重试不会走“播放／暂停切换”。

[ContentStatusViewport](../../app/src/main/kotlin/moe/kirakira/ui/components/status/ContentStatusViewport.kt) 集中计算列表状态区域的剩余高度。调用方传入与列表共用的实际 `contentPadding`、实测的前置内容高度 `leadingContentHeight`，以及尚未被容器避让的底部遮挡高度 `obscuredBottomHeight`。系统 Insets 和列表留白只从实际 padding 里扣一次，不另外维护合计常数。状态内容比剩余空间高时随列表自然撑开；有记录时的局部错误不使用整页最小高度。

扁平全宽列表用 `ContentStatusList`，它在顶栏之下留 8dp、在底部 Insets 之上留 24dp。8dp 沿用 Material 1／2 的列表首尾留白（M3 只规定列表项内边距）：内容滚到毛玻璃顶栏后方时它不起作用，停在顶部时让首行的按压高亮不贴着顶栏阴影。分段圆角列表自带外边距，不套用这组数值。

### 圆形加载器

[KiraCircularProgressIndicator](../../app/src/main/kotlin/moe/kirakira/ui/components/status/KiraCircularProgressIndicator.kt) 封装官方 Material 2 的 `CircularProgressIndicator`，使用它原生的旋转与圆弧伸缩动画，只把端点固定为圆头、轨道设为透明。尺寸见[加载与刷新](../ui-guidelines.md#加载与刷新)。

### 下拉刷新

[ContentPullToRefresh](../../app/src/main/kotlin/moe/kirakira/ui/components/status/ContentPullToRefresh.kt) 保留官方 `PullToRefreshBox` 的状态、手势与阈值；白色圆形容器复制 material3 1.5.0 的 `IndicatorBox` 几何与位移，但把阴影换成共享的 `elevationShadow`。来源、许可与改动见 [Android 刷新指示器说明](../../third_party/android-refresh/README.md)。

- **阴影只由本地容器承载**。外层不能再加阴影 Modifier，否则容器隐藏之后顶部还会残留一个圆形阴影；容器的位移图层只保留 `translationY`，形状裁剪与阴影都由后续 Modifier 分开处理。
- **拉动阶段**按 [Material 2 Android swipe-to-refresh](https://m2.material.io/design/platform-guidance/android-swipe-to-refresh.html) 和 AndroidX Material `PullRefreshIndicator` 的算法：圆弧随拉动逐步增长，超过阈值后用有上限的非线性张力减缓旋转，而不是在阈值处填满整圈。
- **圆弧与箭头先画进同一个离屏层**，合成后再统一应用透明度；否则两者交叠的地方颜色会变深。
- **刷新结束时**在官方状态回到隐藏位置之前保留旋转图形，用回收距离驱动整个指示器缩小淡出，退场时不会重新出现拉动箭头。退场层使用 `CompositingStrategy.ModulateAlpha`，避免透明度低于 1 时自动创建离屏缓冲，把已经位移的容器或外侧阴影裁掉。
- 绘制区域固定为 LTR，RTL 下仍然顺时针旋转。
- `indicatorTopPadding` 只移动覆盖式指示器，不移动滚动视口。
- **下拉带动内容**。`PullToRefreshBox` 的 nested-scroll 在列表的 overscroll 效果之前先消费了顶部下拉，列表自己的回弹看不到这段位移，所以组件按 `state.distanceFraction` 自己平移内容。内容的位移不等于指示器的位移，而是对指示器进度再套一层有理式橡皮筋 `L·(1 − 1/(1 + x·k/L))`（`k = 0.8`、`L = 1.5`，单位为位置阈值）：起步约为指示器的八成，越拉越落后于指示器，到达阈值时约为 0.52 个阈值、拉满（2 个阈值）时约为 0.77 个，指示器始终叠在内容上方形成层级；曲线处处平滑，叠加官方阈值后的张力也没有折角。刷新期间指示器停在阈值处，内容随之停在约 0.52 个阈值。内容包在 `matchParentSize` 的内层 Box 里（直接子项的 `Modifier.align` 仍按外层尺寸对齐），平移只在位移大于 0 时挂图层、逐帧只更新图层平移，并在底部做垂直裁剪，避免移出的内容画到下方。
- **指示器只属于下拉**。调用方的 `isRefreshing` 只表示“正在读取”；`onRefresh` 触发时记下 `pullRefresh`，传给官方组件的是 `isRefreshing && pullRefresh`。首次加载和程序化重新读取因此不弹指示器，官方状态也不会离开 0，内容位移不需要再判断刷新来源，刷新收尾时内容不会被带着下移再滑回。`pullRefresh` 在 `isRefreshing` 为假、距离归零且动画结束后复位，同时覆盖了下拉没有转成真正刷新的情况；这要求调用方在 `onRefresh` 里同步置起 loading，否则官方收起动画结束时标记已被复位。
- **`LocalPullRefreshContentOffset`** 把当前的内容下移距离以 lambda 提供在内层 Box 里，静止时为 0。用 lambda 而不用值，是为了让读取只发生在绘制和图层块里，逐帧不触发重组；用户主页横幅据此放大填充，见[视频页与资料页分页](content.md#吸顶布局)。

## 列表、菜单与对话框

### 连接列表分组

[ConnectedListGroup](../../app/src/main/kotlin/moe/kirakira/ui/components/list/ConnectedListGroup.kt) 提供满宽、零行间距的分组布局和整组阴影，不绘制背景，也不加内边距，默认不裁剪内容。`SettingsSection` 内部复用它，`title` 默认为 `null`。共享的 `connectedListItemShapes(index, count)` 通过官方 `ListItemDefaults.segmentedShapes` 取得首项、末项和单项的主题圆角。账号侧滑组通过 `clipContent` 按整体外轮廓裁剪。

[ConnectedLazyColumn](../../app/src/main/kotlin/moe/kirakira/ui/components/list/ConnectedLazyColumn.kt) 在官方 `LazyColumn` 之外提供分组声明和统一投影：

```kotlin
ConnectedLazyColumn(state = listState, contentPadding = PaddingValues(16.dp)) {
    item("header") { SettingsSectionHeader(title) }
    connectedItemsIndexed("rules", entries, key = { _, entry -> entry.value }) { index, entry ->
        SegmentedListItem(
            shapes = connectedListItemShapes(index, entries.size),
            content = { Text(entry.value) },
        )
    }
}
```

- **使用限制**：只支持正向垂直布局；连接行必须满宽，不加外部纵向 padding、粘性标题或位移动画；每个懒列表条目只承载一行。`groupKey` 在同一列表内必须唯一且跨刷新稳定，空组不占条目。
- **投影怎么画**：宿主在绘制阶段读取可见条目，按分组的索引范围匹配，每组复用一个只负责投影的 `GraphicsLayer`。
- **不可见的端点**延伸到视口外一个视口高度，不估算完整的组高，也不测量屏幕外的行。否则视口边缘会出现本不存在的顶部或底部投影。
- **边缘效果**：Modifier 的顺序固定为“调用方 modifier、`clipToBounds()`、`overscroll(effect)`、整组阴影”，让投影和内容一起参与 overscroll，越界回弹的平移画在这个节点上。内部的 `LazyColumn` 接收同一效果的 `withoutVisualEffect()` 包装，只负责传递滚动与 fling；不这样做的话，内容回弹时投影不会同步移动。

固定的少量菜单可以作为一个普通的 `ConnectedListGroup` 放进一个懒列表条目；会增长的数据列表保留逐项懒加载和分页。

### 越界回弹

[ProvideBounceOverscroll](../../app/src/main/kotlin/moe/kirakira/ui/components/motion/BounceOverscroll.kt) 在 `MainActivity` 的主题内把 `LocalOverscrollFactory` 换成单例 `BounceOverscrollFactory`，全应用的 Lazy 列表、`verticalScroll`、Pager 都使用越界回弹，不再出现平台的拉伸或发光。

`BounceOverscrollEffect` 把未抵消的越界量存在 `raw`（快照状态），可见位移按 iOS UIScrollView 的橡皮筋公式 `v = sign(r)·d·(1 − 1/(|r|·C/d + 1))` 换算，`C = 0.55`，`d` 为该轴视口尺寸，位移饱和于一个视口。手指回拖时在可见空间按 1:1 换算回 `raw`，回拉没有要先还完的空行程；松手后 `raw` 归零走无回弹临界阻尼弹簧（`DampingRatioNoBouncy`、`StiffnessLow`），刻意不取 `MaterialTheme.motionScheme`：回弹要拉出去再收回的长行程，motionScheme 的弹簧过快会把内容甩过边缘、在另一侧露出空隙。某根轴在动画中穿越零点时把当时的速度交还 fling 继续滚动。

位移只在 `raw != 0` 时挂 `placeWithLayer`，静止时没有 RenderNode，每帧只更新图层平移；`viewport` 在 measure 里写普通变量，不写快照状态。`isInProgress` 如实反映回弹弹簧是否在跑。下拉刷新的父级在 nested-scroll 里先消费位移，顶部下拉不会进入回弹；下拉时内容的跟随移动由下拉刷新组件自己实现，见[下拉刷新](#下拉刷新)。

### 列表快滚条

[LazyListScrollbar](../../app/src/main/kotlin/moe/kirakira/ui/components/list/LazyListScrollbar.kt) 用于已加载内容的正向列表，**不支持吸顶标题和反向布局**。它叠加在列表上，不占宽度。中间位置按可见条目的平均高度估算，拖到两端时直接用 `requestScrollToItem` 请求首项或末项，由 LazyColumn 约束实际边界。每次拖动只保留最新的定位请求。

### 弹出菜单

[KiraDropdownMenu](../../app/src/main/kotlin/moe/kirakira/ui/components/overlay/KiraDropdownMenu.kt) 使用官方的可聚焦 `Popup` 和 Material 3 Expressive 的定位器，支持点击外部和返回关闭，退出动画结束后才移除 Popup。

- 动画层使用 `LayerOutsets` 为面板的外阴影预留绘制空间，同时不改变菜单的测量和点击边界。见 [Compose 图层外扩说明](https://developer.android.com/develop/ui/compose/graphics/draw/modifiers#layer-outsets)。
- 条目使用共享的 `KiraMenuDefaults.itemShapes()` 和 `KiraMenuDefaults.itemColors`；只在两个可见的选项组之间放 `KiraMenuDivider`。
- **毛玻璃的采样源**：Android 12+ 由 `HazeInput.Sources` 采样。普通页面的菜单从 `ActivityNavDisplay` 采样导航内容，视频页的菜单用 `VideoScreen` 的独立状态采样简介和详情，配色格式菜单和生日历法菜单从所在对话框采样。**驻留播放器和应用内小窗的 `SurfaceView` 不在这些采样节点里**，否则菜单录制 Compose 图层时会扰动视频合成。Haze 会自动对齐跨窗口的坐标，见 [Haze 跨窗口采样说明](https://chrisbanes.github.io/haze/2.1.0/core-concepts/)。
- Android 8.1–11 和没有采样源的预览使用半透明的主题底色。

### 普通对话框

[KiraAlertDialog](../../app/src/main/kotlin/moe/kirakira/ui/components/overlay/KiraAlertDialog.kt) 封装官方 `AlertDialog`。`onDismissRequest` 与标题插槽必填；`icon` 和正文插槽默认为 `null`，省略图标时官方组件会移除对应的空间。

- `actions` 是普通的内容插槽，**每个直接子项是一个按钮**，按主操作、其他操作、取消的优先级提供。调用方不固定按钮宽度，也不用行列容器把整组按钮包起来。
- 布局在测量阶段查询各按钮的最大固有宽度（含单行标签、内边距和最小尺寸），加上间距后与操作区的实际宽度比较：放得下就横向靠右、首项在末端，否则纵向全宽、首项在顶部。排列不写入状态，宽度、字体或语言变化后会重新测量。
- 错误图标用 `icon = { ErrorIcon() }`，危险确认用 `icon = { DestructiveActionIcon(...) }`。
- 生日选择保留官方的 `DatePickerDialog`。

## 按钮

### 按钮加载反馈

按钮通过 `loading` 接收在途操作的状态。加载期间保留正常的前景、容器配色和静止投影，同时锁定点击与选择回调。`enabled` 仍然只控制空闲时能否操作：即使调用方在请求期间传入 `enabled = false`，正在执行操作的按钮仍显示加载外观。

- **带文字的按钮**：[ButtonLoadingIndicator](../../app/src/main/kotlin/moe/kirakira/ui/components/button/ButtonLoadingIndicator.kt) 先测量按钮，再用 Material 的最小触摸目标对齐线定位可见表面，在表面底边叠加 [KiraLinearProgressIndicator](../../app/src/main/kotlin/moe/kirakira/ui/components/status/KiraLinearProgressIndicator.kt)，并沿当前的按钮轮廓裁剪。覆盖层不参与按钮的尺寸计算。进度线的节奏来自 Cerasus，见[动画来源](../../third_party/cerasus-icons/README.md#不确定线形进度动画)。
- **圆形图标按钮**：`CircularButtonContent` 在图标位置显示圆形加载器，图标保留占位和无障碍名称。
- 系统关闭动画时，进度线显示为居中的静态线段。

### 按钮按压轮廓

按场景选择形变还是固定轮廓的规则见[按钮、单选框与阴影](../ui-guidelines.md#按钮单选框与阴影)。

[ButtonPressShapes](../../app/src/main/kotlin/moe/kirakira/ui/components/button/ButtonPressShapes.kt) 交换官方 Expressive 的静止和按压形状：`pressToRoundButtonShapes()` 用于普通按钮（指定高度时传入 `pressToRoundButtonShapes(height)`），`pressToRoundToggleButtonShapes` 保留官方的选中形状。`KiraButton` 与 `KiraFilledTonalButton` 默认使用前者；两种实心图标按钮默认是固定圆形。

| 按钮 | 写法 |
| --- | --- |
| 带文字的描边按钮 | `OutlinedButton(shapes = pressToRoundButtonShapes(), …)` |
| 描边图标按钮 | `OutlinedIconButton(shape = CircleShape, …)` |
| 平面文字按钮 | 共享的 `KiraTextButton` |
| 固定轮廓的例外 | 让静止与按压形状相同，如 `ButtonShapes(CircleShape, CircleShape)`；共享组件识别到相同形状后直接使用固定轮廓 |

**形变期间 `Shape` 对象的身份必须保持稳定。** Material 3 的水波纹节点工厂会比较形状，如果每帧给按钮传一个新的 `Shape`，节点重建会打断按压水波纹。所以共享动画保持同一个 `Shape` 对象，在 `createOutline` 里读取动画进度并插值轮廓。

[MorphingButtonShape](../../app/src/main/kotlin/moe/kirakira/ui/components/button/MorphingButtonShape.kt) 管理轮廓的起点、目标和进度：返回原起点时交换端点并反转速度；目标轮廓改变时从当前可见的轮廓继续，不跳回旧的静止形状。同一进度的插值结果同时用于表面和双层投影。

### 选择按钮阴影

[KiraToggleButton](../../app/src/main/kotlin/moe/kirakira/ui/components/button/KiraToggleButton.kt) 封装官方 `ToggleButton`，用于独立的选择按钮。可选的 `icon` 和末尾的 `content` 插槽都会收到**当前绘制分支**的 `checked`：随状态变化的内容应读取这个参数，前景才能跟着对应的分支过渡。官方 elevation 设为 `null`，投影规则见[按钮动态阴影](theme.md#按钮动态阴影)。

`FollowButton` 基于它实现。它用 `visualChecked` 在禁用期间保留原来的视觉选择，恢复可用后再同步；无障碍的选中语义始终使用实际的关注状态。`shadowWhenChecked = false` 让已关注状态的投影淡出。

两者通过 [ButtonColorReveal](../../app/src/main/kotlin/moe/kirakira/ui/components/button/ButtonColorReveal.kt) 绘制背景与前景的**圆形扩散**：

- 圆心是实测的图标中心；没有图标时是可见按钮的中心。触摸、键盘、无障碍和程序更新用同一条规则。
- 前景只保留基础状态和一个扩散层：圆内显示新内容，圆外保留旧内容，两者按同一圆心和半径互补裁剪。只有当前目标分支提供内容语义。
- 快速反向切换时，现有的扩散层沿当前半径收回，再次切换则从当前进度继续展开；不叠加冻结的圆形层。
- 加载期间保留当前的前景和背景并暂停扩散，操作完成后向最终状态扩散。
- 内容宽度的变化放在官方按钮**内部**，表面、轮廓和投影才会跟随实际的布局尺寸。

动画状态只存在于组合内存，不改变业务状态和请求时机。

### 危险操作

[DestructiveActions](../../app/src/main/kotlin/moe/kirakira/ui/components/button/DestructiveActions.kt) 提供共用的危险配色。`KiraButton(destructive = true)` 的危险语义优先于调用方传入的 `colors`；安全流程通过 `AccountFlowSubmitButton.destructive` 传递。

[DestructiveDecoration](../../app/src/main/kotlin/moe/kirakira/ui/components/button/DestructiveDecoration.kt) 在可用的危险实心按钮的内容后方绘制漂浮的 Cerasus `close` 图标，悬停时放大并旋转。来源与移植差异见 [Cerasus 图标与动画](../../third_party/cerasus-icons/README.md#危险按钮装饰)。

- 装饰是与按钮可见表面同尺寸的独立绘制节点，裁剪到与投影共用的动画轮廓；不占布局空间，不添加语义。
- 多个图形共用一份固定尺寸的矢量栅格缓存，只靠画布缩放产生大小差异。如果每个图形按自己的尺寸改写缓存，同一帧里反复改写会造成图形截断。
- 禁用、加载或系统动画缩放为零时不组合循环动画。

### 黑底毛玻璃按钮

[KiraFrostedIconButton](../../app/src/main/kotlin/moe/kirakira/ui/components/button/KiraFrostedIconButton.kt) 提供资料页使用的 `KiraFrostedIconButton`：在官方 `FilledIconButton` 的透明表面内部绘制背景，模糊不延伸到最小触摸目标的留白，也不作用于图标或水波纹。

- 按钮显式接收页面拥有的 `HazeState`，用 `HazeInput.Sources` 采样，并通过 `ClearWhenUnavailable` 清除失效的源。
- **不使用原生 backdrop**，原因与[毛玻璃应用栏](#毛玻璃应用栏)相同：即使按钮自己没有阴影，原生 backdrop 仍可能与同一页面的 elevation 和返回淡出产生合成异常。
- Android 12+ 挂载模糊；Android 8.1–11 只画同样的半透明黑底。

播放器的控制按钮不接入这个组件，也不接入 Haze 采样。

## 选择控件

### 分段选择

[KiraSegmentedControl](../../app/src/main/kotlin/moe/kirakira/ui/components/selection/KiraSegmentedControl.kt) 通过 `items` 接收互不相同的选项值，`selected` 由调用方持有，传 `null` 时隐藏指示块。`content` 为每项提供文字和可选的图标，组件负责等宽布局和单选语义。交互参考 [Cerasus Segmented](https://github.com/KIRAKIRA-DOUGA/KIRAKIRA-Cerasus/blob/03047bcec32cc5007a47440c590d643a2e0db04b/components/Segmented/Segmented.vue)。

- 已有选择时，滑块使用与底栏相同的按压收缩、弹性滑动和拖动吸附（共用 `SlidingSelection`）；空选后拖动跟手时同样逐段吸附。空选跟手也经由两条边缘的弹簧绘制，而不是直接画在手指目标上，否则越过中点时目标一跳，滑块就跟着瞬移。
- 空选时，按下即在手指处显示滑块并跟手；键盘、无障碍和程序设置则从目标分段的中心展开。
- 超过横向触摸阈值后才接管手势，选中新分段时只提交一次。接管后手指移出轨道仍继续跟手，松手提交离手指最近的分段；多指介入或手势取消时回到原选择。
- 轨道直接放在灰色页面上时，通过 `parentContainerColor` 传入页面底色。内阴影画在轨道背景与指示块之间。
- 禁用时用无投影的中性色保留选中提示。

### 滑杆点击动画

[KiraSlider](../../app/src/main/kotlin/moe/kirakira/ui/components/selection/KiraSlider.kt) 用于设置、倍速和播放进度。按下轨道即更新实际数值并回调，滑块和已填充轨道用短动画移到目标，不等松手；开始拖动时取消动画并直接跟手。分段滑杆拖动时做成卡槽手感：实际数值仍由官方逐档吸附；显示层让滑块被槽位轻轻吸住：离开档位时以约三成的速度跟手，越接近两档中点跟得越紧，最多拉出约 30% 档宽；越过中点后滑完剩下的距离落进下一档，并触发一次 `SegmentTick` 触感反馈；松手后平滑回到所在的一档。

- 拖动中的换档直接按手指位置判断，与官方吸附用同一套几何，在同一个触摸事件里弹出和振动，不等调用方把新值写回来（设置项要经过 ViewModel 和存储，等回写会让落槽明显滞后）。松手时以调用方最终接受的值为准。
- 手指位置按官方的几何换算：轨道两端各留半个滑块宽（滑块宽在输入层的插槽上测量），按布局方向镜像；未越过触摸阈值时停在按下的位置，越过后扣除阈值，和官方原始偏移一致。
- 卡槽的形状、落槽弹簧和触感在 [Detent.kt](../../app/src/main/kotlin/moe/kirakira/ui/components/motion/Detent.kt)，以“槽位为整数”的单位表达，底栏和 `KiraSegmentedControl` 的拖动吸附也用它。
- 落槽用单独的弹簧（临界阻尼、刚度 1600）：约 150ms 到位，不回弹。更紧的设定（只拉出 15%、离开档位时几乎不动、刚度 3800）落槽感更强，但用起来过于生硬；运动方案里的规格也不合适：标准方案的快速空间弹簧（阻尼 0.9、刚度 1400）留有轻微过冲，Expressive 方案（阻尼 0.6、刚度 800）回弹过大且拖沓。进入拖动和松手仍用标准方案的快速空间弹簧。
- 换档、松手和从按下动画进入拖动，都从当前画出的位置接着弹，并沿用当前速度，没有断档。
- 官方分段几何不连续：中间的值按轨道圆角内缩（`c + (W − 2c)·f`），两端的档位却画在轨道最边缘，值刚好等于端点时滑块会跳过半个轨道高。显示层把所有动画先换算成连续的像素位置；落在最后这段圆角距离里时，按端点档位绘制，并在整个显示层上遮掉滑块间隙内的那段轨道（留出官方的内侧圆角）；滑块不在原位绘制，而是录进单独的图层，在遮罩之后画到平移后的位置。遮罩不能只给滑块留洞：按住或聚焦时官方滑块会收窄到一半，洞里会露出端点档位的轨道；平移也不能放在布局阶段，只改摆放位置时显示层不一定重绘，滑块会留在原处并被遮罩切断。
- 不能在轨道插槽外再套布局：官方用轨道的圆角对齐线计算内缩，多套一层时这条线可能取不到，滑块就会按不内缩的位置摆放，和轨道的间隙错开。所以轨道尺寸由滑杆宽减滑块宽得出，轨道高（16dp）、滑块间隙（6dp）和内侧圆角（2dp）取官方 `SliderDefaults.Track` 的非公开默认值；自定义轨道若改了这些值需要同步。

实现上把官方 `Slider` 的**真实输入状态**和**局部显示状态**分成两层：

- 输入层保留真实的状态和交互源，只是隐藏绘制；它在按下事件的 Final 阶段消费官方已记录的按压偏移，按官方的几何、布局方向和步长计算目标。
- 显示层禁用输入，只用于显示，不回写业务；它关闭了 `shouldAutoSnap`，分档的滑杆也能连续移动。
- 两层共用原有的插槽和交互反馈，根节点统一暴露真实数值和可调节语义。松手不重复派发数值，完成回调沿用官方的时机。

首次显示、外部状态更新、键盘和无障碍调节不走动画，直接同步。

### 确定进度动画

[KiraLinearProgressIndicator](../../app/src/main/kotlin/moe/kirakira/ui/components/status/KiraLinearProgressIndicator.kt) 与 [KiraCircularProgressIndicator](../../app/src/main/kotlin/moe/kirakira/ui/components/status/KiraCircularProgressIndicator.kt) 的确定进度重载包装官方的确定进度指示器，数值改变时滑到新值，不瞬间跳过去。时长与曲线和滑杆的点击动画相同，都取自 [rememberValueChangeAnimationSpec](../../app/src/main/kotlin/moe/kirakira/ui/components/motion/ValueChangeMotion.kt)。

- 与滑杆不同，进度来自外部状态，所以首次显示之后的每次变化都走动画；首次显示直接是目标值。
- 动画值只在指示器的绘制阶段读取，不触发重组。系统关闭动画时直接显示目标值。

### 可拖动开关

[KiraSwitch](../../app/src/main/kotlin/moe/kirakira/ui/components/selection/KiraSwitch.kt) 是自绘的 Material 3 开关，因为官方 `Switch` 不支持拖动（滑块位置由内部的布局节点按 `checked` 决定，无法跟手）。尺寸取官方令牌：轨道 52×32dp、描边 2dp，滑块未选中 16dp、选中或带图标 24dp、按下或拖动时 28dp；颜色仍通过 `SwitchDefaults.colors()` 传入。

- 位置是 0 到 1 的单个进度，由 `fastSpatialSpec` 的弹簧驱动。滑块中心距两端各 16dp，所以无论尺寸如何都只平移 20dp。位移和滑块尺寸是空间属性，跟随弹簧越过端点再回弹（官方 `Switch` 也不截断）；轨道、描边、滑块的颜色和阴影是有界属性，取截断到 0–1 的同一进度，不另起动画，颜色始终对应滑块所在的位置。图标颜色过半时切换。进度只在布局和绘制阶段读取，拖动中只在图标颜色切换时重组一次。
- 超过横向触摸阈值才接管手势，所以整行点击和纵向滚动不受影响。松手时速度超过 400dp/s 按方向落位，否则落在较近的一侧；只有落位与 `checked` 不同时回调一次。落位弹簧以手指的速度为初速度。越过端点的幅度限制在 3dp 内（按下的 28dp 滑块距轨道边缘只有 2dp），初速度相应封顶。按布局方向镜像。
- 松手后滑块先滑到落位，不等调用方写回（设置项经过 ViewModel 和存储）。动画结束时如果调用方没有接受，滑回实际的 `checked`。拖动中外部改变 `checked` 不打断手指。
- 点击和语义由 `onCheckedChange` 控制，拖动由 `onDragCheckedChange` 控制，后者默认与前者相同。整行切换的列表项把前者设为 `null`，只保留拖动，避免点击和语义重复。
- 拖动交互写入同一个交互源，按压和拖动都让滑块放大到 28dp；涟漪画在滑块上，半径 20dp。
- 阴影见[开关阴影](theme.md#开关阴影)。

### 经典复选框

[KiraCheckbox](../../app/src/main/kotlin/moe/kirakira/ui/components/selection/KiraCheckbox.kt) 的方框、方孔和勾形取自 AppCompat `abc_btn_check_material_anim` 的动画矢量（Material Components 1.6 之前的 `MaterialCheckBox` 沿用这套资源）。勾改成了圆角描边，动画改为按笔顺写出，曲线改用 `MaterialTheme.motionScheme` 的弹簧：

- 动画状态是四个弹簧值：方框填充、勾的书写进度、勾的收拢程度和整体缩放。绘制只读这些值，不读 `checked`，所以状态切换后、效应运行前的那一帧仍是旧状态的静止帧，不会闪。
- 空间弹簧用 `fastSpatial`（M3E 给小组件的档位）。各段之间用 [SelectionMotion](../../app/src/main/kotlin/moe/kirakira/ui/components/selection/SelectionMotion.kt) 的 `awaitNear` 衔接：前一段接近目标就开始下一段，不等弹簧收尾——弹簧末段肉眼看不出变化，等它结束会让两段之间出现停顿。
- **可见的回弹靠途经点，不靠弹簧自身的过冲**。M3E 弹簧从静止释放时只越过目标约一成行程，0.1 的缩放行程对应不到 0.1dp，看不出来（勾的行程有近 16dp，所以它的回弹可见）。`animateThrough` 让同一个弹簧依次奔向几个途经点，到达即换下一个目标并接续速度，轨迹是一条连续的摆动，幅度由途经点决定。不用“到底后给一个反向初速度”的做法，因为速度突变看起来生硬。
- 选中：方框按 `defaultEffects` 向内填满（方孔收成一点），填到七成时勾开始按 `fastSpatial` 写出：从左端沿短边写到底部拐点，再沿长边写到右上端。勾的起笔在左侧，碰不到中心尚未合拢的方孔。弹簧回弹时长边沿原方向略微伸出再收回。
- 取消：勾按 `fastEffects` 收向方框中心，收成半径 1dp 的圆点；收到九成时方框开始按 `defaultEffects` 从中心镂空，两段在圆点处衔接。
- 每次真实切换时整体做一次 `animatePop`：缩到 0.92 倍、冲到 1.06 倍、落回原大小，约 0.35 秒。首次显示不播放。
- 中途再次切换会从当前值继续，不从头播放。取消中途改回选中时，收拢的勾直接长回，不重新书写。
- 填充、收拢不用空间弹簧，因为超过端点会让方孔或勾的形状反转。
- 勾沿用原资源 2dp 宽勾形的中线，改为圆头、圆角描边。两端各缩进 1dp 的圆头半径，外沿范围与原勾一致。
- 勾仍是方框上的镂空，透出下层背景：画布放在离屏图层里，勾用 `BlendMode.Clear` 擦除。颜色随状态立即切换，因为原控件通过状态列表着色。
- 投影见[单选框与复选框动态阴影](theme.md#单选框与复选框动态阴影)。
- **交互交给官方 `Checkbox`**：最底层是投影，其上是全透明配色的官方复选框，保留触摸目标、涟漪、焦点环和语义，最上层只负责绘制，做法与 `KiraRadioButton` 相同。不自建 `toggleable`，因为涟漪颜色随选中状态变化时会重建 indication，进行中的水波纹会被截断。官方在 `isCheckboxStylingFixEnabled` 关闭（默认）时涟漪不取方框色，所以透明配色不影响水波纹；开启这个标志前需要重新处理。
- 进度只在绘制阶段读取，动画期间不触发重组。

### 经典单选框

[KiraRadioButton](../../app/src/main/kotlin/moe/kirakira/ui/components/selection/KiraRadioButton.kt) 的几何取自 AppCompat `abc_btn_radio_material_anim`：外径 20dp、2dp 宽的圆环和半径 5dp 的圆点。动画顺序沿用原资源，曲线改用 `MaterialTheme.motionScheme` 的弹簧。结构与[经典复选框](#经典复选框)相同：最底层投影，其上是全透明配色的官方 `RadioButton`，最上层绘制。官方单选框的涟漪不取配色，透明配色不影响水波纹。

- 状态是三个弹簧值：圆环填充（0 为圆环，1 为实心圆）、圆点半径和整体缩放。空间弹簧与段间衔接的做法同[经典复选框](#经典复选框)。
- 选中：圆环按 `fastEffects` 填成实心；圆点在实心圆下方换成 1.5 倍大小，随后按 `fastSpatial` 落回 5dp，圆环按 `defaultEffects` 从中心镂空，露出两者之间的空隙。
- 取消：圆点按 `fastEffects` 胀到圆环内沿，填满圆环；随后在不可见的情况下换成实心圆，再从中心镂空。
- 两个方向都同时对整体做一次 `animatePop`，与填充、镂空互不等待。圆点和圆环乘同一个缩放值，整个图形作为一体弹跳；圆点单独再做一次回弹会和圆环的摆动错开，看起来各动各的。
- 换成实心圆或放大圆点的那一步发生在被完全覆盖的区域，所以没有可见跳变。中途再次切换时从当前值继续；选中中途改回取消、圆点尚未出现时，不再换实心圆，直接从当前填充镂空。
- 填充用效果弹簧而不用空间弹簧，因为超过端点会让圆环内径变为负值。

## 页面骨架

### 毛玻璃应用栏

[KiraScaffold](../../app/src/main/kotlin/moe/kirakira/ui/components/scaffold/KiraScaffold.kt) 为普通页面创建独立的 `HazeState`：用 `hazeSource` 采样内容，单独绘制顶部背景，再绘制透明的官方顶栏。文字和图标不参与模糊。背景的形状、alpha 与阴影如何承载，见[栏面阴影](theme.md#栏面阴影)。

- `frostedBarBackground` 的可选参数 `hazeState` 让自定义布局显式复用同一套背景样式；`shadowElevation` 默认为 0，普通顶栏、视频页的顶部共享背景和胶囊底栏显式传入 `BarShadowElevation`。
- `KiraScaffold.topBarShadowElevation` 供 `AccountFlowScaffold` 按正文的滚动位置调整顶栏高度。
- 胶囊底栏的背景使用外层主页面的采样状态，内部各标签页的顶栏使用独立的状态。
- 滚动列表把顶部和底部的安全区域放进 `contentPadding`（滚动的 Column 则放在 `verticalScroll` 之后）：初始时避开栏面，滚动后内容能进入栏后。
- 视频页为 Tab 栏创建独立的 `HazeState`，只把下方的 Pager 接入采样，播放器不参与。横屏双栏时这个背景只覆盖右栏的 Tab。

**为什么不用原生 backdrop**：在 Android 17 模拟器（`CP41.260828.004.A7`，SkiaGL）上复现了 `RenderNode.setBackdropRenderEffect()` 与半透明父层、elevation 同时使用时的灰框和内部矩形异常。

| 对照 | 结果 |
| --- | --- |
| 父层 alpha 为 1、0.5、0.2，普通 elevation 加 Haze Sources | 正常 |
| 同样条件，Haze Backdrop | 异常；强制 Offscreen 仍异常 |
| 去掉 Compose 和 Haze，只用 Android View 与 RenderNode | 仍能复现 |
| 去掉 backdrop | 恢复正常 |

证据把问题定位到系统原生 backdrop 的合成路径，但尚未定位内部实现的具体错误，也没有在所有设备上验证。因此普通栏面和黑底按钮统一使用 Haze 的 Sources 采样，应用启动时不启用原生 backdrop 的全局实验开关。

### 固定页面顶栏

[KiraTopAppBar](../../app/src/main/kotlin/moe/kirakira/ui/components/scaffold/KiraTopAppBar.kt) 封装 Material 3 的小尺寸 `TopAppBar`，不接入滚动行为；透明的栏面由 `KiraScaffold` 提供毛玻璃与阴影。普通顶栏的配色复用同文件的 `KiraTopAppBarDefaults.colors()`。

```kotlin
val layoutDirection = LocalLayoutDirection.current
KiraScaffold(
    containerColor = MaterialTheme.colorScheme.surfaceContainer,
    topBar = {
        KiraTopAppBar(
            title = stringResource(R.string.me_settings),
            onBack = onBack,
        )
    },
) { innerPadding ->
    Column(
        modifier = Modifier
            .consumeWindowInsets(innerPadding)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                start = innerPadding.calculateStartPadding(layoutDirection) + 16.dp,
                end = innerPadding.calculateEndPadding(layoutDirection) + 16.dp,
                top = innerPadding.calculateTopPadding() + 16.dp,
                bottom = innerPadding.calculateBottomPadding() + 16.dp,
            ),
    ) {
        // 页面内容
    }
}
```

[RailPageFrame.kt](../../app/src/main/kotlin/moe/kirakira/ui/adaptive/RailPageFrame.kt) 提供侧栏一级页面共用的水平框架：先避让横向的系统 Insets，再居中放置限宽的框架。顶栏通过 `topAppBarContentWidth` 放置标题和操作；首页、主搜索和历史共用 `browsePageMaxWidth`；设置目录与账号正文由 `pageContentWidth` 放在各自的内容区内。

### 顶栏图标底纹

[ShadingIcon](../../app/src/main/kotlin/moe/kirakira/ui/components/icon/ShadingIcon.kt) 是顶栏后方的淡色装饰图标。在承载顶栏的 `Box` 里先画底纹，再画透明的顶栏；用 `Modifier.matchParentSize()` 让底纹跟随顶栏的实际尺寸而不参与测量。底纹可以延伸到状态栏后方，**不要给它加顶部的系统内边距**。

```kotlin
Box {
    ShadingIcon(
        icon = R.drawable.ic_icon_settings,
        modifier = Modifier.matchParentSize(),
        rotating = true,
        endPadding = 0.dp,
        alignment = Alignment.BottomEnd,
        offset = DpOffset(32.dp, 32.dp),
    )
    KiraTopAppBar(
        title = stringResource(R.string.me_settings),
        onBack = onBack,
    )
}
```

`rotating` 默认关闭，此时不创建无限动画。使用 `SettingsScaffold` 的设置子页传入各自的图标即可；头像裁剪页不绘制底纹。

## 搜索

### 可复用的顶栏搜索

[PageSearchBarAnchor](../../app/src/main/kotlin/moe/kirakira/ui/components/search/PageSearchBar.kt) 供设置页与历史页放在固定标题栏下方。它接收页面拥有的 `TextFieldState`、`SearchBarState`、提示文案、可用状态和最大内容宽度，使用官方的 `SearchBar`；数据过滤和结果列表归页面。

展开后的 `PageSearchOverlay` 由 `PageSearchOverlayLayout` 按收起搜索栏的实际边界和 `SearchBarState` 的进度，计算位置、尺寸、圆角和结果的透明度。来源与局部返回的适配见 [AndroidX 搜索布局说明](../../third_party/android-search/README.md)。

- 设置页在全屏 Dialog 里挂载覆盖层，历史页在 Activity 的来源 Scene 里挂载（原因见[历史搜索](content.md#历史搜索与收藏)）。
- 局部返回的顺序：先收起键盘，再收起搜索，最后才由页面处理退出。清空只清空文字，提交只收起键盘。
- 展开动画结束后才请求输入焦点。
- 设置搜索和标签选择器在各自的 Dialog 窗口调用 `WindowCompat.enableEdgeToEdge`；结果视口用 `imePadding` 避让键盘。

主搜索的关键词框、已选标签框和全屏标签选择器共用 [SearchFieldContainer](../../app/src/main/kotlin/moe/kirakira/ui/components/search/QuerySearchBar.kt) 与 `SearchQueryField`。

[dismissKeyboardOnBlankTap](../../app/src/main/kotlin/moe/kirakira/ui/components/form/KeyboardDismissal.kt) 在指针的 Final 阶段观察没有被控件消费的短按，只清除焦点并隐藏键盘，不消费事件。**它由各页面显式启用**，普通输入组件和认证表单不会自动继承。在 Dialog 里要挂在 Dialog 的内容上，才能读到那个窗口的焦点管理器和键盘控制器。

### 全屏标签选择器

[TagSearchDialog](../../app/src/main/kotlin/moe/kirakira/ui/components/search/TagSearchDialog.kt) 供视频搜索和屏蔽标签设置共用，负责全屏窗口、固定顶栏、输入框、已选的 Chip、候选列表和键盘交互。调用方传入查询状态和选中的标签，并按自己的场景处理勾选与确认。

- 两个 ViewModel 都通过 `TagSearchLookup` 在各自的账号任务范围内读取候选：输入防抖 500 毫秒，键盘搜索和重试立即查询；查询变化时清空旧结果，更换账号或关闭选择器时取消查询。
- 窗口使用官方 `Dialog`，设置 `usePlatformDefaultWidth = false` 与 `decorFitsSystemWindows = false`，窗口内有独立的返回处理。
- **视频搜索的共享过渡**：`TagSearchAnchor` 记录主搜索框的实测屏幕边界，Dialog 把它换算成本地坐标，并在绘制副本期间隐藏 Activity 上的那个搜索框。圆角底色与内阴影通过 `sharedElement` 共用一个图层，前景通过 `sharedBounds` 交叉淡入淡出。窗口自带的默认动画和遮罩要关闭，否则会与共享过渡叠加。
- 关闭和确认先暂存为界面上的“退出意图”，反向动画完全结束后才发送业务事件，其间忽略重复操作。账号 revision 变化时立即销毁整个窗口，不等退出动画。
- 设置页从添加按钮打开时没有来源边界，使用窗口内容的淡入淡出。

## 账号流程布局

认证页与账号安全的操作页共用 [AccountFlowScaffold](../../app/src/main/kotlin/moe/kirakira/ui/components/form/AccountFlowScaffold.kt)。尺寸与间距见[账号表单与保存](../ui-guidelines.md#账号表单与保存)。

### 骨架

- **滚动状态由宿主持有**。`AccountFlowScaffold` 创建 `rememberScrollState()` 并通过正文插槽传出，页面把它交给 `AccountFlowColumn` 的必填参数 `scrollState`。宿主据此决定顶栏阴影，页面不单独配置。
- **键盘避让只做一次**。宿主的根节点统一应用 `imePadding`，表单和底栏不再重复处理。Scaffold 把底栏的实测高度交给正文的滚动 padding，末项才能滚到按钮上方。
- 主操作通过 `bottomBar` 接入 `AccountFlowActionBar`（复用 [FormActionBar](../../app/src/main/kotlin/moe/kirakira/ui/components/form/FormActionBar.kt)），按钮是 `AccountFlowSubmitButton`；加载时仍然测量标签，以适应字体缩放。
- `AccountFlowSection` 只负责没有底板的标题、上下文和表单布局，接收可空的 `title`、可选的 `supportingContent` 和 `actionContent`。操作插槽按完整操作内容的固有宽度决定是否换行，避免把长按钮挤进剩余的宽度；没有标题、上下文和操作时，不组合页头及其间距。
- 发送验证码的操作移到验证码旁边之后，“密码到验证码”这类 IME 的“下一项”需要用显式的焦点目标连接。
- [FormTextButton](../../app/src/main/kotlin/moe/kirakira/ui/components/form/FormTextButton.kt) 按 `FormButtonEdge.START／END` 选择对齐边，把按钮整体偏移一个内容内边距，使可见文字与标题和输入框的边缘对齐；触摸目标和涟漪不变。

### 输入框

[KiraTextField](../../app/src/main/kotlin/moe/kirakira/ui/components/form/KiraTextField.kt) 接收 `TextFieldState`，内部是 `BasicTextField(state = …)` 加官方的 `TextFieldDefaults.decorator`。

- **内阴影的绘制顺序**。`KiraTextFieldContainer` 先画官方的背景容器，再由一个同级、同尺寸的空 `Box` 应用共享的 `insetShadow`（内部是 Compose 的 `innerShadow`），最后由外层的官方 `indicatorLine` 画底线。当前 Compose 的 `innerShadow` 先于它后面的内容绘制，所以不能直接挂在不透明的背景容器外层，否则阴影会被背景盖住。
- **明暗的判断**用当前主题 `surface` 与 `onSurface` 的明度关系，不依赖系统模式，这样应用内手动切换明暗时也正确。
- **错误**：传入 `errorMessage` 时，组件提供错误图标、supporting text 的过渡和具体的错误语义。只传 `isError` 时回退到项目自己的 `text_field_invalid_input` 字符串，不引用 Compose 的私有资源。
- **编辑状态的归属**：编辑器持有文字、光标、选区和 IME 组合态，ViewModel 接收字符串并负责校验。[TextFieldEdits](../../app/src/main/kotlin/moe/kirakira/ui/components/form/TextFieldEdits.kt) 的绑定只转发已结束组合的文字变化，不把普通的回显写回编辑器；提交前同步读取当前输入，清空或外部替换才显式更新编辑状态。

[KiraPasswordTextField](../../app/src/main/kotlin/moe/kirakira/ui/components/form/KiraPasswordTextField.kt) 用 `BasicSecureTextField` 处理密码编辑：可以粘贴，但即使显示明文也不能复制、剪切或拖出。显隐状态由调用方持有，只存内存。

[AccountFlowFeedback](../../app/src/main/kotlin/moe/kirakira/ui/components/form/AccountFlowFeedback.kt) 在组合内保留非敏感的提示文字，供退出动画完成前绘制；退出中的提示清除无障碍语义。`textFieldSupportingError` 在字段错误退出完成后返回空插槽，输入框恢复正常高度。

### 验证码输入

[KiraOtpInputField](../../app/src/main/kotlin/moe/kirakira/ui/components/form/KiraOtpInputField.kt) 的六个格子只是视觉呈现，底层是**一个** `BasicTextField(state = …)`。

- 完整的编辑器保留布局范围和语义，整个输入组是一个编辑目标，六格内容不重复提供语义。粘贴、退格、全选替换和 IME 操作因此都正常。
- 点击已填的格子会选中对应的字符，点击空格则定位到已有代码的末端。
- 字符输入时有入场动画；删除或替换时旧字符立即移除，不做退场动画，否则会和空格中央的光标重叠。
- `InputTransformation` 按后端的字符集过滤并截断到六位，不自动提交。数字输入和字母数字备用码分别使用数字键盘和 ASCII 键盘。
- TOTP 登录在截断**之前**识别完整的恢复码：粘贴完成后用同一份编辑状态切换到长码输入，不触发认证。

## 文字、数字与图标

### 数字动画与字数计数

[AnimatedNumberText](../../app/src/main/kotlin/moe/kirakira/ui/components/text/AnimatedNumberText.kt) 封装 NumberFlow 的逐位滚动，数位增减时平滑过渡数字区域的宽度，并启用 OpenType 的 `tnum` 等宽数字（实际效果取决于字体是否支持）。来源、许可与固定提交见 [NumberFlow](../../third_party/number-flow/README.md)。

- 只负责数字；固定的单位、上限和负号放在动画区域之外。无障碍语义读取完整的目标数字，不逐字符朗读。
- 提供 Double、Long、Int 重载。互动和统计的整数走 Long 接口，不转成浮点数。
- [AnimatedCountLabel](../../app/src/main/kotlin/moe/kirakira/ui/components/text/AnimatedCountLabel.kt) 从字符串资源的 `%1$s` 占位符拆出静态的前后文；`AnimatedPageCount` 对两个数字分别做动画。复数资源由实际数量选择。
- **受限宽度下的回退**：按完整文本的实测宽度退回普通的文字布局，标签保留换行。固有尺寸的查询也交给完整的普通文本，因为像评论跳页上限这样的辅助文字，输入框会先查询它的固有高度来预留空间。
- **什么时候不播放**：初次显示、未知值变为已知值时直接显示当前值。数字只随现有状态更新，不做乐观计数。
- **按身份重置**：不同对象之间不应该出现“从上一个数字滚到这个数字”。视频通过 `LocalNumberAnimationIdentity` 按会话和内容标识重置，资料按 UID、搜索按 generation、账号相关页面按会话修订隔离；刷新同一个对象则保留数字组件。

[CharacterCount](../../app/src/main/kotlin/moe/kirakira/ui/components/form/CharacterCount.kt) 组合动态的当前字数和静态的斜杠、上限，并合并为一条完整的计数语义。

验证码倒计时、设置读数、播放时间、日期和 ID 不接入数字动画。

### 用户名与日期

- [UsernameText](../../app/src/main/kotlin/moe/kirakira/ui/components/text/UsernameText.kt) 接收原始的 username 并统一添加 `@`；空白值不产生文字和布局。列表的可选副标题插槽仍要在调用处按空白值省略，否则会留下插槽间距。
- [DateFormatting](../../app/src/main/kotlin/moe/kirakira/ui/components/text/DateFormatting.kt) 的 `dateOnlyText` 与 `dateTimeText` 使用应用配置的 Locale，应用单独选择语言后日期随之更新。生日使用 `LocalDate` 的重载，不经过时区转换。

### 图标划线过渡与矢量路径

[AnimatedSlashIcon](../../app/src/main/kotlin/moe/kirakira/ui/components/icon/AnimatedSlashIcon.kt) 为密码可见性按钮和播放器的弹幕开关提供划线过渡。原始 VectorDrawable 的路径只在创建时解析一次；静止的两端直接绘制原始图标路径，保持原有的几何细节。

`rememberSlashIconProgress` 的初始值取当前状态，所以首次显示不播放。播放器在控制栏显隐分支**之外**持有这个状态，重新显示控制栏时不会重播；弹幕设置异步读入时通过 `ready` 建立初始进度。图标只是视觉过渡，业务状态立即切换。

[VectorPaths](../../app/src/main/kotlin/moe/kirakira/ui/components/icon/VectorPaths.kt) 按资源顺序读取 VectorDrawable 的全部 pathData，并为使用绝对 M 命令的动画图标提供轮廓拆分。它只负责读取；各图标自己选择路径、做坐标变换和动画，不能假设所有矢量图标的结构相同。

### 头像

`PlaceholderAvatar` 和 [AccountAvatar](../../app/src/main/kotlin/moe/kirakira/ui/components/avatar/AccountAvatar.kt) 共用同一套中性占位配色，不受强调色影响。`AccountAvatar` 的 `showLoadingIndicator` 按实际的图片 URL 记住局部的加载状态，加载期间用圆形加载器替代默认的人形图标；目前只有个人主页的头像开启。

## 插画

空状态和占位页的插画位于 [ui/components/illustration](../../app/src/main/kotlin/moe/kirakira/ui/components/illustration)，都用 Compose 的图形和计算路径绘制，没有打包参考图。它们不增加无障碍语义，标题沿用原有的空状态文案。

### 搜索空结果图形

| 图形 | 用在哪里 | 来源 |
| --- | --- | --- |
| `SearchHistoryEmptyIllustration`、`SearchVideosEmptyIllustration` | 主搜索的空历史和空结果 | 前者复用历史时钟的绘制；后者的放大镜采用 Material Icons `search` 的路径比例 |
| `HistorySearchIllustration` | 历史页的空记录、搜索无匹配和游客登录提示 | 参考 Android L Clock，见 [Android Classic Icons](../../third_party/android-classic-icons/README.md) |
| `SettingsSearchIllustration` | 设置搜索无匹配、双栏设置的空详情 | 移植 Cerasus 的齿轮，见 [Cerasus 图标说明](../../third_party/cerasus-icons/README.md#设置搜索空结果-logo) |
| `FavoritesIllustration` | 收藏占位页 | Cerasus 的星形轮廓 |
| `FollowingIllustration` | “关注”标签页的占位 | 复用底栏关注图标的路径 |

这些图形是参照 Material Design 1 产品图标的纸层、光向与层次原则做的应用设计，不是 Google 官方的产品图标。

**纸层投影**都走共享的 `elevationShadow`，按“阴影只能压暗它落到的面”选色：

- 落在页面背景上的彩色纸层投自身颜色：`FavoritesIllustration` 的星形、`FollowingIllustration` 的圆形纸、历史时钟的表盘、放大镜手柄和视频胶片。
- 落在另一层彩色纸上的部件投那层纸压暗后的颜色：`FollowingIllustration` 的信号弧取纸色压暗 50%，历史箭头取边框色压暗 45%（比表盘的 24% 更深）；“压暗”都用 `shadowShade` 降低 HCT tone、保留色相与彩度，不混入黑色。浅色部件投灰色会把彩纸弄脏，投自身的亮色则会在深色纸上发光。
- 中性色部件用主题中性阴影：`SettingsSearchIllustration` 近灰的齿轮、视频搜索的灰色放大镜。齿轮上的强调色圆盘投齿轮色压暗 50% 的阴影，浅色主题下齿轮比圆盘深，投强调色会变成一圈亮边。

**入场动画**由 [IllustrationEntrance](../../app/src/main/kotlin/moe/kirakira/ui/components/illustration/IllustrationEntrance.kt) 统一提供：

- 页面或空态重新显示时从头播放。导航以实际的栈顶为准，预测性返回确认之后目标页才播放。
- 保留在组合里的页签和搜索浮层按当前的显示状态触发；持续无匹配时，输入变化不会重播。分页器里的页签以 `targetPage` 为准，页面滑入时就开始播放；若等 `settledPage`，滑入时会先显示终态，停稳后再跳回起点重播。
- 进度只在当前组合内持有，在图层和绘制阶段读取。关闭系统动画或静态预览时直接显示终态。

各图形文件里带有终态预览和按固定时刻采样的动画预览，可以用 Android CLI 导出 PNG 检查路径和裁切，命令见[Compose 布局预览](../development.md#compose-布局预览)。

**长阴影的画法**（`FollowingIllustration`）：把路径轮廓按弧长采样，将相邻的边沿光向扫掠成四边形，缓存整条投影轮廓。几份投影先用不透明的黑色合成，再统一施加透明度，重叠的地方才不会越叠越深。

## 系统状态栏回顶

`StatusBarScrollToTopHost` 在应用导航之上创建与 Activity 生命周期绑定的 [StatusBarScrollToTopBridge](../../app/src/main/kotlin/moe/kirakira/core/system/StatusBarScrollToTopBridge.kt)。页面通过 [StatusBarScrollToTopEffect](../../app/src/main/kotlin/moe/kirakira/ui/components/scaffold/StatusBarScrollToTop.kt) 注册自己的 `LazyListState` 或 `ScrollState`。

### 各厂商的机制

| 系统 | 机制 |
| --- | --- |
| Xiaomi／Redmi／POCO | 在 Compose View 下方安装一个透明、可见、同尺寸的原生 `ScrollView` 作为代理，用真实的滚动范围表达“可以回顶”。系统把代理滚回零时，把事件分发给当前的 Compose 目标 |
| OPPO／OnePlus／realme | 前台动态监听 `com.oplus.clicktop` 与 `com.color.clicktop` 广播 |
| 华为／荣耀（兼容 Android 的系统） | 监听 `com.huawei.intent.action.CLICK_STATUSBAR`，并要求发送方具有 `huawei.permission.CLICK_STATUSBAR_BROADCAST` |
| 其他系统 | 不提供入口；保持原有的滚动行为 |

- 小米的代理不接收触摸和焦点，不显示滚动条，也不进入无障碍子树。子 View 的内容高度通过 `minimumHeight` 提供，才能在 `ScrollView` 的纵向无界测量下形成真实的滚动范围。这条路线参考 [status_bar_scroll_to_top 的原生实现](https://github.com/HBWuChang/status_bar_scroll_to_top/blob/main/android/src/main/java/com/xiebian/statusbar_scroll_to_top/StatusBarScrollToTopPlugin.java)及其 [HyperOS 3 验证记录](https://github.com/HBWuChang/status_bar_scroll_to_top/blob/main/VALIDATION.md)。
- 广播用 `ContextCompat.RECEIVER_EXPORTED` 接收来自系统其他进程的事件，进入后台时注销。不在 Manifest 常驻注册，不请求用户权限，不反射厂商的私有 API。

### 谁响应

- 导航 Scene 通过 `LocalStatusBarScrollToTopEnabled` 把响应限制在转场结束后的当前可交互页面；主界面、资料与邀请码的分页只启用当前且已停止切换的页签。
- 同窗口的弹层通过 `StatusBarScrollToTopPauseEffect` 注册一个最高优先级但不可滚动的目标，事件就不会穿透到正文。
- 同一时刻只运行一个回顶任务。页面或页签失活、窗口失焦、进入后台和手动拖动正文都会取消它。
- `StatusBarScrollToTopHeader` 让个人主页的封面和邀请码的统计区在回顶时一起展开。

[SmoothScrollToTop](../../app/src/main/kotlin/moe/kirakira/ui/components/scaffold/SmoothScrollToTop.kt) 为状态栏、底栏和页内 Tab 的重复点击提供同一个回顶入口。Lazy 列表和网格通过公开的 `LazyLayoutScrollScope` 随实际布局更新剩余的距离，从当前位置连续接近顶部，只在动画结束时对齐首项。

### 尚未验证

小米 HyperOS 已完成实机验收；ColorOS／realme UI、EMUI 和鸿蒙尚未验收。验收范围包括：深列表与仅头部折叠、当前页签独占、重复点击、拖动打断、各类弹层暂停、导航返回、后台恢复，以及全屏与画中画。参考项目的验证不等同于本客户端的实机验收；Debug 构建成功也不代表这些行为已经验证。

## 开发者组件库

关于页的图形 Logo 长按进入 `ComponentGalleryRoute`，代码在 [feature/gallery](../../app/src/main/kotlin/moe/kirakira/feature/gallery)。它用和业务页面相同的共享组件展示各种状态，供开发时对照。

- [ComponentCatalog.kt](../../app/src/main/kotlin/moe/kirakira/feature/gallery/ComponentCatalog.kt) 登记组件的稳定 ID、分组和标题；详情页使用 `ComponentDetailRoute`。
- 首页顶部的 `GalleryWelcomeCard` 沿用关于页页头的强调色卡片与 `cardColorShadow`；组件和分组数量直接取自目录的枚举，增删条目不用改文案。右侧是一张微缩的组件纸（开关、单选、滑块与按钮各一行）和压在它角上的 FAB，用真实控件的样子说明“这里是组件”，而不是摆几块抽象形状。两者落在强调色纸面上，按插画的规则投强调色压暗 50% 的阴影，透明度再降到 60%，白纸才不会像在发光；入场时组件纸按 `rememberIllustrationEntranceProgress` 从更大的倾角落定；其中的控件再沿一条线性时间轴错峰（staggered）动起来——从 150ms 开始，每步间隔 70ms、各持续 380ms，前后大幅重叠，整段约 0.8 秒：开关滑到开启、单选圆点弹出、滑块填到 60%、按钮填色并显出文字，最后 FAB 回弹出现。插画进度的曲线前段极陡，直接切分会把几步挤在头几百毫秒里，所以控件各自对时间轴上的一段做缓动。控件都在绘制阶段画出，入场过程不触发重组。
- 详情页的普通选择用 `rememberSaveable`，输入、密码显隐和弹层用 `remember`。“重置”会重建本页的组合及其协程作用域，从而取消模拟加载和 Snackbar 任务。
- 示例正文是面向开发者的中文，入口、标题和无障碍文案仍然同步五种语言。
- “阴影、图标与插画”分组对照视觉基础：高度阴影页列出各级高度、彩色与中性色、不同轮廓、半透明表面的 `knockout` 对比，并用局部覆盖的 `LocalElevationShadow` 实时调节 `ElevationShadowStyle` 的三个旋钮，调好的数值再写回 `Theme.kt` 的默认值；图标库页展示全应用业务代码与 XML 实际引用的 `ic_icon_*`、`ic_custom_*` 和 `ic_symbol_*` 图标——由 [app/build.gradle.kts](../../app/build.gradle.kts) 中的 `GenerateGalleryIconsTask` 在构建期扫描 `feature/gallery` 之外的业务源码生成纯 `IntArray`（`GalleryIconResIds`），运行时再通过 `Resources.getResourceEntryName` 读取名称与前缀分组，既避免字符串常量膨胀，也不触发资源精简器的 `getIdentifier` Safe Mode，后续业务删除图标时仍可被 R8 和 Lint 正常精简与检出；插画 Logo 页集中展示 `ui/components/illustration` 中的全部 Logo，可重播入场动画。新增插画 Logo 时同步加到这一页。
