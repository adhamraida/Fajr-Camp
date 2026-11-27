package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SupervisorAccount
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.logic.CampLogic
import com.example.data.model.Family
import com.example.data.model.Project
import com.example.data.model.ProjectEntry
import com.example.data.model.RecipientType
import com.example.ui.theme.FajrAmber
import com.example.ui.theme.FajrAmberContainer
import com.example.ui.theme.FajrOnAmberContainer
import com.example.ui.theme.FajrPrimary
import com.example.ui.theme.FajrPrimaryContainer
import com.example.ui.theme.PendingSlate
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.viewmodel.SyncBadgeState

private enum class LiveDeliveryFilter {
    PENDING,
    DELIVERED,
    ALL
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveDeliveryScreen(
    project: Project,
    entries: List<ProjectEntry>,
    families: List<Family>,
    syncBadge: SyncBadgeState,
    deliveringEntryIds: Set<String>,
    onDismiss: () -> Unit,
    onQuickSelfDeliver: (ProjectEntry) -> Unit,
    onQuickProxyDeliver: (ProjectEntry) -> Unit,
    onOpenDeliveryDetails: (ProjectEntry) -> Unit
) {
    val context = LocalContext.current
    val familyByN = remember(families) { families.associateBy { it.n } }
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(LiveDeliveryFilter.PENDING) }

    val deliveredCount = remember(entries) { entries.count { it.got } }
    val pendingCount = (entries.size - deliveredCount).coerceAtLeast(0)
    val selfCount = remember(entries) { entries.count { it.got && it.recipientType != RecipientType.PROXY.code } }
    val proxyCount = remember(entries) { entries.count { it.got && it.recipientType == RecipientType.PROXY.code } }
    val pct = if (entries.isNotEmpty()) ((deliveredCount * 100.0) / entries.size).toInt().coerceIn(0, 100) else 0

