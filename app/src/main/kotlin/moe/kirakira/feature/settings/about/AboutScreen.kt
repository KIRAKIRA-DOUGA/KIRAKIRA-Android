package moe.kirakira.feature.settings.about

import android.content.Context
import android.content.res.Configuration
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import java.time.Month
import java.time.MonthDay
import java.util.Collections
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.kirakira.R
import moe.kirakira.data.update.UpdateChannel
import moe.kirakira.data.update.UpdateSettings
import moe.kirakira.feature.settings.SettingsNavigationItem
import moe.kirakira.feature.settings.SettingsPage
import moe.kirakira.feature.settings.SettingsSection
import moe.kirakira.feature.update.UpdateStatus
import moe.kirakira.feature.update.UpdateUiState
import moe.kirakira.feature.update.previewStableUpdate
import moe.kirakira.ui.theme.BrandTitleFontFamily
import moe.kirakira.ui.theme.KIRAKIRATheme
import moe.kirakira.ui.theme.cardColorShadow

@Composable
internal fun AboutScreen(
    onBack: () -> Unit,
    onNavigateToLicenses: () -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToComponentGallery: () -> Unit = {},
    update: UpdateUiState? = null,
    onCheckUpdate: () -> Unit = {},
    onOpenUpdate: () -> Unit = {},
    onAutoCheckUpdateChange: (Boolean) -> Unit = {},
    onUpdateChannelChange: (UpdateChannel) -> Unit = {},
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val packageInfo = remember(context) {
        context.packageManager.getPackageInfo(context.packageName, 0)
    }

    SettingsPage(
        title = stringResource(R.string.settings_about),
        onBack = onBack,
        shadingIcon = R.drawable.ic_icon_info,
        modifier = modifier.testTag("about_screen"),
        backButtonModifier = Modifier.testTag("about_back"),
    ) {
        AboutHeader(
            versionName = packageInfo.versionName,
            versionCode = PackageInfoCompat.getLongVersionCode(packageInfo),
            onLogoLongClick = onNavigateToComponentGallery,
        )
        if (update != null) {
            AboutUpdateSection(
                state = update,
                onCheck = onCheckUpdate,
                onOpenUpdate = onOpenUpdate,
                onAutoCheckChange = onAutoCheckUpdateChange,
                onChannelChange = onUpdateChannelChange,
            )
        }
        SettingsSection {
            SettingsNavigationItem(
                title = stringResource(R.string.about_github),
                icon = R.drawable.ic_logo_github,
                index = 0,
                count = 4,
                onClick = { uriHandler.openUri("https://github.com/KIRAKIRA-DOUGA/KIRAKIRA-Android") },
            )
            SettingsNavigationItem(
                title = stringResource(R.string.about_licenses),
                icon = R.drawable.ic_icon_file,
                index = 1,
                count = 4,
                onClick = onNavigateToLicenses,
                modifier = Modifier.testTag("about_licenses"),
            )
            SettingsNavigationItem(
                title = stringResource(R.string.about_privacy_policy),
                icon = R.drawable.ic_symbol_policy,
                index = 2,
                count = 4,
                onClick = { /* TODO: Open Privacy Policy */ },
            )
            SettingsNavigationItem(
                title = stringResource(R.string.about_terms),
                icon = R.drawable.ic_symbol_gavel,
                index = 3,
                count = 4,
                onClick = { /* TODO: Open Terms */ },
            )
        }
    }
}

