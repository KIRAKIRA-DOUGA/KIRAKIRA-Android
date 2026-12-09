package moe.kirakira.feature.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import moe.kirakira.R
import moe.kirakira.ui.components.button.KiraTextButton
import moe.kirakira.ui.components.illustration.FavoritesIllustration
import moe.kirakira.ui.components.illustration.FollowingIllustration
import moe.kirakira.ui.components.illustration.HistorySearchIllustration
import moe.kirakira.ui.components.illustration.SearchHistoryEmptyIllustration
import moe.kirakira.ui.components.illustration.SearchVideosEmptyIllustration
import moe.kirakira.ui.components.illustration.SettingsSearchIllustration
import moe.kirakira.ui.theme.ElevationShadowStyle
import moe.kirakira.ui.theme.LocalElevationShadow
import moe.kirakira.ui.theme.LocalThemeSemanticColors
import moe.kirakira.ui.theme.ThemeColorDefaults
import moe.kirakira.ui.theme.elevationShadow
import moe.kirakira.ui.theme.insetShadow
import moe.kirakira.ui.theme.materialColorShadow

private val ShadowSampleElevations = listOf(0, 1, 2, 4, 8, 12)
private const val SHADOW_SAMPLE_MAX_ELEVATION = 24f
private const val SHADOW_SAMPLE_MAX_KNOB = 3f

@Composable
internal fun ShadowSamples() {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large
    SampleSection(R.string.component_gallery_variant_elevations) {
        ShadowSampleRow {
            ShadowSampleElevations.forEach { elevation ->
                SampleLabeledItem("${elevation}dp") {
                    Box(Modifier.size(64.dp).elevationShadow(shape, elevation.dp).background(colors.surface, shape))
                }
            }
        }
    }
    SampleSection(R.string.component_gallery_variant_shadow_colors) {
        val semantic = LocalThemeSemanticColors.current
        ShadowSampleRow {
            listOf(
                "中性" to colors.surface,
                "灰色" to Color(0xFFE0E0E0),
                "主题色" to colors.primary,
                "成功" to semantic.success,
                "警告" to semantic.warning,
                "错误" to colors.error,
            ).forEach { (label, color) ->
                SampleLabeledItem(label) {
                    Box(
                        Modifier.size(64.dp)
                            .materialColorShadow(CircleShape, color) { 4f }
                            .background(color, CircleShape),
                    )
                }
            }
        }
    }
    SampleSection(R.string.component_gallery_variant_shapes) {
        ShadowSampleRow {
            listOf<Pair<String, Shape>>(
                "圆形" to CircleShape,
                "圆角" to RoundedCornerShape(16.dp),
                "矩形" to RectangleShape,
                "切角（路径）" to CutCornerShape(16.dp),
            ).forEach { (label, sampleShape) ->
                SampleLabeledItem(label) {
                    Box(
                        Modifier.size(64.dp)
                            .elevationShadow(sampleShape, 4.dp)
                            .background(colors.surface, sampleShape),
                    )
                }
            }
        }
    }
    SampleSection(R.string.component_gallery_variant_translucent) {
        Text(
            "60% 不透明的表面：不擦除时能透出自己的阴影，knockout 擦掉轮廓内部。",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
        ShadowSampleRow {
            listOf("不擦除" to false, "擦除内部" to true).forEach { (label, knockout) ->
                SampleLabeledItem(label) {
                    Box(
                        Modifier.size(width = 96.dp, height = 64.dp)
                            .elevationShadow(shape, 8.dp, knockout = knockout)
                            .background(colors.surface.copy(alpha = 0.6f), shape),
                    )
                }
            }
        }
    }
    SampleSection(R.string.component_gallery_variant_inset) {
        Text(
            "凹陷的容器：中性色底取主题中性阴影，彩色底取自身颜色压暗。下方实时调节里的输入框同样受三个旋钮控制。",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
        ShadowSampleRow {
            val control = ThemeColorDefaults.controlContainerColor(ThemeColorDefaults.settingsBackgroundColor())
            listOf(
                "中性" to control,
                "主题色浅底" to colors.primaryContainer,
                "主题色" to colors.primary,
            ).forEach { (label, color) ->
                SampleLabeledItem(label) {
                    Box(
                        Modifier.size(width = 96.dp, height = 48.dp)
                            .background(color, shape)
                            .insetShadow(shape, containerColor = color),
                    )
                }
            }
        }
    }
    ShadowTuningSample()
}

@Composable
private fun ShadowTuningSample() {
    val base = LocalElevationShadow.current
    val defaults = base.style
    var elevation by rememberSaveable { mutableFloatStateOf(4f) }
    var range by rememberSaveable { mutableFloatStateOf(defaults.range) }
    var offset by rememberSaveable { mutableFloatStateOf(defaults.offset) }
    var intensity by rememberSaveable { mutableFloatStateOf(defaults.intensity) }
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large
    SampleSection(R.string.component_gallery_variant_live_tuning) {
        CompositionLocalProvider(
            LocalElevationShadow provides base.withStyle(ElevationShadowStyle(range, offset, intensity)),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(width = 120.dp, height = 80.dp)
                        .elevationShadow(shape, elevation.dp)
                        .background(colors.surface, shape),
                )
                Box(
                    Modifier.size(56.dp)
                        .materialColorShadow(CircleShape, colors.primary) { elevation }
                        .background(colors.primary, CircleShape),
                )
                val control = ThemeColorDefaults.controlContainerColor(ThemeColorDefaults.settingsBackgroundColor())
                Box(
                    Modifier.size(width = 72.dp, height = 40.dp)
                        .background(control, shape)
                        .insetShadow(shape, containerColor = control),
                )
            }
        }
        ShadowKnob("高度", "%.1fdp".format(elevation), elevation / SHADOW_SAMPLE_MAX_ELEVATION) {
            elevation = it * SHADOW_SAMPLE_MAX_ELEVATION
        }
        ShadowKnob("range（范围）", "×%.2f".format(range), range / SHADOW_SAMPLE_MAX_KNOB) {
            range = it * SHADOW_SAMPLE_MAX_KNOB
        }
        ShadowKnob("offset（偏移）", "×%.2f".format(offset), offset / SHADOW_SAMPLE_MAX_KNOB) {
            offset = it * SHADOW_SAMPLE_MAX_KNOB
        }
        ShadowKnob("intensity（浓度）", "×%.2f".format(intensity), intensity / SHADOW_SAMPLE_MAX_KNOB) {
            intensity = it * SHADOW_SAMPLE_MAX_KNOB
        }
        KiraTextButton(
            onClick = {
                elevation = 4f
                range = defaults.range
                offset = defaults.offset
                intensity = defaults.intensity
            },
        ) { Text("恢复主题默认值") }
    }
}

