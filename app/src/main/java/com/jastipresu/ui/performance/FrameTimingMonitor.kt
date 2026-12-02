package com.jastipresu.ui.performance

import android.app.Activity
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.util.SparseIntArray
import androidx.core.app.FrameMetricsAggregator
import com.jastipresu.BuildConfig

data class FrameTimingSummary(
    val totalFrames: Int,
    val slowFrames: Int,
    val frozenFrames: Int,
    val slowFramePercent: Float,
    val durationMs: Long,
) {
    val estimatedAvgFps: Float
        get() = if (totalFrames <= 0 || durationMs <= 0L) 0f
        else (totalFrames * 1000f) / durationMs.toFloat()
}

/**
 * Lightweight debug-only frame timing monitor backed by [FrameMetricsAggregator].
 * Captures real hardware frame histograms (no synthetic/hardcoded FPS values).
 */
class FrameTimingMonitor(
    private val enabled: Boolean = BuildConfig.DEBUG,
    private val logger: (String) -> Unit = { msg -> Log.i(TAG, msg) },
) {
    private var aggregator: FrameMetricsAggregator? = null
    private var startedAtMs: Long = 0L
    private var attached: Boolean = false

    fun onStart(activity: Activity) {
        if (!enabled || attached || Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
        runCatching {
            val instance = aggregator ?: FrameMetricsAggregator(FrameMetricsAggregator.TOTAL_DURATION).also {
                aggregator = it
            }
            instance.add(activity)
            startedAtMs = SystemClock.elapsedRealtime()
            attached = true
        }
    }

    fun onStop(activity: Activity): FrameTimingSummary? {
        if (!enabled || !attached || Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return null
        val durationMs = (SystemClock.elapsedRealtime() - startedAtMs).coerceAtLeast(0L)
        return runCatching {
            val currentAggregator = aggregator ?: return null
            val metrics = currentAggregator.remove(activity)
            currentAggregator.reset()
            attached = false
            val totalDurationHistogram = metrics?.getOrNull(FrameMetricsAggregator.TOTAL_INDEX)
            val summary = summarizeHistogram(totalDurationHistogram, durationMs)
            if (summary.totalFrames > 0) {
                logger(
                    "frames=${summary.totalFrames} slow(>16ms)=${summary.slowFrames} " +
                        "(${String.format(java.util.Locale.US, "%.1f", summary.slowFramePercent)}%) " +
                        "frozen(>=700ms)=${summary.frozenFrames} windowMs=${summary.durationMs}"
                )
            }
            summary
        }.getOrElse {
            attached = false
            null
        }
    }

    companion object {
        private const val TAG = "JastipKuFrameTiming"
        const val SLOW_FRAME_THRESHOLD_MS = 16
        const val FROZEN_FRAME_THRESHOLD_MS = 700

        fun summarizeHistogram(histogram: SparseIntArray?, durationMs: Long): FrameTimingSummary {
            if (histogram == null || histogram.size() == 0) {
                return FrameTimingSummary(
                    totalFrames = 0,
                    slowFrames = 0,
                    frozenFrames = 0,
                    slowFramePercent = 0f,
                    durationMs = durationMs
                )
            }
            val buckets = ArrayList<Pair<Int, Int>>(histogram.size())
            for (i in 0 until histogram.size()) {
                buckets.add(histogram.keyAt(i) to histogram.valueAt(i))
            }
            return summarizeBuckets(buckets, durationMs)
        }

        fun summarizeBuckets(buckets: List<Pair<Int, Int>>, durationMs: Long): FrameTimingSummary {
            var total = 0
            var slow = 0
            var frozen = 0
            for ((frameTimeMs, count) in buckets) {
                if (count <= 0) continue
                total += count
                if (frameTimeMs > SLOW_FRAME_THRESHOLD_MS) {
                    slow += count
                }
                if (frameTimeMs >= FROZEN_FRAME_THRESHOLD_MS) {
                    frozen += count
                }
            }
            val slowPct = if (total > 0) (slow * 100f) / total.toFloat() else 0f
            return FrameTimingSummary(
                totalFrames = total,
                slowFrames = slow,
                frozenFrames = frozen,
                slowFramePercent = slowPct,
                durationMs = durationMs.coerceAtLeast(0L)
            )
        }
    }
}
