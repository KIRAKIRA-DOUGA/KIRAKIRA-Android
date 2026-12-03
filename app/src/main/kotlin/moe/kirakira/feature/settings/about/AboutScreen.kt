package moe.kirakira.feature.settings.about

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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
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
            Box(contentAlignment = Alignment.BottomEnd) {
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
                AlphaSplash(modifier = Modifier.offset(x = 48.dp, y = (-8).dp))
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

@Composable
private fun AlphaSplash(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "AlphaSplash")
    val phase = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
        ),
        label = "AlphaSplashPhase",
    )
    val shadowOffset = with(LocalDensity.current) { 2.dp.toPx() }

    Text(
        text = stringResource(R.string.about_alpha),
        modifier = modifier.graphicsLayer {
            // Minecraft's splash uses the absolute sine to pulse twice per second.
            // A wider 10% pulse makes the splash read closer to Minecraft's title screen.
            val scale = 1f - abs(sin(phase.value * 2f * PI.toFloat())) / 10f
            rotationZ = -20f
            scaleX = scale
            scaleY = scale
        },
        color = Color(0xFFFFFF00),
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
