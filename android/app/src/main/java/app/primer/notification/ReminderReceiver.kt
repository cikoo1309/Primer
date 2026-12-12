package app.primer.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.primer.PrimerApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val app = context.applicationContext as PrimerApplication
                ReminderTrigger.evaluateAndNotify(context.applicationContext, app.container, intent.action ?: ACTION_MORNING_REMINDER)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_MORNING_REMINDER = "app.primer.action.MORNING_REMINDER"
        const val ACTION_SNOOZE_FIRE = "app.primer.action.SNOOZE_FIRE"
        const val ACTION_FOLLOW_UP = "app.primer.action.FOLLOW_UP"
        const val NOTIFICATION_ID = 1001
    }
}
