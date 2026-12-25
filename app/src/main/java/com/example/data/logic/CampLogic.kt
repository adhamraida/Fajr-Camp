package com.example.data.logic

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.example.data.model.BenefitRecord
import com.example.data.model.CampStats
import com.example.data.model.CategoryBreakdown
import com.example.data.model.EntryNumberChange
import com.example.data.model.Family
import com.example.data.model.FamilyNumberChange
import com.example.data.model.FamilyReorderPlan
import com.example.data.model.NominationCandidate
import com.example.data.model.NominationConfig
import com.example.data.model.NominationMode
import com.example.data.model.Project
import com.example.data.model.ProjectEntry
import com.example.data.model.ProjectTypeBreakdown
import com.example.data.model.RecipientType
import com.example.data.model.ReorderMode
import com.example.data.model.RoundSummary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.min

object CampLogic {

    const val MASTER_ADMIN_EMAIL = "adham.raida@gmail.com"
    const val TAG_FEMALE_HEAD = "x:انثى"
    const val TAG_ELDERLY = "age:60+"
    const val CATEGORY_ANY = "__any"
    const val CATEGORY_ELDERLY = "__elderly"

    val DEFAULT_CATEGORIES = listOf(
        "امراض مزمنة",
        "حالة مرضية",
        "إعاقة",
        "حالة خاصة",
        "حوامل ومرضعات",
        "بصريات",
        "أيتام",
        "كبار سن"
    )

    val DEFAULT_PROJECT_TYPES = listOf(
        "طرود غذائية",
        "كوبونات",
        "مساعدة نقدية",
        "بطانيات وفرش",
        "ملابس",
        "أدوية",
        "أخرى"
    )

    val DEFAULT_STATUSES = listOf(
        "متزوج",
        "ارملة",
        "مطلق",
        "اعزب",
        "مهجورة",
        "الزوج خارج البلاد",
        "متعدد"
    )

