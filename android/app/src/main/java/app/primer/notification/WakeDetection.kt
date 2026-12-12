package app.primer.notification

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Process
import app.primer.PrimerApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object WakeDetection {
    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            @Suppress("DEPRECATION")
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun wasRecentlyInteractive(context: Context, withinMinutes: Long = 15): Boolean {
        if (!hasUsageAccess(context)) return false
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val end = System.currentTimeMillis()
        val begin = end - withinMinutes * 60_000L
        return try {
            val events = usm.queryEvents(begin, end) ?: return false
            val event = UsageEvents.Event()
            var found = false
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                // Only timestamp/type are used; no package names are stored or logged.
                if (event.eventType == UsageEvents.Event.SCREEN_INTERACTIVE ||
                    event.eventType == UsageEvents.Event.KEYGUARD_HIDDEN ||
                    event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
                ) {
                    found = true
                }
            }
            found
        } catch (_: Throwable) {
            false
        }
    }
}

class ScreenOnReceiver(private val onScreenOn: () -> Unit) : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_SCREEN_ON || intent.action == Intent.ACTION_USER_PRESENT) {
            onScreenOn()
        }
    }

    companion object {
        fun register(context: Context, receiver: ScreenOnReceiver): ScreenOnReceiver {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            if (Build.VERSION.SDK_INT >= 33) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(receiver, filter)
            }
            return receiver
        }
    }
}

fun triggerReminderEvaluation(context: Context) {
    val app = context.applicationContext as? PrimerApplication ?: return
    CoroutineScope(Dispatchers.Default).launch {
        try {
            ReminderTrigger.evaluateAndNotify(context.applicationContext, app.container)
        } catch (_: Throwable) {
            // Best-effort; scheduled fallback remains independent.
        }
    }
}
