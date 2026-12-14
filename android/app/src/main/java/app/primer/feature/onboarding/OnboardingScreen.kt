package app.primer.feature.onboarding

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

private fun hasNotificationPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

@Composable
fun OnboardingScreen(
    remindersEnabled: Boolean,
    onSaveWakeWindow: (Int, Int, Int, Int) -> Unit,
    onCreateStarterRoutine: () -> Unit,
    onEnableReminders: () -> Unit,
    onFinish: () -> Unit,
) {
    var stepIndex by rememberSaveable { mutableIntStateOf(0) }
    var startHour by rememberSaveable { mutableIntStateOf(5) }
    var endHour by rememberSaveable { mutableIntStateOf(9) }
    var starterCreated by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    var notificationsAllowed by remember { mutableStateOf(hasNotificationPermission(context)) }
    var permissionDenied by remember { mutableStateOf(false) }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationsAllowed = granted
        permissionDenied = !granted
        if (granted) onEnableReminders()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationsAllowed = hasNotificationPermission(context)
    }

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
        "Pengingat terjadwal bekerja tanpa Usage Access. Aktifkan pengingat sekarang (butuh izin notifikasi), lalu secara opsional beri Usage Access untuk sinyal tambahan saat layar aktif.",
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

            Text(
                text = titles[stepIndex],
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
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
                3 -> {
                    Text(
                        when {
                            remindersEnabled -> "Pengingat: aktif"
                            permissionDenied -> "Izin notifikasi ditolak. Pengingat tetap nonaktif; kamu bisa mengaktifkannya di Settings."
                            !notificationsAllowed -> "Pengingat: nonaktif. Izin notifikasi diperlukan agar pengingat bisa muncul."
                            else -> "Pengingat: nonaktif."
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = if (remindersEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsAllowed) {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onEnableReminders()
                            }
                        },
                        enabled = !remindersEnabled,
                    ) { Text(if (remindersEnabled) "Pengingat aktif" else "Aktifkan pengingat (disarankan)") }
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(onClick = {
                        context.startActivity(Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    }) { Text("Buka Akses Penggunaan (opsional)") }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Usage Access hanya dipakai untuk mengevaluasi sinyal layar aktif; tanpa itu jadwal fallback tetap bekerja.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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
