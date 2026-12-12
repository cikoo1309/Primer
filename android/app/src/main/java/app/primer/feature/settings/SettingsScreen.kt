package app.primer.feature.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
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
import app.primer.notification.ReminderChannels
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { ReminderScheduler.scheduleMorning(context, app.primer.data.preferences.WakeWindowPreferences(startH, startM, endH, endM), enabled) }) { Text("Jadwalkan ulang") }
            OutlinedButton(onClick = {
                val i = Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
                context.startActivity(i)
            }) { Text("Pengaturan notifikasi") }
            OutlinedButton(onClick = {
                context.startActivity(Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }) { Text("Akses penggunaan (opsional)") }
        }
        val usageAccess = app.primer.notification.WakeDetection.hasUsageAccess(context)
        Text(
            if (usageAccess) "Usage Access: aktif (hanya cek sinyal interaktif; tidak membaca konten/nama aplikasi lain)." else "Usage Access: nonaktif. Smart wake detection opsional; pengingat terjadwal tetap jalan.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        val followUps = prefs?.followUpsEnabled ?: false
        Row {
            Text("Follow-up terbatas (maks 2)", modifier = Modifier.weight(1f))
            Switch(checked = followUps, onCheckedChange = { viewModel.setFollowUpsEnabled(it) })
        }
        Spacer(Modifier.height(8.dp))
        val soundUri = prefs?.soundUri
        val soundLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val picked = if (Build.VERSION.SDK_INT >= 33) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            if (result.resultCode == android.app.Activity.RESULT_OK) {
                val newUri = picked?.toString()
                viewModel.setSoundUri(newUri)
                ReminderChannels.recreateForSound(context, newUri)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                    putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                    putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, soundUri?.let { Uri.parse(it) })
                    putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Pilih suara pengingat")
                }
                soundLauncher.launch(intent)
            }) { Text(if (soundUri == null) "Pilih suara" else "Ganti suara") }
            if (soundUri != null) {
                OutlinedButton(onClick = { viewModel.setSoundUri(null); ReminderChannels.recreateForSound(context, null) }) { Text("Suara default") }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                ReminderChannels.ensureCreated(context)
                val nm = androidx.core.app.NotificationManagerCompat.from(context)
                val granted = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                if (!granted) { notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS); return@OutlinedButton }
                val test = androidx.core.app.NotificationCompat.Builder(context, ReminderChannels.MORNING_ID)
                    .setSmallIcon(android.R.drawable.ic_popup_reminder)
                    .setContentTitle("Tes pengingat Primer")
                    .setContentText("Ini hanya tes notifikasi.")
                    .setPriority(androidx.core.app.NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .build()
                nm.notify(2002, test)
            }) { Text("Tes notifikasi") }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                OutlinedButton(onClick = {
                    val i = Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                    context.startActivity(i)
                }) { Text("Izin alarm presisi") }
            }
        }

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
