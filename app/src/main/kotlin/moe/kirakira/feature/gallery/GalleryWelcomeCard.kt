package moe.kirakira.feature.gallery

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import moe.kirakira.R
import moe.kirakira.ui.components.illustration.rememberIllustrationEntranceProgress
import moe.kirakira.ui.theme.BrandTitleFontFamily
import moe.kirakira.ui.theme.cardColorShadow
import moe.kirakira.ui.theme.elevationShadow
import moe.kirakira.ui.theme.shadowShade

/** Accent welcome banner: brand copy on the start side, floating paper samples on the end side. */
@Composable
internal fun GalleryWelcomeCard(modifier: Modifier = Modifier) {
    val shape = MaterialTheme.shapes.large
    val container = MaterialTheme.colorScheme.primary
    val progress = rememberIllustrationEntranceProgress(isActive = true)
    Surface(
        modifier = modifier.fillMaxWidth().cardColorShadow(shape, container),
        shape = shape,
        color = container,
        contentColor = Color.White,
    ) {
        Box {
            WelcomeBackdrop(Modifier.matchParentSize())
            Row(
                modifier = Modifier.padding(start = 24.dp, top = 24.dp, end = 12.dp, bottom = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.logo_kirakira_wordmark),
                        contentDescription = null,
                        modifier = Modifier.height(12.dp),
                        tint = Color.White.copy(alpha = 0.8f),
                    )
                    Text(
                        text = stringResource(R.string.component_gallery_welcome_title),
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineSmall,
                        fontFamily = BrandTitleFontFamily,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(R.string.component_gallery_welcome_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                    FlowRow(
                        modifier = Modifier.padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val components = GalleryComponent.entries.size
                        val groups = GalleryGroup.entries.size
                        WelcomePill(
                            pluralStringResource(R.plurals.component_gallery_welcome_components, components, components),
                        )
                        WelcomePill(pluralStringResource(R.plurals.component_gallery_welcome_groups, groups, groups))
                    }
                }
                WelcomePaperStack(progress, Modifier.padding(start = 8.dp))
            }
        }
    }
}

@Composable
private fun WelcomePill(text: String) {
    Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.14f), contentColor = Color.White) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
        )
    }
}

/** A top-start sheen and an oversized palette mark, both kept faint behind the copy. */
@Composable
private fun WelcomeBackdrop(modifier: Modifier = Modifier) {
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset.Zero,
                    radius = size.maxDimension,
                ),
            )
        }
        Icon(
            painter = painterResource(R.drawable.ic_icon_palette),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 40.dp, y = 48.dp)
                .size(176.dp)
                .graphicsLayer { rotationZ = -15f },
            tint = Color.White.copy(alpha = 0.08f),
        )
    }
}

/**
 * A miniature component sheet (switch, radio, slider and button rows) with a floating action button
 * over its corner. Both rest on accent paper, so they cast the accent deepened, kept light so the
 * white sheets read as paper rather than glowing.
 */
@Composable
private fun WelcomePaperStack(progress: State<Float>, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val shadowColor = accent.shadowShade(0.5f).copy(alpha = WELCOME_SHADOW_ALPHA)
    val placeholder = accent.copy(alpha = 0.22f)
    val timeline = rememberWelcomeTimeline()
    Box(modifier.size(width = 112.dp, height = 124.dp)) {
        // The sheet settles from a steeper tilt, then its controls switch on one after another and the
        // action button pops in last.
        WelcomePaper(
            rotation = { -6f - 10f * (1f - progress.value) },
            scale = { 0.9f + 0.1f * progress.value },
            shape = RoundedCornerShape(12.dp),
            elevation = 4f,
            shadowColor = shadowColor,
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 4.dp).size(88.dp, 100.dp),
        ) {
            MiniComponentSheet(timeline, accent, placeholder, Modifier.fillMaxSize().padding(10.dp))
        }
        WelcomePaper(
            rotation = { 0f },
            scale = { easeOutBack(timeline.step(FAB_STEP)) },
            shape = CircleShape,
            elevation = 6f,
            shadowColor = shadowColor,
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 2.dp, bottom = 2.dp).size(40.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_icon_add),
                contentDescription = null,
                modifier = Modifier.align(Alignment.Center).size(22.dp),
                tint = accent,
            )
        }
    }
}

@Composable
private fun WelcomePaper(
    rotation: () -> Float,
    scale: () -> Float,
    shape: Shape,
    elevation: Float,
    shadowColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .graphicsLayer {
                rotationZ = rotation()
                scaleX = scale()
                scaleY = scale()
            }
            .elevationShadow(
                shape,
                color = shadowColor,
                rotation = rotation,
                layerScale = scale,
                elevation = { elevation },
            )
            .background(Color.White, shape),
        content = content,
    )
}

