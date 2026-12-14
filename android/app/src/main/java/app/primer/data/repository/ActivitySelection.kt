package app.primer.data.repository

import app.primer.data.local.entity.DailyActivityEntity

/**
 * Picks the activity to surface next (dashboard "next action" and reminder content).
 *
 * The user can explicitly designate a first action that is not necessarily the top row, so the
 * designated action wins while it is still actionable. If it was completed or skipped, the first
 * remaining actionable activity by position is used instead.
 */
fun nextActionableActivity(activities: List<DailyActivityEntity>): DailyActivityEntity? {
    val actionable = activities
        .sortedBy { it.position }
        .filter {
            val status = DailyStatus.fromRaw(it.status)
            status == DailyStatus.PENDING || status == DailyStatus.IN_PROGRESS
        }
    return actionable.firstOrNull { it.isFirstAction } ?: actionable.firstOrNull()
}
