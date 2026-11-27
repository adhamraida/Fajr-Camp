package com.example.data.excel

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.logic.CampLogic
import com.example.data.model.Family
import com.example.data.model.Kid
import com.example.data.model.Project
import com.example.data.model.ProjectEntry
import com.example.data.model.RecipientType
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.Locale
import java.util.zip.ZipInputStream

data class ParsedSpreadsheet(
    val fileName: String,
    val rows: List<List<String>>
)

data class ProjectImportMatchResult(
    val toAdd: List<Family>,
    val duplicates: List<Family>,
    val unmatchedLabels: List<String>,
    val totalRows: Int,
    val sampleRows: List<String>
)

data class SeedOrBackupProject(
    val project: Project,
    val entries: List<ProjectEntry>
)

data class CampBackupImport(
    val families: List<Family>,
    val projects: List<SeedOrBackupProject>?
)

object ExcelParser {

    fun parseProjectBeneficiariesUri(
        context: Context,
        uri: Uri,
        masterFamilies: List<Family>,
        existingEntries: List<ProjectEntry>
    ): Result<ProjectImportMatchResult> = runCatching {
        val sheet = readRawRows(context, uri)
        matchProjectImport(sheet.rows, masterFamilies, existingEntries)
    }

    fun parseCampBackupOrFamiliesUri(
        context: Context,
        uri: Uri
    ): Result<CampBackupImport> = runCatching {
        val fileName = resolveFileName(context, uri)
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("تعذر قراءة الملف المختار")
        if (bytes.isEmpty()) throw IllegalStateException("الملف فارغ")

        val lower = fileName.lowercase(Locale.ROOT)
        if (lower.endsWith(".json") || bytes.decodeSmartText().trimStart().let { it.startsWith("{") || it.startsWith("[") }) {
            return@runCatching parseJsonBackup(bytes.decodeSmartText())
        }

        val rows = when {
            isZipMagic(bytes) || lower.endsWith(".xlsx") -> parseXlsx(bytes.inputStream())
            looksLikeHtmlTable(bytes) -> parseHtmlTable(bytes.decodeSmartText())
            else -> parseDelimitedText(bytes.decodeSmartText())
        }.filter { row -> row.any { it.isNotBlank() } }

        if (rows.size < 2) {
            throw IllegalStateException("الملف لا يحتوي على صفوف أسر كافية")
        }

        val headers = rows.first().map { it.trim() }
        val colN = findHeaderIndex(headers, listOf("الرقم", "رقم الأسرة", "#"))
        val colName = findHeaderIndex(headers, listOf("اسم رب الأسرة رباعي", "رب الأسرة", "اسم رب الأسرة", "الاسم الكامل", "الاسم"))
        if (colName < 0) {
            throw IllegalStateException("تعذر العثور على عمود اسم رب الأسرة داخل الملف")
        }
        val colId = findHeaderIndex(headers, listOf("رقم الهوية", "الهوية"))
        val colDob = findHeaderIndex(headers, listOf("تاريخ الميلاد", "الميلاد"))
        val colSex = findHeaderIndex(headers, listOf("الجنس"))
        val colStatus = findHeaderIndex(headers, listOf("الحالة الاجتماعية", "الحالة"))
        val colWName = findHeaderIndex(headers, listOf("اسم الزوجة رباعي", "اسم الزوجة", "الزوجة"))
        val colWId = findHeaderIndex(headers, listOf("رقم هوية الزوجة", "هوية الزوجة"))
        val colWDob = findHeaderIndex(headers, listOf("تاريخ ميلاد الزوجة", "ميلاد الزوجة"))
        val colSize = findHeaderIndex(headers, listOf("عدد أفراد الأسرة", "عدد الأفراد", "الأفراد"))
        val colM = findHeaderIndex(headers, listOf("ذكور"))
        val colF = findHeaderIndex(headers, listOf("اناث", "إناث"))
        val colTel = findHeaderIndex(headers, listOf("رقم التواصل", "رقم الهاتف", "الهاتف", "الجوال"))
        val colTel2 = findHeaderIndex(headers, listOf("رقم التواصل البديل", "رقم بديل", "هاتف بديل"))
        val colCat = findHeaderIndex(headers, listOf("فئة الملاحظات", "الفئة"))
        val colNote = findHeaderIndex(headers, listOf("ملاحظات", "الملاحظات"))
        val colKids = findHeaderIndex(headers, listOf("الأبناء", "الابناء"))

        fun cell(row: List<String>, idx: Int): String =
            if (idx >= 0) row.getOrNull(idx)?.removePrefix("\t")?.trim().orEmpty() else ""

        var nextN = 1
        val parsedFamilies = rows.drop(1).mapNotNull { row ->
            val name = cell(row, colName).take(140)
            if (name.isBlank()) return@mapNotNull null
            val nVal = CampLogic.digitsOnly(cell(row, colN)).toIntOrNull()?.takeIf { it > 0 } ?: nextN
            if (nVal >= nextN) nextN = nVal + 1 else nextN++
            val mVal = CampLogic.digitsOnly(cell(row, colM)).toIntOrNull()?.coerceIn(0, 100) ?: 0
            val fVal = CampLogic.digitsOnly(cell(row, colF)).toIntOrNull()?.coerceIn(0, 100) ?: 0
            val rawSize = CampLogic.digitsOnly(cell(row, colSize)).toIntOrNull()?.coerceIn(0, 200) ?: 0
            val finalSize = if (mVal + fVal > 0) mVal + fVal else rawSize
            val rawSex = cell(row, colSex)
            val normalizedSex = if (CampLogic.norm(rawSex).contains("انث")) "انثى" else "ذكر"

            val kids = parseKidsCell(cell(row, colKids))

            Family(
                docId = nVal.toString(),
                n = nVal,
                name = name,
                id = CampLogic.digitsOnly(cell(row, colId)).take(40),
                dob = CampLogic.parseDateInput(cell(row, colDob)).take(20),
                sex = normalizedSex,
                status = cell(row, colStatus).ifBlank { "متزوج" }.take(50),
                wname = cell(row, colWName).take(140),
                wid = CampLogic.digitsOnly(cell(row, colWId)).take(40),
                wdob = CampLogic.parseDateInput(cell(row, colWDob)).take(20),
                m = mVal,
                f = fVal,
                size = finalSize,
                kids = kids.take(30),
                cat = cell(row, colCat).take(200),
                note = cell(row, colNote).take(1000),
                tel = CampLogic.digitsOnly(cell(row, colTel)).take(30),
                tel2 = CampLogic.digitsOnly(cell(row, colTel2)).take(30)
            )
        }

        if (parsedFamilies.isEmpty()) {
            throw IllegalStateException("لم يتم العثور على أسر صالحة في الملف")
        }

        CampBackupImport(families = parsedFamilies, projects = null)
    }

