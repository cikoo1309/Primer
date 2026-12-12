package app.primer.feature.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.primer.notification.ReminderScheduler

@Composable
fun SettingsScreen(viewModel: SettingsViewModel) {
    val prefs = viewModel.reminderPreferences.collectAsStateWithLifecycle().value
    val context = LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    val notifPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.setRemindersEnabled(granted)
        if (granted) {
            val ww = viewModel.reminderPreferences.value?.wakeWindow ?: return@rememberLauncherForActivityResult
            ReminderScheduler.scheduleMorning(context, ww, true)
        } else {
            ReminderScheduler.cancelMorning(context)
        }
    }
    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.Top,
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text("Data Primer disimpan lokal di perangkat ini. Belum ada akun/sinkronisasi cloud.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Spacer(Modifier.height(20.dp))
        Text("Reminder (Phase 6)", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        val enabled = prefs?.remindersEnabled ?: true
        val ww = prefs?.wakeWindow
        val startH = ww?.startHour ?: 5
        val endH = ww?.endHour ?: 9
        val startM = ww?.startMinute ?: 0
        val endM = ww?.endMinute ?: 0
        Row {
            Text("Pengingat aktif", modifier = Modifier.weight(1f))
            Switch(checked = enabled, onCheckedChange = { wantOn ->
                if (wantOn && Build.VERSION.SDK_INT >= 33) {
                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                    if (!granted) {
                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        return@Switch
                    }
                }
                viewModel.setRemindersEnabled(wantOn)
                if (wantOn) ReminderScheduler.scheduleMorning(context, app.primer.data.preferences.WakeWindowPreferences(startH, startM, endH, endM), true)
                else ReminderScheduler.cancelMorning(context)
            })
        }
        Spacer(Modifier.height(8.dp))
        Text("Wake window: ${startH}:00 - ${endH}:00 (waktu lokal)", style = MaterialTheme.typography.bodyMedium)
        Text("Window ini batas evaluasi (aturan Rust). Pengiriman OS bisa tidak presisi; Usage Access tidak dipakai.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { viewModel.setWakeWindow((startH - 1).coerceIn(0,23), 0, endH, 0); if (enabled) ReminderScheduler.scheduleMorning(context, app.primer.data.preferences.WakeWindowPreferences((startH - 1).coerceIn(0,23), 0, endH, 0), true) }) { Text("Start -1h") }
            OutlinedButton(onClick = { viewModel.setWakeWindow((startH + 1).coerceIn(0,23), 0, endH, 0); if (enabled) ReminderScheduler.scheduleMorning(context, app.primer.data.preferences.WakeWindowPreferences((startH + 1).coerceIn(0,23), 0, endH, 0), true) }) { Text("Start +1h") }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { viewModel.setWakeWindow(startH, 0, (endH - 1).coerceIn(0,23), 0); if (enabled) ReminderScheduler.scheduleMorning(context, app.primer.data.preferences.WakeWindowPreferences(startH, 0, (endH - 1).coerceIn(0,23), 0), true) }) { Text("End -1h") }
            OutlinedButton(onClick = { viewModel.setWakeWindow(startH, 0, (endH + 1).coerceIn(0,23), 0); if (enabled) ReminderScheduler.scheduleMorning(context, app.primer.data.preferences.WakeWindowPreferences(startH, 0, (endH + 1).coerceIn(0,23), 0), true) }) { Text("End +1h") }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { ReminderScheduler.scheduleMorning(context, app.primer.data.preferences.WakeWindowPreferences(startH, startM, endH, endM), enabled) }) { Text("Jadwalkan ulang pengingat") }

        Spacer(Modifier.height(24.dp))
        Text("Privacy & Data", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        if (!confirm) {
            Button(onClick = { confirm = true }) { Text("Hapus data lokal") }
        } else {
            Text("Yakin hapus semua routine & aktivitas lokal?", color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(8.dp))
            Button(onClick = { viewModel.clearLocalData(); ReminderScheduler.cancelMorning(context); confirm = false }) { Text("Ya, hapus sekarang") }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { confirm = false }) { Text("Batal") }
        }
        Spacer(Modifier.height(24.dp))
        Text("Smart wake detection/Usage Access (Phase 7) belum diaktifkan. Pengingat terjadwal ini opsional, tanpa Usage Access, dan tidak dijamin presisi oleh OS.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
