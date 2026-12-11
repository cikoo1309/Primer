package app.primer.feature.settings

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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun SettingsScreen(viewModel: SettingsViewModel) {
    val prefs = viewModel.reminderPreferences.collectAsStateWithLifecycle().value
    var confirm by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.Top,
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text("Data Primer disimpan lokal di perangkat ini. Belum ada akun/sinkronisasi cloud.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Spacer(Modifier.height(20.dp))
        Text("Reminder (fondasi Phase 6)", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        val enabled = prefs?.remindersEnabled ?: true
        Row {
            Text("Pengingat aktif", modifier = Modifier.weight(1f))
            Switch(checked = enabled, onCheckedChange = { viewModel.setRemindersEnabled(it) })
        }
        val ww = prefs?.wakeWindow
        val startH = ww?.startHour ?: 5
        val endH = ww?.endHour ?: 9
        Spacer(Modifier.height(8.dp))
        Text("Wake window: ${startH}:00 - ${endH}:00 (waktu lokal)", style = MaterialTheme.typography.bodyMedium)
        Text("Window ini dipakai sebagai batas evaluasi reminder; bukan jaminan alarm presisi.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { viewModel.setWakeWindow((startH - 1).coerceIn(0,23), 0, endH, 0) }) { Text("Start -1h") }
            OutlinedButton(onClick = { viewModel.setWakeWindow((startH + 1).coerceIn(0,23), 0, endH, 0) }) { Text("Start +1h") }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { viewModel.setWakeWindow(startH, 0, (endH - 1).coerceIn(0,23), 0) }) { Text("End -1h") }
            OutlinedButton(onClick = { viewModel.setWakeWindow(startH, 0, (endH + 1).coerceIn(0,23), 0) }) { Text("End +1h") }
        }

        Spacer(Modifier.height(24.dp))
        Text("Privacy & Data", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        if (!confirm) {
            Button(onClick = { confirm = true }) { Text("Hapus data lokal") }
        } else {
            Text("Yakin hapus semua routine & aktivitas lokal?", color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(8.dp))
            Button(onClick = { viewModel.clearLocalData(); confirm = false }) { Text("Ya, hapus sekarang") }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { confirm = false }) { Text("Batal") }
        }
        Spacer(Modifier.height(24.dp))
        Text("Pengiriman notifikasi/Usage Access (Phase 6/7) belum diaktifkan. Pengingat terjadwal akan tetap opsional & tanpa Usage Access.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
