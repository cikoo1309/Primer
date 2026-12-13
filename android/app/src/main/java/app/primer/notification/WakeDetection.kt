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
    /** Usage Access bersifat opsional; hanya dipakai untuk rekonsiliasi. */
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

    /**
     * Rekonsiliasi Usage Events: apakah ada sinyal interaktif baru-baru ini
     * (layar interaktif, keyguard dibuka, atau activity resumed).
     *
     * Privasi: hanya tipe + timestamp event yang dibaca; nama/konten aplikasi lain
     * tidak disimpan, dicatat, atau dikirim ke mana pun.
     */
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

    /**
     * Gerbang smart wake. Membaca preferensi terbaru, lalu memutuskan lewat
     * [SmartWakePolicy]. Pengiriman sebenarnya tetap dievaluasi Rust di
     * [ReminderTrigger.evaluateAndNotify]. Jika apa pun gagal, fallback terjadwal
     * tetap berjalan independen.
     */
    fun triggerSmartWakeEvaluation(context: Context, signal: WakeSignal) {
        val app = context.applicationContext as? PrimerApplication ?: return
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val prefs = app.container.userPreferencesRepository.reminderPreferencesOnce()
                val hasUsageAccess = hasUsageAccess(context)
                val recentlyInteractive = if (hasUsageAccess) wasRecentlyInteractive(context) else false
                val shouldEvaluate = SmartWakePolicy.shouldEvaluate(
                    smartWakeEnabled = prefs.smartWakeEnabled,
                    remindersEnabled = prefs.remindersEnabled,
                    signal = signal,
                    hasUsageAccess = hasUsageAccess,
                    recentlyInteractive = recentlyInteractive,
                )
                if (shouldEvaluate) {
                    ReminderTrigger.evaluateAndNotify(context.applicationContext, app.container)
                }
            } catch (_: Throwable) {
                // Best-effort; scheduled fallback remains independent.
            }
        }
    }
}

class ScreenOnReceiver(private val onWake: (WakeSignal) -> Unit) : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_SCREEN_ON -> onWake(WakeSignal.SCREEN_ON)
            Intent.ACTION_USER_PRESENT -> onWake(WakeSignal.USER_PRESENT)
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
