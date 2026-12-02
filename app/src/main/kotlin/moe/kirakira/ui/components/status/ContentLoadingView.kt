package moe.kirakira.ui.components.status

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Loading content follows the same caller-owned viewport as empty and error content. */
@Composable
internal fun ContentLoadingView(
    modifier: Modifier = Modifier,
    presentation: ContentUnavailablePresentation = ContentUnavailablePresentation.PAGE,
) {
    val inspection = LocalInspectionMode.current
    // Fast reads finish before the spinner shows; no minimum display time, it disappears instantly.
    var visible by remember { mutableStateOf(inspection) }
    LaunchedEffect(Unit) {
        delay(LoadingShowDelayMillis)
        visible = true
    }
    Box(
        modifier = modifier
            .then(
                if (presentation == ContentUnavailablePresentation.INLINE) Modifier.fillMaxWidth()
                else Modifier.fillMaxSize(),
            )
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Reserve the indicator's size so inline statuses don't grow when it appears.
        if (visible) IndeterminateCircularProgressIndicator() else Spacer(Modifier.size(LoadingIndicatorSize))
    }
}

private const val LoadingShowDelayMillis = 300L

// Material CircularProgressIndicator default diameter.
private val LoadingIndicatorSize = 40.dp
