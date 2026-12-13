package moe.kirakira.feature.player

import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.yield
import moe.kirakira.data.content.DanmakuEntry
import moe.kirakira.data.content.DanmakuMode
import moe.kirakira.data.settings.DanmakuSettings
import kotlin.math.roundToLong

private const val FIXED_DURATION_MS = 4_000L
private const val MIN_BASE_SCROLL_DURATION_MS = 6_000L
private const val MAX_BASE_SCROLL_DURATION_MS = 8_000L

internal data class DanmakuFlight(
    val entry: DanmakuEntry,
    val startMs: Long,
    val durationMs: Long,
    val width: Float,
    val height: Float,
    val top: Float,
) {
    val endMs: Long get() = startMs + durationMs

    fun leftAt(timeMs: Long, viewportWidth: Float): Float {
        val progress = (timeMs - startMs).toDouble() / durationMs
        return when (entry.style.mode) {
            DanmakuMode.RTL -> (viewportWidth - (viewportWidth + width) * progress).toFloat()
            DanmakuMode.LTR -> (-width + (viewportWidth + width) * progress).toFloat()
            DanmakuMode.TOP, DanmakuMode.BOTTOM -> (viewportWidth - width) / 2f
        }
    }
}

/** Immutable, time-indexed layout. Seeking never replays earlier frames or queues missed comments. */
internal class DanmakuTimeline(private val flights: List<DanmakuFlight>) {
    private val maxDurationMs = flights.maxOfOrNull { it.durationMs } ?: 0L

    fun visibleAt(timeMs: Long): List<DanmakuFlight> {
        val first = firstAfter(timeMs - maxDurationMs)
        val end = firstAfter(timeMs)
        return (first until end).mapNotNull { index -> flights[index].takeIf { timeMs < it.endMs } }
    }

    fun nextStartAfter(timeMs: Long): Long? = flights.getOrNull(firstAfter(timeMs))?.startMs

    private fun firstAfter(timeMs: Long): Int {
        var low = 0
        var high = flights.size
        while (low < high) {
            val middle = (low + high) ushr 1
            if (flights[middle].startMs <= timeMs) low = middle + 1 else high = middle
        }
        return low
    }
}

/** The measurer stays on its owner thread; yield between batches so large pools remain cancellable. */
internal suspend fun buildDanmakuTimeline(
    entries: List<DanmakuEntry>,
    settings: DanmakuSettings,
    width: Float,
    height: Float,
    horizontalGap: Float,
    verticalGap: Float,
    baseScrollSpeedPxPerSecond: Float,
    measure: (DanmakuEntry) -> IntSize,
): DanmakuTimeline {
    if (height <= 0f) return DanmakuTimeline(emptyList())
    val tracks = DanmakuMode.entries.associateWith { DanmakuTracks(it, height, verticalGap) }
    val result = ArrayList<DanmakuFlight>()
    // Keep Cerasus' shared lifetime, but bound the baseline before applying the speed multiplier.
    val baseScrollDurationMs = (width.toDouble() / baseScrollSpeedPxPerSecond * 1000).coerceIn(
        MIN_BASE_SCROLL_DURATION_MS.toDouble(),
        MAX_BASE_SCROLL_DURATION_MS.toDouble(),
    )
    val scrollDurationMs = (baseScrollDurationMs / (settings.speedTenths / 10.0))
        .roundToLong().coerceAtLeast(1L)
    val ordered = entries.sortedBy { it.timeSeconds }
    ordered.forEachIndexed { index, entry ->
        if (index % 32 == 0) yield()
        if (!settings.shows(entry.style.mode)) return@forEachIndexed
        if (!entry.timeSeconds.isFinite() || entry.timeSeconds < 0 || entry.text.isBlank()) return@forEachIndexed
        val start = (entry.timeSeconds * 1000).toLong()
        val mode = entry.style.mode
        val moving = mode == DanmakuMode.RTL || mode == DanmakuMode.LTR
        val duration = if (moving) scrollDurationMs else FIXED_DURATION_MS
        if (start > Long.MAX_VALUE - duration) return@forEachIndexed
        val size = measure(entry)
        val candidate = DanmakuFlight(entry, start, duration, size.width.toFloat(), size.height.toFloat(), 0f)
        result += tracks.getValue(mode).place(candidate, width, horizontalGap)
    }
    return DanmakuTimeline(result)
}

/** Measure distances from the mode's starting edge so bottom comments pack upwards. */
private class DanmakuTracks(mode: DanmakuMode, private val height: Float, private val gap: Float) {
    private val fromBottom = mode == DanmakuMode.BOTTOM
    private val active = mutableListOf<DanmakuFlight>()
    private val edge = gap / 2f
    private var overflowOffset = edge

    fun place(candidate: DanmakuFlight, width: Float, horizontalGap: Float): DanmakuFlight {
        active.removeAll { it.endMs <= candidate.startMs }
        if (active.isEmpty()) overflowOffset = edge
        val limit = height - edge - candidate.height
        var offset = edge
        for (previous in active) {
            val start = offsetOf(previous)
            if (offset + candidate.height + gap <= start) break
            if (offset >= start + previous.height + gap) continue
            if (!canShareTrack(previous, candidate, width, horizontalGap)) {
                offset = start + previous.height + gap
                if (offset > limit) break
            }
        }
        if (offset > limit) {
            // Cycle through the area instead of stacking every overflow comment on the first row.
            offset = when {
                limit < edge -> (height - candidate.height) / 2f
                overflowOffset <= limit -> overflowOffset
                else -> edge
            }
            overflowOffset = offset + candidate.height + gap
        }
        val top = if (fromBottom) height - offset - candidate.height else offset
        val flight = candidate.copy(top = top)
        val index = active.binarySearchBy(offsetOf(flight)) { offsetOf(it) }
        active.add(if (index < 0) -index - 1 else index, flight)
        return flight
    }

    private fun offsetOf(flight: DanmakuFlight): Float =
        if (fromBottom) height - flight.top - flight.height else flight.top
}

private fun canShareTrack(previous: DanmakuFlight, next: DanmakuFlight, width: Float, gap: Float): Boolean {
    val mode = next.entry.style.mode
    if (mode == DanmakuMode.TOP || mode == DanmakuMode.BOTTOM) return false
    // Relative motion is linear. Separation at both ends of the shared lifetime prevents catch-up.
    fun separated(time: Long): Boolean {
        val oldLeft = previous.leftAt(time, width)
        val newLeft = next.leftAt(time, width)
        return if (mode == DanmakuMode.RTL) oldLeft + previous.width + gap <= newLeft
        else newLeft + next.width + gap <= oldLeft
    }
    return separated(next.startMs) && separated(minOf(previous.endMs, next.endMs))
}
