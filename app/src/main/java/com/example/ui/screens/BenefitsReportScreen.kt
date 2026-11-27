package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.logic.CampLogic
import com.example.data.model.BenefitCountGroup
import com.example.data.model.BenefitsFilter
import com.example.data.model.BenefitsSort
import com.example.data.model.CampStats
import com.example.data.model.Family
import com.example.data.model.FamilyWithBenefits
import com.example.data.model.RecipientType
import com.example.data.model.RoundSummary
import com.example.ui.theme.FajrAmber
import com.example.ui.theme.FajrAmberContainer
import com.example.ui.theme.FajrBand
import com.example.ui.theme.FajrPrimary
import com.example.ui.theme.FajrPrimaryContainer
import com.example.ui.theme.PendingSlate
import com.example.ui.theme.PendingSlateContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.viewmodel.ReportsFilterState

@Composable
fun BenefitsReportScreen(
    rankedFamilies: List<FamilyWithBenefits>,
    totalFamiliesCount: Int,
    filterState: ReportsFilterState,
    campStats: CampStats,
    roundSummaries: List<RoundSummary>,
    onQueryChange: (String) -> Unit,
    onFilterChange: (BenefitsFilter) -> Unit,
    onExactCountFilterChange: (Int?) -> Unit,
    onSortChange: (BenefitsSort) -> Unit,
    onFamilyStatementClick: (FamilyWithBenefits) -> Unit,
    onExportFamRankings: () -> Unit,
    onExportCampReport: () -> Unit,
    onOpenMenu: () -> Unit
) {
    var subTab by remember { mutableIntStateOf(0) } // 0 = استفادات الأسر, 1 = موجز الاستفادات
    var sortExpanded by remember { mutableStateOf(false) }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            Surface(color = FajrBand, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            top = innerPadding.calculateTopPadding() + 10.dp,
                            start = 16.dp,
                            end = 16.dp,
                            bottom = 12.dp
                        )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "الاستفادات والتقارير",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = "ترتيب الأسر وإجمالي توزيعات المخيم",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.82f)
                            )
                        }
                        IconButton(onClick = onOpenMenu) {
                            Icon(Icons.Rounded.Menu, contentDescription = "القائمة", tint = Color.White)
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = subTab == 0,
                            onClick = { subTab = 0 },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            modifier = Modifier.testTag("reports_tab_families")
                        ) {
                            Text("استفادات الأسر", fontWeight = FontWeight.Bold)
                        }
                        SegmentedButton(
                            selected = subTab == 1,
                            onClick = { subTab = 1 },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            modifier = Modifier.testTag("reports_tab_totals")
                        ) {
                            Text("موجز الاستفادات", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (subTab == 0) {
                LazyColumn(
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        OutlinedTextField(
                            value = filterState.query,
                            onValueChange = onQueryChange,
                            placeholder = { Text("ابحث بالاسم أو رقم الهوية...") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            filterState.exactCount?.let { exact ->
                                FilterChip(
                                    selected = true,
                                    onClick = { onExactCountFilterChange(null) },
                                    trailingIcon = {
                                        Icon(Icons.Rounded.Close, contentDescription = "إلغاء", modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text("مجموعة: ${CampLogic.formatBenefitCountLabel(exact)}") }
                                )
                            }
                            BenefitsFilter.entries.forEach { bf ->
                                FilterChip(
                                    selected = filterState.exactCount == null && filterState.filter == bf,
                                    onClick = { onFilterChange(bf) },
                                    label = { Text(bf.labelAr) }
                                )
                            }
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "النتائج: ${rankedFamilies.size} من $totalFamiliesCount",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box {
                                    TextButton(onClick = { sortExpanded = true }) {
                                        Icon(Icons.Rounded.Sort, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(filterState.sort.labelAr, fontWeight = FontWeight.Bold)
                                    }
                                    DropdownMenu(
                                        expanded = sortExpanded,
                                        onDismissRequest = { sortExpanded = false }
                                    ) {
                                        BenefitsSort.entries.forEach { bs ->
                                            DropdownMenuItem(
                                                text = { Text(bs.labelAr) },
                                                onClick = {
                                                    sortExpanded = false
                                                    onSortChange(bs)
                                                }
                                            )
                                        }
                                    }
                                }
                                IconButton(onClick = onExportFamRankings) {
                                    Icon(Icons.Rounded.FileDownload, contentDescription = "تصدير القائمة Excel", tint = FajrPrimary)
                                }
                            }
                        }
                    }

                    if (rankedFamilies.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "لا توجد نتائج مطابقة",
                                    modifier = Modifier.padding(24.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(rankedFamilies, key = { it.family.n }) { item ->
                            RankedFamilyCard(
                                item = item,
                                onClick = { onFamilyStatementClick(item) }
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    // 6 KPI Grid (2 rows x 3 cols)
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                KpiTile("عدد المشاريع", campStats.projectsCount.toString(), FajrPrimary, Modifier.weight(1f))
                                KpiTile("إجمالي الاستفادات", campStats.totalBenefits.toString(), FajrPrimary, Modifier.weight(1f))
                                KpiTile("نسبة التغطية", "${campStats.coveragePercent}%", SuccessGreen, Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                KpiTile("أسر استفادت", "${campStats.liveFamilies} / ${campStats.totalFamilies}", SuccessGreen, Modifier.weight(1f))
                                KpiTile("لم تستفد بعد", campStats.neverBenefited.toString(), FajrAmber, Modifier.weight(1f))
                                KpiTile("تم تسليمها", "${campStats.deliveredCount} / ${campStats.totalBenefits}", FajrPrimary, Modifier.weight(1f))
                            }
                        }
                    }

                    // Self vs Proxy Delivery Split
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("طبيعة الاستلام وأفراد الأسر", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = FajrPrimary)
                                KeyValueLine("تسليم للمستفيد نفسه", campStats.selfCount.toString())
                                HorizontalDivider()
                                KeyValueLine("تسليم بالإنابة (شخص آخر)", campStats.proxyCount.toString())
                                HorizontalDivider()
                                KeyValueLine("مجموع أفراد الأسر المشمولة", campStats.coveredIndividuals.toString())
                            }
                        }
                    }

                    // Grouped Families by Exact Benefit Count with Percentages
                    item {
                        BenefitGroupsSummaryCard(
                            groups = campStats.benefitGroups,
                            totalFamilies = campStats.totalFamilies,
                            onFamilyClick = onFamilyStatementClick,
                            onFilterGroupInTab = { exactCount ->
                                onExactCountFilterChange(exactCount)
                                subTab = 0
                            }
                        )
                    }

                    // Rounds Overview
                    if (roundSummaries.isNotEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("إنجاز الدورات", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = FajrPrimary)
                                    roundSummaries.forEachIndexed { idx, rs ->
                                        KeyValueLine(
                                            label = "${rs.cycleName} (${rs.projectsCount} مشاريع)",
                                            value = "${rs.deliveredCount}/${rs.totalAssigned} (${rs.completionPercent}%)"
                                        )
                                        if (idx < roundSummaries.lastIndex) HorizontalDivider()
                                    }
                                }
                            }
                        }
                    }

                    // By Project Type
                    if (campStats.byType.isNotEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("حسب نوع المشروع", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = FajrPrimary)
                                    campStats.byType.forEachIndexed { idx, tb ->
                                        KeyValueLine(
                                            label = "${tb.type} (${tb.projectsCount} مشاريع)",
                                            value = "${tb.beneficiariesCount} استفادة · سُلّم ${tb.deliveredCount}"
                                        )
                                        if (idx < campStats.byType.lastIndex) HorizontalDivider()
                                    }
                                }
                            }
                        }
                    }

                    // By Family Category
                    if (campStats.byCategory.isNotEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("حسب فئة الأسرة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = FajrPrimary)
                                    campStats.byCategory.forEachIndexed { idx, cb ->
                                        KeyValueLine(
                                            label = "${cb.category} (${cb.familiesCount} أسرة)",
                                            value = "${cb.benefitsCount} استفادة · لم تستفد ${cb.neverCount}"
                                        )
                                        if (idx < campStats.byCategory.lastIndex) HorizontalDivider()
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Button(
                            onClick = onExportCampReport,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("export_camp_report_button")
                        ) {
                            Icon(Icons.Rounded.FileDownload, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("تصدير تقرير المخيم الكامل (Excel - 4 أوراق)", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BenefitGroupsSummaryCard(
    groups: List<BenefitCountGroup>,
    totalFamilies: Int,
    onFamilyClick: (FamilyWithBenefits) -> Unit,
    onFilterGroupInTab: (Int) -> Unit
) {
    var descending by remember { mutableStateOf(false) }
    val expandedCounts = remember { mutableStateMapOf<Int, Boolean>() }
    val orderedGroups = remember(groups, descending) {
        if (descending) groups.sortedByDescending { it.benefitCount }
        else groups.sortedBy { it.benefitCount }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("benefit_groups_summary_card")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "تقسيم العائلات حسب مرات الاستفادة",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = FajrPrimary
                    )
                    Text(
                        text = "اضغط على أي مجموعة لعرض العائلات المماثلة ($totalFamilies أسرة)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = { descending = !descending }) {
                    Text(if (descending) "الأكثر أولاً" else "الأقل أولاً", fontWeight = FontWeight.Bold)
                }
            }

            if (orderedGroups.isEmpty()) {
                Text(
                    text = "لا توجد أسر مسجلة بعد",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                orderedGroups.forEachIndexed { idx, grp ->
                    val isExpanded = expandedCounts[grp.benefitCount] == true
                    val pctText = CampLogic.formatPercent(grp.percentage)
                    val isZero = grp.benefitCount == 0
                    val accentColor = if (isZero) FajrAmber else FajrPrimary
                    val containerColor = if (isZero) FajrAmberContainer else FajrPrimaryContainer

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { expandedCounts[grp.benefitCount] = !isExpanded }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(color = containerColor, shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        text = grp.benefitCount.toString(),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = accentColor,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = CampLogic.formatBenefitCountLabel(grp.benefitCount),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${grp.familiesCount} أسرة · $pctText",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor
                                )
                                Icon(
                                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = if (isExpanded) "إخفاء العائلات" else "عرض العائلات",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { (grp.percentage.toFloat() / 100f).coerceIn(0f, 1f) },
                            color = accentColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )

                        AnimatedVisibility(visible = isExpanded) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "العائلات (${grp.families.size})",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = accentColor
                                        )
                                        TextButton(onClick = { onFilterGroupInTab(grp.benefitCount) }) {
                                            Text("تصفية في كشف الأسر", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                    grp.families.forEachIndexed { fIdx, famItem ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { onFamilyClick(famItem) }
                                                .padding(vertical = 5.dp, horizontal = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "#${famItem.family.n} · ${famItem.family.name}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (famItem.lastDate.isNotEmpty()) {
                                                Text(
                                                    text = CampLogic.formatDisplayDate(famItem.lastDate),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        if (fIdx < grp.families.lastIndex) HorizontalDivider()
                                    }
                                }
                            }
                        }
                    }

                    if (idx < orderedGroups.lastIndex) {
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun RankedFamilyCard(
    item: FamilyWithBenefits,
    onClick: () -> Unit
) {
    val f = item.family
    val isFemale = f.sex == "انثى"
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (isFemale) FajrAmberContainer else FajrPrimary.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = f.name.firstOrNull()?.toString() ?: "؟",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isFemale) FajrAmber else FajrPrimary
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "${f.name} (#${f.n})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = if (item.count > 0) SuccessGreenContainer else PendingSlateContainer,
                        shape = RoundedCornerShape(7.dp)
                    ) {
                        Text(
                            text = if (item.count > 0) "الاستفادات: ${item.count}" else "لم تستفد",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (item.count > 0) SuccessGreen else PendingSlate,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    if (item.lastDate.isNotEmpty()) {
                        Text(
                            text = "آخر استفادة: ${CampLogic.formatDisplayDate(item.lastDate)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiTile(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = color)
            Spacer(Modifier.height(2.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun KeyValueLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = FajrPrimary)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonStatementDialog(
    item: FamilyWithBenefits,
    onDismiss: () -> Unit,
    onOpenFamilyRecord: (Family) -> Unit,
    onExportPersonExcel: (FamilyWithBenefits) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = { Text("كشف استفادات الأسرة", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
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
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(item.family.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (item.count > 0) "إجمالي مرات الاستفادة: ${item.count}" else "لم تستفد من أي مشروع بعد",
                            color = if (item.count > 0) SuccessGreen else PendingSlate,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("سجل المشاريع", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = FajrPrimary)
                        if (item.benefits.isEmpty()) {
                            Text("لا توجد استفادات مسجلة", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            item.benefits.forEachIndexed { idx, b ->
                                val status = when {
                                    !b.entry.got -> "مرشح"
                                    b.entry.recipientType == RecipientType.PROXY.code -> "بالإنابة: ${b.entry.proxyName}"
                                    else -> "المستفيد نفسه"
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(b.project.name, fontWeight = FontWeight.Bold)
                                        Text(CampLogic.formatDisplayDate(b.project.date), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text("${b.project.type.ifBlank { "مساعدة" }} · $status", style = MaterialTheme.typography.bodySmall, color = FajrPrimary)
                                }
                                if (idx < item.benefits.lastIndex) HorizontalDivider()
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = { onOpenFamilyRecord(item.family) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("فتح سجل الأسرة")
                }
                Button(
                    onClick = { onExportPersonExcel(item) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Icon(Icons.Rounded.FileDownload, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("تصدير كشف الأسرة Excel", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
