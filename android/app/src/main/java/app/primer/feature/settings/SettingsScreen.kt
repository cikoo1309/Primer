package app.primer.feature.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.primer.data.preferences.WakeWindowPreferences
import app.primer.notification.ReminderChannels
import app.primer.notification.ReminderScheduler
import app.primer.notification.WakeDetection

private enum class NotificationPermissionAction { ENABLE_REMINDERS, TEST_NOTIFICATION }

private const val TEST_NOTIFICATION_ID = 2002

private fun hasPostNotificationsPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

@Composable
fun SettingsScreen(viewModel: SettingsViewModel) {
    val prefs = viewModel.reminderPreferences.collectAsStateWithLifecycle().value
    val context = LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    var notificationsAllowed by remember { mutableStateOf(ReminderChannels.areNotificationsAllowed(context)) }
    var pendingPermissionAction by remember { mutableStateOf<NotificationPermissionAction?>(null) }

    fun openNotificationSettings() {
        val i = Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        context.startActivity(i)
    }

    fun postTestNotification() {
        ReminderChannels.ensureCreated(context, prefs?.soundUri)
        val test = NotificationCompat.Builder(context, ReminderChannels.morningChannelId(prefs?.soundUri))
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Tes pengingat Primer")
            .setContentText("Ini hanya tes notifikasi.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(TEST_NOTIFICATION_ID, test)
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationsAllowed = granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
        val action = pendingPermissionAction
        pendingPermissionAction = null
        when (action) {
            NotificationPermissionAction.ENABLE_REMINDERS -> {
                viewModel.setRemindersEnabled(granted)
                if (granted) {
                    viewModel.reminderPreferences.value?.wakeWindow?.let { ww ->
                        ReminderScheduler.scheduleMorning(context, ww, true)
                    }
                } else {
                    ReminderScheduler.cancelAll(context)
                }
            }
            NotificationPermissionAction.TEST_NOTIFICATION -> if (granted) postTestNotification()
            null -> Unit
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.Top,
    ) {
        Text(
            "Settings",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(8.dp))
        Text("Data Primer disimpan lokal di perangkat ini. Belum ada akun/sinkronisasi cloud.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Spacer(Modifier.height(20.dp))
        Text(
            "Reminder",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(8.dp))
        val enabled = prefs?.remindersEnabled == true
        val ww = prefs?.wakeWindow
        val startH = ww?.startHour ?: 5
        val endH = ww?.endHour ?: 9
        val startM = ww?.startMinute ?: 0
        val endM = ww?.endMinute ?: 0
        val wakeWindow = WakeWindowPreferences(startH, startM, endH, endM)
        Row(
            modifier = Modifier.fillMaxWidth().toggleable(
                value = enabled,
                role = Role.Switch,
                onValueChange = { wantOn ->
                    if (!wantOn) {
                        viewModel.setRemindersEnabled(false)
                        ReminderScheduler.cancelAll(context)
                        return@toggleable
                    }
                    if (!hasPostNotificationsPermission(context)) {
                        pendingPermissionAction = NotificationPermissionAction.ENABLE_REMINDERS
                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else if (!ReminderChannels.areNotificationsAllowed(context)) {
                        openNotificationSettings()
                    } else {
                        viewModel.setRemindersEnabled(true)
                        ReminderScheduler.scheduleMorning(context, wakeWindow, true)
                    }
                },
            ),
        ) {
            Text("Pengingat aktif", modifier = Modifier.weight(1f))
            Switch(checked = enabled, onCheckedChange = null)
        }
        if (enabled && !notificationsAllowed) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Notifikasi diblokir oleh sistem. Pengingat tidak akan muncul sampai izin atau pengaturan notifikasi diaktifkan.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text("Wake window: %02d:%02d - %02d:%02d (waktu lokal)".format(startH, startM, endH, endM), style = MaterialTheme.typography.bodyMedium)
        Text("Window ini batas evaluasi (aturan Rust). Pengiriman OS bisa tidak presisi; jadwal tetap menjadi fallback.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                val newStart = (startH - 1).coerceIn(0, 23)
                viewModel.setWakeWindow(newStart, startM, endH, endM)
                if (enabled) ReminderScheduler.scheduleMorning(context, WakeWindowPreferences(newStart, startM, endH, endM), true)
            }) { Text("Start -1h") }
            OutlinedButton(onClick = {
                val newStart = (startH + 1).coerceIn(0, 23)
                viewModel.setWakeWindow(newStart, startM, endH, endM)
                if (enabled) ReminderScheduler.scheduleMorning(context, WakeWindowPreferences(newStart, startM, endH, endM), true)
            }) { Text("Start +1h") }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                val newEnd = (endH - 1).coerceIn(0, 23)
                viewModel.setWakeWindow(startH, startM, newEnd, endM)
                if (enabled) ReminderScheduler.scheduleMorning(context, WakeWindowPreferences(startH, startM, newEnd, endM), true)
            }) { Text("End -1h") }
            OutlinedButton(onClick = {
                val newEnd = (endH + 1).coerceIn(0, 23)
                viewModel.setWakeWindow(startH, startM, newEnd, endM)
                if (enabled) ReminderScheduler.scheduleMorning(context, WakeWindowPreferences(startH, startM, newEnd, endM), true)
            }) { Text("End +1h") }
        }
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { ReminderScheduler.scheduleMorning(context, wakeWindow, enabled) }) { Text("Jadwalkan ulang") }
            OutlinedButton(onClick = { openNotificationSettings() }) { Text("Pengaturan notifikasi") }
        }
        Spacer(Modifier.height(8.dp))
        val followUps = prefs?.followUpsEnabled == true
        Row(
            modifier = Modifier.fillMaxWidth().toggleable(
                value = followUps,
                role = Role.Switch,
                onValueChange = { viewModel.setFollowUpsEnabled(it) },
            ),
        ) {
            Text("Follow-up terbatas (maks 2)", modifier = Modifier.weight(1f))
            Switch(checked = followUps, onCheckedChange = null)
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
                ReminderChannels.updateForSound(context, soundUri, newUri)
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
                OutlinedButton(onClick = { viewModel.setSoundUri(null); ReminderChannels.updateForSound(context, soundUri, null) }) { Text("Suara default") }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                if (!hasPostNotificationsPermission(context)) {
                    pendingPermissionAction = NotificationPermissionAction.TEST_NOTIFICATION
                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else if (!ReminderChannels.areNotificationsAllowed(context)) {
                    openNotificationSettings()
                } else {
                    postTestNotification()
                }
            }) { Text("Tes notifikasi") }
            // The manifest only requests SCHEDULE_EXACT_ALARM up to Android 12L, so this
            // user-action entry point is only meaningful there. Newer versions use the
            // inexact fallback by design.
            if (Build.VERSION.SDK_INT in Build.VERSION_CODES.S..Build.VERSION_CODES.S_V2) {
                OutlinedButton(onClick = {
                    val i = Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                    context.startActivity(i)
                }) { Text("Izin alarm presisi") }
            }
        }

        Spacer(Modifier.height(24.dp))
        Text(
            "Smart wake detection",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(8.dp))
        val smartWake = prefs?.smartWakeEnabled == true
        Row(
            modifier = Modifier.fillMaxWidth().toggleable(
                value = smartWake,
                role = Role.Switch,
                onValueChange = { viewModel.setSmartWakeEnabled(it) },
            ),
        ) {
            Text("Deteksi saat layar aktif", modifier = Modifier.weight(1f))
            Switch(checked = smartWake, onCheckedChange = null)
        }
        Text(
            "Saat aktif, Primer mengevaluasi pengingat ketika layar menyala atau kunci dibuka selama proses aplikasi berjalan. Hanya sinyal waktu/tipe yang dipakai; isi atau nama aplikasi lain tidak dibaca.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        var usageAccess by remember { mutableStateOf(WakeDetection.hasUsageAccess(context)) }
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
            usageAccess = WakeDetection.hasUsageAccess(context)
            notificationsAllowed = ReminderChannels.areNotificationsAllowed(context)
        }
        Text(
            if (usageAccess) "Usage Access: aktif - dipakai hanya untuk rekonsiliasi sinyal interaktif saat proses mulai." else "Usage Access: nonaktif (opsional). Tanpa ini, deteksi tetap jalan saat proses aktif; rekonsiliasi saat proses mulai dilewati.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = {
            context.startActivity(Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }) { Text(if (usageAccess) "Kelola Akses Penggunaan" else "Buka Akses Penggunaan (opsional)") }
        Text(
            "Pengingat terjadwal tetap berjalan independen dari smart wake detection.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(24.dp))
        Text(
            "Privacy & Data",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(8.dp))
        if (!confirm) {
            Button(onClick = { confirm = true }) { Text("Hapus data lokal") }
        } else {
            Text(
                "Yakin hapus semua data lokal? Routine, aktivitas, refleksi mingguan, dan pengaturan akan dihapus, lalu aplikasi kembali ke onboarding.",
                color = MaterialTheme.colorScheme.error,
            )
            Spacer(Modifier.height(8.dp))
            Button(onClick = {
                viewModel.clearLocalData()
                ReminderScheduler.cancelAll(context)
                NotificationManagerCompat.from(context).cancelAll()
                confirm = false
            }) { Text("Ya, hapus sekarang") }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { confirm = false }) { Text("Batal") }
        }
    }
}
