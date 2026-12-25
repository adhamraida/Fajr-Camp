package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.logic.CampLogic
import com.example.data.model.Family
import com.example.data.model.FamilyReorderPlan
import com.example.data.model.ProjectEntry
import com.example.data.model.ReorderMode
import com.example.ui.theme.FajrAmber
import com.example.ui.theme.FajrAmberContainer
import com.example.ui.theme.FajrOnAmberContainer
import com.example.ui.theme.FajrPrimary
import com.example.ui.theme.FajrPrimaryContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FamilyReorderScreen(
    families: List<Family>,
    entries: List<ProjectEntry>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSavePlan: (FamilyReorderPlan, String) -> Unit
) {
    val originalSorted = remember(families) { families.sortedBy { it.n } }
    val orderSignature = remember(originalSorted) {
        originalSorted.map { it.docId.ifBlank { it.n.toString() } to it.n }
    }
    val workingList = remember(orderSignature) {
        mutableStateListOf<Family>().apply { addAll(originalSorted) }
    }
    val originalNumberByDocId = remember(orderSignature) {
        originalSorted.associate { it.docId.ifBlank { it.n.toString() } to it.n }
    }

    var searchQuery by remember { mutableStateOf("") }
    var moveDialogTarget by remember { mutableStateOf<Family?>(null) }
    var showPickAndMoveDialog by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    var draggingKey by remember { mutableStateOf<String?>(null) }
    var draggingOffsetY by remember { mutableFloatStateOf(0f) }

    val searchTerms = remember(searchQuery) { CampLogic.searchTerms(searchQuery) }
    val isFiltering = searchTerms.isNotEmpty()

    val currentPlan = remember(originalSorted, workingList.toList(), entries) {
        CampLogic.computeReorderPlanFromList(originalSorted, workingList.toList(), entries)
    }

    val displayedEntries = remember(workingList.toList(), searchTerms) {
        workingList.mapIndexedNotNull { idx, fam ->
            if (searchTerms.isEmpty() || CampLogic.matchesSearch(fam, searchTerms)) {
                idx to fam
            } else {
                null
            }
        }
    }

    fun moveItemIndex(fromIdx: Int, toIdx: Int) {
        if (fromIdx == toIdx) return
        if (fromIdx !in workingList.indices || toIdx !in workingList.indices) return
        val item = workingList.removeAt(fromIdx)
        workingList.add(toIdx, item)
    }

    fun saveNow() {
        if (currentPlan.isEmpty || isBusy) return
        val summary = currentPlan.familyChanges.take(3)
            .joinToString("، ") { "${it.familyName} (#${it.oldN}→#${it.newN})" }
        onSavePlan(currentPlan, summary.ifBlank { "إعادة ترتيب الأسر" })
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
                                text = "تعديل ترتيب الأسر",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Text(
                                text = if (currentPlan.isEmpty) {
                                    "إجمالي الأسر: ${workingList.size}"
                                } else {
                                    "تعديلات غير محفوظة: ${currentPlan.familyChanges.size} أسرة"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (currentPlan.isEmpty) MaterialTheme.colorScheme.onSurfaceVariant else FajrAmber,
                                maxLines = 1
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss, enabled = !isBusy) {
                            Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = { saveNow() },
                            enabled = !currentPlan.isEmpty && !isBusy,
                            modifier = Modifier.testTag("top_save_reorder_button")
                        ) {
                            Text(
                                text = if (currentPlan.isEmpty) "حفظ" else "حفظ (${currentPlan.familyChanges.size})",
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
                            onClick = {
                                workingList.clear()
                                workingList.addAll(originalSorted)
                            },
                            enabled = !currentPlan.isEmpty && !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("reset_reorder_button")
                        ) {
                            Icon(Icons.Rounded.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تراجع", maxLines = 1)
                        }
                        Button(
                            onClick = { saveNow() },
                            enabled = !currentPlan.isEmpty && !isBusy,
                            modifier = Modifier
                                .weight(1.45f)
                                .height(48.dp)
                                .testTag("save_reorder_button")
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
                                Text(
                                    text = if (currentPlan.isEmpty) "لا توجد تعديلات" else "حفظ الترتيب (${currentPlan.familyChanges.size})",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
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
                // Pinned Instructions + Move-by-Number Action + Search Bar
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = FajrPrimaryContainer.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = if (isFiltering) {
                                        "اضغط «نقل» لنقل الأسرة لأي رقم مع إزاحة الباقي أو التبديل."
                                    } else {
                                        "اسحب المقبض، أو استخدم الأسهم، أو اضغط «نقل» لاختيار الرقم."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FajrPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                            Button(
                                onClick = { showPickAndMoveDialog = true },
                                enabled = workingList.size >= 2 && !isBusy,
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("open_move_by_number_button")
                            ) {
                                Icon(Icons.Rounded.SwapVert, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("نقل برقم", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("ابحث بالاسم أو الهوية أو الرقم للانتقال السريع...") },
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
                                .testTag("reorder_search_input")
                        )
                    }
                }

                if (displayedEntries.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "لا توجد أسرة مطابقة للبحث «$searchQuery».",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(
                            items = displayedEntries,
                            key = { _, (_, fam) -> fam.docId.ifBlank { fam.n.toString() } }
                        ) { _, (actualIndex, family) ->
                            val itemKey = family.docId.ifBlank { family.n.toString() }
                            val originalN = originalNumberByDocId[itemKey] ?: family.n
                            val displayPos = actualIndex + 1
                            val isMoved = displayPos != originalN
                            val isDragging = draggingKey == itemKey

                            ReorderFamilyCard(
                                family = family,
                                currentPosition = displayPos,
                                originalNumber = originalN,
                                isMoved = isMoved,
                                canDrag = !isFiltering && !isBusy,
                                isDragging = isDragging,
                                dragOffsetY = if (isDragging) draggingOffsetY else 0f,
                                canMoveUp = !isFiltering && actualIndex > 0 && !isBusy,
                                canMoveDown = !isFiltering && actualIndex < workingList.lastIndex && !isBusy,
                                onMoveUp = { moveItemIndex(actualIndex, actualIndex - 1) },
                                onMoveDown = { moveItemIndex(actualIndex, actualIndex + 1) },
                                onOpenMoveDialog = {
                                    moveDialogTarget = family.copy(n = displayPos)
                                },
                                dragHandleModifier = if (!isFiltering && !isBusy) {
                                    Modifier.pointerInput(itemKey) {
                                        detectDragGestures(
                                            onDragStart = {
                                                draggingKey = itemKey
                                                draggingOffsetY = 0f
                                            },
                                            onDragEnd = {
                                                draggingKey = null
                                                draggingOffsetY = 0f
                                            },
                                            onDragCancel = {
                                                draggingKey = null
                                                draggingOffsetY = 0f
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                draggingOffsetY += dragAmount.y
                                                val currentListIdx = workingList.indexOfFirst {
                                                    it.docId.ifBlank { it.n.toString() } == itemKey
                                                }
                                                if (currentListIdx < 0) return@detectDragGestures

                                                val visible = listState.layoutInfo.visibleItemsInfo
                                                val activeInfo = visible.firstOrNull { it.key == itemKey }
                                                    ?: return@detectDragGestures
                                                val activeCenter = activeInfo.offset + draggingOffsetY + activeInfo.size / 2f

                                                val viewportHeight = listState.layoutInfo.viewportEndOffset -
                                                    listState.layoutInfo.viewportStartOffset
                                                val edgeThreshold = 140f
                                                if (activeInfo.offset + draggingOffsetY < edgeThreshold) {
                                                    coroutineScope.launch { listState.scrollBy(-24f) }
                                                } else if (activeInfo.offset + draggingOffsetY + activeInfo.size > viewportHeight - edgeThreshold) {
                                                    coroutineScope.launch { listState.scrollBy(24f) }
                                                }

                                                val nextInfo = visible.firstOrNull { it.index == activeInfo.index + 1 }
                                                val prevInfo = visible.firstOrNull { it.index == activeInfo.index - 1 }

                                                if (nextInfo != null && activeCenter > nextInfo.offset + nextInfo.size / 2f) {
                                                    val shift = nextInfo.offset - activeInfo.offset
                                                    moveItemIndex(currentListIdx, currentListIdx + 1)
                                                    draggingOffsetY -= shift
                                                } else if (prevInfo != null && activeCenter < prevInfo.offset + prevInfo.size / 2f) {
                                                    val shift = activeInfo.offset - prevInfo.offset
                                                    moveItemIndex(currentListIdx, currentListIdx - 1)
                                                    draggingOffsetY += shift
                                                }
                                            }
                                        )
                                    }
                                } else Modifier,
                                modifier = Modifier
                                    .then(
                                        if (isDragging) {
                                            Modifier.zIndex(10f)
                                        } else {
                                            Modifier.animateItem(
                                                fadeInSpec = null,
                                                fadeOutSpec = null,
                                                placementSpec = spring(
                                                    stiffness = Spring.StiffnessMediumLow
                                                )
                                            )
                                        }
                                    )
                            )
                        }
                    }
                }
            }
        }
    }

    // Move specific family inside workingList (staged until Save is tapped)
    moveDialogTarget?.let { targetFam ->
        val stagedFamilies = remember(workingList.toList()) {
            workingList.mapIndexed { idx, fam -> fam.copy(n = idx + 1) }
        }
        MoveFamilyDialog(
            initialFamily = targetFam,
            allFamilies = stagedFamilies,
            entries = entries,
            isBusy = isBusy,
            confirmLabel = "تطبيق النقل",
            onDismiss = { moveDialogTarget = null },
            onConfirmPlan = { plan, _ ->
                val updated = CampLogic.applyReorderPlanToList(stagedFamilies, plan)
                workingList.clear()
                workingList.addAll(updated)
                moveDialogTarget = null
            }
        )
    }

    // Pick any family from top button and move it inside workingList
    if (showPickAndMoveDialog) {
        val stagedFamilies = remember(workingList.toList()) {
            workingList.mapIndexed { idx, fam -> fam.copy(n = idx + 1) }
        }
        MoveFamilyDialog(
            initialFamily = null,
            allFamilies = stagedFamilies,
            entries = entries,
            isBusy = isBusy,
            confirmLabel = "تطبيق النقل",
            onDismiss = { showPickAndMoveDialog = false },
            onConfirmPlan = { plan, _ ->
                val updated = CampLogic.applyReorderPlanToList(stagedFamilies, plan)
                workingList.clear()
                workingList.addAll(updated)
                showPickAndMoveDialog = false
            }
        )
    }
}

@Composable
private fun ReorderFamilyCard(
    family: Family,
    currentPosition: Int,
    originalNumber: Int,
    isMoved: Boolean,
    canDrag: Boolean,
    isDragging: Boolean,
    dragOffsetY: Float,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onOpenMoveDialog: () -> Unit,
    dragHandleModifier: Modifier,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = when {
                isDragging -> FajrPrimaryContainer
                isMoved -> FajrAmberContainer.copy(alpha = 0.28f)
                else -> MaterialTheme.colorScheme.surface
            }
        ),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (isDragging) 10.dp else 1.dp
        ),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = dragOffsetY
                val scale = if (isDragging) 1.02f else 1f
                scaleX = scale
                scaleY = scale
            }
            .testTag("reorder_card_${family.docId.ifBlank { family.n.toString() }}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (canDrag) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = dragHandleModifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = "اسحب لتغيير الترتيب",
                        tint = if (isDragging) FajrPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Position badge
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isMoved) FajrAmberContainer else FajrPrimaryContainer.copy(alpha = 0.7f))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "#$currentPosition",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isMoved) FajrOnAmberContainer else FajrPrimary
                )
                if (isMoved) {
                    Text(
                        text = "كان #$originalNumber",
                        style = MaterialTheme.typography.labelSmall,
                        color = FajrOnAmberContainer
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = family.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (family.id.isNotBlank()) {
                        Text(
                            text = family.id,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (family.effectiveSize > 0) {
                        Text(
                            text = "${family.effectiveSize} أفراد",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Move to specific number
            IconButton(
                onClick = onOpenMoveDialog,
                modifier = Modifier.testTag("move_btn_${currentPosition}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapVert,
                    contentDescription = "نقل إلى رقم محدد",
                    tint = FajrPrimary
                )
            }

            if (canDrag) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = onMoveUp,
                        enabled = canMoveUp,
                        modifier = Modifier.testTag("move_up_${currentPosition}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "تحريك للأعلى"
                        )
                    }
                    IconButton(
                        onClick = onMoveDown,
                        enabled = canMoveDown,
                        modifier = Modifier.testTag("move_down_${currentPosition}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "تحريك للأسفل"
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoveFamilyDialog(
    initialFamily: Family?,
    allFamilies: List<Family>,
    entries: List<ProjectEntry>,
    isBusy: Boolean,
    confirmLabel: String = "حفظ النقل الآن",
    onDismiss: () -> Unit,
    onConfirmPlan: (FamilyReorderPlan, String) -> Unit
) {
    val sorted = remember(allFamilies) { allFamilies.sortedBy { it.n } }
    var selectedFamily by remember(initialFamily, sorted) { mutableStateOf(initialFamily) }
    var pickerQuery by remember { mutableStateOf("") }
    var targetText by remember(selectedFamily) {
        mutableStateOf(selectedFamily?.n?.toString().orEmpty())
    }
    var mode by remember { mutableStateOf(ReorderMode.SHIFT) }

    val targetNum = CampLogic.digitsOnly(targetText).toIntOrNull()
    val maxPos = sorted.size.coerceAtLeast(1)

    val previewPlan = remember(selectedFamily, targetNum, mode, sorted, entries) {
        val fam = selectedFamily
        if (fam == null || targetNum == null || targetNum < 1) {
            null
        } else {
            CampLogic.computeMovePlan(sorted, entries, fam, targetNum, mode)
        }
    }

    val previewTargetFamily = remember(sorted, targetNum, selectedFamily) {
        val famKey = selectedFamily?.docId?.ifBlank { selectedFamily?.n.toString() }
        sorted.firstOrNull {
            it.n == targetNum && it.docId.ifBlank { it.n.toString() } != famKey
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (initialFamily == null && selectedFamily != null) {
                    IconButton(onClick = { selectedFamily = null }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "اختيار أسرة أخرى")
                    }
                }
                Text(
                    text = if (selectedFamily == null) "اختر الأسرة المراد نقلها" else "نقل ترتيب الأسرة",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            if (selectedFamily == null) {
                val terms = CampLogic.searchTerms(pickerQuery)
                val filtered = sorted.filter { CampLogic.matchesSearch(it, terms) }.take(40)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = pickerQuery,
                        onValueChange = { pickerQuery = it },
                        placeholder = { Text("ابحث بالاسم أو الرقم...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        filtered.forEach { fam ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedFamily = fam }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "#${fam.n}",
                                        fontWeight = FontWeight.ExtraBold,
                                        color = FajrPrimary
                                    )
                                    Text(
                                        text = fam.name,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                        if (filtered.isEmpty()) {
                            Text(
                                text = "لا توجد أسرة مطابقة.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            } else {
                val fam = selectedFamily!!
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = FajrPrimaryContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(fam.name, fontWeight = FontWeight.Bold)
                            Text(
                                text = "الترتيب الحالي: #${fam.n} (من أصل ${sorted.size} أسرة)",
                                style = MaterialTheme.typography.bodySmall,
                                color = FajrPrimary
                            )
                        }
                    }

                    Text("طريقة النقل", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = mode == ReorderMode.SHIFT,
                            onClick = { mode = ReorderMode.SHIFT },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            modifier = Modifier.testTag("reorder_mode_shift")
                        ) {
                            Text("إزاحة الترتيب", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        SegmentedButton(
                            selected = mode == ReorderMode.SWAP,
                            onClick = { mode = ReorderMode.SWAP },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            modifier = Modifier.testTag("reorder_mode_swap")
                        ) {
                            Text("تبديل مع الرقم", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }

                    Text("الرقم / الموقع الجديد", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        IconButton(
                            onClick = {
                                val next = ((targetNum ?: fam.n) - 1).coerceAtLeast(1)
                                targetText = next.toString()
                            }
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "إنقاص الرقم")
                        }
                        OutlinedTextField(
                            value = targetText,
                            onValueChange = { v -> targetText = CampLogic.digitsOnly(v).take(6) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            label = { Text("1 - $maxPos") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("move_target_number_input")
                        )
                        IconButton(
                            onClick = {
                                val next = ((targetNum ?: fam.n) + 1).coerceAtMost(maxPos)
                                targetText = next.toString()
                            }
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "زيادة الرقم")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = targetNum == 1,
                            onClick = { targetText = "1" },
                            label = { Text("الأول (#1)") }
                        )
                        FilterChip(
                            selected = targetNum == maxPos,
                            onClick = { targetText = maxPos.toString() },
                            label = { Text("الأخير (#$maxPos)") }
                        )
                    }

                    // Live preview box
                    val plan = previewPlan
                    if (plan != null && !plan.isEmpty) {
                        val movedInfo = plan.familyChanges.firstOrNull {
                            it.docId == fam.docId.ifBlank { fam.n.toString() }
                        }
                        val shiftCount = (plan.familyChanges.size - 1).coerceAtLeast(0)
                        Surface(
                            color = SuccessGreenContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "معاينة التغيير:",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = SuccessGreen
                                )
                                val desc = when {
                                    mode == ReorderMode.SWAP && previewTargetFamily != null ->
                                        "سيتم تبديل موقع «${fam.name}» (#${fam.n}) مع «${previewTargetFamily.name}» (#${previewTargetFamily.n})."
                                    mode == ReorderMode.SWAP ->
                                        "سيتغير رقم «${fam.name}» من #${fam.n} إلى #${movedInfo?.newN ?: targetNum}."
                                    movedInfo != null && movedInfo.newN < movedInfo.oldN ->
                                        "ستنتقل «${fam.name}» من #${movedInfo.oldN} إلى #${movedInfo.newN}، وستُزاح $shiftCount أسر للأسفل بمقدار خانة واحدة."
                                    movedInfo != null && movedInfo.newN > movedInfo.oldN ->
                                        "ستنتقل «${fam.name}» من #${movedInfo.oldN} إلى #${movedInfo.newN}، وستُزاح $shiftCount أسر للأعلى بمقدار خانة واحدة."
                                    else -> "سيتم تحديث ترتيب ${plan.familyChanges.size} أسرة."
                                }
                                Text(text = desc, style = MaterialTheme.typography.bodySmall)
                                if (plan.entryChanges.isNotEmpty()) {
                                    Text(
                                        text = "سيتم تلقائياً تحديث رقم الأسرة في ${plan.entryChanges.size} سجل استفادة بالمشاريع دون فقدان أي بيانات.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else if (targetNum != null && targetNum == fam.n) {
                        Text(
                            text = "اختر رقماً مختلفاً عن الترتيب الحالي (#${fam.n}).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (selectedFamily != null) {
                Button(
                    onClick = {
                        val fam = selectedFamily ?: return@Button
                        val plan = previewPlan ?: return@Button
                        if (!plan.isEmpty) {
                            val modeLabel = if (mode == ReorderMode.SWAP) "تبديل" else "إزاحة"
                            val summary = "$modeLabel: ${fam.name} (#${fam.n} → #$targetNum)"
                            onConfirmPlan(plan, summary)
                        }
                    },
                    enabled = !isBusy && previewPlan != null && !previewPlan.isEmpty,
                    modifier = Modifier.testTag("confirm_move_family_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text(confirmLabel, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("إلغاء")
            }
        }
    )
}