@Composable
private fun ShadowKnob(label: String, value: String, fraction: Float, onChange: (Float) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(
            value,
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    SampleSlider(
        value = fraction.coerceIn(0f, 1f),
        onValueChange = onChange,
        modifier = Modifier.semantics { contentDescription = label },
    )
}

/** Wider gaps than [SampleRow] so neighbouring shadows stay readable. */
@Composable
private fun ShadowSampleRow(content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        content = content,
    )
}

@Composable
internal fun LogoSamples() {
    var replay by rememberSaveable { mutableIntStateOf(0) }
    SampleSection(R.string.component_gallery_variant_all_logos) {
        KiraTextButton(onClick = { replay++ }) { Text("重播入场动画") }
        // Recreating the logos restarts their entrance animations.
        key(replay) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                SampleLabeledItem("关注（FollowingIllustration）") { FollowingIllustration() }
                SampleLabeledItem("收藏（FavoritesIllustration）") { FavoritesIllustration() }
                SampleLabeledItem("历史（HistorySearchIllustration）") { HistorySearchIllustration() }
                SampleLabeledItem("设置搜索（SettingsSearchIllustration）") { SettingsSearchIllustration(isActive = true) }
                SampleLabeledItem("搜索历史为空（SearchHistoryEmptyIllustration）") { SearchHistoryEmptyIllustration() }
                SampleLabeledItem("视频搜索为空（SearchVideosEmptyIllustration）") { SearchVideosEmptyIllustration() }
            }
        }
    }
}
