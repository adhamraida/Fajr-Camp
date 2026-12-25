package com.example.data.excel

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.logic.CampLogic
import com.example.data.model.CampStats
import com.example.data.model.Family
import com.example.data.model.FamilyWithBenefits
import com.example.data.model.Project
import com.example.data.model.ProjectEntry
import com.example.data.model.RecipientType
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class XlsxSheetSpec(
    val name: String,
    val headers: List<String>,
    val rows: List<List<Any?>>,
    val colWidths: List<Int>,
    val numericCols: Set<Int> = emptySet()
)

object XlsxExporter {

    private fun reportsDir(context: Context): File =
        File(context.cacheDir, "reports").apply { mkdirs() }

    private fun stamp(): String =
        SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())

    private fun safeFileName(s: String): String =
        s.replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_").take(50)

    fun exportFamiliesXlsx(
        context: Context,
        families: List<Family>,
        includeKids: Boolean
    ): Uri {
        val famHeaders = listOf(
            "الرقم", "اسم رب الأسرة رباعي", "رقم الهوية", "تاريخ الميلاد", "الجنس",
            "الحالة الاجتماعية", "اسم الزوجة رباعي", "رقم هوية الزوجة", "تاريخ ميلاد الزوجة",
            "عدد أفراد الأسرة", "ذكور", "اناث", "رقم التواصل", "رقم التواصل البديل",
            "فئة الملاحظات", "ملاحظات"
        )
        val famRows = families.map { r ->
            listOf(
                r.n, r.name, r.id, r.dob, r.sex, r.status,
                r.wname, r.wid, r.wdob,
                r.effectiveSize, r.m, r.f, r.tel, r.tel2, r.cat, r.note
            )
        }
        val sheets = mutableListOf(
            XlsxSheetSpec(
                name = "الأسر",
                headers = famHeaders,
                rows = famRows,
                colWidths = listOf(8, 30, 14, 13, 8, 16, 30, 14, 13, 12, 8, 8, 14, 14, 22, 32),
                numericCols = setOf(0, 9, 10, 11)
            )
        )
        if (includeKids) {
            val kidsRows = mutableListOf<List<Any?>>()
            families.forEach { r ->
                r.kids.forEachIndexed { idx, k ->
                    kidsRows.add(listOf(r.n, r.name, idx + 1, k.name, k.id, k.dob, k.sex))
                }
            }
            sheets.add(
                XlsxSheetSpec(
                    name = "الأبناء",
                    headers = listOf("رقم الأسرة", "رب الأسرة", "م", "اسم الابن/الابنة", "رقم الهوية", "تاريخ الميلاد", "الجنس"),
                    rows = kidsRows,
                    colWidths = listOf(10, 30, 6, 30, 14, 13, 8),
                    numericCols = setOf(0, 2)
                )
            )
        }
        val suffix = if (includeKids) "بالأبناء" else "الأسر"
        return writeXlsx(context, "سجل_أسر_مخيم_الفجر_${suffix}_${stamp()}.xlsx", sheets)
    }

    fun exportProjectXlsx(
        context: Context,
        project: Project,
        entries: List<ProjectEntry>,
        families: List<Family>
    ): Uri {
        val famByN = families.associateBy { it.n }
        val rows = entries.mapIndexed { idx, e ->
            val fam = famByN[e.familyN]
            val deliveryStatus = if (e.got) "نعم" else "لا"
            val recLabel = when {
                !e.got -> ""
                e.recipientType == RecipientType.PROXY.code -> "بالإنابة: ${e.proxyName} (${e.proxyRelation})"
                else -> "المستفيد نفسه"
            }
            listOf(
                idx + 1,
                fam?.name ?: e.familyName,
                fam?.id ?: e.familyNationalId,
                fam?.effectiveSize ?: e.familySize,
                fam?.cat.orEmpty(),
                fam?.tel.orEmpty(),
                deliveryStatus,
                recLabel,
                e.gotAt,
                ""
            )
        }
        val targetsLabel = project.tg.joinToString("، ") { CampLogic.targetLabel(it) }
        val metaRows = listOf(
            listOf("اسم المشروع", project.name),
            listOf("الدورة", "${project.cycleName} (رقم ${project.roundNumber})"),
            listOf("التاريخ", CampLogic.formatDisplayDate(project.date)),
            listOf("النوع", project.type),
            listOf("العدد المستهدف", if (project.k > 0) project.k else ""),
            listOf("عدد المستفيدين", entries.size),
            listOf("تم تسليمهم", entries.count { it.got }),
            listOf("الفئات المستهدفة", targetsLabel),
            listOf("ملاحظات", project.note)
        )
        return writeXlsx(
            context = context,
            fileName = "كشف_مشروع_${safeFileName(project.name)}_${project.date}.xlsx",
            sheets = listOf(
                XlsxSheetSpec(
                    name = "كشف المشروع",
                    headers = listOf("م", "رب الأسرة", "رقم الهوية", "عدد الأفراد", "الفئة", "رقم التواصل", "تم التسليم", "جهة الاستلام", "تاريخ التسليم", "التوقيع"),
                    rows = rows,
                    colWidths = listOf(6, 32, 14, 10, 22, 14, 11, 26, 13, 18),
                    numericCols = setOf(0, 3)
                ),
                XlsxSheetSpec(
                    name = "بيانات المشروع",
                    headers = listOf("البند", "القيمة"),
                    rows = metaRows,
                    colWidths = listOf(22, 50)
                )
            )
        )
    }

    fun exportCampReportXlsx(
        context: Context,
        families: List<Family>,
        projects: List<Project>,
        entries: List<ProjectEntry>,
        stats: CampStats
    ): Uri {
        val famByN = families.associateBy { it.n }
        val entriesByProject = entries.groupBy { it.projectId }
        val history = CampLogic.computeHistoryByFamilyN(projects, entries)
        val sortedProjects = projects.sortedBy { it.date }

        val summaryRows = mutableListOf<List<Any?>>(
            listOf("عدد المشاريع", stats.projectsCount),
            listOf("إجمالي الاستفادات", stats.totalBenefits),
            listOf("الأسر المسجلة", stats.totalFamilies),
            listOf("أسر استفادت", stats.liveFamilies),
            listOf("أسر لم تستفد بعد", stats.neverBenefited),
            listOf("نسبة التغطية %", stats.coveragePercent),
            listOf("مجموع أفراد الأسر المشمولة", stats.coveredIndividuals),
            listOf("تم تسليمها", stats.deliveredCount),
            listOf("تسليم للمستفيد نفسه", stats.selfCount),
            listOf("تسليم بالإنابة", stats.proxyCount)
        )
        stats.benefitGroups.forEach { grp ->
            summaryRows.add(
                listOf(
                    "مجموعة ${CampLogic.formatBenefitCountLabel(grp.benefitCount)} (${CampLogic.formatPercent(grp.percentage)})",
                    grp.familiesCount
                )
            )
        }

        val projectRows = sortedProjects.map { p ->
            val pEntries = entriesByProject[p.docId].orEmpty()
            listOf(
                CampLogic.formatDisplayDate(p.date),
                p.cycleName,
                p.name,
                p.type,
                if (p.k > 0) p.k else "",
                pEntries.size,
                pEntries.count { it.got },
                p.tg.joinToString("، ") { CampLogic.targetLabel(it) }
            )
        }

        val detailRows = mutableListOf<List<Any?>>()
        sortedProjects.forEach { p ->
            entriesByProject[p.docId].orEmpty().forEach { e ->
                val f = famByN[e.familyN]
                val rec = when {
                    !e.got -> "بانتظار التسليم"
                    e.recipientType == RecipientType.PROXY.code -> "بالإنابة: ${e.proxyName}"
                    else -> "بنفسه"
                }
                detailRows.add(
                    listOf(
                        CampLogic.formatDisplayDate(p.date),
                        p.name,
                        p.type,
                        e.familyN,
                        f?.name ?: e.familyName,
                        f?.id ?: e.familyNationalId,
                        f?.effectiveSize ?: e.familySize,
                        rec
                    )
                )
            }
        }

        val famRows = families.map { f ->
            val a = history[f.n].orEmpty()
            listOf(
                f.n,
                f.name,
                f.id,
                a.size,
                a.firstOrNull()?.project?.date?.let { CampLogic.formatDisplayDate(it) } ?: "",
                a.joinToString("، ") { "${it.project.name} (${CampLogic.formatDisplayDate(it.project.date)})" }
            )
        }

        return writeXlsx(
            context = context,
            fileName = "تقرير_استفادات_مخيم_الفجر_${stamp()}.xlsx",
            sheets = listOf(
                XlsxSheetSpec("الإجمالي", listOf("المؤشر", "القيمة"), summaryRows, listOf(36, 14), setOf(1)),
                XlsxSheetSpec("المشاريع", listOf("التاريخ", "الدورة", "المشروع", "النوع", "المستهدف", "المستفيدون", "تم التسليم", "الفئات المستهدفة"), projectRows, listOf(13, 18, 30, 18, 10, 11, 11, 28), setOf(4, 5, 6)),
                XlsxSheetSpec("كشف المشاريع", listOf("التاريخ", "المشروع", "النوع", "رقم الأسرة", "رب الأسرة", "رقم الهوية", "الأفراد", "الاستلام"), detailRows, listOf(13, 30, 18, 10, 32, 14, 10, 22), setOf(3, 6)),
                XlsxSheetSpec("استفادات الأسر", listOf("رقم الأسرة", "رب الأسرة", "رقم الهوية", "عدد الاستفادات", "آخر استفادة", "المشاريع (بتاريخها)"), famRows, listOf(10, 32, 14, 12, 13, 70), setOf(0, 3))
            )
        )
    }

    fun exportFamRankingsXlsx(context: Context, list: List<FamilyWithBenefits>): Uri {
        val rows = list.map { o ->
            listOf(
                o.family.n,
                o.family.name,
                o.family.id,
                o.count,
                o.lastDate.let { if (it.isNotEmpty()) CampLogic.formatDisplayDate(it) else "" },
                o.benefits.joinToString("، ") { "${it.project.name} (${CampLogic.formatDisplayDate(it.project.date)})" }
            )
        }
        return writeXlsx(
            context = context,
            fileName = "استفادات_الأسر_${stamp()}.xlsx",
            sheets = listOf(
                XlsxSheetSpec(
                    name = "استفادات الأسر",
                    headers = listOf("رقم الأسرة", "رب الأسرة", "رقم الهوية", "عدد الاستفادات", "آخر استفادة", "المشاريع (بتاريخها)"),
                    rows = rows,
                    colWidths = listOf(10, 32, 14, 12, 13, 70),
                    numericCols = setOf(0, 3)
                )
            )
        )
    }

    fun exportPersonStatementXlsx(context: Context, item: FamilyWithBenefits): Uri {
        val rows = item.benefits.map { b ->
            val rec = when {
                !b.entry.got -> "مرشح"
                b.entry.recipientType == RecipientType.PROXY.code -> "بالإنابة: ${b.entry.proxyName}"
                else -> "المستفيد نفسه"
            }
            listOf(CampLogic.formatDisplayDate(b.project.date), b.project.name, b.project.type, rec)
        }
        return writeXlsx(
            context = context,
            fileName = "استفادات_${safeFileName(item.family.name)}_${stamp()}.xlsx",
            sheets = listOf(
                XlsxSheetSpec(
                    name = "كشف الاستفادات",
                    headers = listOf("التاريخ", "المشروع", "النوع", "حالة الاستلام"),
                    rows = rows,
                    colWidths = listOf(14, 36, 20, 26)
                ),
                XlsxSheetSpec(
                    name = "بيانات الأسرة",
                    headers = listOf("البند", "القيمة"),
                    rows = listOf(
                        listOf("رقم الأسرة", item.family.n),
                        listOf("رب الأسرة", item.family.name),
                        listOf("رقم الهوية", item.family.id),
                        listOf("عدد الاستفادات", item.count)
                    ),
                    colWidths = listOf(20, 40),
                    numericCols = setOf(1)
                )
            )
        )
    }

    fun exportJsonBackup(
        context: Context,
        families: List<Family>,
        projects: List<Project>,
        entries: List<ProjectEntry>
    ): Uri {
        val entriesByProject = entries.groupBy { it.projectId }
        val fArr = JSONArray()
        families.sortedBy { it.n }.forEach { f ->
            val kArr = JSONArray()
            f.kids.forEach { k ->
                kArr.put(JSONObject().apply {
                    put("name", k.name)
                    put("id", k.id)
                    put("dob", k.dob)
                    put("sex", k.sex)
                })
            }
            fArr.put(JSONObject().apply {
                put("n", f.n)
                put("name", f.name)
                put("id", f.id)
                put("dob", f.dob)
                put("sex", f.sex)
                put("status", f.status)
                put("wname", f.wname)
                put("wid", f.wid)
                put("wdob", f.wdob)
                put("m", f.m)
                put("f", f.f)
                put("size", f.effectiveSize)
                put("kids", kArr)
                put("cat", f.cat)
                put("note", f.note)
                put("tel", f.tel)
                put("tel2", f.tel2)
                put("schemaVersion", f.schemaVersion)
                if (f.customFields.isNotEmpty()) {
                    put("customFields", JSONObject(f.customFields))
                }
            })
        }

        val pArr = JSONArray()
        projects.forEach { p ->
            val bArr = JSONArray()
            entriesByProject[p.docId].orEmpty().forEach { e ->
                bArr.put(JSONObject().apply {
                    put("n", e.familyN)
                    put("name", e.familyName)
                    put("id", e.familyNationalId)
                    put("sz", e.familySize)
                    put("got", e.got)
                    put("gotAt", e.gotAt)
                    put("at", e.addedAt)
                    put("recipientType", e.recipientType)
                    put("proxyName", e.proxyName)
                    put("proxyNationalId", e.proxyNationalId)
                    put("proxyRelation", e.proxyRelation)
                    put("aidItem", e.aidItem)
                    put("quantity", e.quantity)
                    put("unit", e.unit)
                    put("notes", e.notes)
                    put("schemaVersion", e.schemaVersion)
                    if (e.customFields.isNotEmpty()) {
                        put("customFields", JSONObject(e.customFields))
                    }
                })
            }
            val tgArr = JSONArray()
            p.tg.forEach { tgArr.put(it) }
            pArr.put(JSONObject().apply {
                put("id", p.docId)
                put("name", p.name)
                put("date", p.date)
                put("type", p.type)
                put("k", p.k)
                put("roundNumber", p.roundNumber)
                put("cycleName", p.cycleName)
                put("note", p.note)
                put("mode", p.mode)
                put("tg", tgArr)
                put("schemaVersion", p.schemaVersion)
                if (p.customFields.isNotEmpty()) {
                    put("customFields", JSONObject(p.customFields))
                }
                put("ben", bArr)
            })
        }

        val root = JSONObject().apply {
            put("v", 3)
            put("families", fArr)
            put("projects", pArr)
        }
        val file = File(reportsDir(context), "نسخة_مخيم_الفجر_${stamp()}.json")
        file.writeText(root.toString(2), Charsets.UTF_8)
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun writeXlsx(context: Context, fileName: String, sheets: List<XlsxSheetSpec>): Uri {
        val file = File(reportsDir(context), fileName)
        val ns = "xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\""
        val xmlHdr = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
        val rt = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"

        ZipOutputStream(FileOutputStream(file)).use { zip ->
            fun addEntry(path: String, content: String) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }

            val sheetOverrides = sheets.indices.joinToString("") { i ->
                "<Override PartName=\"/xl/worksheets/sheet${i + 1}.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>"
            }
            addEntry(
                "[Content_Types].xml",
                "$xmlHdr<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
                    "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
                    "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
                    "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>" +
                    sheetOverrides +
                    "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>" +
                    "</Types>"
            )

            addEntry(
                "_rels/.rels",
                "$xmlHdr<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                    "<Relationship Id=\"rId1\" Type=\"$rt/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>"
            )

            val sheetTags = sheets.mapIndexed { i, s ->
                "<sheet name=\"${xmlEsc(s.name.take(31))}\" sheetId=\"${i + 1}\" r:id=\"rId${i + 1}\"/>"
            }.joinToString("")
            addEntry(
                "xl/workbook.xml",
                "$xmlHdr<workbook $ns xmlns:r=\"$rt\"><bookViews><workbookView/></bookViews><sheets>$sheetTags</sheets></workbook>"
            )

            val relTags = sheets.indices.joinToString("") { i ->
                "<Relationship Id=\"rId${i + 1}\" Type=\"$rt/worksheet\" Target=\"worksheets/sheet${i + 1}.xml\"/>"
            }
            addEntry(
                "xl/_rels/workbook.xml.rels",
                "$xmlHdr<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                    relTags +
                    "<Relationship Id=\"rId${sheets.size + 1}\" Type=\"$rt/styles\" Target=\"styles.xml\"/></Relationships>"
            )

            addEntry(
                "xl/styles.xml",
                "$xmlHdr<styleSheet $ns>" +
                    "<fonts count=\"2\"><font><sz val=\"11\"/><name val=\"Arial\"/></font>" +
                    "<font><b/><sz val=\"11\"/><color rgb=\"FFFFFFFF\"/><name val=\"Arial\"/></font></fonts>" +
                    "<fills count=\"3\"><fill><patternFill patternType=\"none\"/></fill>" +
                    "<fill><patternFill patternType=\"gray125\"/></fill>" +
                    "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF0B4F5E\"/><bgColor indexed=\"64\"/></patternFill></fill></fills>" +
                    "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>" +
                    "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
                    "<cellXfs count=\"2\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>" +
                    "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\" applyAlignment=\"1\">" +
                    "<alignment horizontal=\"center\" vertical=\"center\" wrapText=\"1\"/></xf></cellXfs>" +
                    "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles></styleSheet>"
            )

            sheets.forEachIndexed { i, spec ->
                addEntry("xl/worksheets/sheet${i + 1}.xml", buildSheetXml(spec))
            }
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun buildSheetXml(spec: XlsxSheetSpec): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
        sb.append("<sheetViews><sheetView rightToLeft=\"1\" workbookViewId=\"0\"/></sheetViews>")
        sb.append("<cols>")
        spec.headers.indices.forEach { idx ->
            val w = spec.colWidths.getOrElse(idx) { 16 }
            sb.append("<col min=\"${idx + 1}\" max=\"${idx + 1}\" width=\"$w\" customWidth=\"1\"/>")
        }
        sb.append("</cols><sheetData>")

        sb.append("<row r=\"1\" ht=\"26\" customHeight=\"1\">")
        spec.headers.forEachIndexed { cIdx, h ->
            val ref = "${colLetter(cIdx)}1"
            sb.append("<c r=\"$ref\" s=\"1\" t=\"inlineStr\"><is><t>${xmlEsc(h)}</t></is></c>")
        }
        sb.append("</row>")

        spec.rows.forEachIndexed { rIdx, row ->
            val rowNum = rIdx + 2
            sb.append("<row r=\"$rowNum\">")
            spec.headers.indices.forEach { cIdx ->
                val ref = "${colLetter(cIdx)}$rowNum"
                val valObj = row.getOrNull(cIdx)
                val asText = valObj?.toString().orEmpty()
                val num = if (cIdx in spec.numericCols) asText.toDoubleOrNull() else null
                if (num != null && asText.isNotEmpty()) {
                    sb.append("<c r=\"$ref\"><v>$asText</v></c>")
                } else if (asText.isNotEmpty()) {
                    sb.append("<c r=\"$ref\" t=\"inlineStr\"><is><t>${xmlEsc(asText)}</t></is></c>")
                }
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun colLetter(zeroIndex: Int): String {
        var n = zeroIndex + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun xmlEsc(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> {
                    val code = ch.code
                    if (code == 0x9 || code == 0xA || code == 0xD || code >= 0x20) {
                        sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }
}
