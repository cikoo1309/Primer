package app.primer.feature.plan

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.primer.data.local.entity.RoutineEntity
import app.primer.data.local.entity.RoutineStepEntity
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlanScreen(viewModel: PlanViewModel) {
    val routines by viewModel.routines.collectAsStateWithLifecycle()
    val selectedRoutineId by viewModel.selectedRoutineIdState.collectAsStateWithLifecycle()
    val selectedSteps by viewModel.selectedRoutineSteps.collectAsStateWithLifecycle()
    val targetDate by viewModel.targetDateState.collectAsStateWithLifecycle()
    val plan by viewModel.planForTargetDate.collectAsStateWithLifecycle()

    var routineName by rememberSaveable { mutableStateOf("") }
    var routineCategory by rememberSaveable { mutableStateOf("") }
    var routineDays by rememberSaveable { mutableStateOf("") }
    var stepTitle by rememberSaveable { mutableStateOf("") }
    var stepIsFirst by rememberSaveable { mutableStateOf(false) }
    var stepTime by rememberSaveable { mutableStateOf("") }
    var stepDuration by rememberSaveable { mutableStateOf("") }
    var intentionNote by rememberSaveable { mutableStateOf("") }
    var tomorrowActivityTitle by rememberSaveable { mutableStateOf("") }
    var tomorrowActivities by rememberSaveable { mutableStateOf(listOf<String>()) }
    var firstActionIndex by rememberSaveable { mutableStateOf(0) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                "Plan",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                "Bangun rutinitas dan niat besok. Semua data tetap di perangkat ini.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item {
            SectionCard(title = "Routines") {
                OutlinedTextField(
                    value = routineName,
                    onValueChange = { routineName = it },
                    label = { Text("Nama routine") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = routineCategory,
                    onValueChange = { routineCategory = it },
                    label = { Text("Kategori (opsional, mis. Pagi/Belajar)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = routineDays,
                    onValueChange = { routineDays = it },
                    label = { Text("Hari aktif (opsional, mis. MON,TUE,WED)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        viewModel.createRoutine(routineName, routineCategory, routineDays)
                        routineName = ""
                        routineCategory = ""
                        routineDays = ""
                    },
                    enabled = routineName.trim().isNotEmpty(),
                ) { Text("Tambah routine") }
                if (routines.isEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("Belum ada routine.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        items(routines, key = { it.id }) { routine ->
            val selected = routine.id == selectedRoutineId
            RoutineCard(
                routine = routine,
                selected = selected,
                onSelect = { viewModel.selectRoutine(if (selected) null else routine.id) },
                onRename = { name, category, days -> viewModel.renameRoutine(routine, name, category, days) },
                onToggleActive = { active -> viewModel.setRoutineActive(routine, active) },
                onDelete = { viewModel.deleteRoutine(routine) },
            )
        }

        if (selectedRoutineId != null) {
            item {
                SectionCard(title = "Langkah routine") {
                    OutlinedTextField(
                        value = stepTitle,
                        onValueChange = { stepTitle = it },
                        label = { Text("Langkah / aktivitas") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = stepTime,
                            onValueChange = { stepTime = it },
                            label = { Text("Waktu (HH:mm, opsional)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            isError = stepTime.isNotBlank() && !app.primer.data.repository.isValidLocalTimeInput(stepTime),
                            supportingText = {
                                if (stepTime.isNotBlank() && !app.primer.data.repository.isValidLocalTimeInput(stepTime)) Text("Format HH:mm (00:00-23:59)")
                            },
                        )
                        OutlinedTextField(
                            value = stepDuration,
                            onValueChange = { stepDuration = it.filter { c -> c.isDigit() } },
                            label = { Text("Durasi menit") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { stepIsFirst = !stepIsFirst }) {
                            Text(if (stepIsFirst) "Aksi pertama: Ya" else "Aksi pertama: Tidak")
                        }
                        Spacer(Modifier.weight(1f))
                        val timeValid = stepTime.isBlank() || app.primer.data.repository.isValidLocalTimeInput(stepTime)
                        Button(
                            onClick = {
                                val id = selectedRoutineId ?: return@Button
                                viewModel.addStep(id, stepTitle, stepIsFirst, stepTime, stepDuration)
                                stepTitle = ""
                                stepIsFirst = false
                                stepTime = ""
                                stepDuration = ""
                            },
                            enabled = stepTitle.trim().isNotEmpty() && timeValid,
                        ) { Text("Tambah langkah") }
                    }
                    if (selectedSteps.isEmpty()) {
                        Text("Belum ada langkah.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        selectedSteps.forEachIndexed { index, step ->
                            StepRow(
                                step = step,
                                canMoveUp = index > 0,
                                canMoveDown = index < selectedSteps.lastIndex,
                                onMoveUp = { viewModel.moveStep(step, -1) },
                                onMoveDown = { viewModel.moveStep(step, 1) },
                                onSave = { title, time, duration -> viewModel.updateStepDetails(step, title, time, duration) },
                                onSetFirst = { viewModel.setFirstAction(step.routineId, step.id) },
                                onDelete = { viewModel.deleteStep(step) },
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                viewModel.prefillFromSelectedRoutine { titles -> tomorrowActivities = titles; if (firstActionIndex !in titles.indices) firstActionIndex = 0 }
                            }) { Text("Prefill judul") }
                            OutlinedButton(onClick = { viewModel.saveFromRoutine(intentionNote) }) { Text("Simpan dari routine") }
                        }
                        Text("“Simpan dari routine” menyalin waktu/durasi/aksi pertama dari langkah (snapshot; edit template tidak mengubah rencana tersimpan).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        item {
            SectionCard(title = "Niat (tanggal target)") {
                val targetDateKey = targetDate.toString()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Tanggal: $targetDateKey", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(onClick = { viewModel.setTargetDate(java.time.LocalDate.now()) }) { Text("Hari ini") }
                    OutlinedButton(onClick = { viewModel.setTargetDate(java.time.LocalDate.now().plusDays(1)) }) { Text("Besok") }
                }
                Spacer(Modifier.height(8.dp))
                val existing = plan
                if (existing?.intention != null) {
                    Text(
                        "Tersimpan untuk $targetDateKey (${existing.activities.size} aktivitas). Menyimpan lagi akan mengganti rencana tanggal ini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = {
                        intentionNote = existing.intention.note.orEmpty()
                        val sorted = existing.activities.sortedBy { it.position }
                        tomorrowActivities = sorted.map { it.titleSnapshot }
                        val idx = sorted.indexOfFirst { it.isFirstAction }
                        firstActionIndex = if (idx >= 0) idx else 0
                    }) { Text("Muat rencana tersimpan") }
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedTextField(
                    value = intentionNote,
                    onValueChange = { intentionNote = it },
                    label = { Text("Catatan niat (opsional)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = tomorrowActivityTitle,
                    onValueChange = { tomorrowActivityTitle = it },
                    label = { Text("Aktivitas rencana") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            val trimmed = tomorrowActivityTitle.trim()
                            if (trimmed.isNotEmpty()) {
                                tomorrowActivities = tomorrowActivities + trimmed
                                if (tomorrowActivities.size == 1) firstActionIndex = 0
                                tomorrowActivityTitle = ""
                            }
                        },
                        enabled = tomorrowActivityTitle.trim().isNotEmpty(),
                    ) { Text("Tambah ke daftar") }
                    Button(
                        onClick = { viewModel.saveIntention(intentionNote, tomorrowActivities, firstActionIndex) },
                        enabled = intentionNote.trim().isNotEmpty() || tomorrowActivities.isNotEmpty(),
                    ) { Text("Simpan niat") }
                    TextButton(onClick = { intentionNote = ""; tomorrowActivities = emptyList(); tomorrowActivityTitle = ""; firstActionIndex = 0 }) { Text("Reset form") }
                    TextButton(onClick = { viewModel.clearPlanForTargetDate(); intentionNote = ""; tomorrowActivities = emptyList(); tomorrowActivityTitle = ""; firstActionIndex = 0 }) { Text("Hapus rencana tanggal ini") }
                }
                if (tomorrowActivities.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    tomorrowActivities.forEachIndexed { index, title ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${index + 1}. $title")
                                if (index == firstActionIndex) {
                                    Text("Aksi pertama", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            if (index != firstActionIndex) {
                                TextButton(onClick = { firstActionIndex = index }) { Text("Jadikan pertama") }
                            }
                            TextButton(onClick = {
                                val updated = tomorrowActivities.toMutableList().also { it.removeAt(index) }
                                tomorrowActivities = updated
                                when {
                                    updated.isEmpty() -> firstActionIndex = 0
                                    firstActionIndex == index -> firstActionIndex = 0
                                    firstActionIndex > index -> firstActionIndex -= 1
                                }
                            }) { Text("Hapus") }
                        }
                    }
                } else {
                    Spacer(Modifier.height(8.dp))
                    Text("Belum ada aktivitas besok.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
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
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun RoutineCard(
    routine: RoutineEntity,
    selected: Boolean,
    onSelect: () -> Unit,
    onRename: (String, String?, String?) -> Unit,
    onToggleActive: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    var editing by rememberSaveable(routine.id) { mutableStateOf(false) }
    var draft by rememberSaveable(routine.id, routine.name) { mutableStateOf(routine.name) }
    var categoryDraft by rememberSaveable(routine.id, routine.category) { mutableStateOf(routine.category.orEmpty()) }
    var daysDraft by rememberSaveable(routine.id, routine.activeDaysCsv) { mutableStateOf(routine.activeDaysCsv.orEmpty()) }
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    if (editing) {
                        OutlinedTextField(value = draft, onValueChange = { draft = it }, label = { Text("Nama routine") }, singleLine = true)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = categoryDraft, onValueChange = { categoryDraft = it }, label = { Text("Kategori (opsional)") }, singleLine = true)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = daysDraft, onValueChange = { daysDraft = it }, label = { Text("Hari aktif (opsional, MON,TUE)") }, singleLine = true)
                    } else {
                        Text(routine.name, style = MaterialTheme.typography.titleMedium)
                        val status = if (routine.isActive) "Aktif" else "Nonaktif"
                        val meta = listOfNotNull(routine.category?.takeIf { it.isNotBlank() }, routine.activeDaysCsv?.takeIf { it.isNotBlank() }, status, if (selected) "Dipilih — kelola langkah di bawah" else "Ketuk untuk kelola langkah").joinToString(" · ")
                        Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (editing) {
                    TextButton(onClick = { onRename(draft, categoryDraft, daysDraft); editing = false }) { Text("Simpan") }
                    TextButton(onClick = { draft = routine.name; categoryDraft = routine.category.orEmpty(); daysDraft = routine.activeDaysCsv.orEmpty(); editing = false }) { Text("Batal") }
                } else {
                    TextButton(onClick = { onToggleActive(!routine.isActive) }) { Text(if (routine.isActive) "Nonaktifkan" else "Aktifkan") }
                    TextButton(onClick = { editing = true }) { Text("Ubah") }
                    TextButton(onClick = onDelete) { Text("Hapus") }
                }
            }
        }
    }
}

@Composable
private fun StepRow(
    step: RoutineStepEntity,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onSave: (String, String, String) -> Unit,
    onSetFirst: () -> Unit,
    onDelete: () -> Unit,
) {
    var editing by rememberSaveable(step.id) { mutableStateOf(false) }
    var draft by rememberSaveable(step.id, step.title) { mutableStateOf(step.title) }
    var timeDraft by rememberSaveable(step.id, step.preferredLocalTime) { mutableStateOf(step.preferredLocalTime.orEmpty()) }
    var durationDraft by rememberSaveable(step.id, step.durationMinutes) { mutableStateOf(step.durationMinutes?.toString().orEmpty()) }
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                if (editing) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(value = draft, onValueChange = { draft = it }, label = { Text("Nama langkah") }, singleLine = true)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = timeDraft, onValueChange = { timeDraft = it }, label = { Text("Waktu HH:mm") }, modifier = Modifier.weight(1f), singleLine = true)
                            OutlinedTextField(value = durationDraft, onValueChange = { durationDraft = it.filter { c -> c.isDigit() } }, label = { Text("Durasi menit") }, modifier = Modifier.weight(1f), singleLine = true)
                        }
                    }
                } else {
                    Text(step.title, style = MaterialTheme.typography.bodyLarge)
                    val meta = listOfNotNull(
                        step.preferredLocalTime?.takeIf { it.isNotBlank() },
                        step.durationMinutes?.let { "$it menit" },
                        if (step.isFirstAction) "Aksi pertama" else null,
                    ).joinToString(" · ")
                    if (meta.isNotBlank()) Text(meta, style = MaterialTheme.typography.labelSmall, color = if (step.isFirstAction) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (editing) {
                TextButton(onClick = { onSave(draft, timeDraft, durationDraft); editing = false }) { Text("Simpan") }
                TextButton(onClick = { draft = step.title; timeDraft = step.preferredLocalTime.orEmpty(); durationDraft = step.durationMinutes?.toString().orEmpty(); editing = false }) { Text("Batal") }
            } else {
                TextButton(onClick = { editing = true }) { Text("Ubah") }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onMoveUp, enabled = canMoveUp) { Text("Naik") }
            TextButton(onClick = onMoveDown, enabled = canMoveDown) { Text("Turun") }
            if (!step.isFirstAction) TextButton(onClick = onSetFirst) { Text("Jadikan pertama") }
            TextButton(onClick = onDelete) { Text("Hapus") }
        }
    }
}