@Composable
private fun AboutHeader(versionName: String?, versionCode: Long, onLogoLongClick: () -> Unit) {
    val logoInteraction = remember { MutableInteractionSource() }
    val logoPressed by logoInteraction.collectIsPressedAsState()
    val logoScale = animateFloatAsState(
        targetValue = if (logoPressed) 0.9f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "aboutLogoPressScale",
    )
    val shape = MaterialTheme.shapes.large
    val container = MaterialTheme.colorScheme.primary
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .cardColorShadow(shape, container),
        shape = shape,
        color = container,
        contentColor = Color.White,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .combinedClickable(
                        interactionSource = logoInteraction,
                        indication = null,
                        onClick = {},
                        onLongClickLabel = stringResource(R.string.component_gallery_open),
                        onLongClick = onLogoLongClick,
                    ),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(R.drawable.ic_launcher_foreground),
                        contentDescription = stringResource(R.string.app_name),
                        modifier = Modifier.requiredSize(156.dp).graphicsLayer {
                            scaleX = logoScale.value
                            scaleY = logoScale.value
                        },
                    )
                }
            }
            SplashTitle {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.logo_kirakira_wordmark),
                        contentDescription = stringResource(R.string.app_name),
                        modifier = Modifier.height(20.dp),
                        tint = Color.White,
                    )
                    Text(
                        text = stringResource(R.string.about_for_android),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = BrandTitleFontFamily,
                        color = Color.White,
                    )
                }
            }
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                if (versionName != null) {
                    CompositionLocalProvider(
                        LocalTextSelectionColors provides TextSelectionColors(
                            handleColor = Color.White,
                            backgroundColor = Color.White.copy(alpha = 0.4f),
                        ),
                    ) {
                        SelectionContainer {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.1f),
                            ) {
                                Text(
                                    text = stringResource(R.string.about_version, versionName, versionCode),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Lays out [title] centered with a Minecraft-style splash floating at its bottom-end corner.
 *
 * The splash keeps its full size whenever its rotated bounds fit between the anchor and the card's
 * edge, and only shrinks by the amount it would otherwise overflow.
 */
@Composable
private fun SplashTitle(modifier: Modifier = Modifier, title: @Composable () -> Unit) {
    val context = LocalContext.current
    var splash by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        if (splash == null) splash = loadRandomSplash(context)
    }

    val transition = rememberInfiniteTransition(label = "SplashText")
    val phase = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
        ),
        label = "SplashTextPhase",
    )
    val shadowOffset = with(LocalDensity.current) { 2.dp.toPx() }

    Layout(
        content = {
            title()
            splash?.let { text ->
                Text(
                    text = text,
                    color = Color(0xFFFFFF00),
                    maxLines = 1,
                    softWrap = false,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        shadow = Shadow(
                            color = Color(0xFF3F3F00),
                            offset = Offset(shadowOffset, shadowOffset),
                        ),
                    ),
                )
            }
        },
        modifier = modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val titlePlaceable = measurables[0].measure(constraints.copy(minWidth = 0, minHeight = 0))
        val splashPlaceable = measurables.getOrNull(1)
            ?.measure(Constraints(maxWidth = Constraints.Infinity, maxHeight = constraints.maxHeight))
        val width = constraints.maxWidth
        val titleX = (width - titlePlaceable.width) / 2
        val anchorX = titleX + titlePlaceable.width + SPLASH_ANCHOR_X.roundToPx()
        val anchorY = titlePlaceable.height - SPLASH_ANCHOR_Y.roundToPx()

        val fitScale = splashPlaceable?.let {
            val radians = SPLASH_ROTATION * PI.toFloat() / 180f
            val rotatedWidth = it.width * abs(cos(radians)) + it.height * abs(sin(radians))
            // The splash is centered on its anchor, so the nearer edge decides the room on both sides.
            val halfRoom = minOf(anchorX, width - anchorX) + SPLASH_EDGE_OVERFLOW.toPx()
            minOf(1f, 2f * halfRoom / rotatedWidth)
        } ?: 1f

        layout(width, titlePlaceable.height) {
            titlePlaceable.place(titleX, 0)
            splashPlaceable?.placeWithLayer(
                x = anchorX - splashPlaceable.width / 2,
                y = anchorY - splashPlaceable.height / 2,
            ) {
                // Minecraft's splash uses the absolute sine to pulse twice per second.
                // A wider 10% pulse makes the splash read closer to Minecraft's title screen.
                val scale = fitScale * (1f - abs(sin(phase.value * 2f * PI.toFloat())) / 10f)
                rotationZ = SPLASH_ROTATION
                scaleX = scale
                scaleY = scale
            }
        }
    }
}

private const val SPLASH_ROTATION = -20f
private val SPLASH_ANCHOR_X = 8.dp
private val SPLASH_ANCHOR_Y = 22.dp

// The header's horizontal padding, minus a margin that keeps the splash off the card's edge.
private val SPLASH_EDGE_OVERFLOW = 12.dp
private const val SPLASH_ASSET = "about_splashes.txt"

// Like Minecraft, these dates pick from their own splashes instead of the asset list.
private val SPECIAL_SPLASHES = mapOf(
    MonthDay.of(Month.JANUARY, 1) to listOf("Happy new year!"),
    MonthDay.of(Month.DECEMBER, 24) to listOf("Happy birthday, Aira!", "Merry X-mas!"),
    MonthDay.of(Month.DECEMBER, 25) to listOf("Merry X-mas!"),
)

private suspend fun loadRandomSplash(context: Context): String? {
    val today = MonthDay.now()
    SPECIAL_SPLASHES[today]?.let { return SplashShuffle.next(today.toString(), it) }
    return SplashShuffle.next(SPLASH_ASSET, SplashShuffle.assetSplashes(context))
}

/**
 * Shuffles splashes like a music player: every splash in a pool appears once per round, and a new
 * round never starts with the splash that ended the previous one. Rounds live for the process only.
 */
private object SplashShuffle {
    private val queues = mutableMapOf<String, ArrayDeque<String>>()
    private val lastPicked = mutableMapOf<String, String>()
    private var assetSplashes: List<String>? = null

    suspend fun assetSplashes(context: Context): List<String> = assetSplashes ?: withContext(Dispatchers.IO) {
        context.assets.open(SPLASH_ASSET).bufferedReader().useLines { lines ->
            lines.map(String::trim).filter { it.isNotEmpty() && !it.startsWith("#") }.toList()
        }
    }.also { assetSplashes = it }

    @Synchronized
    fun next(key: String, pool: List<String>): String? {
        if (pool.isEmpty()) return null
        val queue = queues.getOrPut(key) { ArrayDeque() }
        if (queue.isEmpty()) {
            val round = pool.shuffled().toMutableList()
            if (round.size > 1 && round.first() == lastPicked[key]) {
                Collections.swap(round, 0, (1 until round.size).random())
            }
            queue.addAll(round)
        }
        return queue.removeFirst().also { lastPicked[key] = it }
    }
}

@Preview(name = "About · English", locale = "en", showBackground = true)
@Preview(name = "关于 · 中文", locale = "zh", showBackground = true)
@Preview(name = "About · Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun AboutPreview() {
    KIRAKIRATheme(dynamicColor = false) {
        AboutScreen(onBack = {}, onNavigateToLicenses = {})
    }
}

@Preview(name = "About · Update available", locale = "en", heightDp = 1400, showBackground = true)
@Preview(name = "关于 · 发现新版本", locale = "zh", heightDp = 1400, showBackground = true)
@Composable
private fun AboutWithUpdatePreview() {
    KIRAKIRATheme(dynamicColor = false) {
        AboutScreen(
            onBack = {},
            onNavigateToLicenses = {},
            update = UpdateUiState(
                settings = UpdateSettings(channel = UpdateChannel.STABLE),
                status = UpdateStatus.Available(previewStableUpdate),
            ),
        )
    }
}