    fun normalizeDigits(input: String?): String {
        if (input.isNullOrEmpty()) return ""
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '\u0660'..'\u0669' -> sb.append(('0'.code + (ch.code - '\u0660'.code)).toChar())
                in '\u06F0'..'\u06F9' -> sb.append(('0'.code + (ch.code - '\u06F0'.code)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun digitsOnly(input: String?): String =
        normalizeDigits(input).filter { it.isDigit() }

    /**
     * Exact Arabic normalization parity with the HTML reference:
     * strips diacritics/tatweel, unifies alef forms, taa marbuta -> haa, alef maqsura -> yaa,
     * normalizes digits, collapses whitespace, lowercases.
     */
    fun norm(input: String?): String {
        if (input.isNullOrBlank()) return ""
        val sb = StringBuilder(input.length)
        var lastSpace = true
        for (rawCh in input) {
            val code = rawCh.code
            // Strip Arabic harakat (064B..0652) and tatweel (0640)
            if (code in 0x064B..0x0652 || code == 0x0640) continue
            val ch = when (rawCh) {
                'أ', 'إ', 'آ' -> 'ا'
                'ة' -> 'ه'
                'ى' -> 'ي'
                in '\u0660'..'\u0669' -> ('0'.code + (code - 0x0660)).toChar()
                in '\u06F0'..'\u06F9' -> ('0'.code + (code - 0x06F0)).toChar()
                else -> rawCh.lowercaseChar()
            }
            if (ch.isWhitespace()) {
                if (!lastSpace) {
                    sb.append(' ')
                    lastSpace = true
                }
            } else {
                sb.append(ch)
                lastSpace = false
            }
        }
        return sb.toString().trim()
    }

    fun searchTerms(query: String): List<String> =
        norm(query).split(' ').filter { it.isNotBlank() }

    fun matchesSearch(family: Family, terms: List<String>): Boolean {
        if (terms.isEmpty()) return true
        val haystack = buildString {
            append(family.n).append(' ')
            append(family.name).append(' ')
            append(family.id).append(' ')
            append(family.wname).append(' ')
            append(family.wid).append(' ')
            append(family.cat).append(' ')
            append(family.note).append(' ')
            family.kids.forEach { kid ->
                append(kid.name).append(' ').append(kid.id).append(' ')
            }
            family.customFields.forEach { (k, v) ->
                append(k).append(' ').append(v).append(' ')
            }
        }
        val nh = norm(haystack)
        return terms.all { nh.contains(it) }
    }

    fun highlight(
        text: String,
        terms: List<String>,
        highlightBg: Color,
        highlightFg: Color
    ): AnnotatedString {
        if (text.isEmpty() || terms.isEmpty()) return AnnotatedString(text)
        val normalizedRanges = mutableListOf<IntRange>()
        // Map normalized char index back to original string indices
        val origIndexMap = ArrayList<Int>(text.length)
        val normBuilder = StringBuilder(text.length)
        for (i in text.indices) {
            val rawCh = text[i]
            val code = rawCh.code
            if (code in 0x064B..0x0652 || code == 0x0640) continue
            val ch = when (rawCh) {
                'أ', 'إ', 'آ' -> 'ا'
                'ة' -> 'ه'
                'ى' -> 'ي'
                in '\u0660'..'\u0669' -> ('0'.code + (code - 0x0660)).toChar()
                in '\u06F0'..'\u06F9' -> ('0'.code + (code - 0x06F0)).toChar()
                else -> rawCh.lowercaseChar()
            }
            normBuilder.append(ch)
            origIndexMap.add(i)
        }
        val normText = normBuilder.toString()
        for (term in terms) {
            if (term.isEmpty()) continue
            var start = 0
            while (start < normText.length) {
                val found = normText.indexOf(term, start)
                if (found < 0) break
                val origStart = origIndexMap[found]
                val endIdx = found + term.length - 1
                var origEnd = origIndexMap[endIdx] + 1
                // Extend over trailing diacritics if any
                while (origEnd < text.length && (text[origEnd].code in 0x064B..0x0652 || text[origEnd].code == 0x0640)) {
                    origEnd++
                }
                normalizedRanges.add(origStart until origEnd)
                start = found + term.length
            }
        }
        return buildAnnotatedString {
            append(text)
            normalizedRanges.forEach { range ->
                addStyle(
                    SpanStyle(
                        background = highlightBg,
                        color = highlightFg,
                        fontWeight = FontWeight.Bold
                    ),
                    start = range.first,
                    end = range.last + 1
                )
            }
        }
    }

    fun todayIso(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date())
    }

    fun formatDisplayDate(iso: String?): String {
        val clean = iso?.trim().orEmpty()
        val match = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$").matchEntire(clean) ?: return clean
        return "${match.groupValues[3]}/${match.groupValues[2]}/${match.groupValues[1]}"
    }

    fun isValidDate(value: String?): Boolean {
        val clean = value?.trim().orEmpty()
        if (clean.isEmpty()) return true
        val match = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$").matchEntire(clean) ?: return false
        val y = match.groupValues[1].toIntOrNull() ?: return false
        val m = match.groupValues[2].toIntOrNull() ?: return false
        val d = match.groupValues[3].toIntOrNull() ?: return false
        if (y < 1900 || m !in 1..12 || d !in 1..31) return false
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            isLenient = false
            set(y, m - 1, d, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return try {
            val time = cal.time
            time.time <= System.currentTimeMillis() + TimeUnit.DAYS.toMillis(1)
        } catch (_: Exception) {
            false
        }
    }

    fun parseDateInput(raw: String?): String {
        val v = normalizeDigits(raw).trim()
        if (v.isEmpty()) return ""
        val parts = v.split(Regex("[/\\-.\\s]+"))
        if (parts.size != 3) return v
        val arranged = when {
            parts[0].length == 4 -> parts
            parts[2].length == 4 -> listOf(parts[2], parts[1], parts[0])
            else -> return v
        }
        val y = arranged[0].toIntOrNull() ?: return v
        val m = arranged[1].toIntOrNull() ?: return v
        val d = arranged[2].toIntOrNull() ?: return v
        val iso = String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
        return if (isValidDate(iso)) iso else v
    }

    fun ageFromDob(dob: String?): Int? {
        val clean = dob?.trim().orEmpty()
        val match = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$").matchEntire(clean) ?: return null
        val y = match.groupValues[1].toIntOrNull() ?: return null
        val m = match.groupValues[2].toIntOrNull() ?: return null
        val d = match.groupValues[3].toIntOrNull() ?: return null
        val now = Calendar.getInstance()
        var age = now.get(Calendar.YEAR) - y
        val curMonth = now.get(Calendar.MONTH) + 1
        val curDay = now.get(Calendar.DAY_OF_MONTH)
        if (curMonth < m || (curMonth == m && curDay < d)) age--
        return age.takeIf { it >= 0 }
    }

    fun isElderly(family: Family): Boolean {
        val headAge = ageFromDob(family.dob)
        val wifeAge = ageFromDob(family.wdob)
        if ((headAge != null && headAge >= 60) || (wifeAge != null && wifeAge >= 60)) return true
        return catsOf(family).any { norm(it).contains("كبار سن") || norm(it).contains("مسن") }
    }

    fun hasInvalidDates(family: Family): Boolean {
        if (!isValidDate(family.dob) || !isValidDate(family.wdob)) return true
        return family.kids.any { !isValidDate(it.dob) }
    }

    fun dialNumber(tel: String?): String {
        val digits = digitsOnly(tel)
        return if (digits.length == 9) "0$digits" else digits
    }

    fun catsOf(family: Family): List<String> =
        family.cat.split(Regex("[،,;؛.+]+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    fun allCategories(families: List<Family>): List<String> {
        val counts = linkedMapOf<String, Int>()
        families.forEach { f ->
            catsOf(f).forEach { c -> counts[c] = (counts[c] ?: 0) + 1 }
        }
        return counts.entries.sortedByDescending { it.value }.map { it.key }
    }

    fun allStatuses(families: List<Family>): List<String> {
        val counts = linkedMapOf<String, Int>()
        families.forEach { f ->
            if (f.status.isNotBlank()) counts[f.status] = (counts[f.status] ?: 0) + 1
        }
        return counts.entries.sortedByDescending { it.value }.map { it.key }
    }

    fun targetOptions(families: List<Family>, existingTargets: List<String> = emptyList()): List<String> {
        val set = linkedSetOf<String>()
        allCategories(families).forEach { set.add("c:$it") }
        allStatuses(families).forEach { set.add("s:$it") }
        set.add(TAG_FEMALE_HEAD)
        set.add(TAG_ELDERLY)
        existingTargets.forEach { set.add(it) }
        return set.toList()
    }

    fun targetLabel(tag: String): String = when {
        tag == TAG_FEMALE_HEAD -> "ترأسها أنثى"
        tag == TAG_ELDERLY -> "كبار سن (60+)"
        tag.startsWith("c:") -> tag.removePrefix("c:")
        tag.startsWith("s:") -> tag.removePrefix("s:")
        else -> tag
    }

    fun matchesTarget(family: Family, tag: String): Boolean = when {
        tag == TAG_FEMALE_HEAD -> family.sex == "انثى"
        tag == TAG_ELDERLY -> isElderly(family)
        tag.startsWith("c:") -> catsOf(family).contains(tag.removePrefix("c:"))
        tag.startsWith("s:") -> family.status == tag.removePrefix("s:")
        else -> false
    }

    fun completeKidName(first: String, headName: String, headSex: String): String {
        val trimmed = first.trim()
        if (trimmed.isEmpty() || trimmed.contains(Regex("\\s")) || headSex == "انثى") return trimmed
        val tokens = headName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.toMutableList()
        if (tokens.isEmpty()) return trimmed
        val famParts = mutableListOf(tokens.removeAt(tokens.lastIndex))
        if (tokens.size > 1 && tokens.last() in listOf("ابو", "أبو", "ابي", "أبي", "بن", "ابن")) {
            famParts.add(0, tokens.removeAt(tokens.lastIndex))
        }
        val units = mutableListOf<String>()
        var i = 0
        while (i < tokens.size) {
            if (tokens[i] in listOf("عبد", "ابو", "أبو") && i + 1 < tokens.size) {
                units.add("${tokens[i]} ${tokens[i + 1]}")
                i += 2
            } else {
                units.add(tokens[i])
                i++
            }
        }
        if (units.isEmpty()) return trimmed
        val result = mutableListOf(trimmed)
        result.addAll(units.take(2))
        result.addAll(famParts)
        return result.joinToString(" ")
    }

    fun findDuplicateNationalId(
        candidateId: String,
        excludingFamilyN: Int?,
        families: List<Family>
    ): String? {
        val clean = digitsOnly(candidateId)
        if (clean.length < 6) return null
        families.forEach { f ->
            if (excludingFamilyN != null && f.n == excludingFamilyN) return@forEach
            if (digitsOnly(f.id) == clean) return "${f.name} (رب الأسرة #${f.n})"
            if (digitsOnly(f.wid) == clean) return "${f.wname} (زوجة #${f.n})"
            f.kids.forEach { k ->
                if (digitsOnly(k.id) == clean) return "${k.name} (ابن/ة #${f.n})"
            }
        }
        return null
    }

    fun statusTone(status: String): String {
        val s = norm(status)
        return when {
            s.contains("ارمل") -> "widow"
            s.contains("مطلق") || s.contains("مهجور") -> "divorced"
            s.contains("اعزب") || s.contains("انسه") -> "single"
            s.contains("متزوج") || s.contains("متعدد") || s.contains("خارج") -> "married"
            else -> "other"
        }
    }

    private fun mulberry32(seed: Int): Double {
        var t = (seed + 0x6D2B79F5)
        t = (t xor (t ushr 15)) * (t or 1)
        t = t xor (t + (t xor (t ushr 7)) * (t or 61))
        val unsigned = (t xor (t ushr 14)).toLong() and 0xFFFFFFFFL
        return unsigned.toDouble() / 4294967296.0
    }

    private fun daysBetweenIso(fromIso: String, toIso: String): Int? {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return try {
            val d1 = sdf.parse(fromIso) ?: return null
            val d2 = sdf.parse(toIso) ?: return null
            TimeUnit.MILLISECONDS.toDays(d2.time - d1.time).toInt()
        } catch (_: Exception) {
            null
        }
    }

    fun computeHistoryByFamilyN(
        projects: List<Project>,
        entries: List<ProjectEntry>
    ): Map<Int, List<BenefitRecord>> {
        val projectMap = projects.associateBy { it.docId }
        val result = mutableMapOf<Int, MutableList<BenefitRecord>>()
        entries.forEach { entry ->
            val proj = projectMap[entry.projectId] ?: return@forEach
            result.getOrPut(entry.familyN) { mutableListOf() }.add(BenefitRecord(proj, entry))
        }
        result.values.forEach { list ->
            list.sortByDescending { it.project.date }
        }
        return result
    }

    fun computeNomination(
        project: Project,
        families: List<Family>,
        existingProjectEntries: List<ProjectEntry>,
        historyByFamilyN: Map<Int, List<BenefitRecord>>,
        config: NominationConfig
    ): Pair<List<NominationCandidate>, Set<Int>> {
        val alreadyInProject = existingProjectEntries.map { it.familyN }.toSet()
        val refDate = project.date.ifBlank { todayIso() }
        val targets = project.tg
        val onlyTargets = project.mode == "only" && targets.isNotEmpty()

        val candidates = mutableListOf<NominationCandidate>()
        families.forEach { fam ->
            if (fam.n in alreadyInProject) return@forEach
            val priorRecords = historyByFamilyN[fam.n].orEmpty().filter { it.project.docId != project.docId }
            val priorCount = priorRecords.size
            val lastDate = priorRecords.firstOrNull()?.project?.date.orEmpty()
            val days = if (lastDate.isNotEmpty()) daysBetweenIso(lastDate, refDate) else null
            val matched = targets.filter { matchesTarget(fam, it) }

            if (!config.manual) {
                if (onlyTargets && matched.isEmpty()) return@forEach
                if (config.gapDays > 0 && days != null && days < config.gapDays) return@forEach
            }

            val months = if (days == null) 6.0 else min(maxOf(days, 0) / 30.0, 6.0)
            val fairness = -2.0 * priorCount + 0.2 * months
            var need = min(matched.size, 2) * 3.0
            if (config.considerFamilySize) {
                need += min(fam.effectiveSize, 8) * 0.25
            }
            val score = (config.balanceSlider / 50.0) * need + ((100 - config.balanceSlider) / 50.0) * fairness
            val rotation = if (fam.n >= config.startFamilyN) fam.n - config.startFamilyN else 1_000_000 + fam.n
            val tieBreaker = mulberry32(config.seed * 100003 + fam.n)

            candidates.add(
                NominationCandidate(
                    family = fam,
                    priorCount = priorCount,
                    lastDate = lastDate,
                    daysSinceLast = days,
                    matchedTargets = matched,
                    score = score,
                    rotationRank = rotation,
                    tieBreaker = tieBreaker
                )
            )
        }

        if (config.manual) {
            candidates.sortBy { it.family.n }
            return candidates to emptySet()
        }

        val k = config.targetCount.coerceAtLeast(0)
        if (config.mode == NominationMode.FILE) {
            candidates.sortWith(
                compareBy<NominationCandidate> { it.priorCount }
                    .thenByDescending { if (it.matchedTargets.isNotEmpty()) 1 else 0 }
                    .thenBy { it.rotationRank }
            )
            val auto = candidates.take(k).map { it.family.n }.toSet()
            return candidates to auto
        }

        candidates.sortWith(
            compareByDescending<NominationCandidate> { it.score }
                .thenBy { it.tieBreaker }
        )
        val hasTargetQuota = targets.isNotEmpty() && !onlyTargets
        val quotaCount = if (hasTargetQuota) ((k * config.targetQuotaPercent) / 100.0).toInt() else 0
        val firstBatch = candidates.filter { it.matchedTargets.isNotEmpty() }.take(quotaCount)
        val firstSet = firstBatch.map { it.family.n }.toSet()
        val remainingNeeded = (k - firstBatch.size).coerceAtLeast(0)
        val secondBatch = candidates.filter { it.family.n !in firstSet }.take(remainingNeeded)
        val pickedSet = (firstBatch + secondBatch).map { it.family.n }.toSet()
        val ordered = candidates.filter { it.family.n in pickedSet } +
            candidates.filter { it.family.n !in pickedSet }
        return ordered to pickedSet
    }

    fun computeCampStats(
        families: List<Family>,
        projects: List<Project>,
        entries: List<ProjectEntry>,
        historyByFamilyN: Map<Int, List<BenefitRecord>>
    ): CampStats {
        val familyByN = families.associateBy { it.n }
        var totalBenefits = 0
        var coveredIndividuals = 0
        var deliveredCount = 0
        var selfCount = 0
        var proxyCount = 0

        val entriesByProject = entries.groupBy { it.projectId }
        entries.forEach { e ->
            totalBenefits++
            val famSize = familyByN[e.familyN]?.effectiveSize ?: e.familySize
            coveredIndividuals += famSize
            if (e.got) {
                deliveredCount++
                when (RecipientType.fromCode(e.recipientType)) {
                    RecipientType.PROXY -> proxyCount++
                    else -> selfCount++
                }
            }
        }

        var liveFamilies = 0
        var dist0 = 0
        var dist1 = 0
        var dist2 = 0
        var dist3 = 0
        val catAcc = mutableMapOf<String, Triple<Int, Int, Int>>() // fam, ben, never
        val countGroupsMap = sortedMapOf<Int, MutableList<com.example.data.model.FamilyWithBenefits>>()

        families.forEach { f ->
            val bens = historyByFamilyN[f.n].orEmpty()
            val count = bens.size
            if (count > 0) liveFamilies++
            when {
                count == 0 -> dist0++
                count == 1 -> dist1++
                count == 2 -> dist2++
                else -> dist3++
            }
            countGroupsMap.getOrPut(count) { mutableListOf() }
                .add(com.example.data.model.FamilyWithBenefits(f, bens))
            catsOf(f).forEach { cat ->
                val cur = catAcc[cat] ?: Triple(0, 0, 0)
                catAcc[cat] = Triple(
                    cur.first + 1,
                    cur.second + count,
                    cur.third + if (count == 0) 1 else 0
                )
            }
        }

        val typeAcc = mutableMapOf<String, Triple<Int, Int, Int>>() // projects, ben, delivered
        projects.forEach { p ->
            val key = p.type.ifBlank { "غير محدد" }
            val pEntries = entriesByProject[p.docId].orEmpty()
            val cur = typeAcc[key] ?: Triple(0, 0, 0)
            typeAcc[key] = Triple(
                cur.first + 1,
                cur.second + pEntries.size,
                cur.third + pEntries.count { it.got }
            )
        }

        val totalFam = families.size
        val coverage = if (totalFam > 0) ((liveFamilies * 100.0) / totalFam).toInt() else 0
        val benefitGroups = countGroupsMap.entries.map { (bCount, groupList) ->
            val sortedList = groupList.sortedBy { it.family.n }
            val pct = if (totalFam > 0) (sortedList.size * 100.0) / totalFam else 0.0
            com.example.data.model.BenefitCountGroup(
                benefitCount = bCount,
                familiesCount = sortedList.size,
                percentage = pct,
                families = sortedList
            )
        }

        return CampStats(
            projectsCount = projects.size,
            totalBenefits = totalBenefits,
            totalFamilies = totalFam,
            liveFamilies = liveFamilies,
            neverBenefited = totalFam - liveFamilies,
            coveragePercent = coverage,
            coveredIndividuals = coveredIndividuals,
            deliveredCount = deliveredCount,
            selfCount = selfCount,
            proxyCount = proxyCount,
            distZero = dist0,
            distOne = dist1,
            distTwo = dist2,
            distThreePlus = dist3,
            benefitGroups = benefitGroups,
            byCategory = catAcc.entries
                .map { CategoryBreakdown(it.key, it.value.first, it.value.second, it.value.third) }
                .sortedByDescending { it.familiesCount },
            byType = typeAcc.entries
                .map { ProjectTypeBreakdown(it.key, it.value.first, it.value.second, it.value.third) }
                .sortedByDescending { it.beneficiariesCount }
        )
    }

    fun formatBenefitCountLabel(count: Int): String = when (count) {
        0 -> "لم تستفد (0)"
        1 -> "استفادة واحدة (1)"
        2 -> "مرتان (2)"
        in 3..10 -> "$count مرات"
        else -> "$count مرة"
    }

    fun formatPercent(pct: Double): String {
        val roundedOne = kotlin.math.round(pct * 10.0) / 10.0
        return if (roundedOne % 1.0 == 0.0) {
            "${roundedOne.toInt()}%"
        } else {
            String.format(Locale.US, "%.1f%%", roundedOne)
        }
    }

    fun computeRoundSummaries(
        projects: List<Project>,
        entries: List<ProjectEntry>
    ): List<RoundSummary> {
        val entriesByProject = entries.groupBy { it.projectId }
        return projects.groupBy { it.roundNumber.coerceAtLeast(1) }
            .entries
            .sortedByDescending { it.key }
            .map { (roundNum, roundProjects) ->
                val cycleName = roundProjects.firstOrNull { it.cycleName.isNotBlank() }?.cycleName
                    ?: "الدورة $roundNum"
                var totalAssigned = 0
                var totalTarget = 0
                var delivered = 0
                roundProjects.forEach { p ->
                    val pEntries = entriesByProject[p.docId].orEmpty()
                    totalAssigned += pEntries.size
                    totalTarget += if (p.k > 0) p.k else pEntries.size
                    delivered += pEntries.count { it.got }
                }
                RoundSummary(
                    roundNumber = roundNum,
                    cycleName = cycleName,
                    projectsCount = roundProjects.size,
                    totalAssigned = totalAssigned,
                    totalTarget = totalTarget,
                    deliveredCount = delivered
                )
            }
    }

    /**
     * Computes exact Firestore updates for `Family.n` and linked `ProjectEntry.familyN`
     * given the desired ordered list of families. Uses stable `docId` mapping so
     * project benefit history always stays attached to the right family.
     */
    fun computeReorderPlanFromList(
        originalFamilies: List<Family>,
        reorderedFamilies: List<Family>,
        entries: List<ProjectEntry>
    ): FamilyReorderPlan {
        val origByKey = originalFamilies.associateBy { it.docId.ifBlank { it.n.toString() } }
        val familyChanges = mutableListOf<FamilyNumberChange>()
        reorderedFamilies.forEachIndexed { idx, fam ->
            val key = fam.docId.ifBlank { fam.n.toString() }
            val origN = origByKey[key]?.n ?: fam.n
            val newN = idx + 1
            if (origN != newN) {
                familyChanges.add(
                    FamilyNumberChange(
                        docId = key,
                        oldN = origN,
                        newN = newN,
                        familyName = fam.name
                    )
                )
            }
        }
        return FamilyReorderPlan(
            familyChanges = familyChanges,
            entryChanges = computeEntryChanges(familyChanges, entries)
        )
    }

    /**
     * Moves [movingFamily] to [targetNumber] using either:
     * - [ReorderMode.SHIFT]: removes from current position, inserts at target, and shifts intermediate families by ±1.
     * - [ReorderMode.SWAP]: swaps `n` directly with the family at [targetNumber] (or moves to [targetNumber] if empty).
     */
    fun computeMovePlan(
        families: List<Family>,
        entries: List<ProjectEntry>,
        movingFamily: Family,
        targetNumber: Int,
        mode: ReorderMode
    ): FamilyReorderPlan {
        if (families.isEmpty()) return FamilyReorderPlan(emptyList(), emptyList())
        val sorted = families.sortedBy { it.n }
        val movingKey = movingFamily.docId.ifBlank { movingFamily.n.toString() }
        val fromIdx = sorted.indexOfFirst { it.docId.ifBlank { it.n.toString() } == movingKey }
        if (fromIdx < 0) return FamilyReorderPlan(emptyList(), emptyList())

        val safeTarget = targetNumber.coerceIn(1, 1_000_000)

        return if (mode == ReorderMode.SHIFT) {
            val targetIdx = when {
                sorted.any { it.n == safeTarget } -> sorted.indexOfFirst { it.n == safeTarget }
                safeTarget <= sorted.first().n -> 0
                safeTarget > sorted.last().n -> sorted.lastIndex
                else -> sorted.indexOfFirst { it.n >= safeTarget }.takeIf { it >= 0 } ?: sorted.lastIndex
            }.coerceIn(0, sorted.lastIndex)

            val mutable = sorted.toMutableList()
            val item = mutable.removeAt(fromIdx)
            mutable.add(targetIdx, item)
            computeReorderPlanFromList(sorted, mutable, entries)
        } else {
            val other = sorted.firstOrNull {
                it.n == safeTarget && it.docId.ifBlank { it.n.toString() } != movingKey
            }
            val familyChanges = mutableListOf<FamilyNumberChange>()
            if (other != null) {
                val otherKey = other.docId.ifBlank { other.n.toString() }
                if (movingFamily.n != other.n) {
                    familyChanges.add(FamilyNumberChange(movingKey, movingFamily.n, other.n, movingFamily.name))
                    familyChanges.add(FamilyNumberChange(otherKey, other.n, movingFamily.n, other.name))
                }
            } else if (movingFamily.n != safeTarget) {
                familyChanges.add(FamilyNumberChange(movingKey, movingFamily.n, safeTarget, movingFamily.name))
            }
            FamilyReorderPlan(
                familyChanges = familyChanges,
                entryChanges = computeEntryChanges(familyChanges, entries)
            )
        }
    }

    fun applyReorderPlanToList(
        families: List<Family>,
        plan: FamilyReorderPlan
    ): List<Family> {
        if (plan.familyChanges.isEmpty()) return families.sortedBy { it.n }
        val newNByDocId = plan.familyChanges.associate { it.docId to it.newN }
        return families.map { fam ->
            val key = fam.docId.ifBlank { fam.n.toString() }
            val updatedN = newNByDocId[key]
            if (updatedN != null) fam.copy(n = updatedN) else fam
        }.sortedBy { it.n }
    }

    private fun computeEntryChanges(
        familyChanges: List<FamilyNumberChange>,
        entries: List<ProjectEntry>
    ): List<EntryNumberChange> {
        if (familyChanges.isEmpty() || entries.isEmpty()) return emptyList()
        val newNByDocId = familyChanges.associate { it.docId to it.newN }
        val newNByOldN = familyChanges.associate { it.oldN to it.newN }
        val changes = mutableListOf<EntryNumberChange>()
        entries.forEach { entry ->
            val targetN = if (entry.familyDocId.isNotBlank()) {
                newNByDocId[entry.familyDocId] ?: return@forEach
            } else {
                newNByOldN[entry.familyN] ?: return@forEach
            }
            if (entry.familyN != targetN && entry.docId.isNotBlank()) {
                changes.add(
                    EntryNumberChange(
                        entryDocId = entry.docId,
                        oldFamilyN = entry.familyN,
                        newFamilyN = targetN
                    )
                )
            }
        }
        return changes
    }
}