    val filteredEntries = remember(entries, searchQuery, filter, familyByN) {
        val terms = CampLogic.searchTerms(searchQuery)
        entries.filter { e ->
            val passFilter = when (filter) {
                LiveDeliveryFilter.PENDING -> !e.got
                LiveDeliveryFilter.DELIVERED -> e.got
                LiveDeliveryFilter.ALL -> true
            }
            if (!passFilter) return@filter false
            if (terms.isEmpty()) return@filter true
            val fam = familyByN[e.familyN]
            val hay = CampLogic.norm(
                "${e.familyN} ${fam?.name ?: e.familyName} ${fam?.id ?: e.familyNationalId} " +
                    "${fam?.wname.orEmpty()} ${fam?.tel.orEmpty()} ${e.proxyName} ${e.deliveredByName}"
            )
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
                    title = {
                        Column {
                            Text(
                                text = "تسليم: ${project.name}",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Text(
                                text = "${project.cycleName} · مزامنة فورية متعددة المستخدمين",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "إغلاق وضع التسليم")
                        }
                    },
                    actions = {
                        val isSyncing = syncBadge.hasPendingWrites || deliveringEntryIds.isNotEmpty()
                        Surface(
                            color = if (isSyncing) FajrAmberContainer else SuccessGreenContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.padding(end = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (isSyncing) FajrAmber else SuccessGreen)
                                )
                                Text(
                                    text = if (isSyncing) "مزامنة…" else "مباشر",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSyncing) FajrOnAmberContainer else SuccessGreen
                                )
                            }
                        }
                    }
                )
            },
            containerColor = MaterialTheme.colorScheme.background
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                // Pinned Live Progress + Search + Queue Tabs
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "تم التسليم: $deliveredCount من ${entries.size} (بنفسه $selfCount · بالإنابة $proxyCount)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$pct%",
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
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("ابحث بالاسم، الهوية، الهاتف، أو رقم الأسرة...") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "مسح البحث")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("live_delivery_search")
                        )

                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = filter == LiveDeliveryFilter.PENDING,
                                onClick = { filter = LiveDeliveryFilter.PENDING },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                                modifier = Modifier.testTag("live_tab_pending")
                            ) {
                                Text("متبقي ($pendingCount)", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            SegmentedButton(
                                selected = filter == LiveDeliveryFilter.DELIVERED,
                                onClick = { filter = LiveDeliveryFilter.DELIVERED },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                                modifier = Modifier.testTag("live_tab_delivered")
                            ) {
                                Text("استلم ($deliveredCount)", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            SegmentedButton(
                                selected = filter == LiveDeliveryFilter.ALL,
                                onClick = { filter = LiveDeliveryFilter.ALL },
                                shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                                modifier = Modifier.testTag("live_tab_all")
                            ) {
                                Text("الكل (${entries.size})", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (filteredEntries.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (filter == LiveDeliveryFilter.PENDING && pendingCount == 0 && entries.isNotEmpty() && searchQuery.isBlank()) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = SuccessGreen,
                                            modifier = Modifier.size(44.dp)
                                        )
                                        Text(
                                            text = "اكتمل تسليم جميع المستفيدين في هذا المشروع!",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = SuccessGreen
                                        )
                                        OutlinedButton(onClick = { filter = LiveDeliveryFilter.DELIVERED }) {
                                            Text("عرض قائمة المسلَّمين ($deliveredCount)")
                                        }
                                    } else {
                                        Text(
                                            text = if (searchQuery.isNotBlank()) "لا توجد نتائج مطابقة للبحث «$searchQuery»." else "لا توجد سجلات في هذا التبويب.",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        itemsIndexed(filteredEntries, key = { _, e -> e.docId }) { index, entry ->
                            val fam = familyByN[entry.familyN]
                            val isSaving = entry.docId in deliveringEntryIds
                            LiveDeliveryCard(
                                rank = index + 1,
                                entry = entry,
                                family = fam,
                                isSaving = isSaving,
                                onCall = { tel ->
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$tel")))
                                },
                                onQuickSelf = { onQuickSelfDeliver(entry) },
                                onQuickProxy = { onQuickProxyDeliver(entry) },
                                onOpenDetails = { onOpenDeliveryDetails(entry) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveDeliveryCard(
    rank: Int,
    entry: ProjectEntry,
    family: Family?,
    isSaving: Boolean,
    onCall: (String) -> Unit,
    onQuickSelf: () -> Unit,
    onQuickProxy: () -> Unit,
    onOpenDetails: () -> Unit
) {
    val displayName = family?.name ?: entry.familyName
    val displayId = family?.id ?: entry.familyNationalId
    val phone = CampLogic.dialNumber(family?.tel.orEmpty())
    val isProxy = entry.got && entry.recipientType == RecipientType.PROXY.code

    Card(
        colors = CardDefaults.cardColors(
            containerColor = when {
                !entry.got -> MaterialTheme.colorScheme.surface
                isProxy -> FajrAmberContainer.copy(alpha = 0.25f)
                else -> SuccessGreenContainer.copy(alpha = 0.3f)
            }
        ),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !isSaving, onClick = onOpenDetails)
            .testTag("live_entry_${entry.familyN}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "$rank. $displayName",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "#${entry.familyN}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = FajrPrimary
                        )
                        if (displayId.isNotBlank()) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = displayId,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        val sizeCount = family?.effectiveSize ?: entry.familySize
                        if (sizeCount > 0) {
                            Text(
                                text = "$sizeCount أفراد",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (phone.isNotEmpty()) {
                    IconButton(onClick = { onCall(phone) }) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = "اتصال بالمستفيد",
                            tint = SuccessGreen
                        )
                    }
                }
            }

            if (!entry.got) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onQuickSelf,
                        enabled = !isSaving,
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1.35f)
                            .height(48.dp)
                            .testTag("quick_deliver_self_${entry.familyN}")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("استلم بنفسه", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = onQuickProxy,
                        enabled = !isSaving,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("quick_deliver_proxy_${entry.familyN}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SupervisorAccount,
                            contentDescription = null,
                            tint = FajrAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text("بالإنابة", color = FajrAmber, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(
                            color = if (isProxy) FajrAmberContainer else SuccessGreenContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            val statusLabel = if (isProxy) {
                                val rel = entry.proxyRelation.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                                "بالإنابة: ${entry.proxyName}$rel"
                            } else {
                                "استلم المستفيد نفسه"
                            }
                            Text(
                                text = "$statusLabel · ${CampLogic.formatDisplayDate(entry.gotAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isProxy) FajrOnAmberContainer else SuccessGreen,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        val deliverer = entry.deliveredByName.ifBlank { entry.deliveredByEmail }
                        if (deliverer.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Sync,
                                    contentDescription = null,
                                    tint = PendingSlate,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "سلّمها: $deliverer",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenDetails,
                        enabled = !isSaving,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.height(42.dp)
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("تعديل", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
