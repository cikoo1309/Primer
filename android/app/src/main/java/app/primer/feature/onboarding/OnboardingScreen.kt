package app.primer.feature.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun OnboardingScreen(
    onSaveWakeWindow: (Int, Int, Int, Int) -> Unit,
    onCreateStarterRoutine: () -> Unit,
    onFinish: () -> Unit,
) {
    var stepIndex by rememberSaveable { mutableIntStateOf(0) }
    var startHour by rememberSaveable { mutableIntStateOf(5) }
    var endHour by rememberSaveable { mutableIntStateOf(9) }
    var starterCreated by rememberSaveable { mutableStateOf(false) }

    val titles = listOf(
        "Welcome to Primer",
        "Atur wake window",
        "Routine awal (opsional)",
        "Privasi & izin",
    )
    val bodies = listOf(
        "Primer membantu menghubungkan niat yang kamu pilih dengan aksi kecil yang realistis. Tanpa akun, data tetap di perangkat.",
        "Wake window adalah rentang waktu lokal saat Primer boleh mengingatkan aksi pertamamu. Ini bukan deteksi bangun tidur yang pasti, hanya sinyal bantu + jadwal fallback.",
        "Kamu bisa mulai dari routine pagi sederhana. Bisa diubah atau dilewati.",
        "Pengingat terjadwal tetap bisa jalan tanpa Usage Access. Izin notifikasi/Usage Access (opsional) akan dijelaskan sebelum diminta saat fitur reminder Phase 6/7 diaktifkan.",
    )
    val isLastStep = stepIndex == titles.lastIndex

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onFinish) { Text("Skip") }
            }

            Spacer(modifier = Modifier.weight(1f))

            Text(text = titles[stepIndex], style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
            Spacer(modifier = Modifier.height(16.dp))
            Text(text = bodies[stepIndex], style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(16.dp))

            when (stepIndex) {
                1 -> {
                    Text("Mulai: ${startHour}:00", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { startHour = (startHour - 1).coerceIn(0, 23) }) { Text("-1 jam") }
                        OutlinedButton(onClick = { startHour = (startHour + 1).coerceIn(0, 23) }) { Text("+1 jam") }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Selesai: ${endHour}:00", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { endHour = (endHour - 1).coerceIn(0, 23) }) { Text("-1 jam") }
                        OutlinedButton(onClick = { endHour = (endHour + 1).coerceIn(0, 23) }) { Text("+1 jam") }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Disimpan saat lanjut.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                2 -> {
                    if (starterCreated) {
                        Text("Routine awal sudah dibuat. Kamu bisa ubah di tab Plan.", color = MaterialTheme.colorScheme.primary)
                    } else {
                        Button(onClick = { onCreateStarterRoutine(); starterCreated = true }) { Text("Buat routine pagi contoh") }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (stepIndex > 0) {
                    OutlinedButton(onClick = { stepIndex -= 1 }, modifier = Modifier.weight(1f)) { Text("Back") }
                }
                Button(
                    onClick = {
                        if (stepIndex == 1) onSaveWakeWindow(startHour, 0, endHour, 0)
                        if (isLastStep) onFinish() else stepIndex += 1
                    },
                    modifier = Modifier.weight(1f),
                ) { Text(if (isLastStep) "Open Primer" else "Next") }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(text = "${stepIndex + 1} of ${titles.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
