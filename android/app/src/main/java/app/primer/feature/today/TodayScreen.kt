package app.primer.feature.today

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.primer.data.local.entity.DailyActivityEntity
import app.primer.data.repository.DailyStatus
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import java.time.LocalTime

@Composable
fun TodayScreen(viewModel: TodayViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshDate() }
    var quickTitle by rememberSaveable { mutableStateOf("") }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val plan = state.plan
    val activities = plan?.activities.orEmpty()

    androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                greetingForLocalTime(LocalTime.now()),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                state.date.toString(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (state.totalCount > 0) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Progress", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        val targetProgress = (state.progressPercent / 100.0).coerceIn(0.0, 1.0).toFloat()
                        val progress by animateFloatAsState(
                            targetValue = targetProgress,
                            animationSpec = tween(durationMillis = 400),
                            label = "dailyProgress",
                        )
                        val progressDescription = "Progres harian ${state.progressPercent.roundToInt()} persen, " +
                            "${state.completedCount} dari ${state.totalCount} aktivitas selesai"
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentDescription = progressDescription },
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("${state.progressPercent.roundToInt()}% selesai (${state.completedCount}/${state.totalCount} aktivitas)", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Dihitung dari aktivitas hari ini.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (state.nextActivityTitle != null) {
                            Spacer(Modifier.height(8.dp))
                            Text("Aksi berikutnya: ${state.nextActivityTitle}", style = MaterialTheme.typography.bodyMedium)
                        } else if (state.totalCount > 0) {
                            Spacer(Modifier.height(8.dp))
                            Text("Semua aktivitas sudah ditangani.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        val recoveryTarget = activities.firstOrNull { it.id == state.recoveryActivityId }
        if (recoveryTarget != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Satu langkah kecil", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Belum apa-apa hari ini. Kalau mau, mulai dari satu aksi ini. Tidak apa-apa kalau belum sekarang.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            recoveryTarget.titleSnapshot,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { viewModel.setStatus(recoveryTarget, DailyStatus.IN_PROGRESS) }) {
                            Text("Mulai satu langkah")
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Tambah aktivitas cepat", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = quickTitle,
                        onValueChange = { quickTitle = it },
                        label = { Text("Aktivitas hari ini") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            viewModel.addQuickActivity(quickTitle)
                            quickTitle = ""
                        },
                        enabled = quickTitle.trim().isNotEmpty(),
                    ) { Text("Tambah") }
                }
            }
        }

        if (plan?.intention?.note?.isNotBlank() == true) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Niat hari ini", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(plan.intention.note, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }

        if (activities.isEmpty()) {
            item {
                Text(
                    "Belum ada aktivitas hari ini. Tambah aktivitas cepat atau simpan niat dari tab Plan.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            itemsIndexed(activities, key = { _, item: DailyActivityEntity -> item.id }) { index: Int, activity: DailyActivityEntity ->
                ActivityCard(
                    activity = activity,
                    canMoveUp = index > 0,
                    canMoveDown = index < activities.lastIndex,
                    onMoveUp = { viewModel.move(activity, -1) },
                    onMoveDown = { viewModel.move(activity, 1) },
                    onSave = { title, time, duration -> viewModel.updateDetails(activity, title, time, duration) },
                    onSetFirstAction = { viewModel.setFirstAction(activity) },
                    onSetStatus = { status: DailyStatus -> viewModel.setStatus(activity, status) },
                    onDelete = {
                        viewModel.delete(activity)
                        scope.launch {
                            val r = snackbarHostState.showSnackbar("Aktivitas dihapus", actionLabel = "Urungkan")
                            if (r == androidx.compose.material3.SnackbarResult.ActionPerformed) viewModel.undoDelete()
                        }
                    },
                )
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
    SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter))
    }
}
@Composable
private fun ActivityCard(
    activity: DailyActivityEntity,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onSave: (String, String, String) -> Unit,
    onSetFirstAction: () -> Unit,
    onSetStatus: (DailyStatus) -> Unit,
    onDelete: () -> Unit,
) {
    val status = DailyStatus.fromRaw(activity.status)
    var editing by androidx.compose.runtime.saveable.rememberSaveable(activity.id) { androidx.compose.runtime.mutableStateOf(false) }
    var draft by androidx.compose.runtime.saveable.rememberSaveable(activity.id, activity.titleSnapshot) { androidx.compose.runtime.mutableStateOf(activity.titleSnapshot) }
    var timeDraft by androidx.compose.runtime.saveable.rememberSaveable(activity.id, activity.scheduledLocalTime) { androidx.compose.runtime.mutableStateOf(activity.scheduledLocalTime.orEmpty()) }
    var durationDraft by androidx.compose.runtime.saveable.rememberSaveable(activity.id, activity.durationMinutes) { androidx.compose.runtime.mutableStateOf(activity.durationMinutes?.toString().orEmpty()) }
    val timeValid = timeDraft.isBlank() || app.primer.data.repository.isValidLocalTimeInput(timeDraft)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    if (editing) {
                        OutlinedTextField(value = draft, onValueChange = { draft = it }, label = { Text("Nama aktivitas") }, singleLine = true)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = timeDraft,
                                onValueChange = { timeDraft = it },
                                label = { Text("Waktu HH:mm") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                isError = !timeValid,
                                supportingText = { if (!timeValid) Text("Format HH:mm") },
                            )
                            OutlinedTextField(
                                value = durationDraft,
                                onValueChange = { durationDraft = it.filter { c -> c.isDigit() } },
                                label = { Text("Durasi menit") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                            )
                        }
                    } else {
                        Text(activity.titleSnapshot, style = MaterialTheme.typography.titleMedium)
                        val meta = listOfNotNull(
                            activity.scheduledLocalTime?.takeIf { it.isNotBlank() },
                            activity.durationMinutes?.let { "$it menit" },
                            if (activity.isFirstAction) "Aksi pertama" else null,
                        ).joinToString(" · ")
                        if (meta.isNotBlank()) Text(meta, style = MaterialTheme.typography.labelSmall, color = if (activity.isFirstAction) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(statusLabel(status), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (editing) {
                    TextButton(onClick = { if (timeValid) { onSave(draft, timeDraft, durationDraft); editing = false } }) { Text("Simpan") }
                    TextButton(onClick = { draft = activity.titleSnapshot; timeDraft = activity.scheduledLocalTime.orEmpty(); durationDraft = activity.durationMinutes?.toString().orEmpty(); editing = false }) { Text("Batal") }
                } else {
                    TextButton(onClick = { editing = true }) { Text("Ubah") }
                    TextButton(onClick = onDelete) { Text("Hapus") }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (status != DailyStatus.COMPLETED) {
                    Button(onClick = { onSetStatus(DailyStatus.COMPLETED) }) { Text("Selesai") }
                } else {
                    OutlinedButton(onClick = { onSetStatus(DailyStatus.PENDING) }) { Text("Batalkan selesai") }
                }
                if (status == DailyStatus.PENDING) {
                    OutlinedButton(onClick = { onSetStatus(DailyStatus.IN_PROGRESS) }) { Text("Mulai") }
                }
                if (status != DailyStatus.SKIPPED && status != DailyStatus.COMPLETED) {
                    TextButton(onClick = { onSetStatus(DailyStatus.SKIPPED) }) { Text("Lewati") }
                }
            }
            Row {
                TextButton(onClick = onMoveUp, enabled = canMoveUp) { Text("Naik") }
                TextButton(onClick = onMoveDown, enabled = canMoveDown) { Text("Turun") }
                if (!activity.isFirstAction) TextButton(onClick = onSetFirstAction) { Text("Jadikan pertama") }
            }
        }
    }
}

private fun statusLabel(status: DailyStatus): String = when (status) {
    DailyStatus.PENDING -> "Belum dimulai"
    DailyStatus.IN_PROGRESS -> "Sedang dikerjakan"
    DailyStatus.COMPLETED -> "Selesai"
    DailyStatus.SKIPPED -> "Dilewati"
}

/** Context-sensitive greeting. Uses local wall-clock time only for presentation. */
private fun greetingForLocalTime(time: LocalTime): String = when (time.hour) {
    in 5..10 -> "Selamat pagi"
    in 11..14 -> "Selamat siang"
    in 15..18 -> "Selamat sore"
    else -> "Selamat malam"
}