// customTint halves this for the key layer: 30% / 15% of the deepened accent.
private const val WELCOME_SHADOW_ALPHA = 0.6f

/**
 * A linear clock for the controls' staggered cascade. The sheet itself uses the shared, strongly
 * eased illustration progress, which would squeeze sequential steps into its first few hundred
 * milliseconds; each control eases its own window of this clock instead.
 */
@Composable
private fun rememberWelcomeTimeline(): State<Float> {
    val showFinalFrame = LocalInspectionMode.current
    val timeline = remember { Animatable(if (showFinalFrame) 1f else 0f) }
    LaunchedEffect(timeline) {
        timeline.animateTo(1f, tween(WELCOME_TIMELINE_MILLIS, easing = LinearEasing))
    }
    return timeline.asState()
}

// Staggered cascade: each step starts shortly after the previous one and overlaps it.
private const val STAGGER_START_MILLIS = 150
private const val STAGGER_STEP_MILLIS = 70
private const val STAGGER_DURATION_MILLIS = 380
private const val SWITCH_STEP = 0
private const val RADIO_STEP = 1
private const val SLIDER_STEP = 2
private const val BUTTON_STEP = 3
private const val FAB_STEP = 4
private const val WELCOME_TIMELINE_MILLIS = STAGGER_START_MILLIS + FAB_STEP * STAGGER_STEP_MILLIS + STAGGER_DURATION_MILLIS

/** Linear progress of one cascade [step] on the timeline. */
private fun State<Float>.step(step: Int): Float {
    val start = STAGGER_START_MILLIS + step * STAGGER_STEP_MILLIS
    return ((value * WELCOME_TIMELINE_MILLIS - start) / STAGGER_DURATION_MILLIS).coerceIn(0f, 1f)
}

private fun easeOutBack(t: Float): Float {
    val x = t - 1f
    return 1f + 2.70158f * x * x * x + 1.70158f * x * x
}

/**
 * The sheet's four rows drawn in the draw phase, so the entrance never recomposes: the switch slides
 * on, the radio dot pops, the slider fills to 60% and the button fills with its label fading in.
 */
@Composable
private fun MiniComponentSheet(timeline: State<Float>, accent: Color, placeholder: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val unit = 1.dp.toPx()
        val width = size.width
        val rowGap = (size.height - (12f * 3 + 18f) * unit) / 3f
        fun rowCenter(index: Int) = (6f + index * 12f) * unit + index * rowGap
        fun label(centerY: Float) = drawRoundRect(
            placeholder,
            topLeft = Offset(26f * unit, centerY - 2f * unit),
            size = Size(width - 26f * unit, 4f * unit),
            cornerRadius = CornerRadius(2f * unit),
        )

        val switchOn = FastOutSlowInEasing.transform(timeline.step(SWITCH_STEP))
        val switchY = rowCenter(0)
        drawRoundRect(
            lerp(placeholder, accent, switchOn),
            topLeft = Offset(0f, switchY - 6f * unit),
            size = Size(20f * unit, 12f * unit),
            cornerRadius = CornerRadius(6f * unit),
        )
        drawCircle(Color.White, 4f * unit, Offset((6f + 8f * switchOn) * unit, switchY))
        label(switchY)

        val radioY = rowCenter(1)
        drawCircle(accent, 5f * unit, Offset(6f * unit, radioY), style = Stroke(2f * unit))
        val dot = easeOutBack(timeline.step(RADIO_STEP))
        if (dot > 0f) drawCircle(accent, 2.5f * unit * dot, Offset(6f * unit, radioY))
        label(radioY)

        val sliderY = rowCenter(2)
        val fill = width * 0.6f * FastOutSlowInEasing.transform(timeline.step(SLIDER_STEP))
        val trackTop = sliderY - 1.5f * unit
        drawRoundRect(placeholder, Offset(0f, trackTop), Size(width, 3f * unit), CornerRadius(1.5f * unit))
        drawRoundRect(accent, Offset(0f, trackTop), Size(fill, 3f * unit), CornerRadius(1.5f * unit))
        drawCircle(accent, 5f * unit, Offset(fill.coerceAtLeast(5f * unit), sliderY))

        val press = FastOutSlowInEasing.transform(timeline.step(BUTTON_STEP))
        val buttonTop = size.height - 18f * unit
        drawRoundRect(
            lerp(placeholder, accent, press),
            topLeft = Offset(0f, buttonTop),
            size = Size(width, 18f * unit),
            cornerRadius = CornerRadius(9f * unit),
        )
        drawRoundRect(
            Color.White.copy(alpha = press),
            topLeft = Offset((width - 28f * unit) / 2f, buttonTop + 7.5f * unit),
            size = Size(28f * unit, 3f * unit),
            cornerRadius = CornerRadius(1.5f * unit),
        )
    }
}
