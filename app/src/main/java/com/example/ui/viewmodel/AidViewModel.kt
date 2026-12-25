package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.excel.CampBackupImport
import com.example.data.excel.ExcelParser
import com.example.data.excel.ProjectImportMatchResult
import com.example.data.excel.XlsxExporter
import com.example.data.firebase.authStateFlow
import com.example.data.logic.CampLogic
import com.example.data.model.AppUser
import com.example.data.model.AuditLog
import com.example.data.model.BenefitRecord
import com.example.data.model.BenefitsFilter
import com.example.data.model.BenefitsSort
import com.example.data.model.CampModuleConfig
import com.example.data.model.CampStats
import com.example.data.model.Family
import com.example.data.model.FamilyReorderPlan
import com.example.data.model.FamilySortOption
import com.example.data.model.FamilyWithBenefits
import com.example.data.model.Project
import com.example.data.model.ProjectEntry
import com.example.data.model.RecipientType
import com.example.data.model.RoundSummary
import com.example.data.model.UserRole
import com.example.data.repository.AidRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class AuthGateState {
    data object Loading : AuthGateState()
    data object SignedOut : AuthGateState()
    data class Error(val message: String) : AuthGateState()
    data class Pending(val user: AppUser) : AuthGateState()
    data class Approved(val user: AppUser) : AuthGateState()
}

data class FamilyFilterState(
    val query: String = "",
    val sex: String = "",
    val status: String = "",
    val category: String = "",
    val sort: FamilySortOption = FamilySortOption.BY_NUMBER
)

data class ReportsFilterState(
    val query: String = "",
    val filter: BenefitsFilter = BenefitsFilter.ALL,
    val exactCount: Int? = null,
    val sort: BenefitsSort = BenefitsSort.MOST
)

data class SyncBadgeState(
    val fromCache: Boolean = true,
    val hasPendingWrites: Boolean = false,
    val serverConfirmedFamilies: Boolean = false,
    val serverConfirmedProjects: Boolean = false
) {
    val labelAr: String
        get() = when {
            hasPendingWrites -> "جارٍ المزامنة…"
            fromCache -> "محفوظ على الجهاز · جارٍ الاتصال"
            else -> "متصل ومتزامن"
        }
}

class AidViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AidRepository(application.applicationContext)

    private val _firebaseUser = MutableStateFlow<FirebaseUser?>(null)
    private val _currentAppUser = MutableStateFlow<AppUser?>(null)
    private val _authError = MutableStateFlow<String?>(null)
    private val _isCheckingRole = MutableStateFlow(true)

    private val _families = MutableStateFlow<List<Family>>(emptyList())
    val families: StateFlow<List<Family>> = _families.asStateFlow()

    private val _projects = MutableStateFlow<List<Project>>(emptyList())
    val projects: StateFlow<List<Project>> = _projects.asStateFlow()

    private val _entries = MutableStateFlow<List<ProjectEntry>>(emptyList())
    val entries: StateFlow<List<ProjectEntry>> = _entries.asStateFlow()

    private val _allUsers = MutableStateFlow<List<AppUser>>(emptyList())
    val allUsers: StateFlow<List<AppUser>> = _allUsers.asStateFlow()

    private val _auditLogs = MutableStateFlow<List<AuditLog>>(emptyList())
    val auditLogs: StateFlow<List<AuditLog>> = _auditLogs.asStateFlow()

    private val _campConfig = MutableStateFlow(CampModuleConfig())
    val campConfig: StateFlow<CampModuleConfig> = _campConfig.asStateFlow()

    private val _syncBadge = MutableStateFlow(SyncBadgeState())
    val syncBadge: StateFlow<SyncBadgeState> = _syncBadge.asStateFlow()

    private val _familyFilter = MutableStateFlow(FamilyFilterState())
    val familyFilter: StateFlow<FamilyFilterState> = _familyFilter.asStateFlow()

    private val _reportsFilter = MutableStateFlow(ReportsFilterState())
    val reportsFilter: StateFlow<ReportsFilterState> = _reportsFilter.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _deliveringEntryIds = MutableStateFlow<Set<String>>(emptySet())
    val deliveringEntryIds: StateFlow<Set<String>> = _deliveringEntryIds.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _shareUriEvents = MutableSharedFlow<Pair<Uri, String>>(extraBufferCapacity = 4)
    val shareUriEvents: SharedFlow<Pair<Uri, String>> = _shareUriEvents.asSharedFlow()

    val authGateState: StateFlow<AuthGateState> = combine(
        _firebaseUser,
        _currentAppUser,
        _isCheckingRole,
        _authError
    ) { fbUser, appUser, checking, authErr ->
        when {
            fbUser == null -> AuthGateState.SignedOut
            appUser != null -> if (appUser.userRole == UserRole.PENDING) {
                AuthGateState.Pending(appUser)
            } else {
                AuthGateState.Approved(appUser)
            }
            checking -> AuthGateState.Loading
            !authErr.isNullOrBlank() -> AuthGateState.Error(authErr)
            else -> AuthGateState.Loading
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AuthGateState.Loading)

    val isAdmin: StateFlow<Boolean> = combine(_currentAppUser, _firebaseUser) { appUser, fbUser ->
        val isMaster = fbUser?.isEmailVerified == true &&
            fbUser.email.equals(CampLogic.MASTER_ADMIN_EMAIL, ignoreCase = true)
        isMaster || appUser?.userRole == UserRole.ADMIN
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val canDeliver: StateFlow<Boolean> = combine(_currentAppUser, _firebaseUser) { appUser, fbUser ->
        val isMaster = fbUser?.isEmailVerified == true &&
            fbUser.email.equals(CampLogic.MASTER_ADMIN_EMAIL, ignoreCase = true)
        isMaster || appUser?.userRole == UserRole.ADMIN || appUser?.userRole == UserRole.DISTRIBUTOR
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val historyByFamilyN: StateFlow<Map<Int, List<BenefitRecord>>> = combine(_projects, _entries) { ps, es ->
        CampLogic.computeHistoryByFamilyN(ps, es)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val campStats: StateFlow<CampStats> = combine(_families, _projects, _entries, historyByFamilyN) { fs, ps, es, hist ->
        CampLogic.computeCampStats(fs, ps, es, hist)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CampStats())

    val roundSummaries: StateFlow<List<RoundSummary>> = combine(_projects, _entries) { ps, es ->
        CampLogic.computeRoundSummaries(ps, es)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredFamilies: StateFlow<List<Family>> = combine(_families, _familyFilter, historyByFamilyN) { list, f, hist ->
        val terms = CampLogic.searchTerms(f.query)
        val filtered = list.filter { fam ->
            if (f.sex.isNotEmpty() && fam.sex != f.sex) return@filter false
            if (f.status.isNotEmpty() && fam.status != f.status) return@filter false
            when (f.category) {
                "" -> Unit
                CampLogic.CATEGORY_ANY -> if (fam.cat.isBlank() && fam.note.isBlank()) return@filter false
                CampLogic.CATEGORY_ELDERLY -> if (!CampLogic.isElderly(fam)) return@filter false
                else -> if (!CampLogic.catsOf(fam).contains(f.category)) return@filter false
            }
            CampLogic.matchesSearch(fam, terms)
        }
        when (f.sort) {
            FamilySortOption.BY_NUMBER -> filtered.sortedBy { it.n }
            FamilySortOption.BY_NAME -> filtered.sortedBy { it.name }
            FamilySortOption.BY_SIZE_DESC -> filtered.sortedWith(
                compareByDescending<Family> { it.effectiveSize }.thenBy { it.n }
            )
            FamilySortOption.LEAST_BENEFITED -> filtered.sortedWith(
                compareBy<Family> { hist[it.n]?.size ?: 0 }.thenBy { it.n }
            )
            FamilySortOption.MOST_BENEFITED -> filtered.sortedWith(
                compareByDescending<Family> { hist[it.n]?.size ?: 0 }.thenBy { it.n }
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val rankedFamilies: StateFlow<List<FamilyWithBenefits>> = combine(_families, _reportsFilter, historyByFamilyN) { list, rf, hist ->
        val terms = CampLogic.searchTerms(rf.query)
        val mapped = list.mapNotNull { fam ->
            val bens = hist[fam.n].orEmpty()
            val c = bens.size
            val passFilter = if (rf.exactCount != null) {
                c == rf.exactCount
            } else {
                when (rf.filter) {
                    BenefitsFilter.ALL -> true
                    BenefitsFilter.ZERO -> c == 0
                    BenefitsFilter.ONE -> c == 1
                    BenefitsFilter.TWO_PLUS -> c >= 2
                }
            }
            if (!passFilter) return@mapNotNull null
            if (terms.isNotEmpty() && !CampLogic.matchesSearch(fam, terms)) {
                return@mapNotNull null
            }
            FamilyWithBenefits(fam, bens)
        }
        when (rf.sort) {
            BenefitsSort.MOST -> mapped.sortedWith(compareByDescending<FamilyWithBenefits> { it.count }.thenBy { it.family.n })
            BenefitsSort.LEAST -> mapped.sortedWith(compareBy<FamilyWithBenefits> { it.count }.thenBy { it.family.n })
            BenefitsSort.LATEST -> mapped.sortedWith(compareByDescending<FamilyWithBenefits> { it.lastDate }.thenBy { it.family.n })
            BenefitsSort.BY_NUMBER -> mapped.sortedBy { it.family.n }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var userDocJob: Job? = null
    private var campSyncJobs: MutableList<Job> = mutableListOf()
    private var adminUsersJob: Job? = null

    init {
        viewModelScope.launch {
            repository.deferredWriteErrors.collect { errMsg ->
                _messages.tryEmit(errMsg)
            }
        }
        viewModelScope.launch {
            Firebase.auth.authStateFlow().collect { fbUser ->
                _firebaseUser.value = fbUser
                if (fbUser == null) {
                    stopAllListeners()
                    _currentAppUser.value = null
                    _isCheckingRole.value = false
                } else {
                    onUserSignedIn(fbUser)
                }
            }
        }
    }

    private fun onUserSignedIn(fbUser: FirebaseUser) {
        if (_currentAppUser.value?.uid != fbUser.uid) {
            _isCheckingRole.value = true
        }
        _authError.value = null
        userDocJob?.cancel()
        userDocJob = viewModelScope.launch {
            repository.ensureUserDocument(fbUser)
                .onSuccess { ensured ->
                    if (_currentAppUser.value == null) {
                        _currentAppUser.value = ensured
                    }
                }
                .onFailure { err ->
                    _authError.value = err.localizedMessage ?: "تعذر التحقق من صلاحيات الحساب"
                }
            repository.observeCurrentUser(fbUser.uid)
                .catch { e ->
                    _authError.value = e.localizedMessage ?: "تعذر قراءة بيانات الحساب"
                    _isCheckingRole.value = false
                }
                .collect { appUser ->
                    if (appUser != null) {
                        _currentAppUser.value = appUser
                    }
                    _isCheckingRole.value = false
                    if (appUser != null && appUser.userRole != UserRole.PENDING) {
                        startCampSync(appUser.userRole == UserRole.ADMIN)
                    } else {
                        stopCampSyncOnly()
                    }
                }
        }
    }

    fun syncCurrentAuthUser() {
        val current = Firebase.auth.currentUser
        if (current != null) {
            _firebaseUser.value = current
            if (_currentAppUser.value?.uid != current.uid || userDocJob?.isActive != true) {
                onUserSignedIn(current)
            }
        }
    }

    fun refreshAuthRole() {
        val fbUser = _firebaseUser.value ?: Firebase.auth.currentUser ?: return
        _firebaseUser.value = fbUser
        onUserSignedIn(fbUser)
    }

    private fun startCampSync(adminUser: Boolean) {
        if (campSyncJobs.isEmpty()) {
            campSyncJobs.add(
                viewModelScope.launch {
                    repository.observeFamilies()
                        .catch { e -> _messages.tryEmit("تعذر مزامنة الأسر: ${e.localizedMessage}") }
                        .collect { snap ->
                            _families.value = snap.items
                            _syncBadge.value = _syncBadge.value.copy(
                                fromCache = snap.fromCache,
                                hasPendingWrites = snap.hasPendingWrites,
                                serverConfirmedFamilies = _syncBadge.value.serverConfirmedFamilies || !snap.fromCache
                            )
                        }
                }
            )
            campSyncJobs.add(
                viewModelScope.launch {
                    repository.observeProjects()
                        .catch { e -> _messages.tryEmit("تعذر مزامنة المشاريع: ${e.localizedMessage}") }
                        .collect { snap ->
                            _projects.value = snap.items
                            _syncBadge.value = _syncBadge.value.copy(
                                fromCache = snap.fromCache,
                                hasPendingWrites = snap.hasPendingWrites,
                                serverConfirmedProjects = _syncBadge.value.serverConfirmedProjects || !snap.fromCache
                            )
                        }
                }
            )
            campSyncJobs.add(
                viewModelScope.launch {
                    repository.observeProjectEntries()
                        .catch { e -> _messages.tryEmit("تعذر مزامنة بيانات التسليم: ${e.localizedMessage}") }
                        .collect { snap ->
                            _entries.value = snap.items
                            _syncBadge.value = _syncBadge.value.copy(
                                fromCache = snap.fromCache,
                                hasPendingWrites = snap.hasPendingWrites
                            )
                        }
                }
            )
            campSyncJobs.add(
                viewModelScope.launch {
                    repository.observeAuditLogs()
                        .collect { logs -> _auditLogs.value = logs }
                }
            )
            campSyncJobs.add(
                viewModelScope.launch {
                    repository.observeCampConfig()
                        .collect { cfg -> _campConfig.value = cfg }
                }
            )
        }

        if (adminUser && adminUsersJob == null) {
            adminUsersJob = viewModelScope.launch {
                repository.observeAllUsers()
                    .catch { /* ignored for non-admins */ }
                    .collect { list -> _allUsers.value = list }
            }
        } else if (!adminUser) {
            adminUsersJob?.cancel()
            adminUsersJob = null
            _allUsers.value = emptyList()
        }
    }

    private fun stopCampSyncOnly() {
        campSyncJobs.forEach { it.cancel() }
        campSyncJobs.clear()
        adminUsersJob?.cancel()
        adminUsersJob = null
        _families.value = emptyList()
        _projects.value = emptyList()
        _entries.value = emptyList()
        _allUsers.value = emptyList()
        _auditLogs.value = emptyList()
        _campConfig.value = CampModuleConfig()
        _syncBadge.value = SyncBadgeState()
    }

    private fun stopAllListeners() {
        userDocJob?.cancel()
        userDocJob = null
        stopCampSyncOnly()
    }

    // Filter updates
    fun updateFamilyQuery(q: String) { _familyFilter.value = _familyFilter.value.copy(query = q) }
    fun toggleFamilySex(sex: String) {
        val cur = _familyFilter.value.sex
        _familyFilter.value = _familyFilter.value.copy(sex = if (cur == sex) "" else sex)
    }
    fun toggleFamilyStatus(status: String) {
        val cur = _familyFilter.value.status
        _familyFilter.value = _familyFilter.value.copy(status = if (cur == status) "" else status)
    }
    fun toggleFamilyCategory(cat: String) {
        val cur = _familyFilter.value.category
        _familyFilter.value = _familyFilter.value.copy(category = if (cur == cat) "" else cat)
    }
    fun clearFamilyFilters() {
        _familyFilter.value = _familyFilter.value.copy(sex = "", status = "", category = "")
    }
    fun updateFamilySort(sort: FamilySortOption) {
        _familyFilter.value = _familyFilter.value.copy(sort = sort)
    }

    fun updateReportsQuery(q: String) { _reportsFilter.value = _reportsFilter.value.copy(query = q) }
    fun updateReportsFilter(f: BenefitsFilter) {
        _reportsFilter.value = _reportsFilter.value.copy(filter = f, exactCount = null)
    }
    fun updateReportsExactCount(count: Int?) {
        _reportsFilter.value = _reportsFilter.value.copy(exactCount = count)
    }
    fun updateReportsSort(s: BenefitsSort) { _reportsFilter.value = _reportsFilter.value.copy(sort = s) }

    // Write Operations (Admin)
    private fun actorInfo(): Pair<String, String>? {
        val u = _firebaseUser.value ?: return null
        return u.uid to (u.email ?: _currentAppUser.value?.email.orEmpty())
    }

    private fun offlineSuffix(queuedOffline: Boolean): String =
        if (queuedOffline) " (محلياً · سيُزامن عند توفر الإنترنت)" else ""

    fun saveFamily(family: Family, isNew: Boolean, onDone: () -> Unit = {}) {
        val (uid, email) = actorInfo() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveFamily(family, isNew, uid, email)
                .onSuccess { res ->
                    val base = if (isNew) "تمت إضافة الأسرة بنجاح" else "تم حفظ التعديلات"
                    _messages.tryEmit(base + offlineSuffix(res.queuedOffline))
                    onDone()
                }
                .onFailure { err ->
                    _messages.tryEmit("تعذر الحفظ: ${err.localizedMessage}")
                }
            _isBusy.value = false
        }
    }

    fun deleteFamily(family: Family, onDone: () -> Unit = {}) {
        val (uid, email) = actorInfo() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteFamily(family, uid, email)
                .onSuccess { res ->
                    _messages.tryEmit("تم حذف سجل الأسرة" + offlineSuffix(res.queuedOffline))
                    onDone()
                }
                .onFailure { err -> _messages.tryEmit("تعذر الحذف: ${err.localizedMessage}") }
            _isBusy.value = false
        }
    }

    fun reorderFamilies(
        plan: FamilyReorderPlan,
        auditTarget: String,
        onDone: () -> Unit = {}
    ) {
        if (plan.isEmpty) {
            onDone()
            return
        }
        val (uid, email) = actorInfo() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.applyFamilyReorderPlan(plan, uid, email, auditTarget)
                .onSuccess { res ->
                    val linkedNote = if (plan.entryChanges.isNotEmpty()) {
                        " (وتحديث ${plan.entryChanges.size} سجل في المشاريع)"
                    } else ""
                    _messages.tryEmit(
                        "تم حفظ الترتيب الجديد لـ ${plan.familyChanges.size} أسرة$linkedNote" +
                            offlineSuffix(res.queuedOffline)
                    )
                    onDone()
                }
                .onFailure { err ->
                    _messages.tryEmit("تعذر حفظ الترتيب: ${err.localizedMessage}")
                }
            _isBusy.value = false
        }
    }

    fun saveProject(project: Project, isNew: Boolean, onSaved: (String) -> Unit = {}) {
        val (uid, email) = actorInfo() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveProject(project, isNew, uid, email)
                .onSuccess { res ->
                    val base = if (isNew) "تم إنشاء المشروع بنجاح" else "تم تحديث بيانات المشروع"
                    _messages.tryEmit(base + offlineSuffix(res.queuedOffline))
                    onSaved(res.data)
                }
                .onFailure { err -> _messages.tryEmit("تعذر حفظ المشروع: ${err.localizedMessage}") }
            _isBusy.value = false
        }
    }

    fun deleteProject(project: Project, onDone: () -> Unit = {}) {
        val (uid, email) = actorInfo() ?: return
        val projEntries = _entries.value.filter { it.projectId == project.docId }
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteProject(project, projEntries, uid, email)
                .onSuccess { res ->
                    _messages.tryEmit("تم حذف المشروع" + offlineSuffix(res.queuedOffline))
                    onDone()
                }
                .onFailure { err -> _messages.tryEmit("تعذر حذف المشروع: ${err.localizedMessage}") }
            _isBusy.value = false
        }
    }

    fun addBeneficiariesToProject(project: Project, familiesToAdd: List<Family>, onDone: (Int) -> Unit = {}) {
        val (uid, email) = actorInfo() ?: return
        val projEntries = _entries.value.filter { it.projectId == project.docId }
        viewModelScope.launch {
            _isBusy.value = true
            repository.addBeneficiariesToProject(project, familiesToAdd, projEntries, uid, email)
                .onSuccess { res ->
                    _messages.tryEmit("تم اعتماد ${res.data} مستفيد في المشروع" + offlineSuffix(res.queuedOffline))
                    onDone(res.data)
                }
                .onFailure { err -> _messages.tryEmit("تعذر إضافة المستفيدين: ${err.localizedMessage}") }
            _isBusy.value = false
        }
    }

    fun removeBeneficiaryFromProject(project: Project, entry: ProjectEntry) {
        val (uid, email) = actorInfo() ?: return
        val projEntries = _entries.value.filter { it.projectId == project.docId }
        viewModelScope.launch {
            repository.removeBeneficiaryFromProject(project, entry, projEntries, uid, email)
                .onSuccess { res ->
                    _messages.tryEmit("تمت إزالة المستفيد من المشروع" + offlineSuffix(res.queuedOffline))
                }
                .onFailure { err -> _messages.tryEmit("تعذر الإزالة: ${err.localizedMessage}") }
        }
    }

    fun recordDelivery(
        project: Project,
        entry: ProjectEntry,
        got: Boolean,
        recipientType: RecipientType,
        proxyName: String,
        proxyNationalId: String,
        proxyRelation: String,
        aidItem: String,
        quantity: Int,
        unit: String,
        notes: String,
        preventDuplicateOverwrite: Boolean = false,
        onDone: () -> Unit = {}
    ) {
        val (uid, email) = actorInfo() ?: return
        val actorName = _currentAppUser.value?.displayName.orEmpty()
            .ifBlank { _firebaseUser.value?.displayName.orEmpty() }
            .ifBlank { email.substringBefore('@') }
        val projEntries = _entries.value.filter { it.projectId == project.docId }
        viewModelScope.launch {
            _deliveringEntryIds.update { it + entry.docId }
            try {
                repository.recordDelivery(
                    project = project,
                    entry = entry,
                    currentProjectEntries = projEntries,
                    got = got,
                    recipientType = recipientType,
                    proxyName = proxyName,
                    proxyNationalId = proxyNationalId,
                    proxyRelation = proxyRelation,
                    aidItem = aidItem,
                    quantity = quantity,
                    unit = unit,
                    notes = notes,
                    actorUid = uid,
                    actorEmail = email,
                    actorName = actorName,
                    preventDuplicateOverwrite = preventDuplicateOverwrite
                )
                    .onSuccess { res ->
                        val base = if (got) "تم توثيق التسليم (${entry.familyName})" else "تم إلغاء حالة التسليم"
                        _messages.tryEmit(base + offlineSuffix(res.queuedOffline))
                        onDone()
                    }
                    .onFailure { err -> _messages.tryEmit(err.localizedMessage ?: "تعذر تحديث التسليم") }
            } finally {
                _deliveringEntryIds.update { it - entry.docId }
            }
        }
    }

    fun markAllDeliveredSelf(project: Project) {
        val (uid, email) = actorInfo() ?: return
        val projEntries = _entries.value.filter { it.projectId == project.docId }
        viewModelScope.launch {
            _isBusy.value = true
            repository.markAllDeliveredSelf(project, projEntries, uid, email)
                .onSuccess { res ->
                    _messages.tryEmit("تم تحديد جميع المستفيدين كمسلَّمين (بنفسهم)" + offlineSuffix(res.queuedOffline))
                }
                .onFailure { err -> _messages.tryEmit("تعذر التحديث: ${err.localizedMessage}") }
            _isBusy.value = false
        }
    }

    fun updateUserRole(targetUser: AppUser, newRole: UserRole) {
        val (uid, email) = actorInfo() ?: return
        viewModelScope.launch {
            repository.updateUserRole(targetUser, newRole, uid, email)
                .onSuccess { res ->
                    _messages.tryEmit("تم تحديث صلاحية ${targetUser.email}" + offlineSuffix(res.queuedOffline))
                }
                .onFailure { err -> _messages.tryEmit("تعذر تحديث الصلاحية: ${err.localizedMessage}") }
        }
    }

    fun uploadInitialCampSeed() {
        val (uid, email) = actorInfo() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = withContext(Dispatchers.IO) {
                repository.uploadInitialSeed(uid, email)
            }
            result.onSuccess { (famCount, projCount) ->
                _messages.tryEmit("تم رفع بيانات مخيم الفجر بنجاح ($famCount أسرة و $projCount مشروع)")
            }.onFailure { err ->
                _messages.tryEmit("تعذر رفع البيانات: ${err.localizedMessage}")
            }
            _isBusy.value = false
        }
    }

    // Import & Export helpers
    fun matchProjectImportUri(
        uri: Uri,
        project: Project,
        onResult: (Result<ProjectImportMatchResult>) -> Unit
    ) {
        val existingEntries = _entries.value.filter { it.projectId == project.docId }
        val master = _families.value
        viewModelScope.launch {
            _isBusy.value = true
            val res = withContext(Dispatchers.IO) {
                ExcelParser.parseProjectBeneficiariesUri(getApplication(), uri, master, existingEntries)
            }
            _isBusy.value = false
            onResult(res)
        }
    }

    fun parseBackupOrFamiliesUri(uri: Uri, onParsed: (Result<CampBackupImport>) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = withContext(Dispatchers.IO) {
                ExcelParser.parseCampBackupOrFamiliesUri(getApplication(), uri)
            }
            _isBusy.value = false
            onParsed(res)
        }
    }

    fun applyCampBackupImport(importData: CampBackupImport, onDone: () -> Unit = {}) {
        val (uid, email) = actorInfo() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = withContext(Dispatchers.IO) {
                repository.replaceCampDataFromImport(
                    families = importData.families,
                    projects = importData.projects,
                    actorUid = uid,
                    actorEmail = email
                )
            }
            res.onSuccess {
                _messages.tryEmit("تم استيراد ${importData.families.size} أسرة إلى السحابة")
                onDone()
            }.onFailure { err ->
                _messages.tryEmit("فشل الاستيراد: ${err.localizedMessage}")
            }
            _isBusy.value = false
        }
    }

    fun exportFamiliesExcel(onlyFiltered: Boolean, includeKids: Boolean) {
        val list = if (onlyFiltered) filteredFamilies.value else _families.value
        if (list.isEmpty()) {
            _messages.tryEmit("لا توجد أسر للتصدير")
            return
        }
        viewModelScope.launch {
            val uri = withContext(Dispatchers.IO) {
                XlsxExporter.exportFamiliesXlsx(getApplication(), list, includeKids)
            }
            _shareUriEvents.tryEmit(uri to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
        }
    }

    fun exportProjectExcel(project: Project) {
        val projEntries = _entries.value.filter { it.projectId == project.docId }
        viewModelScope.launch {
            val uri = withContext(Dispatchers.IO) {
                XlsxExporter.exportProjectXlsx(getApplication(), project, projEntries, _families.value)
            }
            _shareUriEvents.tryEmit(uri to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
        }
    }

    fun exportCampReportExcel() {
        viewModelScope.launch {
            val uri = withContext(Dispatchers.IO) {
                XlsxExporter.exportCampReportXlsx(
                    getApplication(),
                    _families.value,
                    _projects.value,
                    _entries.value,
                    campStats.value
                )
            }
            _shareUriEvents.tryEmit(uri to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
        }
    }

    fun exportFamRankingsExcel() {
        val list = rankedFamilies.value
        if (list.isEmpty()) {
            _messages.tryEmit("لا توجد نتائج لتصديرها")
            return
        }
        viewModelScope.launch {
            val uri = withContext(Dispatchers.IO) {
                XlsxExporter.exportFamRankingsXlsx(getApplication(), list)
            }
            _shareUriEvents.tryEmit(uri to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
        }
    }

    fun exportPersonStatementExcel(item: FamilyWithBenefits) {
        viewModelScope.launch {
            val uri = withContext(Dispatchers.IO) {
                XlsxExporter.exportPersonStatementXlsx(getApplication(), item)
            }
            _shareUriEvents.tryEmit(uri to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
        }
    }

    fun exportJsonBackup() {
        viewModelScope.launch {
            val uri = withContext(Dispatchers.IO) {
                XlsxExporter.exportJsonBackup(getApplication(), _families.value, _projects.value, _entries.value)
            }
            _shareUriEvents.tryEmit(uri to "application/json")
        }
    }
}
