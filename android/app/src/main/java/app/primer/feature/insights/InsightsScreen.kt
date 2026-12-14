package app.primer.feature.insights

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.primer.data.preferences.WeeklyReflection

@Composable
fun InsightsScreen(viewModel: InsightsViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshDate() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "Insights",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            "Ringkasan sederhana dari aktivitas yang kamu catat. Tanpa prediksi atau penilaian.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(4.dp))

        if (!state.hasAnyData) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Belum ada data", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Selesaikan aktivitas di tab Today untuk melihat ringkasan di sini.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            StatCard(
                title = "Aktivitas selesai",
                value = state.totalCompleted.toString(),
                detail = "Total sepanjang waktu, semua hari.",
            )
            StatCard(
                title = "Hari dengan aktivitas selesai",
                value = state.daysWithCompletion.toString(),
                detail = "Jumlah hari berbeda yang punya minimal satu aktivitas selesai.",
            )
            StatCard(
                title = "Rasio ${state.windowDays} hari terakhir",
                value = state.windowRatePercent?.let { "$it%" } ?: "—",
                detail = "${state.windowCompleted} dari ${state.windowTotal} aktivitas selesai · ${state.windowSkipped} dilewati.",
            )
        }

        Spacer(Modifier.height(8.dp))
        Text(
            "Rasio dihitung sebagai aktivitas selesai dibagi aktivitas yang dijadwalkan pada rentang tersebut. " +
                "Aktivitas yang dilewati tetap dihitung di penyebut. Tidak ada interpretasi kesehatan atau AI.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        WeeklyReflectionCard(
            weekKey = state.weekKey,
            reflection = state.reflection,
            loaded = state.reflectionLoaded,
            onSave = viewModel::saveReflection,
        )

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun WeeklyReflectionCard(
    weekKey: String,
    reflection: WeeklyReflection,
    loaded: Boolean,
    onSave: (String, String, String?) -> Unit,
) {
    var easiest by rememberSaveable(weekKey) { mutableStateOf("") }
    var adjust by rememberSaveable(weekKey) { mutableStateOf("") }
    var realistic by rememberSaveable(weekKey) { mutableStateOf<String?>(null) }
    var seededWeek by rememberSaveable { mutableStateOf<String?>(null) }
    var savedNotice by remember { mutableStateOf(false) }

    LaunchedEffect(loaded, weekKey) {
        if (loaded && seededWeek != weekKey) {
            easiest = reflection.easiestToStart
            adjust = reflection.adjustNextWeek
            realistic = reflection.realistic
            seededWeek = weekKey
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Refleksi mingguan",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                "Opsional dan tidak memblokir aktivitas. Jawaban disimpan di perangkat.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = easiest,
                onValueChange = { easiest = it; savedNotice = false },
                label = { Text("Aktivitas apa yang paling mudah dimulai?") },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = adjust,
                onValueChange = { adjust = it; savedNotice = false },
                label = { Text("Apa yang ingin kamu sesuaikan minggu depan?") },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                "Apakah rutinitas ini realistis untuk jadwalmu?",
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RealisticChip("Ya", "YES", realistic) { realistic = it; savedNotice = false }
                RealisticChip("Sebagian", "SOME", realistic) { realistic = it; savedNotice = false }
                RealisticChip("Belum", "NO", realistic) { realistic = it; savedNotice = false }
            }
            Button(
                onClick = {
                    onSave(easiest, adjust, realistic)
                    savedNotice = true
                },
            ) { Text("Simpan refleksi") }
            if (savedNotice) {
                Text(
                    "Tersimpan di perangkat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun RealisticChip(
    label: String,
    value: String,
    selected: String?,
    onToggle: (String?) -> Unit,
) {
    val isSelected = selected == value
    FilterChip(
        selected = isSelected,
        onClick = { onToggle(if (isSelected) null else value) },
        label = { Text(label) },
    )
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    detail: String,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(4.dp))
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
