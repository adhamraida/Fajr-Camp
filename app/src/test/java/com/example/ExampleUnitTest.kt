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

    @Test
    fun reorderShiftAndSwap_preserveFamilyDataAndBenefitsHistory() {
        val families = listOf(
            Family(docId = "f1", n = 1, name = "أحمد علي", id = "1001", note = "ملاحظة 1"),
            Family(docId = "f2", n = 2, name = "محمد حسن", id = "1002", note = "ملاحظة 2"),
            Family(docId = "f3", n = 3, name = "خالد عمر", id = "1003", note = "ملاحظة 3"),
            Family(docId = "f4", n = 4, name = "سعيد سالم", id = "1004", note = "ملاحظة 4")
        )
        val projects = listOf(
            Project(docId = "p1", name = "طرود", date = "2026-11-01")
        )
        val entries = listOf(
            ProjectEntry(docId = "e1", projectId = "p1", familyDocId = "f1", familyN = 1, familyName = "أحمد علي", got = true),
            ProjectEntry(docId = "e2", projectId = "p1", familyDocId = "f2", familyN = 2, familyName = "محمد حسن", got = true),
            ProjectEntry(docId = "e3", projectId = "p1", familyDocId = "f4", familyN = 4, familyName = "سعيد سالم", got = true)
        )

        // Shift f4 (#4) -> #2: order becomes [f1(1), f4(2), f2(3), f3(4)]
        val shiftUpPlan = CampLogic.computeMovePlan(
            families = families,
            entries = entries,
            movingFamily = families[3],
            targetNumber = 2,
            mode = com.example.data.model.ReorderMode.SHIFT
        )
        val shifted = CampLogic.applyReorderPlanToList(families, shiftUpPlan)
        assertEquals(listOf("f1", "f4", "f2", "f3"), shifted.map { it.docId })
        assertEquals(listOf(1, 2, 3, 4), shifted.map { it.n })
        // Data intact
        assertEquals("ملاحظة 4", shifted.first { it.docId == "f4" }.note)
        assertEquals("1002", shifted.first { it.docId == "f2" }.id)

        // Entry updates follow familyDocId cleanly
        val updatedEntries = entries.map { e ->
            val ch = shiftUpPlan.entryChanges.firstOrNull { it.entryDocId == e.docId }
            if (ch != null) e.copy(familyN = ch.newFamilyN) else e
        }
        val history = CampLogic.computeHistoryByFamilyN(projects, updatedEntries)
        assertEquals(1, history[1]?.size) // f1 stayed #1
        assertEquals(1, history[2]?.size) // f4 moved to #2 with its benefit
        assertEquals("e3", history[2]?.first()?.entry?.docId)
        assertEquals(1, history[3]?.size) // f2 shifted to #3 with its benefit
        assertEquals("e2", history[3]?.first()?.entry?.docId)
        assertTrue(history[4].isNullOrEmpty()) // f3 still has 0 benefits

        // Swap f1 (#1) <-> f4 (#2) on shifted state
        val swapPlan = CampLogic.computeMovePlan(
            families = shifted,
            entries = updatedEntries,
            movingFamily = shifted.first { it.docId == "f1" },
            targetNumber = 2,
            mode = com.example.data.model.ReorderMode.SWAP
        )
        val swapped = CampLogic.applyReorderPlanToList(shifted, swapPlan)
        assertEquals(listOf("f4", "f1", "f2", "f3"), swapped.map { it.docId })
        assertEquals(2, swapPlan.familyChanges.size)
        val swappedEntries = updatedEntries.map { e ->
            val ch = swapPlan.entryChanges.firstOrNull { it.entryDocId == e.docId }
            if (ch != null) e.copy(familyN = ch.newFamilyN) else e
        }
        val historyAfterSwap = CampLogic.computeHistoryByFamilyN(projects, swappedEntries)
        assertEquals("e3", historyAfterSwap[1]?.first()?.entry?.docId)
        assertEquals("e1", historyAfterSwap[2]?.first()?.entry?.docId)
    }
}
