package app.primer.feature.today

import app.primer.data.local.entity.DailyActivityEntity
import app.primer.data.repository.DailyStatus
import app.primer.data.repository.nextActionableActivity
import app.primer.data.repository.normalizeLocalTimeInput

/**
 * Decides whether to surface a gentle "one small next action" recovery prompt for today.
 *
 * The prompt appears only when nothing has been completed or started yet AND the day's schedule
 * threshold has passed. The threshold is the latest planned local time among today's activities, or
 * [fallbackThresholdMinutesOfDay] (typically the wake-window end) when no activity has a time.
 *
 * This is a suggestion, never a failure signal, and it never blocks the user. Inputs are explicit so
 * the decision stays deterministic and testable.
 */
fun recoverySuggestion(
    activities: List<DailyActivityEntity>,
    nowMinutesOfDay: Int,
    fallbackThresholdMinutesOfDay: Int,
): DailyActivityEntity? {
    if (activities.isEmpty()) return null

    val alreadyStartedOrDone = activities.any { activity ->
        when (DailyStatus.fromRaw(activity.status)) {
            DailyStatus.IN_PROGRESS, DailyStatus.COMPLETED -> true
            else -> false
        }
    }
    if (alreadyStartedOrDone) return null

    val threshold = activities
        .mapNotNull { minutesOfDay(it.scheduledLocalTime) }
        .maxOrNull()
        ?: fallbackThresholdMinutesOfDay
    if (nowMinutesOfDay < threshold) return null

    return nextActionableActivity(activities)
}

/** Parses a normalized "HH:mm" local time into minutes since midnight, or null when absent/invalid. */
internal fun minutesOfDay(localTime: String?): Int? {
    val normalized = normalizeLocalTimeInput(localTime) ?: return null
    val parts = normalized.split(":")
    val hour = parts.getOrNull(0)?.toIntOrNull() ?: return null
    val minute = parts.getOrNull(1)?.toIntOrNull() ?: return null
    return hour * 60 + minute
}
