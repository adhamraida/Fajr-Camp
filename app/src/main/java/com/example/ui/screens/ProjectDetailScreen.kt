package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Pending
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SupervisorAccount
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.excel.ProjectImportMatchResult
import com.example.data.logic.CampLogic
import com.example.data.model.Family
import com.example.data.model.Project
import com.example.data.model.ProjectEntry
import com.example.data.model.RecipientType
import com.example.ui.theme.DangerRed
import com.example.ui.theme.FajrAmber
import com.example.ui.theme.FajrAmberContainer
import com.example.ui.theme.FajrOnAmberContainer
import com.example.ui.theme.FajrPrimary
import com.example.ui.theme.FajrPrimaryContainer
import com.example.ui.theme.PendingSlate
import com.example.ui.theme.PendingSlateContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer

private enum class EntryFilter(val label: String) {
    ALL("الكل"),
    PENDING("لم يستلم"),
    DELIVERED("تم التسليم"),
    SELF("بنفسه"),
    PROXY("بالإنابة")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectDetailDialog(
    project: Project,
    entries: List<ProjectEntry>,
    families: List<Family>,
    isAdmin: Boolean,
    canDeliver: Boolean,
    onDismiss: () -> Unit,
    onEditProject: () -> Unit,
    onDeleteProject: () -> Unit,
    onStartLiveDelivery: () -> Unit,
    onOpenNomination: (Boolean) -> Unit,
    onImportExcel: () -> Unit,
    onExportExcel: () -> Unit,
    onMarkAllDeliveredSelf: () -> Unit,
    onDeliverEntryClick: (ProjectEntry) -> Unit,
    onRemoveEntry: (ProjectEntry) -> Unit
) {
    val familyByN = remember(families) { families.associateBy { it.n } }
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(EntryFilter.ALL) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val deliveredCount = remember(entries) { entries.count { it.got } }
    val pct = if (entries.isNotEmpty()) ((deliveredCount * 100.0) / entries.size).toInt().coerceIn(0, 100) else 0

    val filteredEntries = remember(entries, searchQuery, filter, familyByN) {
        val terms = CampLogic.searchTerms(searchQuery)
        entries.filter { e ->
            val passFilter = when (filter) {
                EntryFilter.ALL -> true
                EntryFilter.PENDING -> !e.got
                EntryFilter.DELIVERED -> e.got
                EntryFilter.SELF -> e.got && e.recipientType != RecipientType.PROXY.code
                EntryFilter.PROXY -> e.got && e.recipientType == RecipientType.PROXY.code
            }
            if (!passFilter) return@filter false
            if (terms.isEmpty()) return@filter true
            val fam = familyByN[e.familyN]
            val hay = CampLogic.norm("${e.familyN} ${fam?.name ?: e.familyName} ${fam?.id ?: e.familyNationalId} ${e.proxyName}")
            terms.all { hay.contains(it) }
        }
    }

    BackHandler { onDismiss() }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = { Text(project.name, fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                        }
                    },
                    actions = {
                        IconButton(onClick = onExportExcel) {
                            Icon(Icons.Rounded.FileDownload, contentDescription = "تصدير Excel")
                        }
                        if (isAdmin) {
                            IconButton(onClick = onEditProject) {
                                Icon(Icons.Rounded.Edit, contentDescription = "تعديل المشروع")
                            }
                            IconButton(onClick = { showDeleteConfirm = true }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "حذف المشروع", tint = DangerRed)
                            }
                        }
                    }
                )
            },
            containerColor = MaterialTheme.colorScheme.background
        ) { padding ->
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = padding.calculateTopPadding() + 10.dp,
                    bottom = padding.calculateBottomPadding() + 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // Progress & Meta Card
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(color = FajrPrimaryContainer, shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        text = "${project.cycleName} · ${CampLogic.formatDisplayDate(project.date)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = FajrPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Text(
                                    text = "$pct% مكتمل",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (pct == 100) SuccessGreen else FajrPrimary
                                )
                            }

                            LinearProgressIndicator(
                                progress = { (pct / 100f).coerceIn(0f, 1f) },
                                color = if (pct == 100) SuccessGreen else FajrPrimary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(9.dp)
                                    .clip(RoundedCornerShape(5.dp))
                            )

                            Text(
                                text = "المستفيدون: ${entries.size}" +
                                    (if (project.k > 0) " من ${project.k} (متبقي ${maxOf(project.k - entries.size, 0)})" else "") +
                                    " · تم التسليم: $deliveredCount",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )

                            if (project.type.isNotBlank()) {
                                Text("النوع: ${project.type}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (project.tg.isNotEmpty()) {
                                val modeLabel = if (project.mode == "only") "حصراً" else "أولوية"
                                Text(
                                    text = "الفئات المستهدفة ($modeLabel): ${project.tg.joinToString("، ") { CampLogic.targetLabel(it) }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (project.note.isNotBlank()) {
                                Text(project.note, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                // Live Field Delivery Launch Button (Admins & Distributors)
                if (canDeliver && entries.isNotEmpty()) {
                    item {
                        val remaining = (entries.size - deliveredCount).coerceAtLeast(0)
                        Button(
                            onClick = onStartLiveDelivery,
                            colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("start_live_delivery_button")
                        ) {
                            Icon(Icons.Rounded.LocalShipping, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (remaining > 0) {
                                    "بدء عملية التسليم المباشر (متبقي $remaining)"
                                } else {
                                    "مراجعة / تعديل التسليمات (${entries.size})"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Admin Action Buttons
                if (isAdmin) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { onOpenNomination(false) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("nominate_button")
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("ترشيح عادل")
                                }
                                OutlinedButton(
                                    onClick = { onOpenNomination(true) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("manual_add_button")
                                ) {
                                    Icon(Icons.Rounded.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("إضافة يدوياً")
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = onImportExcel,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("import_project_excel_button")
                                ) {
                                    Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("استيراد Excel/CSV")
                                }
                                if (entries.any { !it.got }) {
                                    OutlinedButton(
                                        onClick = onMarkAllDeliveredSelf,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("تسليم الكل (بنفسه)")
                                    }
                                }
                            }
                        }
                    }
                }

                // Search & Entry Filters
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("ابحث في قائمة مستفيدي المشروع...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        EntryFilter.entries.forEach { ef ->
                            FilterChip(
                                selected = filter == ef,
                                onClick = { filter = ef },
                                label = { Text(ef.label) }
                            )
                        }
                    }
                }

                if (filteredEntries.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "لا يوجد مستفيدون مطابقون. استخدم «ترشيح عادل» أو «استيراد Excel/CSV».",
                                modifier = Modifier.padding(22.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    itemsIndexed(filteredEntries, key = { _, e -> e.docId }) { index, entry ->
                        val fam = familyByN[entry.familyN]
                        ProjectEntryCard(
                            rank = index + 1,
                            entry = entry,
                            family = fam,
                            isAdmin = isAdmin,
                            canDeliver = canDeliver,
                            onDeliverClick = { onDeliverEntryClick(entry) },
                            onRemoveClick = { onRemoveEntry(entry) }
                        )
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("حذف المشروع") },
            text = { Text("هل تريد حذف مشروع «${project.name}» وجميع سجلات المستفيدين المرتبطة به (${entries.size})؟") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteProject()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun ProjectEntryCard(
    rank: Int,
    entry: ProjectEntry,
    family: Family?,
    isAdmin: Boolean,
    canDeliver: Boolean,
    onDeliverClick: () -> Unit,
    onRemoveClick: () -> Unit
) {
    val displayName = family?.name ?: entry.familyName
    val displayId = family?.id ?: entry.familyNationalId
    val isProxy = entry.got && entry.recipientType == RecipientType.PROXY.code

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = canDeliver, onClick = onDeliverClick)
            .testTag("project_entry_${entry.familyN}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = when {
                    !entry.got -> PendingSlateContainer
                    isProxy -> FajrAmberContainer
                    else -> SuccessGreenContainer
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = when {
                        !entry.got -> Icons.Rounded.Pending
                        isProxy -> Icons.Rounded.SupervisorAccount
                        else -> Icons.Rounded.CheckCircle
                    },
                    contentDescription = null,
                    tint = when {
                        !entry.got -> PendingSlate
                        isProxy -> FajrAmber
                        else -> SuccessGreen
                    },
                    modifier = Modifier.padding(8.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "$rank. $displayName",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("#${entry.familyN}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (displayId.isNotBlank()) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(displayId, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (family == null) {
                        Text("(محذوفة من السجل)", style = MaterialTheme.typography.labelSmall, color = DangerRed)
                    }
                }
                if (entry.got) {
                    Surface(
                        color = if (isProxy) FajrAmberContainer else SuccessGreenContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        val statusLabel = if (isProxy) {
                            val rel = entry.proxyRelation.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                            "استلم بالإنابة: ${entry.proxyName}$rel"
                        } else {
                            "استلم المستفيد نفسه"
                        }
                        Text(
                            text = "$statusLabel · ${CampLogic.formatDisplayDate(entry.gotAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isProxy) FajrOnAmberContainer else SuccessGreen,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    val deliverer = entry.deliveredByName.ifBlank { entry.deliveredByEmail }
                    if (deliverer.isNotBlank()) {
                        Text(
                            text = "سلّمها: $deliverer",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Text(
                        text = if (canDeliver) "اضغط لتسجيل التسليم (بنفسه / بالإنابة)" else "بانتظار التسليم",
                        style = MaterialTheme.typography.labelSmall,
                        color = PendingSlate
                    )
                }
            }

            if (canDeliver) {
                IconButton(onClick = onDeliverClick) {
                    Icon(
                        imageVector = if (entry.got) Icons.Rounded.Edit else Icons.Rounded.Person,
                        contentDescription = "توثيق التسليم",
                        tint = FajrPrimary
                    )
                }
            }
            if (isAdmin) {
                IconButton(onClick = onRemoveClick) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "إزالة",
                        tint = DangerRed.copy(alpha = 0.78f)
                    )
                }
            }
        }
    }
}

@Composable
fun ProjectImportPreviewDialog(
    project: Project,
    result: ProjectImportMatchResult,
    onDismiss: () -> Unit,
    onApprove: (List<Family>) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("معاينة استيراد كشف المستفيدين", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("المشروع: ${project.name}", fontWeight = FontWeight.SemiBold)
                Text("سيتم إضافتهم: ${result.toAdd.size}", color = SuccessGreen, fontWeight = FontWeight.Bold)
                Text("موجودون مسبقاً: ${result.duplicates.size}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("لم يُعثر عليهم في سجل الأسر: ${result.unmatchedLabels.size}", color = if (result.unmatchedLabels.isNotEmpty()) FajrAmber else MaterialTheme.colorScheme.onSurfaceVariant)
                if (result.unmatchedLabels.isNotEmpty()) {
                    Text(
                        text = "أمثلة غير مطابقة: ${result.unmatchedLabels.take(4).joinToString("، ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = DangerRed
                    )
                }
                if (result.toAdd.isEmpty() && result.duplicates.isEmpty() && result.sampleRows.isNotEmpty()) {
                    Text(
                        text = "عينة من الملف (${result.totalRows} صف): ${result.sampleRows.first()}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApprove(result.toAdd) },
                enabled = result.toAdd.isNotEmpty()
            ) {
                Text("اعتماد (${result.toAdd.size})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("رجوع") }
        }
    )
}
