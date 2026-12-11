package app.primer.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen(onClearLocalData: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.Top,
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text("Data Primer disimpan lokal di perangkat ini. Belum ada akun/sinkronisasi cloud.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        Text("Privacy & Data", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        if (!confirm) {
            Button(onClick = { confirm = true }) { Text("Hapus data lokal") }
        } else {
            Text("Yakin hapus semua routine & aktivitas lokal?", color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(8.dp))
            Button(onClick = { onClearLocalData(); confirm = false }) { Text("Ya, hapus sekarang") }
            Spacer(Modifier.height(8.dp))
            Button(onClick = { confirm = false }) { Text("Batal") }
        }
        Spacer(Modifier.height(24.dp))
        Text("Notifikasi & deteksi layar (Phase 6/7) belum diaktifkan.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
