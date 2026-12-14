package app.primer.feature.insights

import kotlin.math.roundToInt

/**
 * Pure helpers for the basic Insights summaries.
 *
 * Completion rate is deliberately defined as completed / total activities that were scheduled in
 * the window. Skipped activities stay in the denominator (they were planned but not done), and an
 * empty window returns null instead of dividing by zero.
 */
object InsightsSummary {
    fun completionRatePercent(completed: Int, total: Int): Int? {
        if (total <= 0) return null
        val safeCompleted = completed.coerceIn(0, total)
        return ((safeCompleted.toDouble() / total.toDouble()) * 100.0).roundToInt()
    }
}
