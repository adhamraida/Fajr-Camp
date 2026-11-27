package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.logic.CampLogic
import com.example.data.model.CampStats
import com.example.data.model.Family
import com.example.data.model.Project
import com.example.data.model.ProjectEntry
import com.example.data.model.RoundSummary
import com.example.ui.theme.DangerRed
import com.example.ui.theme.FajrAmber
import com.example.ui.theme.FajrAmberContainer
import com.example.ui.theme.FajrBand
import com.example.ui.theme.FajrOnAmberContainer
import com.example.ui.theme.FajrPrimary
import com.example.ui.theme.FajrPrimaryContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun ProjectsScreen(
    projects: List<Project>,
    entries: List<ProjectEntry>,
    roundSummaries: List<RoundSummary>,
    campStats: CampStats,
    isAdmin: Boolean,
    onOpenMenu: () -> Unit,
    onProjectClick: (Project) -> Unit,
    onNewProjectClick: () -> Unit
) {
    var selectedRound by remember { mutableStateOf<Int?>(null) }
    val entriesByProject = remember(entries) { entries.groupBy { it.projectId } }

    val activeRoundSummary = remember(roundSummaries, selectedRound) {
        if (selectedRound != null) {
            roundSummaries.firstOrNull { it.roundNumber == selectedRound }
        } else {
            roundSummaries.firstOrNull()
        }
    }

    val displayedProjects = remember(projects, selectedRound) {
        val sorted = projects.sortedByDescending { it.date }
        if (selectedRound == null) sorted else sorted.filter { it.roundNumber == selectedRound }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (isAdmin) {
                FloatingActionButton(
                    onClick = onNewProjectClick,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("new_project_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "مشروع جديد")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            Surface(color = FajrBand, modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            top = innerPadding.calculateTopPadding() + 10.dp,
                            start = 16.dp,
                            end = 16.dp,
                            bottom = 14.dp
                        )
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "المشاريع والدورات",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = "${projects.size} مشروع · ${roundSummaries.size} دورات توزيع",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.82f)
                        )
                    }
                    IconButton(onClick = onOpenMenu) {
                        Icon(Icons.Rounded.Menu, contentDescription = "القائمة", tint = Color.White)
                    }
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // Current Round Completion Card
                if (activeRoundSummary != null) {
                    item {
                        RoundProgressCard(summary = activeRoundSummary)
                    }
                }

                // Round Filter Chips
                if (roundSummaries.isNotEmpty()) {
                    item {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            FilterChip(
                                selected = selectedRound == null,
                                onClick = { selectedRound = null },
                                label = { Text("كل الدورات (${projects.size})") }
                            )
                            roundSummaries.forEach { rs ->
                                FilterChip(
                                    selected = selectedRound == rs.roundNumber,
                                    onClick = {
                                        selectedRound = if (selectedRound == rs.roundNumber) null else rs.roundNumber
                                    },
                                    label = { Text("${rs.cycleName} (${rs.completionPercent}%)") }
                                )
                            }
                        }
                    }
                }

                // Mini Camp Coverage Summary
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp, horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            MiniStat("نسبة التغطية", "${campStats.coveragePercent}%", FajrPrimary)
                            MiniStat("أسر استفادت", "${campStats.liveFamilies}/${campStats.totalFamilies}", SuccessGreen)
                            MiniStat("لم تستفد", campStats.neverBenefited.toString(), FajrAmber)
                            MiniStat("تم التسليم", campStats.deliveredCount.toString(), FajrPrimary)
                        }
                    }
                }

                if (displayedProjects.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("لا توجد مشاريع في هذه الدورة", fontWeight = FontWeight.Bold)
                                Text(
                                    "أضف مشروعاً (طرود، كوبونات، مساعدات...) ثم رشّح له الأسماء.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (isAdmin) {
                                    Button(onClick = onNewProjectClick) {
                                        Icon(Icons.Rounded.Add, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("إنشاء مشروع جديد")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(displayedProjects, key = { it.docId }) { project ->
                        val pEntries = entriesByProject[project.docId].orEmpty()
                        ProjectCard(
                            project = project,
                            assignedCount = pEntries.size,
                            deliveredCount = pEntries.count { it.got },
                            onClick = { onProjectClick(project) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoundProgressCard(summary: RoundSummary) {
    val pct = summary.completionPercent
    val remaining = (summary.totalAssigned - summary.deliveredCount).coerceAtLeast(0)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.TrackChanges, contentDescription = null, tint = FajrPrimary)
                    Column {
                        Text(
                            text = "نسبة الإنجاز في ${summary.cycleName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${summary.projectsCount} مشاريع · الدورة رقم ${summary.roundNumber}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    color = if (pct == 100) SuccessGreenContainer else FajrPrimaryContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (pct == 100) SuccessGreen else FajrPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { (pct / 100f).coerceIn(0f, 1f) },
                color = if (pct == 100) SuccessGreen else FajrPrimary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(6.dp))
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "تم التسليم: ${summary.deliveredCount}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = SuccessGreen
                )
                Text(
                    text = "المتبقي: $remaining",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (remaining > 0) FajrAmber else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "الإجمالي: ${summary.totalAssigned}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ProjectCard(
    project: Project,
    assignedCount: Int,
    deliveredCount: Int,
    onClick: () -> Unit
) {
    val denom = assignedCount.takeIf { it > 0 } ?: project.k.coerceAtLeast(1)
    val pct = if (assignedCount > 0) ((deliveredCount * 100.0) / denom).toInt().coerceIn(0, 100) else 0

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("project_card_${project.docId}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = project.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = FajrAmberContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = project.cycleName.ifBlank { "الدورة ${project.roundNumber}" },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = FajrOnAmberContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = CampLogic.formatDisplayDate(project.date),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (project.type.isNotBlank()) {
                    Surface(color = FajrPrimaryContainer, shape = RoundedCornerShape(7.dp)) {
                        Text(
                            text = project.type,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = FajrPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "المستفيدون: $assignedCount" + if (project.k > 0) " من ${project.k}" else "",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                LinearProgressIndicator(
                    progress = { (pct / 100f).coerceIn(0f, 1f) },
                    color = if (pct == 100) SuccessGreen else FajrPrimary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
                Text(
                    text = "$deliveredCount / $assignedCount ($pct%)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (pct == 100) SuccessGreen else FajrPrimary
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProjectFormDialog(
    initialProject: Project?,
    families: List<Family>,
    suggestedNextRound: Int,
    isBusy: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (Project, Boolean, Boolean) -> Unit
) {
    val isNew = initialProject == null
    var name by remember { mutableStateOf(initialProject?.name.orEmpty()) }
    var date by remember { mutableStateOf(initialProject?.date ?: CampLogic.todayIso()) }
    var type by remember { mutableStateOf(initialProject?.type ?: "طرود غذائية") }
    var kText by remember { mutableStateOf(initialProject?.k?.takeIf { it > 0 }?.toString().orEmpty()) }
    var roundText by remember { mutableStateOf((initialProject?.roundNumber ?: suggestedNextRound).toString()) }
    var cycleName by remember { mutableStateOf(initialProject?.cycleName ?: "الدورة $suggestedNextRound") }
    var mode by remember { mutableStateOf(initialProject?.mode ?: "prio") }
    var note by remember { mutableStateOf(initialProject?.note.orEmpty()) }
    val selectedTargets = remember {
        mutableStateListOf<String>().apply { addAll(initialProject?.tg.orEmpty()) }
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val targetOptions = remember(families, initialProject) {
        CampLogic.targetOptions(families, initialProject?.tg.orEmpty())
    }

    fun buildValidatedProject(): Project? {
        val cleanName = name.trim()
        val cleanDate = CampLogic.parseDateInput(date)
        if (cleanName.isBlank()) {
            errorText = "اكتب اسم المشروع أولاً"
            return null
        }
        if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(cleanDate)) {
            errorText = "اختر تاريخ المشروع بصيغة YYYY-MM-DD"
            return null
        }
        errorText = null
        val roundNum = CampLogic.digitsOnly(roundText).toIntOrNull()?.coerceIn(1, 10000) ?: 1
        val kVal = CampLogic.digitsOnly(kText).toIntOrNull()?.coerceIn(0, 100000) ?: 0
        return Project(
            docId = initialProject?.docId.orEmpty(),
            name = cleanName,
            date = cleanDate,
            type = type.trim(),
            k = kVal,
            roundNumber = roundNum,
            cycleName = cycleName.trim().ifBlank { "الدورة $roundNum" },
            note = note.trim(),
            tg = selectedTargets.toList(),
            mode = mode,
            totalBeneficiaries = initialProject?.totalBeneficiaries ?: 0,
            deliveredCount = initialProject?.deliveredCount ?: 0,
            schemaVersion = maxOf(initialProject?.schemaVersion ?: 2, 2),
            customFields = initialProject?.customFields.orEmpty()
        )
    }

    Dialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = { Text(if (isNew) "مشروع توزيع جديد" else "تعديل المشروع", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss, enabled = !isBusy) {
                            Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = {
                                buildValidatedProject()?.let { onSave(it, isNew, isNew) }
                            },
                            enabled = !isBusy,
                            modifier = Modifier.testTag("top_save_project_button")
                        ) {
                            Text(
                                text = if (isNew) "التالي: ترشيح" else "حفظ",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                )
            },
            bottomBar = {
                Surface(
                    shadowElevation = 8.dp,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isNew) {
                            OutlinedButton(
                                onClick = { buildValidatedProject()?.let { onSave(it, true, false) } },
                                enabled = !isBusy,
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("save_project_button")
                            ) {
                                Text("حفظ فقط", maxLines = 1)
                            }
                            Button(
                                onClick = { buildValidatedProject()?.let { onSave(it, true, true) } },
                                enabled = !isBusy,
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .weight(1.35f)
                                    .height(48.dp)
                                    .testTag("save_and_nominate_button")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(Icons.Rounded.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("حفظ وترشيح", fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = onDismiss,
                                enabled = !isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("إلغاء")
                            }
                            Button(
                                onClick = { buildValidatedProject()?.let { onSave(it, false, false) } },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(48.dp)
                                    .testTag("save_project_button")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Text("حفظ التعديلات", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (errorText != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(errorText.orEmpty(), color = DangerRed, modifier = Modifier.padding(12.dp))
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم المشروع *") },
                    placeholder = { Text("مثال: طرود غذائية - الدفعة الأولى") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_name_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = date,
                        onValueChange = { date = it },
                        label = { Text("التاريخ") },
                        trailingIcon = {
                            IconButton(onClick = { showDatePicker = true }) {
                                Icon(Icons.Rounded.CalendarToday, contentDescription = "اختر التاريخ")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = kText,
                        onValueChange = { kText = it },
                        label = { Text("العدد المستهدف") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = roundText,
                        onValueChange = { roundText = it },
                        label = { Text("رقم الدورة") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(110.dp)
                    )
                    OutlinedTextField(
                        value = cycleName,
                        onValueChange = { cycleName = it },
                        label = { Text("اسم الدورة") },
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("نوع المشروع", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    CampLogic.DEFAULT_PROJECT_TYPES.forEach { pt ->
                        FilterChip(
                            selected = type == pt,
                            onClick = { type = pt },
                            label = { Text(pt) }
                        )
                    }
                }
                OutlinedTextField(
                    value = type,
                    onValueChange = { type = it },
                    label = { Text("نوع المساعدة (أو اكتب نوعاً مخصصاً)") },
                    modifier = Modifier.fillMaxWidth()
                )

                Text("الفئات المستهدفة (اختياري)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "اختر المعايير المستهدفة (حالات خاصة، كبار سن، أو حسب الحالة الاجتماعية). إن لم تختر شيئاً فالمشروع لكل الأسر.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    targetOptions.forEach { t ->
                        val isSelected = t in selectedTargets
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                if (isSelected) selectedTargets.remove(t) else selectedTargets.add(t)
                            },
                            label = { Text(CampLogic.targetLabel(t)) }
                        )
                    }
                }

                Text("طريقة مراعاة الفئات", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mode == "prio",
                        onClick = { mode = "prio" },
                        label = { Text("أولوية (تتقدم المستهدفة)") }
                    )
                    FilterChip(
                        selected = mode == "only",
                        onClick = { mode = "only" },
                        label = { Text("حصراً (المستهدفة فقط)") }
                    )
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("ملاحظات المشروع") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(4.dp))
                if (isNew) {
                    Button(
                        onClick = { buildValidatedProject()?.let { onSave(it, true, true) } },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("inline_save_and_nominate_button")
                    ) {
                        Icon(Icons.Rounded.GroupAdd, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("حفظ المشروع والانتقال لترشيح المستفيدين", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { buildValidatedProject()?.let { onSave(it, true, false) } },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("inline_save_project_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("حفظ المشروع فقط بدون ترشيح")
                    }
                } else {
                    Button(
                        onClick = { buildValidatedProject()?.let { onSave(it, false, false) } },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Text("حفظ التعديلات", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            date = sdf.format(Date(millis))
                        }
                        showDatePicker = false
                    }
                ) { Text("تأكيد") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("إلغاء") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
