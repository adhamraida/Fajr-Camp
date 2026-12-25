package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.logic.CampLogic
import com.example.data.model.BenefitRecord
import com.example.data.model.Family
import com.example.data.model.FamilySortOption
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedContainer
import com.example.ui.theme.FajrAmber
import com.example.ui.theme.FajrAmberContainer
import com.example.ui.theme.FajrBand
import com.example.ui.theme.FajrOnAmberContainer
import com.example.ui.theme.FajrPrimary
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.InfoBlueContainer
import com.example.ui.theme.PurpleBadge
import com.example.ui.theme.PurpleBadgeContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.viewmodel.FamilyFilterState
import com.example.ui.viewmodel.SyncBadgeState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FamiliesScreen(
    allFamilies: List<Family>,
    filteredFamilies: List<Family>,
    filterState: FamilyFilterState,
    historyByFamilyN: Map<Int, List<BenefitRecord>>,
    syncBadge: SyncBadgeState,
    isAdmin: Boolean,
    isBusy: Boolean,
    showSeedOffer: Boolean,
    onQueryChange: (String) -> Unit,
    onToggleSex: (String) -> Unit,
    onToggleStatus: (String) -> Unit,
    onToggleCategory: (String) -> Unit,
    onClearFilters: () -> Unit,
    onSortChange: (FamilySortOption) -> Unit,
    onUploadInitialSeed: () -> Unit,
    onOpenMenu: () -> Unit,
    onFamilyClick: (Family) -> Unit,
    onAddFamily: (String?, String?) -> Unit,
    onEditFamily: (Family) -> Unit,
    onOpenReorder: () -> Unit
) {
    val context = LocalContext.current
    val searchTerms = remember(filterState.query) { CampLogic.searchTerms(filterState.query) }
    val statuses = remember(allFamilies) { CampLogic.allStatuses(allFamilies) }
    val categories = remember(allFamilies) { CampLogic.allCategories(allFamilies) }

    val totalFamiliesCount = filteredFamilies.size
    val totalMales = remember(filteredFamilies) { filteredFamilies.sumOf { it.m } }
    val totalFemales = remember(filteredFamilies) { filteredFamilies.sumOf { it.f } }
    val totalIndividuals = remember(filteredFamilies) { filteredFamilies.sumOf { it.effectiveSize } }

    var sortExpanded by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (isAdmin) {
                FloatingActionButton(
                    onClick = { onAddFamily(null, null) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_family_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "إضافة أسرة")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            // Al-Fajr Header Band
            Surface(color = FajrBand, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            top = innerPadding.calculateTopPadding() + 10.dp,
                            start = 16.dp,
                            end = 16.dp,
                            bottom = 14.dp
                        )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "مخيم الفجر",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = "سجل الأسر · ${syncBadge.labelAr}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.82f)
                            )
                        }
                        if (!isAdmin) {
                            Surface(
                                color = Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.padding(end = 6.dp)
                            ) {
                                Text(
                                    text = "للمشاهدة",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenMenu,
                            modifier = Modifier.testTag("data_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Menu,
                                contentDescription = "القائمة والبيانات",
                                tint = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = filterState.query,
                        onValueChange = onQueryChange,
                        placeholder = {
                            Text(
                                "ابحث بالاسم أو الهوية أو الأبناء أو الملاحظات...",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (filterState.query.isNotEmpty()) {
                                IconButton(onClick = { onQueryChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "مسح البحث")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("families_search_input")
                    )
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // 4-Column KPI Bar
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            KpiCell(value = totalFamiliesCount.toString(), label = "أسرة", color = FajrPrimary)
                            KpiCell(value = totalIndividuals.toString(), label = "فرد", color = MaterialTheme.colorScheme.onSurface)
                            KpiCell(value = totalMales.toString(), label = "ذكور", color = FajrPrimary)
                            KpiCell(value = totalFemales.toString(), label = "إناث", color = FajrAmber)
                        }
                    }
                }

                // Filter Chips Strip
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val allSelected = filterState.sex.isEmpty() && filterState.status.isEmpty() && filterState.category.isEmpty()
                        FilterChip(
                            selected = allSelected,
                            onClick = onClearFilters,
                            label = { Text("الكل") }
                        )
                        FilterChip(
                            selected = filterState.sex == "ذكر",
                            onClick = { onToggleSex("ذكر") },
                            label = { Text("ذكر") }
                        )
                        FilterChip(
                            selected = filterState.sex == "انثى",
                            onClick = { onToggleSex("انثى") },
                            label = { Text("أنثى") }
                        )
                        statuses.forEach { st ->
                            FilterChip(
                                selected = filterState.status == st,
                                onClick = { onToggleStatus(st) },
                                label = { Text(st) }
                            )
                        }
                        FilterChip(
                            selected = filterState.category == CampLogic.CATEGORY_ELDERLY,
                            onClick = { onToggleCategory(CampLogic.CATEGORY_ELDERLY) },
                            label = { Text("كبار سن (60+)") }
                        )
                        FilterChip(
                            selected = filterState.category == CampLogic.CATEGORY_ANY,
                            onClick = { onToggleCategory(CampLogic.CATEGORY_ANY) },
                            label = { Text("بملاحظات") }
                        )
                        categories.forEach { cat ->
                            FilterChip(
                                selected = filterState.category == cat,
                                onClick = { onToggleCategory(cat) },
                                label = { Text(cat) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = FajrPrimary.copy(alpha = 0.16f)
                                )
                            )
                        }
                    }
                }

                // Summary + Sort Row
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = "النتائج: $totalFamiliesCount من ${allFamilies.size}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isAdmin && allFamilies.size >= 2) {
                                TextButton(
                                    onClick = onOpenReorder,
                                    modifier = Modifier.testTag("open_reorder_families_button")
                                ) {
                                    Icon(Icons.Rounded.SwapVert, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("ترتيب الأسر", fontWeight = FontWeight.Bold)
                                }
                            }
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
                                    FamilySortOption.entries.forEach { option ->
                                        DropdownMenuItem(
                                            text = { Text(option.labelAr) },
                                            onClick = {
                                                sortExpanded = false
                                                onSortChange(option)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Cloud Empty Seed Offer Card
                if (showSeedOffer) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = FajrAmberContainer),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "قاعدة البيانات السحابية فارغة",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = FajrOnAmberContainer
                                )
                                Text(
                                    text = "يمكنك رفع بيانات مخيم الفجر الكاملة (120 أسرة و 10 مشاريع تاريخية) إلى السحابة بضغطة واحدة لتظهر عبر جميع الأجهزة.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = FajrOnAmberContainer
                                )
                                Button(
                                    onClick = onUploadInitialSeed,
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("upload_seed_button")
                                ) {
                                    if (isBusy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("جارٍ رفع البيانات...")
                                    } else {
                                        Icon(Icons.Rounded.CloudUpload, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("رفع بيانات مخيم الفجر (120 أسرة و 10 مشاريع)")
                                    }
                                }
                            }
                        }
                    }
                }

                if (filteredFamilies.isEmpty()) {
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
                                Text(
                                    text = if (filterState.query.isNotBlank()) "لا يوجد سجل مطابق" else "لا توجد أسر مسجلة",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (filterState.query.isNotBlank()) {
                                        "تأكد من الاسم أو رقم الهوية، أو أضف أسرة جديدة."
                                    } else {
                                        "ابدأ بإضافة أسرة أو رفع بيانات المخيم."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (isAdmin) {
                                    Spacer(Modifier.height(6.dp))
                                    val digits = CampLogic.digitsOnly(filterState.query)
                                    Button(
                                        onClick = {
                                            if (digits.length >= 4 && digits == filterState.query.trim()) {
                                                onAddFamily(null, digits)
                                            } else {
                                                onAddFamily(filterState.query.trim().takeIf { it.isNotEmpty() }, null)
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("إضافة أسرة جديدة")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(filteredFamilies, key = { it.docId.ifBlank { it.n.toString() } }) { family ->
                        val benefitCount = historyByFamilyN[family.n]?.size ?: 0
                        FamilyCard(
                            family = family,
                            benefitCount = benefitCount,
                            searchTerms = searchTerms,
                            isAdmin = isAdmin,
                            onClick = { onFamilyClick(family) },
                            onCall = {
                                val tel = CampLogic.dialNumber(family.tel).ifBlank { CampLogic.dialNumber(family.tel2) }
                                if (tel.isNotEmpty()) {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$tel")))
                                }
                            },
                            onEdit = { onEditFamily(family) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiCell(value: String, label: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun FamilyCard(
    family: Family,
    benefitCount: Int,
    searchTerms: List<String>,
    isAdmin: Boolean,
    onClick: () -> Unit,
    onCall: () -> Unit,
    onEdit: () -> Unit
) {
    val isFemale = family.sex == "انثى"
    val avatarBg = if (isFemale) FajrAmberContainer else FajrPrimary.copy(alpha = 0.13f)
    val avatarFg = if (isFemale) FajrAmber else FajrPrimary
    val initial = family.name.trim().firstOrNull()?.toString() ?: "؟"
    val highlightBg = FajrAmber.copy(alpha = 0.35f)
    val highlightFg = MaterialTheme.colorScheme.onSurface
    val hasWarn = remember(family) { CampLogic.hasInvalidDates(family) }
    val matchedKids = remember(family.kids, searchTerms) {
        if (searchTerms.isEmpty()) emptyList()
        else family.kids.filter { kid ->
            val h = CampLogic.norm("${kid.name} ${kid.id}")
            searchTerms.all { h.contains(it) }
        }
    }
    val cats = remember(family) { CampLogic.catsOf(family) }
    val hasPhone = family.tel.isNotBlank() || family.tel2.isNotBlank()

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("family_card_${family.n}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(avatarBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = avatarFg
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = CampLogic.highlight(family.name, searchTerms, highlightBg, highlightFg),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "#${family.n}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (family.id.isNotBlank()) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = CampLogic.highlight(family.id, searchTerms, highlightBg, highlightFg),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (family.status.isNotBlank()) {
                        StatusPill(family.status)
                    }
                    if (benefitCount > 0) {
                        Surface(
                            color = SuccessGreenContainer,
                            shape = RoundedCornerShape(7.dp)
                        ) {
                            Text(
                                text = "الاستفادات: $benefitCount",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = SuccessGreen,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (hasWarn) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = "تاريخ غير صالح",
                            tint = DangerRed,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // M/F Ratio Bar
                if (family.effectiveSize > 0) {
                    val m = family.m.coerceAtLeast(0)
                    val f = family.f.coerceAtLeast(0)
                    val tot = (m + f).coerceAtLeast(1)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .width(78.dp)
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            if (m > 0) {
                                Box(
                                    modifier = Modifier
                                        .weight(m.toFloat() / tot)
                                        .fillMaxHeight()
                                        .background(FajrPrimary)
                                )
                            }
                            if (f > 0) {
                                Box(
                                    modifier = Modifier
                                        .weight(f.toFloat() / tot)
                                        .fillMaxHeight()
                                        .background(FajrAmber)
                                )
                            }
                        }
                        Text(
                            text = "${family.effectiveSize} أفراد (${m}ذ · ${f}أ)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (cats.isNotEmpty() || CampLogic.isElderly(family)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        if (CampLogic.isElderly(family) && cats.none { it.contains("كبار") }) {
                            CategoryPill("كبار سن")
                        }
                        cats.forEach { CategoryPill(it) }
                    }
                }

                if (matchedKids.isNotEmpty()) {
                    Text(
                        text = "الأبناء: " + matchedKids.joinToString("، ") { it.name },
                        style = MaterialTheme.typography.labelSmall,
                        color = FajrPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (hasPhone) {
                    IconButton(
                        onClick = onCall,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = "اتصال",
                            tint = SuccessGreen
                        )
                    }
                }
                if (isAdmin) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "تعديل الأسرة",
                            tint = FajrPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StatusPill(status: String) {
    val (bg, fg) = when (CampLogic.statusTone(status)) {
        "married" -> InfoBlueContainer to InfoBlue
        "widow" -> DangerRedContainer to DangerRed
        "divorced" -> PurpleBadgeContainer to PurpleBadge
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(color = bg, shape = RoundedCornerShape(7.dp)) {
        Text(
            text = status,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun CategoryPill(label: String) {
    Surface(
        color = FajrAmberContainer,
        shape = RoundedCornerShape(7.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = FajrOnAmberContainer,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}