    fun parseSeedAsset(context: Context): CampBackupImport {
        val jsonText = context.assets.open("fajr_seed.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        return parseJsonBackup(jsonText, assignDefaultRounds = true)
    }

    fun parseJsonBackup(jsonText: String, assignDefaultRounds: Boolean = false): CampBackupImport {
        val trimmed = jsonText.trim()
        val familiesArr: JSONArray
        val projectsArr: JSONArray?
        if (trimmed.startsWith("{")) {
            val root = JSONObject(trimmed)
            familiesArr = root.getJSONArray("families")
            projectsArr = root.optJSONArray("projects")
        } else {
            familiesArr = JSONArray(trimmed)
            projectsArr = null
        }

        var fallbackN = 1
        val families = mutableListOf<Family>()
        for (i in 0 until familiesArr.length()) {
            val obj = familiesArr.getJSONObject(i)
            val nVal = obj.optInt("n", 0).takeIf { it > 0 } ?: fallbackN
            if (nVal >= fallbackN) fallbackN = nVal + 1 else fallbackN++
            val mVal = parseFlexibleInt(obj.opt("m")).coerceIn(0, 100)
            val fVal = parseFlexibleInt(obj.opt("f")).coerceIn(0, 100)
            val rawSize = parseFlexibleInt(obj.opt("size")).coerceIn(0, 200)
            val sizeVal = if (mVal + fVal > 0) mVal + fVal else rawSize
            val rawSex = obj.optString("sex", "ذكر")
            val sexVal = if (CampLogic.norm(rawSex).contains("انث")) "انثى" else "ذكر"

            val kidsArr = obj.optJSONArray("kids")
            val kids = mutableListOf<Kid>()
            if (kidsArr != null) {
                val limit = minOf(kidsArr.length(), 30)
                for (kIdx in 0 until limit) {
                    val ko = kidsArr.getJSONObject(kIdx)
                    val kSex = if (CampLogic.norm(ko.optString("sex", "ذكر")).contains("انث")) "انثى" else "ذكر"
                    kids.add(
                        Kid(
                            name = ko.optString("name", "").trim().take(140),
                            id = CampLogic.digitsOnly(ko.optString("id", "")).take(40),
                            dob = CampLogic.parseDateInput(ko.optString("dob", "")).take(20),
                            sex = kSex
                        )
                    )
                }
            }

            val customFields = parseCustomFieldsJson(obj.optJSONObject("customFields"))
            val schemaVer = obj.optInt("schemaVersion", 2).coerceIn(1, 1000)

            val name = obj.optString("name", "").trim().take(140)
            if (name.isBlank()) continue
            families.add(
                Family(
                    docId = nVal.toString(),
                    n = nVal,
                    name = name,
                    id = CampLogic.digitsOnly(obj.optString("id", "")).take(40),
                    dob = CampLogic.parseDateInput(obj.optString("dob", "")).take(20),
                    sex = sexVal,
                    status = obj.optString("status", "متزوج").trim().take(50),
                    wname = obj.optString("wname", "").trim().take(140),
                    wid = CampLogic.digitsOnly(obj.optString("wid", "")).take(40),
                    wdob = CampLogic.parseDateInput(obj.optString("wdob", "")).take(20),
                    m = mVal,
                    f = fVal,
                    size = sizeVal,
                    kids = kids,
                    cat = obj.optString("cat", "").trim().take(200),
                    note = obj.optString("note", "").trim().take(1000),
                    tel = CampLogic.digitsOnly(obj.optString("tel", "")).take(30),
                    tel2 = CampLogic.digitsOnly(obj.optString("tel2", "")).take(30),
                    schemaVersion = schemaVer,
                    customFields = customFields
                )
            )
        }

        val projectsWithEntries = projectsArr?.let { arr ->
            val list = mutableListOf<SeedOrBackupProject>()
            for (i in 0 until arr.length()) {
                val po = arr.getJSONObject(i)
                val rawPid = po.optString("id", "").ifBlank { "p_${i + 1}" }
                val pid = rawPid.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(100)
                val date = po.optString("date", CampLogic.todayIso()).take(20)
                val type = po.optString("type", "").take(80)
                val kVal = parseFlexibleInt(po.opt("k")).coerceIn(0, 100000)
                val mode = if (po.optString("mode", "prio") == "only") "only" else "prio"

                val roundNum = po.optInt("roundNumber", 0).takeIf { it >= 1 }
                    ?: if (assignDefaultRounds) {
                        when {
                            date < "2026-11-05" -> 1
                            date < "2026-11-20" -> 2
                            else -> 3
                        }
                    } else 1
                val cycleName = po.optString("cycleName", "").ifBlank {
                    when (roundNum) {
                        1 -> "الدورة الأولى"
                        2 -> "الدورة الثانية"
                        3 -> "الدورة الثالثة"
                        else -> "الدورة $roundNum"
                    }
                }.take(120)

                val tgArr = po.optJSONArray("tg")
                val tgList = mutableListOf<String>()
                if (tgArr != null) {
                    for (ti in 0 until minOf(tgArr.length(), 30)) {
                        tgArr.optString(ti).takeIf { it.isNotBlank() }?.let { tgList.add(it) }
                    }
                }

                val benArr = po.optJSONArray("ben") ?: JSONArray()
                val entries = mutableListOf<ProjectEntry>()
                var delivered = 0
                for (bi in 0 until benArr.length()) {
                    val bo = benArr.getJSONObject(bi)
                    val famN = bo.optInt("n", 0)
                    if (famN <= 0) continue
                    val famName = bo.optString("name", "").trim().ifBlank { "أسرة #$famN" }.take(140)
                    val got = bo.optBoolean("got", false)
                    if (got) delivered++
                    val recType = bo.optString("recipientType", "").ifBlank {
                        if (got) RecipientType.SELF.code else ""
                    }
                    val proxyName = bo.optString("proxyName", "").take(120)
                    val safeRecType = if (recType == RecipientType.PROXY.code && proxyName.isBlank()) {
                        RecipientType.SELF.code
                    } else recType

                    val eid = "${pid}_${bi}_${famN}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
                    entries.add(
                        ProjectEntry(
                            docId = eid,
                            projectId = pid,
                            familyDocId = famN.toString(),
                            familyN = famN,
                            familyName = famName,
                            familyNationalId = CampLogic.digitsOnly(bo.optString("id", "")).take(40),
                            familySize = parseFlexibleInt(bo.opt("sz")).coerceIn(0, 200),
                            got = got,
                            gotAt = bo.optString("gotAt", "").take(30),
                            recipientType = if (got) safeRecType else "",
                            proxyName = if (got) proxyName else "",
                            proxyNationalId = if (got) CampLogic.digitsOnly(bo.optString("proxyNationalId", "")).take(40) else "",
                            proxyRelation = if (got) bo.optString("proxyRelation", "").take(60) else "",
                            aidItem = bo.optString("aidItem", "").ifBlank { type.ifBlank { "مساعدة" } }.take(120),
                            quantity = bo.optInt("quantity", 1).coerceIn(1, 10000),
                            unit = bo.optString("unit", "طرد").ifBlank { "طرد" }.take(40),
                            notes = bo.optString("notes", "").take(500),
                            addedAt = bo.optString("at", date).take(30),
                            schemaVersion = bo.optInt("schemaVersion", 2).coerceIn(1, 1000),
                            customFields = parseCustomFieldsJson(bo.optJSONObject("customFields"))
                        )
                    )
                }

                val project = Project(
                    docId = pid,
                    name = po.optString("name", "").trim().ifBlank { "مشروع ${i + 1}" }.take(140),
                    date = date,
                    type = type,
                    k = kVal,
                    roundNumber = roundNum,
                    cycleName = cycleName,
                    note = po.optString("note", "").take(1000),
                    tg = tgList,
                    mode = mode,
                    totalBeneficiaries = entries.size,
                    deliveredCount = delivered,
                    schemaVersion = po.optInt("schemaVersion", 2).coerceIn(1, 1000),
                    customFields = parseCustomFieldsJson(po.optJSONObject("customFields"))
                )
                list.add(SeedOrBackupProject(project, entries))
            }
            list
        }

        return CampBackupImport(families = families, projects = projectsWithEntries)
    }

    private fun parseCustomFieldsJson(obj: JSONObject?): Map<String, String> {
        if (obj == null) return emptyMap()
        val map = linkedMapOf<String, String>()
        val keys = obj.keys()
        while (keys.hasNext() && map.size < 50) {
            val k = keys.next().trim().take(100)
            val v = obj.optString(k, "").trim().take(300)
            if (k.isNotEmpty() && v.isNotEmpty()) {
                map[k] = v
            }
        }
        return map
    }

    private fun readRawRows(context: Context, uri: Uri): ParsedSpreadsheet {
        val fileName = resolveFileName(context, uri)
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("تعذر قراءة الملف المختار")
        if (bytes.isEmpty()) throw IllegalStateException("الملف المختار فارغ")

        val lower = fileName.lowercase(Locale.ROOT)
        val rawRows = when {
            isZipMagic(bytes) || lower.endsWith(".xlsx") -> parseXlsx(bytes.inputStream())
            looksLikeHtmlTable(bytes) -> parseHtmlTable(bytes.decodeSmartText())
            lower.endsWith(".xls") && !looksLikeText(bytes) ->
                throw IllegalArgumentException("صيغة .xls القديمة غير مدعومة؛ احفظ الملف بصيغة .xlsx أو .csv.")
            else -> parseDelimitedText(bytes.decodeSmartText())
        }.filter { row -> row.any { it.isNotBlank() } }

        if (rawRows.isEmpty()) {
            throw IllegalStateException("لم يتم العثور على صفوف بيانات داخل الملف")
        }
        return ParsedSpreadsheet(fileName, rawRows)
    }

    /**
     * Exact matchImport parity with the HTML reference:
     * Matches rows against the Master Camp Families DB by National ID (>= 8 digits) first,
     * then by unique normalized Arabic name / token subset match.
     */
    fun matchProjectImport(
        rows: List<List<String>>,
        families: List<Family>,
        existingEntries: List<ProjectEntry>
    ): ProjectImportMatchResult {
        fun tokens(s: String): List<String> = CampLogic.norm(s).split(' ').filter { it.isNotBlank() }
        fun idOf(cell: String): String {
            var x = cell.trim()
            if (Regex("^\\d+(\\.\\d+)?[eE]\\+?\\d+$").matches(x)) {
                x = x.toDoubleOrNull()?.toLong()?.toString() ?: x
            }
            return CampLogic.digitsOnly(x)
        }

        val byId = mutableMapOf<String, Family>()
        families.forEach { f ->
            val d = CampLogic.digitsOnly(f.id)
            if (d.isNotEmpty()) byId[d] = f
        }
        val indexedFamilies = families.map { f ->
            Triple(f, tokens(f.name), CampLogic.norm(f.name))
        }

        val inProject = existingEntries.map { it.familyN }.toSet()
        val seen = mutableSetOf<Int>()
        val toAdd = mutableListOf<Family>()
        val dup = mutableListOf<Family>()
        val miss = mutableListOf<String>()
        val headerRegex = Regex("هويه|^اسم|^الاسم|^م$|^#$|^رقم|التوقيع|التسليم|الفئه|الاسره|رباعي|الجنس|الهاتف|التواصل")
        val numericOnlyRegex = Regex("^[\\d\\s.\\-/]+$")

        rows.forEach { row ->
            val cells = row.map { it.trim() }.filter { it.isNotEmpty() }
            if (cells.isEmpty()) return@forEach

            var matched: Family? = null
            for (c in cells) {
                val d = idOf(c)
                if (d.length >= 8 && byId.containsKey(d)) {
                    matched = byId[d]
                    break
                }
            }
            if (matched == null) {
                for (c in cells) {
                    if (numericOnlyRegex.matches(c)) continue
                    val normC = CampLogic.norm(c)
                    val tokC = tokens(c)
                    if (tokC.size < 2) continue
                    var hits = indexedFamilies.filter { it.third == normC }
                    if (hits.size != 1) hits = indexedFamilies.filter { (_, famTokens, _) -> tokC.all { famTokens.contains(it) } }
                    if (hits.size != 1 && tokC.size >= 3) hits = indexedFamilies.filter { (_, famTokens, _) -> famTokens.all { tokC.contains(it) } }
                    if (hits.size == 1) {
                        matched = hits.first().first
                        break
                    }
                }
            }

            if (matched == null) {
                if (cells.all { numericOnlyRegex.matches(it) && CampLogic.digitsOnly(it).length < 8 }) return@forEach
                if (cells.any { headerRegex.containsMatchIn(CampLogic.norm(it)) } && cells.none { idOf(it).length >= 8 }) return@forEach
                val label = cells.firstOrNull { !numericOnlyRegex.matches(it) && tokens(it).size >= 2 }
                    ?: cells.firstOrNull { idOf(it).length >= 8 }
                    ?: cells.first()
                miss.add(label)
            } else {
                if (matched.n in inProject || matched.n in seen) {
                    dup.add(matched)
                } else {
                    seen.add(matched.n)
                    toAdd.add(matched)
                }
            }
        }

        val samples = rows.take(3).map { r -> r.filter { it.isNotBlank() }.joinToString(" | ") }
        return ProjectImportMatchResult(
            toAdd = toAdd,
            duplicates = dup,
            unmatchedLabels = miss,
            totalRows = rows.size,
            sampleRows = samples
        )
    }

    private fun parseKidsCell(raw: String): List<Kid> {
        if (raw.isBlank()) return emptyList()
        return raw.split('|').mapNotNull { part ->
            val p = part.trim()
            if (p.isEmpty()) return@mapNotNull null
            val fields = p.split(Regex("\\s*-\\s*")).map { it.trim() }
            val name = fields.getOrNull(0).orEmpty().take(140)
            val id = CampLogic.digitsOnly(fields.getOrNull(1)).take(40)
            val dob = CampLogic.parseDateInput(fields.getOrNull(2)).take(20)
            val sex = if (CampLogic.norm(fields.getOrNull(3)).contains("انث")) "انثى" else "ذكر"
            if (name.isBlank() && id.isBlank()) null else Kid(name = name, id = id, dob = dob, sex = sex)
        }
    }

    private fun findHeaderIndex(headers: List<String>, candidates: List<String>): Int {
        val normHeaders = headers.map { CampLogic.norm(it) }
        candidates.forEach { cand ->
            val nc = CampLogic.norm(cand)
            val exact = normHeaders.indexOfFirst { it == nc }
            if (exact >= 0) return exact
        }
        candidates.forEach { cand ->
            val nc = CampLogic.norm(cand)
            val partial = normHeaders.indexOfFirst { it.contains(nc) }
            if (partial >= 0) return partial
        }
        return -1
    }

    private fun parseFlexibleInt(raw: Any?): Int {
        return when (raw) {
            is Number -> raw.toInt()
            is String -> CampLogic.digitsOnly(raw).toIntOrNull() ?: 0
            else -> 0
        }
    }

    private fun resolveFileName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "كشف_مستفيدين.xlsx"
    }

