package moe.kirakira.feature.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import moe.kirakira.R
import moe.kirakira.core.network.ApiFailure
import moe.kirakira.feature.settings.SettingsDefaults
import moe.kirakira.ui.components.avatar.AccountAvatar
import moe.kirakira.ui.components.button.KiraTextButton
import moe.kirakira.ui.components.icon.IconBadge
import moe.kirakira.ui.components.icon.IconBadgeTone
import moe.kirakira.ui.components.status.ContentStatus
import moe.kirakira.ui.components.status.ContentUnavailablePresentation
import moe.kirakira.ui.components.text.AnimatedCountLabel
import moe.kirakira.ui.components.text.AnimatedNumberText
import moe.kirakira.ui.components.text.AnimatedPageCount
import moe.kirakira.ui.components.text.ExpandableText
import moe.kirakira.ui.content.ContentState

@Composable
internal fun ContentStateSamples(onFeedback: (String) -> Unit, modifier: Modifier = Modifier) {
    var state by rememberSaveable { mutableIntStateOf(1) }
    var presentation by rememberSaveable { mutableIntStateOf(1) }
    val retryClicked = stringResource(R.string.component_gallery_content_retry_clicked)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(SettingsDefaults.SectionSpacing)) {
        SampleSection(R.string.component_gallery_variant_content_state) {
            SampleRow {
                listOf(
                    R.string.component_gallery_content_state_loading,
                    R.string.component_gallery_content_state_empty,
                    R.string.component_gallery_content_state_error,
                ).forEachIndexed { index, labelRes ->
                    KiraTextButton(onClick = { state = index }, enabled = state != index) {
                        Text(stringResource(labelRes))
                    }
                }
            }
        }
        SampleSection(R.string.component_gallery_variant_presentation) {
            SampleRow {
                listOf(
                    R.string.component_gallery_content_presentation_page,
                    R.string.component_gallery_content_presentation_inline,
                    R.string.component_gallery_content_presentation_media,
                ).forEachIndexed { index, labelRes ->
                    KiraTextButton(onClick = { presentation = index }, enabled = presentation != index) {
                        Text(stringResource(labelRes))
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(280.dp)) {
            ContentStatus(
                state = ContentState<Unit>(
                    loading = state == 0,
                    error = if (state == 2) ApiFailure.NETWORK else null,
                ),
                onRetry = { onFeedback(retryClicked) },
                presentation = ContentUnavailablePresentation.entries[presentation],
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
internal fun NumberSamples(modifier: Modifier = Modifier) {
    var count by rememberSaveable { mutableLongStateOf(9L) }
    var page by rememberSaveable { mutableIntStateOf(1) }
    val pluralQuantity = abs(count).toInt()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AnimatedNumberText(value = count, style = MaterialTheme.typography.headlineMedium)
        AnimatedCountLabel(
            count = count,
            template = pluralStringResource(R.plurals.component_gallery_number_items, pluralQuantity),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SampleRow {
            KiraTextButton(onClick = { count-- }, enabled = count > -1000) {
                Text(stringResource(R.string.component_gallery_number_decrement))
            }
            KiraTextButton(onClick = { count++ }, enabled = count < 1000) {
                Text(stringResource(R.string.component_gallery_number_increment))
            }
            KiraTextButton(onClick = { count = if (count == 9L) 10L else 9L }) { Text("9 ↔ 10") }
            KiraTextButton(onClick = { count = if (count == 99L) 100L else 99L }) { Text("99 ↔ 100") }
            KiraTextButton(onClick = { count = -count }) {
                Text(stringResource(R.string.component_gallery_number_toggle_sign))
            }
        }
        // The same count in a narrow region exercises the label's overflow fallback.
        AnimatedCountLabel(
            count = count,
            template = pluralStringResource(R.plurals.component_gallery_number_results, pluralQuantity),
            modifier = Modifier.widthIn(max = 80.dp),
        )
        AnimatedPageCount(
            currentPage = page,
            totalPages = 12,
            template = stringResource(R.string.component_gallery_number_page_template),
        )
        SampleRow {
            KiraTextButton(onClick = { page-- }, enabled = page > 1) {
                Text(stringResource(R.string.component_gallery_number_prev_page))
            }
            KiraTextButton(onClick = { page++ }, enabled = page < 12) {
                Text(stringResource(R.string.component_gallery_number_next_page))
            }
        }
    }
}

@Composable
internal fun ExpandableTextSamples(modifier: Modifier = Modifier) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var shortExpanded by rememberSaveable { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ExpandableText(
            text = stringResource(R.string.component_gallery_expandable_short),
            expanded = shortExpanded,
            onExpandedChange = { shortExpanded = it },
        )
        ExpandableText(
            text = stringResource(R.string.component_gallery_expandable_long),
            expanded = expanded,
            onExpandedChange = { expanded = it },
        )
    }
}

@Composable
internal fun AvatarSamples() {
    SampleRow {
        listOf(24, 40, 64).forEach { size ->
            SampleLabeledItem(stringResource(R.string.component_gallery_size_dp, size), minPreviewHeight = 64.dp) {
                AccountAvatar(url = null, size = size.dp)
            }
        }
    }
}

@Composable
internal fun BadgeSamples() {
    SampleSection(R.string.component_gallery_variant_badge_colors) {
        val tones = listOf(
            IconBadgeTone.PRIMARY to R.string.component_gallery_tone_primary,
            IconBadgeTone.SECONDARY to R.string.component_gallery_tone_secondary,
            IconBadgeTone.TERTIARY to R.string.component_gallery_tone_tertiary,
            IconBadgeTone.NEUTRAL to R.string.component_gallery_tone_neutral,
            IconBadgeTone.ERROR to R.string.component_gallery_tone_error,
        )
        SampleRow {
            tones.forEach { (tone, label) ->
                SampleLabeledItem(stringResource(label)) {
                    IconBadge(icon = R.drawable.ic_icon_info, tone = tone)
                }
            }
        }
    }
    SampleSection(R.string.component_gallery_variant_disabled) {
        IconBadge(icon = R.drawable.ic_icon_lock, enabled = false)
    }
}
