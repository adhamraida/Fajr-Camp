package com.example.ui.navigation

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.excel.CampBackupImport
import com.example.data.excel.ProjectImportMatchResult
import com.example.data.model.AppUser
import com.example.data.model.Family
import com.example.data.model.FamilyWithBenefits
import com.example.data.model.MainTab
import com.example.data.model.Project
import com.example.data.model.ProjectEntry
import com.example.data.model.RecipientType
import com.example.ui.screens.AdminUsersDialog
import com.example.ui.screens.AuditLogDialog
import com.example.ui.screens.BenefitsReportScreen
import com.example.ui.screens.ConfirmBackupImportDialog
import com.example.ui.screens.DataMenuSheet
import com.example.ui.screens.DeliveryBottomSheet
import com.example.ui.screens.FamiliesScreen
import com.example.ui.screens.FamilyDetailDialog
import com.example.ui.screens.FamilyFormDialog
import com.example.ui.screens.FamilyReorderScreen
import com.example.ui.screens.LiveDeliveryScreen
import com.example.ui.screens.MoveFamilyDialog
import com.example.ui.screens.NominationDialog
import com.example.ui.screens.PersonStatementDialog
import com.example.ui.screens.ProjectDetailDialog
import com.example.ui.screens.ProjectFormDialog
import com.example.ui.screens.ProjectImportPreviewDialog
import com.example.ui.screens.ProjectsScreen
import com.example.ui.viewmodel.AidViewModel

