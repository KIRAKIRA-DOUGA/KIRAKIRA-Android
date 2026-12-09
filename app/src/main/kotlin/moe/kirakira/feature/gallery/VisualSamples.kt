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
import androidx.compose.ui.res.stringResource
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
                SampleLabeledItem(stringResource(R.string.component_gallery_size_dp, elevation)) {
                    Box(Modifier.size(64.dp).elevationShadow(shape, elevation.dp).background(colors.surface, shape))
                }
            }
        }
    }
    SampleSection(R.string.component_gallery_variant_shadow_colors) {
        val semantic = LocalThemeSemanticColors.current
        ShadowSampleRow {
            listOf(
                R.string.component_gallery_shadow_neutral to colors.surface,
                R.string.component_gallery_shadow_grey to Color(0xFFE0E0E0),
                R.string.component_gallery_shadow_primary to colors.primary,
                R.string.component_gallery_shadow_success to semantic.success,
                R.string.component_gallery_shadow_warning to semantic.warning,
                R.string.component_gallery_shadow_error to colors.error,
            ).forEach { (labelRes, color) ->
                SampleLabeledItem(stringResource(labelRes)) {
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
            listOf<Pair<Int, Shape>>(
                R.string.component_gallery_shadow_shape_circle to CircleShape,
                R.string.component_gallery_shadow_shape_rounded to RoundedCornerShape(16.dp),
                R.string.component_gallery_shadow_shape_rectangle to RectangleShape,
                R.string.component_gallery_shadow_shape_cut to CutCornerShape(16.dp),
            ).forEach { (labelRes, sampleShape) ->
                SampleLabeledItem(stringResource(labelRes)) {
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
            stringResource(R.string.component_gallery_shadow_translucent_desc),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
        ShadowSampleRow {
            listOf(
                R.string.component_gallery_shadow_without_knockout to false,
                R.string.component_gallery_shadow_with_knockout to true,
            ).forEach { (labelRes, knockout) ->
                SampleLabeledItem(stringResource(labelRes)) {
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
            stringResource(R.string.component_gallery_shadow_inset_desc),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
        ShadowSampleRow {
            val control = ThemeColorDefaults.controlContainerColor(ThemeColorDefaults.settingsBackgroundColor())
            listOf(
                R.string.component_gallery_shadow_neutral to control,
                R.string.component_gallery_shadow_primary_container to colors.primaryContainer,
                R.string.component_gallery_shadow_primary to colors.primary,
            ).forEach { (labelRes, color) ->
                SampleLabeledItem(stringResource(labelRes)) {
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
        ShadowKnob(
            stringResource(R.string.component_gallery_shadow_knob_elevation),
            stringResource(R.string.component_gallery_shadow_elevation_value, elevation),
            elevation / SHADOW_SAMPLE_MAX_ELEVATION,
        ) {
            elevation = it * SHADOW_SAMPLE_MAX_ELEVATION
        }
        ShadowKnob(
            stringResource(R.string.component_gallery_shadow_knob_range),
            stringResource(R.string.component_gallery_shadow_multiplier_value, range),
            range / SHADOW_SAMPLE_MAX_KNOB,
        ) {
            range = it * SHADOW_SAMPLE_MAX_KNOB
        }
        ShadowKnob(
            stringResource(R.string.component_gallery_shadow_knob_offset),
            stringResource(R.string.component_gallery_shadow_multiplier_value, offset),
            offset / SHADOW_SAMPLE_MAX_KNOB,
        ) {
            offset = it * SHADOW_SAMPLE_MAX_KNOB
        }
        ShadowKnob(
            stringResource(R.string.component_gallery_shadow_knob_intensity),
            stringResource(R.string.component_gallery_shadow_multiplier_value, intensity),
            intensity / SHADOW_SAMPLE_MAX_KNOB,
        ) {
            intensity = it * SHADOW_SAMPLE_MAX_KNOB
        }
        KiraTextButton(
            onClick = {
                elevation = 4f
                range = defaults.range
                offset = defaults.offset
                intensity = defaults.intensity
            },
        ) { Text(stringResource(R.string.component_gallery_shadow_reset_defaults)) }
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
        KiraTextButton(onClick = { replay++ }) {
            Text(stringResource(R.string.component_gallery_illustration_replay))
        }
        // Recreating the logos restarts their entrance animations.
        key(replay) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                SampleLabeledItem(
                    stringResource(
                        R.string.component_gallery_illustration_label,
                        stringResource(R.string.component_gallery_illustration_following),
                        "FollowingIllustration",
                    ),
                ) { FollowingIllustration() }
                SampleLabeledItem(
                    stringResource(
                        R.string.component_gallery_illustration_label,
                        stringResource(R.string.component_gallery_illustration_favorites),
                        "FavoritesIllustration",
                    ),
                ) { FavoritesIllustration() }
                SampleLabeledItem(
                    stringResource(
                        R.string.component_gallery_illustration_label,
                        stringResource(R.string.component_gallery_illustration_history),
                        "HistorySearchIllustration",
                    ),
                ) { HistorySearchIllustration() }
                SampleLabeledItem(
                    stringResource(
                        R.string.component_gallery_illustration_label,
                        stringResource(R.string.component_gallery_illustration_settings_search),
                        "SettingsSearchIllustration",
                    ),
                ) { SettingsSearchIllustration(isActive = true) }
                SampleLabeledItem(
                    stringResource(
                        R.string.component_gallery_illustration_label,
                        stringResource(R.string.component_gallery_illustration_search_history_empty),
                        "SearchHistoryEmptyIllustration",
                    ),
                ) { SearchHistoryEmptyIllustration() }
                SampleLabeledItem(
                    stringResource(
                        R.string.component_gallery_illustration_label,
                        stringResource(R.string.component_gallery_illustration_search_videos_empty),
                        "SearchVideosEmptyIllustration",
                    ),
                ) { SearchVideosEmptyIllustration() }
            }
        }
    }
}