    private fun ByteArray.decodeSmartText(): String {
        val utf8Decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return try {
            utf8Decoder.decode(ByteBuffer.wrap(this)).toString()
        } catch (_: Exception) {
            try {
                String(this, Charset.forName("windows-1256"))
            } catch (_: Exception) {
                String(this, Charsets.UTF_8)
            }
        }
    }

    private fun isZipMagic(bytes: ByteArray): Boolean =
        bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()

    private fun looksLikeHtmlTable(bytes: ByteArray): Boolean {
        val sample = bytes.take(512).toByteArray().toString(Charsets.UTF_8).lowercase(Locale.ROOT)
        return sample.contains("<html") || sample.contains("<table") || sample.contains("<tr")
    }

    private fun looksLikeText(bytes: ByteArray): Boolean {
        val checkLen = minOf(bytes.size, 512)
        var controlCount = 0
        for (i in 0 until checkLen) {
            val b = bytes[i].toInt() and 0xFF
            if (b == 0) return false
            if (b < 0x09 || (b in 0x0E..0x1F)) controlCount++
        }
        return controlCount < checkLen / 10
    }

    private fun parseXlsx(inputStream: InputStream): List<List<String>> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name] = zip.readBytes()
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()
        val firstSheetPath = resolveFirstSheetPath(entries)
            ?: entries.keys.sorted().firstOrNull { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }
            ?: throw IllegalStateException("لم يتم العثور على ورقة عمل داخل ملف الإكسل (.xlsx)")
        val sheetBytes = entries[firstSheetPath]
            ?: throw IllegalStateException("تعذر فتح ورقة العمل الأولى في الملف")
        return parseSheetXml(sheetBytes, sharedStrings)
    }

    private fun resolveFirstSheetPath(entries: Map<String, ByteArray>): String? {
        val workbookBytes = entries["xl/workbook.xml"] ?: return null
        val relsBytes = entries["xl/_rels/workbook.xml.rels"] ?: return null
        var firstRelId: String? = null
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val wbParser = factory.newPullParser()
        wbParser.setInput(ByteArrayInputStream(workbookBytes), "UTF-8")
        var event = wbParser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && wbParser.name.endsWith("sheet")) {
                firstRelId = wbParser.getAttributeValue(null, "r:id") ?: wbParser.getAttributeValue(null, "id")
                if (!firstRelId.isNullOrBlank()) break
            }
            event = wbParser.next()
        }
        if (firstRelId == null) return null

        val relParser = factory.newPullParser()
        relParser.setInput(ByteArrayInputStream(relsBytes), "UTF-8")
        event = relParser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && relParser.name.endsWith("Relationship")) {
                val id = relParser.getAttributeValue(null, "Id")
                val target = relParser.getAttributeValue(null, "Target")
                if (id == firstRelId && !target.isNullOrBlank()) {
                    val normalized = target.trimStart('/')
                    return if (normalized.startsWith("xl/")) normalized else "xl/$normalized"
                }
            }
            event = relParser.next()
        }
        return null
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val strings = mutableListOf<String>()
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var inSi = false
        var inText = false
        val current = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name.substringAfterLast(':')) {
                        "si" -> { inSi = true; current.clear() }
                        "t" -> if (inSi) inText = true
                    }
                }
                XmlPullParser.TEXT -> if (inSi && inText) current.append(parser.text)
                XmlPullParser.END_TAG -> {
                    when (parser.name.substringAfterLast(':')) {
                        "t" -> inText = false
                        "si" -> { inSi = false; strings.add(current.toString()) }
                    }
                }
            }
            event = parser.next()
        }
        return strings
    }

    private fun parseSheetXml(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var currentRow: MutableList<String>? = null
        var currentColIndex = -1
        var cellType = ""
        var inValueTag = false
        var inInlineTextTag = false
        val valueBuilder = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name.substringAfterLast(':')) {
                        "row" -> currentRow = mutableListOf()
                        "c" -> {
                            val ref = parser.getAttributeValue(null, "r")
                            currentColIndex = if (!ref.isNullOrBlank()) columnRefToIndex(ref) else (currentRow?.size ?: 0)
                            cellType = parser.getAttributeValue(null, "t").orEmpty()
                            valueBuilder.clear()
                        }
                        "v" -> inValueTag = true
                        "t" -> if (cellType == "inlineStr") inInlineTextTag = true
                    }
                }
                XmlPullParser.TEXT -> if (inValueTag || inInlineTextTag) valueBuilder.append(parser.text)
                XmlPullParser.END_TAG -> {
                    when (parser.name.substringAfterLast(':')) {
                        "v" -> inValueTag = false
                        "t" -> inInlineTextTag = false
                        "c" -> {
                            val row = currentRow
                            if (row != null && currentColIndex >= 0) {
                                while (row.size <= currentColIndex) row.add("")
                                val raw = valueBuilder.toString().trim()
                                val resolved = when (cellType) {
                                    "s" -> {
                                        val idx = raw.toIntOrNull()
                                        if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else raw
                                    }
                                    "b" -> if (raw == "1") "نعم" else "لا"
                                    "inlineStr", "str" -> raw
                                    else -> formatNumericCell(raw)
                                }
                                row[currentColIndex] = resolved.trim()
                            }
                        }
                        "row" -> {
                            currentRow?.let { rows.add(it) }
                            currentRow = null
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun columnRefToIndex(cellRef: String): Int {
        var col = 0
        for (ch in cellRef) {
            when (ch) {
                in 'A'..'Z' -> col = col * 26 + (ch - 'A' + 1)
                in 'a'..'z' -> col = col * 26 + (ch - 'a' + 1)
                else -> break
            }
        }
        return (col - 1).coerceAtLeast(0)
    }

    private fun formatNumericCell(raw: String): String {
        if (raw.isEmpty()) return ""
        val asDouble = raw.toDoubleOrNull() ?: return raw
        return if (asDouble % 1.0 == 0.0 && kotlin.math.abs(asDouble) < 1e15) {
            asDouble.toLong().toString()
        } else raw
    }

    private fun parseDelimitedText(rawText: String): List<List<String>> {
        val text = rawText.removePrefix("\uFEFF")
        val lines = text.lines().filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()
        val firstLine = lines.first()
        val delimiter = when {
            firstLine.count { it == '\t' } >= firstLine.count { it == ',' } &&
                firstLine.count { it == '\t' } >= firstLine.count { it == ';' } &&
                firstLine.contains('\t') -> '\t'
            firstLine.count { it == ';' } > firstLine.count { it == ',' } -> ';'
            else -> ','
        }

        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val currentField = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                inQuotes -> {
                    if (c == '"') {
                        if (i + 1 < text.length && text[i + 1] == '"') {
                            currentField.append('"')
                            i++
                        } else inQuotes = false
                    } else currentField.append(c)
                }
                c == '"' -> inQuotes = true
                c == delimiter -> {
                    currentRow.add(currentField.toString().trim())
                    currentField.clear()
                }
                c == '\n' -> {
                    currentRow.add(currentField.toString().trim())
                    currentField.clear()
                    if (currentRow.any { it.isNotBlank() }) rows.add(currentRow.toList())
                    currentRow.clear()
                }
                c != '\r' -> currentField.append(c)
            }
            i++
        }
        if (currentField.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(currentField.toString().trim())
            if (currentRow.any { it.isNotBlank() }) rows.add(currentRow.toList())
        }
        return rows
    }

    private fun parseHtmlTable(html: String): List<List<String>> {
        val rowRegex = Regex("(?is)<tr[^>]*>(.*?)</tr>")
        val cellRegex = Regex("(?is)<t[dh][^>]*>(.*?)</t[dh]>")
        val tagRegex = Regex("<[^>]+>")
        return rowRegex.findAll(html).mapNotNull { rowMatch ->
            val cells = cellRegex.findAll(rowMatch.groupValues[1]).map { cellMatch ->
                cellMatch.groupValues[1]
                    .replace(tagRegex, " ")
                    .replace("&nbsp;", " ")
                    .replace("&amp;", "&")
                    .trim()
            }.toList()
            cells.takeIf { it.any { c -> c.isNotBlank() } }
        }.toList()
    }
}
