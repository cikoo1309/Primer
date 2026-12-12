package app.primer.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.primer.PrimerApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_TIME_CHANGED && action != Intent.ACTION_TIMEZONE_CHANGED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val app = context.applicationContext as PrimerApplication
                val prefs = app.container.userPreferencesRepository.reminderPreferencesOnce()
                ReminderScheduler.scheduleMorning(context, prefs.wakeWindow, prefs.remindersEnabled)
            } finally {
                pending.finish()
            }
        }
    }
}