@Composable
fun AlFajrMainShell(
    viewModel: AidViewModel,
    currentUser: AppUser,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val canDeliver by viewModel.canDeliver.collectAsStateWithLifecycle()
    val allFamilies by viewModel.families.collectAsStateWithLifecycle()
    val filteredFamilies by viewModel.filteredFamilies.collectAsStateWithLifecycle()
    val familyFilter by viewModel.familyFilter.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val historyByFamilyN by viewModel.historyByFamilyN.collectAsStateWithLifecycle()
    val campStats by viewModel.campStats.collectAsStateWithLifecycle()
    val roundSummaries by viewModel.roundSummaries.collectAsStateWithLifecycle()
    val rankedFamilies by viewModel.rankedFamilies.collectAsStateWithLifecycle()
    val reportsFilter by viewModel.reportsFilter.collectAsStateWithLifecycle()
    val allUsers by viewModel.allUsers.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val syncBadge by viewModel.syncBadge.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val deliveringEntryIds by viewModel.deliveringEntryIds.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainTab.FAMILIES) }

    // Modal states
    var detailFamilyN by remember { mutableStateOf<Int?>(null) }
    var editingFamily by remember { mutableStateOf<Pair<Family?, Pair<String?, String?>>?>(null) }
    var showReorderScreen by remember { mutableStateOf(false) }
    var movingFamily by remember { mutableStateOf<Family?>(null) }
    var activeProjectId by remember { mutableStateOf<String?>(null) }
    var liveDeliveryProjectId by remember { mutableStateOf<String?>(null) }
    var editingProject by remember { mutableStateOf<Project?>(null) }
    var showNewProjectForm by remember { mutableStateOf(false) }
    var nominationState by remember { mutableStateOf<Pair<Project, Boolean>?>(null) }
    var deliveryRequest by remember { mutableStateOf<Triple<Project, ProjectEntry, RecipientType?>?>(null) }
    var projectImportPreview by remember { mutableStateOf<Pair<Project, ProjectImportMatchResult>?>(null) }
    var personStatement by remember { mutableStateOf<FamilyWithBenefits?>(null) }
    var showDataMenu by remember { mutableStateOf(false) }
    var showAdminUsers by remember { mutableStateOf(false) }
    var showAuditLogs by remember { mutableStateOf(false) }
    var pendingBackupImport by remember { mutableStateOf<CampBackupImport?>(null) }
    var importTargetProject by remember { mutableStateOf<Project?>(null) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.shareUriEvents.collect { (uri, mime) ->
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "مشاركة أو حفظ الملف"))
        }
    }

    val projectFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val targetProj = importTargetProject
        importTargetProject = null
        if (uri != null && targetProj != null) {
            viewModel.matchProjectImportUri(uri, targetProj) { res ->
                res.onSuccess { match ->
                    projectImportPreview = targetProj to match
                }.onFailure { err ->
                    // Handled via message snackbar
                }
            }
        }
    }

    val backupFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.parseBackupOrFamiliesUri(uri) { res ->
                res.onSuccess { parsed ->
                    pendingBackupImport = parsed
                }
            }
        }
    }

    val tabIcons = mapOf(
        MainTab.FAMILIES to Icons.Rounded.Groups,
        MainTab.PROJECTS to Icons.Rounded.Inventory2,
        MainTab.REPORTS to Icons.Rounded.Assessment
    )

    val showSeedOffer = isAdmin &&
        syncBadge.serverConfirmedFamilies &&
        syncBadge.serverConfirmedProjects &&
        allFamilies.isEmpty() &&
        projects.isEmpty()

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        MainTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = tabIcons.getValue(tab),
                                        contentDescription = tab.labelAr
                                    )
                                },
                                label = { Text(tab.labelAr) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding())
            ) {
                if (useRail) {
                    NavigationRail {
                        MainTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = tabIcons.getValue(tab),
                                        contentDescription = tab.labelAr
                                    )
                                },
                                label = { Text(tab.labelAr) },
                                modifier = Modifier.testTag("rail_${tab.route}")
                            )
                        }
                    }
                }

                when (currentTab) {
                    MainTab.FAMILIES -> FamiliesScreen(
                        allFamilies = allFamilies,
                        filteredFamilies = filteredFamilies,
                        filterState = familyFilter,
                        historyByFamilyN = historyByFamilyN,
                        syncBadge = syncBadge,
                        isAdmin = isAdmin,
                        isBusy = isBusy,
                        showSeedOffer = showSeedOffer,
                        onQueryChange = viewModel::updateFamilyQuery,
                        onToggleSex = viewModel::toggleFamilySex,
                        onToggleStatus = viewModel::toggleFamilyStatus,
                        onToggleCategory = viewModel::toggleFamilyCategory,
                        onClearFilters = viewModel::clearFamilyFilters,
                        onSortChange = viewModel::updateFamilySort,
                        onUploadInitialSeed = viewModel::uploadInitialCampSeed,
                        onOpenMenu = { showDataMenu = true },
                        onFamilyClick = { fam -> detailFamilyN = fam.n },
                        onAddFamily = { preName, preId -> editingFamily = null to (preName to preId) },
                        onEditFamily = { fam -> editingFamily = fam to (null to null) },
                        onOpenReorder = { showReorderScreen = true }
                    )

                    MainTab.PROJECTS -> ProjectsScreen(
                        projects = projects,
                        entries = entries,
                        roundSummaries = roundSummaries,
                        campStats = campStats,
                        isAdmin = isAdmin,
                        onOpenMenu = { showDataMenu = true },
                        onProjectClick = { proj -> activeProjectId = proj.docId },
                        onNewProjectClick = { showNewProjectForm = true }
                    )

                    MainTab.REPORTS -> BenefitsReportScreen(
                        rankedFamilies = rankedFamilies,
                        totalFamiliesCount = allFamilies.size,
                        filterState = reportsFilter,
                        campStats = campStats,
                        roundSummaries = roundSummaries,
                        onQueryChange = viewModel::updateReportsQuery,
                        onFilterChange = viewModel::updateReportsFilter,
                        onExactCountFilterChange = viewModel::updateReportsExactCount,
                        onSortChange = viewModel::updateReportsSort,
                        onFamilyStatementClick = { item -> personStatement = item },
                        onExportFamRankings = viewModel::exportFamRankingsExcel,
                        onExportCampReport = viewModel::exportCampReportExcel,
                        onOpenMenu = { showDataMenu = true }
                    )
                }
            }
        }
    }

    // Family Detail Dialog
    detailFamilyN?.let { n ->
        val fam = allFamilies.firstOrNull { it.n == n }
        if (fam != null) {
            FamilyDetailDialog(
                family = fam,
                benefits = historyByFamilyN[fam.n].orEmpty(),
                isAdmin = isAdmin,
                onDismiss = { detailFamilyN = null },
                onEdit = {
                    detailFamilyN = null
                    editingFamily = fam to (null to null)
                },
                onMovePosition = {
                    movingFamily = fam
                },
                onDelete = {
                    viewModel.deleteFamily(fam) { detailFamilyN = null }
                }
            )
        }
    }

    // Direct Move Family Dialog (opened from Family Detail)
    movingFamily?.let { fam ->
        MoveFamilyDialog(
            initialFamily = fam,
            allFamilies = allFamilies,
            entries = entries,
            isBusy = isBusy,
            confirmLabel = "حفظ النقل الآن",
            onDismiss = { movingFamily = null },
            onConfirmPlan = { plan, summary ->
                val movedDocId = fam.docId.ifBlank { fam.n.toString() }
                val newN = plan.familyChanges.firstOrNull { it.docId == movedDocId }?.newN
                viewModel.reorderFamilies(plan, summary) {
                    movingFamily = null
                    if (newN != null && detailFamilyN == fam.n) {
                        detailFamilyN = newN
                    }
                }
            }
        )
    }

    // Full-screen Family Reorder Screen
    if (showReorderScreen) {
        FamilyReorderScreen(
            families = allFamilies,
            entries = entries,
            isBusy = isBusy,
            onDismiss = { showReorderScreen = false },
            onSavePlan = { plan, summary ->
                viewModel.reorderFamilies(plan, summary) {
                    showReorderScreen = false
                }
            }
        )
    }

    // Add/Edit Family Form Dialog
    editingFamily?.let { (initial, prefill) ->
        val nextN = remember(allFamilies) { (allFamilies.maxOfOrNull { it.n } ?: 0) + 1 }
        FamilyFormDialog(
            initialFamily = initial,
            prefillName = prefill.first,
            prefillId = prefill.second,
            existingFamilies = allFamilies,
            suggestedNextN = nextN,
            onDismiss = { editingFamily = null },
            onSave = { fam, isNew ->
                viewModel.saveFamily(fam, isNew) {
                    editingFamily = null
                }
            }
        )
    }

    // Project Detail Dialog
    activeProjectId?.let { pid ->
        val proj = projects.firstOrNull { it.docId == pid }
        if (proj != null) {
            val projEntries = entries.filter { it.projectId == pid }
            ProjectDetailDialog(
                project = proj,
                entries = projEntries,
                families = allFamilies,
                isAdmin = isAdmin,
                canDeliver = canDeliver,
                onDismiss = { activeProjectId = null },
                onEditProject = { editingProject = proj },
                onDeleteProject = {
                    viewModel.deleteProject(proj) { activeProjectId = null }
                },
                onStartLiveDelivery = { liveDeliveryProjectId = proj.docId },
                onOpenNomination = { manual -> nominationState = proj to manual },
                onImportExcel = {
                    importTargetProject = proj
                    projectFileLauncher.launch(
                        arrayOf(
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                            "text/csv",
                            "text/comma-separated-values",
                            "text/plain",
                            "*/*"
                        )
                    )
                },
                onExportExcel = { viewModel.exportProjectExcel(proj) },
                onMarkAllDeliveredSelf = { viewModel.markAllDeliveredSelf(proj) },
                onDeliverEntryClick = { entry -> deliveryRequest = Triple(proj, entry, null) },
                onRemoveEntry = { entry -> viewModel.removeBeneficiaryFromProject(proj, entry) }
            )
        }
    }

    // Live Multi-User Field Delivery Mode
    liveDeliveryProjectId?.let { pid ->
        val proj = projects.firstOrNull { it.docId == pid }
        if (proj != null) {
            val projEntries = entries.filter { it.projectId == pid }
            LiveDeliveryScreen(
                project = proj,
                entries = projEntries,
                families = allFamilies,
                syncBadge = syncBadge,
                deliveringEntryIds = deliveringEntryIds,
                onDismiss = { liveDeliveryProjectId = null },
                onQuickSelfDeliver = { entry ->
                    viewModel.recordDelivery(
                        project = proj,
                        entry = entry,
                        got = true,
                        recipientType = RecipientType.SELF,
                        proxyName = "",
                        proxyNationalId = "",
                        proxyRelation = "",
                        aidItem = entry.aidItem.ifBlank { proj.type.ifBlank { "مساعدة" } },
                        quantity = entry.quantity.coerceAtLeast(1),
                        unit = entry.unit.ifBlank { "طرد" },
                        notes = entry.notes,
                        preventDuplicateOverwrite = true
                    )
                },
                onQuickProxyDeliver = { entry ->
                    deliveryRequest = Triple(proj, entry, RecipientType.PROXY)
                },
                onOpenDeliveryDetails = { entry ->
                    deliveryRequest = Triple(proj, entry, null)
                }
            )
        }
    }

    // Create / Edit Project Dialog
    if (showNewProjectForm || editingProject != null) {
        val suggestedRound = remember(roundSummaries) {
            roundSummaries.maxOfOrNull { it.roundNumber } ?: 1
        }
        ProjectFormDialog(
            initialProject = editingProject,
            families = allFamilies,
            suggestedNextRound = suggestedRound,
            isBusy = isBusy,
            onDismiss = {
                showNewProjectForm = false
                editingProject = null
            },
            onSave = { proj, isNew, openNominationAfter ->
                viewModel.saveProject(proj, isNew) { newId ->
                    showNewProjectForm = false
                    editingProject = null
                    activeProjectId = newId
                    if (openNominationAfter) {
                        nominationState = proj.copy(docId = newId) to false
                    }
                }
            }
        )
    }

    // Nomination Dialog
    nominationState?.let { (proj, manual) ->
        val projEntries = entries.filter { it.projectId == proj.docId }
        NominationDialog(
            project = proj,
            manualInitial = manual,
            families = allFamilies,
            existingEntries = projEntries,
            historyByFamilyN = historyByFamilyN,
            isBusy = isBusy,
            onDismiss = { nominationState = null },
            onApprove = { chosen ->
                viewModel.addBeneficiariesToProject(proj, chosen) {
                    nominationState = null
                }
            }
        )
    }

    // Delivery Bottom Sheet (Self vs Proxy)
    deliveryRequest?.let { (proj, entry, initialRecType) ->
        val fam = allFamilies.firstOrNull { it.n == entry.familyN }
        DeliveryBottomSheet(
            project = proj,
            entry = entry,
            family = fam,
            initialRecipientType = initialRecType,
            isBusy = isBusy || entry.docId in deliveringEntryIds,
            onDismiss = { deliveryRequest = null },
            onConfirmDelivery = { got, recType, pName, pId, pRel, aidItem, qty, unit, notes ->
                viewModel.recordDelivery(
                    project = proj,
                    entry = entry,
                    got = got,
                    recipientType = recType,
                    proxyName = pName,
                    proxyNationalId = pId,
                    proxyRelation = pRel,
                    aidItem = aidItem,
                    quantity = qty,
                    unit = unit,
                    notes = notes,
                    preventDuplicateOverwrite = !entry.got && got
                ) {
                    deliveryRequest = null
                }
            }
        )
    }

    // Project Import Match Preview Dialog
    projectImportPreview?.let { (proj, match) ->
        ProjectImportPreviewDialog(
            project = proj,
            result = match,
            onDismiss = { projectImportPreview = null },
            onApprove = { toAdd ->
                viewModel.addBeneficiariesToProject(proj, toAdd) {
                    projectImportPreview = null
                }
            }
        )
    }

    // Person Benefit Statement Dialog
    personStatement?.let { item ->
        PersonStatementDialog(
            item = item,
            onDismiss = { personStatement = null },
            onOpenFamilyRecord = { fam ->
                personStatement = null
                detailFamilyN = fam.n
            },
            onExportPersonExcel = viewModel::exportPersonStatementExcel
        )
    }

    // Data & Admin Menu Sheet
    if (showDataMenu) {
        DataMenuSheet(
            currentUser = currentUser,
            isAdmin = isAdmin,
            syncBadge = syncBadge,
            allFamiliesCount = allFamilies.size,
            filteredFamiliesCount = filteredFamilies.size,
            onDismiss = { showDataMenu = false },
            onOpenUsersManagement = {
                showDataMenu = false
                showAdminUsers = true
            },
            onOpenAuditLogs = {
                showDataMenu = false
                showAuditLogs = true
            },
            onExportFamiliesExcel = { onlyFiltered, includeKids ->
                showDataMenu = false
                viewModel.exportFamiliesExcel(onlyFiltered, includeKids)
            },
            onExportJsonBackup = {
                showDataMenu = false
                viewModel.exportJsonBackup()
            },
            onImportFamiliesOrBackup = {
                showDataMenu = false
                backupFileLauncher.launch(arrayOf("application/json", "text/csv", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "*/*"))
            },
            onSignOut = {
                showDataMenu = false
                onSignOut()
            }
        )
    }

    if (showAdminUsers) {
        AdminUsersDialog(
            users = allUsers,
            currentUid = currentUser.uid,
            onDismiss = { showAdminUsers = false },
            onUpdateRole = viewModel::updateUserRole
        )
    }

    if (showAuditLogs) {
        AuditLogDialog(
            logs = auditLogs,
            onDismiss = { showAuditLogs = false }
        )
    }

    pendingBackupImport?.let { backup ->
        ConfirmBackupImportDialog(
            backup = backup,
            onDismiss = { pendingBackupImport = null },
            onConfirm = {
                viewModel.applyCampBackupImport(backup) {
                    pendingBackupImport = null
                }
            }
        )
    }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(androidx.compose.ui.Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 76.dp, start = 12.dp, end = 12.dp)
        )
    }
}
