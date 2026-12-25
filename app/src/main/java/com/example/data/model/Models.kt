package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

enum class UserRole(val code: String, val labelAr: String) {
    PENDING("pending", "بانتظار الموافقة / موقوف"),
    VIEWER("viewer", "مشاهد (قراءة فقط)"),
    DISTRIBUTOR("distributor", "موزّع (تسليم المساعدات)"),
    ADMIN("admin", "مدير (تحكم كامل)");

    companion object {
        fun fromCode(code: String?): UserRole =
            entries.firstOrNull { it.code == code } ?: PENDING
    }
}

enum class RecipientType(val code: String, val labelAr: String) {
    SELF("SELF", "المستفيد نفسه"),
    PROXY("PROXY", "شخص آخر بالإنابة");

    companion object {
        fun fromCode(code: String?): RecipientType? =
            entries.firstOrNull { it.code == code }
    }
}

@Keep
@IgnoreExtraProperties
data class AppUser(
    @DocumentId
    val docId: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val role: String = UserRole.PENDING.code,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val userRole: UserRole get() = UserRole.fromCode(role)
}

@Keep
@IgnoreExtraProperties
data class Kid(
    val name: String = "",
    val id: String = "",
    val dob: String = "",
    val sex: String = "ذكر"
)

@Keep
@IgnoreExtraProperties
data class Family(
    @DocumentId
    val docId: String = "",
    val n: Int = 0,
    val name: String = "",
    val id: String = "",
    val dob: String = "",
    val sex: String = "ذكر",
    val status: String = "متزوج",
    val wname: String = "",
    val wid: String = "",
    val wdob: String = "",
    val m: Int = 0,
    val f: Int = 0,
    val size: Int = 0,
    val kids: List<Kid> = emptyList(),
    val cat: String = "",
    val note: String = "",
    val tel: String = "",
    val tel2: String = "",
    val updatedBy: String = "",
    val schemaVersion: Int = 2,
    val customFields: Map<String, String> = emptyMap(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val effectiveSize: Int get() = (m + f).takeIf { it > 0 } ?: size
}

@Keep
@IgnoreExtraProperties
data class Project(
    @DocumentId
    val docId: String = "",
    val name: String = "",
    val date: String = "",
    val type: String = "",
    val k: Int = 0,
    val roundNumber: Int = 1,
    val cycleName: String = "الدورة 1",
    val note: String = "",
    val tg: List<String> = emptyList(),
    val mode: String = "prio",
    val totalBeneficiaries: Int = 0,
    val deliveredCount: Int = 0,
    val schemaVersion: Int = 2,
    val customFields: Map<String, String> = emptyMap(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProjectEntry(
    @DocumentId
    val docId: String = "",
    val projectId: String = "",
    val familyDocId: String = "",
    val familyN: Int = 0,
    val familyName: String = "",
    val familyNationalId: String = "",
    val familySize: Int = 0,
    val got: Boolean = false,
    val gotAt: String = "",
    val recipientType: String = "",
    val proxyName: String = "",
    val proxyNationalId: String = "",
    val proxyRelation: String = "",
    val aidItem: String = "",
    val quantity: Int = 1,
    val unit: String = "طرد",
    val notes: String = "",
    val addedAt: String = "",
    val schemaVersion: Int = 2,
    val customFields: Map<String, String> = emptyMap(),
    val deliveredTimestamp: Timestamp? = null,
    val deliveredByUid: String = "",
    val deliveredByEmail: String = "",
    val deliveredByName: String = "",
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CampModuleConfig(
    @DocumentId
    val docId: String = "",
    val schemaVersion: Int = 2,
    val customFamilyKeys: List<String> = emptyList(),
    val extraProjectTypes: List<String> = emptyList(),
    val extraStatuses: List<String> = emptyList(),
    val settings: Map<String, String> = emptyMap(),
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId
    val docId: String = "",
    val uid: String = "",
    val email: String = "",
    val action: String = "",
    val target: String = "",
    val at: Timestamp? = null
)

data class BenefitRecord(
    val project: Project,
    val entry: ProjectEntry
)

data class FamilyWithBenefits(
    val family: Family,
    val benefits: List<BenefitRecord>
) {
    val count: Int get() = benefits.size
    val lastDate: String get() = benefits.firstOrNull()?.project?.date.orEmpty()
}

data class BenefitCountGroup(
    val benefitCount: Int,
    val familiesCount: Int,
    val percentage: Double,
    val families: List<FamilyWithBenefits> = emptyList()
)

data class CategoryBreakdown(
    val category: String,
    val familiesCount: Int,
    val benefitsCount: Int,
    val neverCount: Int
)

data class ProjectTypeBreakdown(
    val type: String,
    val projectsCount: Int,
    val beneficiariesCount: Int,
    val deliveredCount: Int
)

data class RoundSummary(
    val roundNumber: Int,
    val cycleName: String,
    val projectsCount: Int,
    val totalAssigned: Int,
    val totalTarget: Int,
    val deliveredCount: Int
) {
    val completionPercent: Int
        get() = if (totalAssigned > 0) ((deliveredCount * 100.0) / totalAssigned).toInt().coerceIn(0, 100) else 0
}

data class CampStats(
    val projectsCount: Int = 0,
    val totalBenefits: Int = 0,
    val totalFamilies: Int = 0,
    val liveFamilies: Int = 0,
    val neverBenefited: Int = 0,
    val coveragePercent: Int = 0,
    val coveredIndividuals: Int = 0,
    val deliveredCount: Int = 0,
    val selfCount: Int = 0,
    val proxyCount: Int = 0,
    val distZero: Int = 0,
    val distOne: Int = 0,
    val distTwo: Int = 0,
    val distThreePlus: Int = 0,
    val benefitGroups: List<BenefitCountGroup> = emptyList(),
    val byCategory: List<CategoryBreakdown> = emptyList(),
    val byType: List<ProjectTypeBreakdown> = emptyList()
)

enum class FamilySortOption(val labelAr: String) {
    BY_NUMBER("حسب الرقم"),
    BY_NAME("حسب الاسم"),
    BY_SIZE_DESC("أكبر عائلة"),
    LEAST_BENEFITED("أقل استفادة أولاً"),
    MOST_BENEFITED("أكثر استفادة أولاً")
}

enum class BenefitsFilter(val labelAr: String) {
    ALL("الكل"),
    ZERO("لم تستفد"),
    ONE("استفادة واحدة"),
    TWO_PLUS("مرتان أو أكثر")
}

enum class BenefitsSort(val labelAr: String) {
    MOST("الأكثر استفادة"),
    LEAST("الأقل استفادة"),
    LATEST("آخر استفادة"),
    BY_NUMBER("حسب الرقم")
}

enum class NominationMode(val code: String, val labelAr: String) {
    FILE("file", "حسب ترتيب الملف: الأقل استفادة أولاً"),
    SCORE("score", "بالنقاط: الفئات والحاجة والتدوير")
}

data class NominationConfig(
    val manual: Boolean = false,
    val mode: NominationMode = NominationMode.FILE,
    val startFamilyN: Int = 1,
    val targetCount: Int = 10,
    val balanceSlider: Int = 50,
    val gapDays: Int = 0,
    val considerFamilySize: Boolean = true,
    val targetQuotaPercent: Int = 60,
    val seed: Int = 1
)

data class NominationCandidate(
    val family: Family,
    val priorCount: Int,
    val lastDate: String,
    val daysSinceLast: Int?,
    val matchedTargets: List<String>,
    val score: Double,
    val rotationRank: Int,
    val tieBreaker: Double
)

enum class MainTab(val route: String, val labelAr: String) {
    FAMILIES("families", "سجل الأسر"),
    PROJECTS("projects", "المشاريع والدورات"),
    REPORTS("reports", "الاستفادات والتقارير")
}

enum class ReorderMode(val labelAr: String) {
    SHIFT("إزاحة الترتيب"),
    SWAP("تبديل مع الرقم")
}

data class FamilyNumberChange(
    val docId: String,
    val oldN: Int,
    val newN: Int,
    val familyName: String
)

data class EntryNumberChange(
    val entryDocId: String,
    val oldFamilyN: Int,
    val newFamilyN: Int
)

data class FamilyReorderPlan(
    val familyChanges: List<FamilyNumberChange>,
    val entryChanges: List<EntryNumberChange>
) {
    val isEmpty: Boolean get() = familyChanges.isEmpty() && entryChanges.isEmpty()
}

