package com.example

import com.example.data.logic.CampLogic
import com.example.data.model.Family
import com.example.data.model.NominationConfig
import com.example.data.model.Project
import com.example.data.model.ProjectEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun benefitGroups_groupsExactCountsAndPercentagesCorrectly() {
        val families = listOf(
            Family(docId = "1", n = 1, name = "أحمد محمد علي"),
            Family(docId = "2", n = 2, name = "محمود حسن سعيد"),
            Family(docId = "3", n = 3, name = "سالم خالد عمر"),
            Family(docId = "4", n = 4, name = "فاطمة إبراهيم يوسف")
        )
        val projects = listOf(
            Project(docId = "p1", name = "مشروع 1", date = "2026-11-01"),
            Project(docId = "p2", name = "مشروع 2", date = "2026-11-10"),
            Project(docId = "p3", name = "مشروع 3", date = "2026-11-20")
        )
        val entries = listOf(
            ProjectEntry(docId = "e1", projectId = "p1", familyN = 1, got = true),
            ProjectEntry(docId = "e2", projectId = "p2", familyN = 1, got = true),
            ProjectEntry(docId = "e3", projectId = "p3", familyN = 1, got = true),
            ProjectEntry(docId = "e4", projectId = "p1", familyN = 2, got = true),
            ProjectEntry(docId = "e5", projectId = "p2", familyN = 3, got = true)
        )

        val history = CampLogic.computeHistoryByFamilyN(projects, entries)
        val stats = CampLogic.computeCampStats(families, projects, entries, history)

        // Groups: 0 (1 family -> 25%), 1 (2 families -> 50%), 3 (1 family -> 25%)
        assertEquals(3, stats.benefitGroups.size)

        val g0 = stats.benefitGroups[0]
        assertEquals(0, g0.benefitCount)
        assertEquals(1, g0.familiesCount)
        assertEquals(25.0, g0.percentage, 0.01)
        assertEquals(listOf(4), g0.families.map { it.family.n })

        val g1 = stats.benefitGroups[1]
        assertEquals(1, g1.benefitCount)
        assertEquals(2, g1.familiesCount)
        assertEquals(50.0, g1.percentage, 0.01)
        assertEquals(listOf(2, 3), g1.families.map { it.family.n })

        val g3 = stats.benefitGroups[2]
        assertEquals(3, g3.benefitCount)
        assertEquals(1, g3.familiesCount)
        assertEquals(25.0, g3.percentage, 0.01)
        assertEquals(listOf(1), g3.families.map { it.family.n })
    }

    @Test
    fun searchAndNomination_supportsArabicNameAndCustomFields() {
        val fam = Family(
            docId = "10",
            n = 10,
            name = "إبراهيم خليل أبوريدة",
            customFields = mapOf("رقم الخيمة" to "B-14")
        )
        assertTrue(CampLogic.matchesSearch(fam, CampLogic.searchTerms("ابراهيم")))
        assertTrue(CampLogic.matchesSearch(fam, CampLogic.searchTerms("B-14")))

        val proj = Project(docId = "p_new", name = "طرود جديدة", date = "2026-11-27", k = 5)
        val (candidates, selected) = CampLogic.computeNomination(
            project = proj,
            families = listOf(fam),
            existingProjectEntries = emptyList(),
            historyByFamilyN = emptyMap(),
            config = NominationConfig(manual = true)
        )
        assertEquals(1, candidates.size)
        assertTrue(selected.isEmpty())
    }
}
