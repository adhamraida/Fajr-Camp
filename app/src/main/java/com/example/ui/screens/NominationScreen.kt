package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.logic.CampLogic
import com.example.data.model.BenefitRecord
import com.example.data.model.Family
import com.example.data.model.NominationCandidate
import com.example.data.model.NominationConfig
import com.example.data.model.NominationMode
import com.example.data.model.Project
import com.example.data.model.ProjectEntry
import com.example.ui.theme.FajrAmber
import com.example.ui.theme.FajrAmberContainer
import com.example.ui.theme.FajrOnAmberContainer
import com.example.ui.theme.FajrPrimary
import com.example.ui.theme.FajrPrimaryContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NominationDialog(
    project: Project,
    manualInitial: Boolean,
    families: List<Family>,
    existingEntries: List<ProjectEntry>,
    historyByFamilyN: Map<Int, List<BenefitRecord>>,
    isBusy: Boolean = false,
    onDismiss: () -> Unit,
    onApprove: (List<Family>) -> Unit
) {
    val remainingTarget = remember(project, existingEntries) {
        val rem = (project.k - existingEntries.size).coerceAtLeast(0)
        if (rem > 0) rem else 10
    }
    var config by remember(project.docId, manualInitial) {
        mutableStateOf(
            NominationConfig(
                manual = manualInitial,
                mode = NominationMode.FILE,
                startFamilyN = 1,
                targetCount = remainingTarget,
                balanceSlider = 50,
                gapDays = 0,
                considerFamilySize = true,
                targetQuotaPercent = 60,
                seed = 1
            )
        )
    }

    val (candidates, autoSelected) = remember(project, families, existingEntries, historyByFamilyN, config) {
        CampLogic.computeNomination(project, families, existingEntries, historyByFamilyN, config)
    }

    var selectedNs by remember { mutableStateOf(autoSelected) }
    LaunchedEffect(autoSelected, config) {
        if (!config.manual) {
            selectedNs = autoSelected
        }
    }

    var searchQuery by remember { mutableStateOf("") }
    var showSelectedOnly by remember { mutableStateOf(false) }
    var settingsExpanded by remember { mutableStateOf(!manualInitial) }

    val searchTerms = remember(searchQuery) { CampLogic.searchTerms(searchQuery) }
    val alreadyInProject = remember(existingEntries) { existingEntries.map { it.familyN }.toSet() }

    val visibleCandidates = remember(candidates, searchTerms, showSelectedOnly, selectedNs) {
        candidates.filter { c ->
            if (showSelectedOnly && c.family.n !in selectedNs) return@filter false
            CampLogic.matchesSearch(c.family, searchTerms)
        }
    }

    // When searching by name in Smart mode, also surface matching camp families excluded by gapDays/onlyTargets
    val extraSearchMatches = remember(
        families,
        alreadyInProject,
        candidates,
        searchTerms,
        showSelectedOnly,
        selectedNs,
        config.manual,
        historyByFamilyN,
        project
    ) {
        if (config.manual || searchTerms.isEmpty()) emptyList()
        else {
            val candidateNs = candidates.map { it.family.n }.toSet()
            families.filter { fam ->
                fam.n !in alreadyInProject &&
                    fam.n !in candidateNs &&
                    (!showSelectedOnly || fam.n in selectedNs) &&
                    CampLogic.matchesSearch(fam, searchTerms)
            }.map { fam ->
                val priorRecords = historyByFamilyN[fam.n].orEmpty().filter { it.project.docId != project.docId }
                NominationCandidate(
                    family = fam,
                    priorCount = priorRecords.size,
                    lastDate = priorRecords.firstOrNull()?.project?.date.orEmpty(),
                    daysSinceLast = null,
                    matchedTargets = project.tg.filter { CampLogic.matchesTarget(fam, it) },
                    score = 0.0,
                    rotationRank = fam.n,
                    tieBreaker = 0.0
                )
            }
        }
    }

    val startFamilyName = remember(families, config.startFamilyN) {
        families.firstOrNull { it.n == config.startFamilyN }?.name
    }

    fun approveSelected() {
        if (selectedNs.isEmpty() || isBusy) return
        val candidateOrdered = candidates
            .filter { it.family.n in selectedNs }
            .map { it.family }
        val candidateSet = candidateOrdered.map { it.n }.toSet()
        val extraChosen = families.filter {
            it.n in selectedNs && it.n !in candidateSet && it.n !in alreadyInProject
        }
        onApprove(candidateOrdered + extraChosen)
    }

    BackHandler(enabled = !isBusy) { onDismiss() }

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
                                text = if (config.manual) "بحث واختيار بالاسم" else "ترشيح المستفيدين",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Text(
                                text = project.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss, enabled = !isBusy) {
                            Icon(Icons.Rounded.Close, contentDescription = "رجوع")
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = { approveSelected() },
                            enabled = selectedNs.isNotEmpty() && !isBusy,
                            modifier = Modifier.testTag("top_approve_nomination_button")
                        ) {
                            Text(
                                text = "حفظ (${selectedNs.size})",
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
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("رجوع")
                        }
                        Button(
                            onClick = { approveSelected() },
                            enabled = selectedNs.isNotEmpty() && !isBusy,
                            modifier = Modifier
                                .weight(1.45f)
                                .height(48.dp)
                                .testTag("approve_nomination_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("حفظ واعتماد (${selectedNs.size})", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                }
            },
            containerColor = MaterialTheme.colorScheme.background
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                // Pinned Mode Switcher + Search Bar (always visible when nominating)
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
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = !config.manual,
                                onClick = { config = config.copy(manual = false) },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                modifier = Modifier.testTag("nomination_mode_smart")
                            ) {
                                Text("ترشيح ذكي وعادل", fontWeight = FontWeight.Bold)
                            }
                            SegmentedButton(
                                selected = config.manual,
                                onClick = { config = config.copy(manual = true) },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                modifier = Modifier.testTag("nomination_mode_manual")
                            ) {
                                Text("بحث واختيار بالاسم", fontWeight = FontWeight.Bold)
                            }
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("ابحث بالاسم، الهوية، الزوجة، الأبناء، أو رقم الأسرة...") },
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
                                .testTag("nomination_search_input")
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = !showSelectedOnly,
                                onClick = { showSelectedOnly = false },
                                label = { Text("الكل (${visibleCandidates.size + extraSearchMatches.size})") }
                            )
                            FilterChip(
                                selected = showSelectedOnly,
                                onClick = { showSelectedOnly = !showSelectedOnly },
                                label = { Text("المحدّدون فقط (${selectedNs.size})") }
                            )
                            if (!config.manual) {
                                FilterChip(
                                    selected = settingsExpanded,
                                    onClick = { settingsExpanded = !settingsExpanded },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Tune,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = if (settingsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text("معايير الترشيح") }
                                )
                            }
                        }
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        Text(
                            text = "${CampLogic.formatDisplayDate(project.date)}" +
                                if (project.tg.isNotEmpty()) " · ${project.tg.joinToString("، ") { CampLogic.targetLabel(it) }}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (!config.manual) {
                        item {
                            AnimatedVisibility(visible = settingsExpanded) {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text("طريقة الترشيح", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            FilterChip(
                                                selected = config.mode == NominationMode.FILE,
                                                onClick = { config = config.copy(mode = NominationMode.FILE) },
                                                label = { Text("الأقل استفادة أولاً") }
                                            )
                                            FilterChip(
                                                selected = config.mode == NominationMode.SCORE,
                                                onClick = { config = config.copy(mode = NominationMode.SCORE) },
                                                label = { Text("بالنقاط والمعايير") }
                                            )
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            OutlinedTextField(
                                                value = config.targetCount.toString(),
                                                onValueChange = { v ->
                                                    val k = CampLogic.digitsOnly(v).toIntOrNull() ?: 0
                                                    config = config.copy(targetCount = k)
                                                },
                                                label = { Text("العدد المطلوب") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedTextField(
                                                value = config.gapDays.toString(),
                                                onValueChange = { v ->
                                                    val g = CampLogic.digitsOnly(v).toIntOrNull() ?: 0
                                                    config = config.copy(gapDays = g)
                                                },
                                                label = { Text("استبعاد آخر (يوم)") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                modifier = Modifier.weight(1f)
                                            )
                                        }

                                        if (config.mode == NominationMode.FILE) {
                                            OutlinedTextField(
                                                value = config.startFamilyN.toString(),
                                                onValueChange = { v ->
                                                    val s = (CampLogic.digitsOnly(v).toIntOrNull() ?: 1).coerceAtLeast(1)
                                                    config = config.copy(startFamilyN = s)
                                                },
                                                label = { Text("البدء من رقم الأسرة في الملف") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            Text(
                                                text = startFamilyName?.let { "يبدأ من: $it" }
                                                    ?: "سيبدأ من أقرب رقم أكبر في السجل.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = FajrPrimary
                                            )
                                        } else {
                                            Text(
                                                text = "التوازن بين العدالة والحاجة: ${config.balanceSlider}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Slider(
                                                value = config.balanceSlider.toFloat(),
                                                onValueChange = { config = config.copy(balanceSlider = it.toInt()) },
                                                valueRange = 0f..100f,
                                                steps = 9
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text("تدوير الاستفادة", style = MaterialTheme.typography.labelSmall)
                                                Text("الحاجة والفئة", style = MaterialTheme.typography.labelSmall)
                                            }

                                            if (project.tg.isNotEmpty() && project.mode != "only") {
                                                OutlinedTextField(
                                                    value = config.targetQuotaPercent.toString(),
                                                    onValueChange = { v ->
                                                        val q = (CampLogic.digitsOnly(v).toIntOrNull() ?: 0).coerceIn(0, 100)
                                                        config = config.copy(targetQuotaPercent = q)
                                                    },
                                                    label = { Text("حصة الفئات المستهدفة (%)") },
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("مراعاة عدد أفراد الأسرة", style = MaterialTheme.typography.bodyMedium)
                                                Switch(
                                                    checked = config.considerFamilySize,
                                                    onCheckedChange = { config = config.copy(considerFamilySize = it) }
                                                )
                                            }

                                            OutlinedButton(
                                                onClick = { config = config.copy(seed = config.seed + 1) },
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Icon(Icons.Rounded.Casino, contentDescription = null)
                                                Spacer(Modifier.width(6.dp))
                                                Text("إعادة السحب للمتساوين")
                                            }
                                        }
                                    }
                                }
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
                                text = "الظاهر: ${visibleCandidates.size} · المحدّد: ${selectedNs.size}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TextButton(onClick = {
                                    val visibleIds = visibleCandidates.map { it.family.n } + extraSearchMatches.map { it.family.n }
                                    selectedNs = selectedNs + visibleIds
                                }) { Text("تحديد الظاهر") }
                                TextButton(onClick = {
                                    val visibleIds = (visibleCandidates.map { it.family.n } + extraSearchMatches.map { it.family.n }).toSet()
                                    selectedNs = selectedNs - visibleIds
                                }) { Text("إلغاء") }
                            }
                        }
                    }

                    if (visibleCandidates.isEmpty() && extraSearchMatches.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (searchTerms.isNotEmpty()) "لا توجد أسرة غير مضافة مطابقة للبحث «$searchQuery»." else "لا توجد أسر متاحة للترشيح.",
                                    modifier = Modifier.padding(24.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        itemsIndexed(visibleCandidates, key = { _, c -> c.family.n }) { idx, candidate ->
                            CandidateCard(
                                rank = idx + 1,
                                candidate = candidate,
                                searchTerms = searchTerms,
                                isManual = config.manual,
                                isOutOfCriteria = false,
                                mode = config.mode,
                                checked = candidate.family.n in selectedNs,
                                onToggle = {
                                    selectedNs = if (candidate.family.n in selectedNs) {
                                        selectedNs - candidate.family.n
                                    } else {
                                        selectedNs + candidate.family.n
                                    }
                                }
                            )
                        }

                        if (extraSearchMatches.isNotEmpty()) {
                            item {
                                Text(
                                    text = "أسر مطابقة للبحث خارج معايير التصفية (${extraSearchMatches.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = FajrAmber,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                            itemsIndexed(extraSearchMatches, key = { _, c -> "extra_${c.family.n}" }) { idx, candidate ->
                                CandidateCard(
                                    rank = idx + 1,
                                    candidate = candidate,
                                    searchTerms = searchTerms,
                                    isManual = true,
                                    isOutOfCriteria = true,
                                    mode = config.mode,
                                    checked = candidate.family.n in selectedNs,
                                    onToggle = {
                                        selectedNs = if (candidate.family.n in selectedNs) {
                                            selectedNs - candidate.family.n
                                        } else {
                                            selectedNs + candidate.family.n
                                        }
                                    }
                                )
                            }
                        }

                        if (selectedNs.isNotEmpty()) {
                            item {
                                Spacer(Modifier.height(6.dp))
                                Button(
                                    onClick = { approveSelected() },
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("inline_approve_nomination_button")
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("حفظ واعتماد المستفيدين (${selectedNs.size})", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CandidateCard(
    rank: Int,
    candidate: NominationCandidate,
    searchTerms: List<String>,
    isManual: Boolean,
    isOutOfCriteria: Boolean,
    mode: NominationMode,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (checked) FajrPrimaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .testTag("nomination_candidate_${candidate.family.n}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Checkbox(checked = checked, onCheckedChange = { onToggle() })
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = CampLogic.highlight(
                        text = "${candidate.family.name} (#${candidate.family.n})",
                        terms = searchTerms,
                        highlightBg = FajrAmberContainer,
                        highlightFg = FajrOnAmberContainer
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = if (candidate.priorCount == 0) FajrPrimaryContainer else SuccessGreenContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (candidate.priorCount == 0) "لم تستفد" else "الاستفادات: ${candidate.priorCount}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (candidate.priorCount == 0) FajrPrimary else SuccessGreen,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    if (isOutOfCriteria) {
                        Surface(color = FajrAmberContainer, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = "خارج المعايير",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = FajrOnAmberContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (candidate.lastDate.isNotEmpty()) {
                        Text(
                            text = "آخرها ${CampLogic.formatDisplayDate(candidate.lastDate)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (candidate.family.effectiveSize > 0) {
                        Text(
                            text = "${candidate.family.effectiveSize} أفراد",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (candidate.family.id.isNotBlank() || candidate.family.wname.isNotBlank()) {
                    val extraMeta = listOfNotNull(
                        candidate.family.id.takeIf { it.isNotBlank() }?.let { "هوية: $it" },
                        candidate.family.wname.takeIf { it.isNotBlank() && searchTerms.isNotEmpty() }?.let { "الزوجة: $it" }
                    ).joinToString(" · ")
                    if (extraMeta.isNotEmpty()) {
                        Text(
                            text = CampLogic.highlight(extraMeta, searchTerms, FajrAmberContainer, FajrOnAmberContainer),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (candidate.matchedTargets.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        candidate.matchedTargets.forEach { t ->
                            Surface(color = FajrAmberContainer, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = CampLogic.targetLabel(t),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FajrOnAmberContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
            if (!isManual) {
                Text(
                    text = if (mode == NominationMode.FILE) "#$rank" else String.format(Locale.US, "%.1f", candidate.score),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = FajrPrimary
                )
            }
        }
    }
}
