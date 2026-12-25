package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.logic.CampLogic
import com.example.data.model.BenefitRecord
import com.example.data.model.Family
import com.example.data.model.Kid
import com.example.ui.theme.DangerRed
import com.example.ui.theme.FajrAmber
import com.example.ui.theme.FajrAmberContainer
import com.example.ui.theme.FajrPrimary
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FamilyDetailDialog(
    family: Family,
    benefits: List<BenefitRecord>,
    isAdmin: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onMovePosition: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    BackHandler { onDismiss() }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = { Text("تفاصيل الأسرة #${family.n}", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                        }
                    }
                )
            },
            containerColor = MaterialTheme.colorScheme.background
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Hero Card
                val isFemale = family.sex == "انثى"
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(if (isFemale) FajrAmberContainer else FajrPrimary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = family.name.firstOrNull()?.toString() ?: "؟",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isFemale) FajrAmber else FajrPrimary
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = family.name,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (family.status.isNotBlank()) StatusPill(family.status)
                                Surface(
                                    color = if (benefits.isNotEmpty()) SuccessGreenContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(7.dp)
                                ) {
                                    Text(
                                        text = if (benefits.isNotEmpty()) "الاستفادات: ${benefits.size}" else "لم تستفد",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (benefits.isNotEmpty()) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Quick Actions
                val primaryTel = CampLogic.dialNumber(family.tel)
                if (primaryTel.isNotEmpty() || isAdmin) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (primaryTel.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$primaryTel"))) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Call, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("اتصال", maxLines = 1)
                                }
                            }
                            if (isAdmin) {
                                Button(
                                    onClick = onEdit,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("تعديل البيانات", maxLines = 1)
                                }
                            }
                        }
                        if (isAdmin) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onMovePosition,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("family_detail_move_button")
                                ) {
                                    Icon(Icons.Rounded.SwapVert, contentDescription = null, tint = FajrPrimary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("نقل الترتيب", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { showDeleteConfirm = true },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("حذف", maxLines = 1)
                                }
                            }
                        }
                    }
                }

                // Head Info
                DetailSectionCard(title = "بيانات رب الأسرة") {
                    DetailKv("رقم السجل", family.n.toString())
                    DetailKv("رقم الهوية", family.id, ltr = true)
                    DetailKv("تاريخ الميلاد", CampLogic.formatDisplayDate(family.dob), ltr = true, bad = !CampLogic.isValidDate(family.dob))
                    DetailKv("الجنس", family.sex)
                    DetailKv("عدد الأفراد", "${family.effectiveSize} (ذكور: ${family.m} · إناث: ${family.f})")
                    DetailKv("رقم الهاتف", CampLogic.dialNumber(family.tel), ltr = true)
                    if (family.tel2.isNotBlank() && family.tel2 != family.tel) {
                        DetailKv("رقم بديل", CampLogic.dialNumber(family.tel2), ltr = true)
                    }
                }

                if (family.wname.isNotBlank() || family.wid.isNotBlank() || family.wdob.isNotBlank()) {
                    DetailSectionCard(title = "بيانات الزوج / الزوجة") {
                        DetailKv("الاسم", family.wname)
                        DetailKv("رقم الهوية", family.wid, ltr = true)
                        DetailKv("تاريخ الميلاد", CampLogic.formatDisplayDate(family.wdob), ltr = true, bad = !CampLogic.isValidDate(family.wdob))
                    }
                }

                if (family.kids.isNotEmpty()) {
                    DetailSectionCard(title = "الأبناء (${family.kids.size})") {
                        family.kids.forEachIndexed { idx, kid ->
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                Text(
                                    text = "${idx + 1}. ${kid.name}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                val sub = listOfNotNull(
                                    kid.id.takeIf { it.isNotBlank() }?.let { "هوية: $it" },
                                    kid.dob.takeIf { it.isNotBlank() }?.let { "ميلاد: ${CampLogic.formatDisplayDate(it)}" },
                                    kid.sex.takeIf { it.isNotBlank() }
                                ).joinToString(" · ")
                                if (sub.isNotEmpty()) {
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (!CampLogic.isValidDate(kid.dob)) DangerRed else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (idx < family.kids.lastIndex) HorizontalDivider()
                        }
                    }
                }

                if (family.cat.isNotBlank() || family.note.isNotBlank()) {
                    DetailSectionCard(title = "الفئة والملاحظات") {
                        DetailKv("الفئة", family.cat)
                        if (family.note.isNotBlank()) {
                            Text(
                                text = family.note,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }

                if (family.customFields.isNotEmpty()) {
                    DetailSectionCard(title = "بيانات إضافية مخصصة") {
                        family.customFields.entries.forEachIndexed { idx, (k, v) ->
                            DetailKv(k, v)
                            if (idx < family.customFields.size - 1) HorizontalDivider()
                        }
                    }
                }

                DetailSectionCard(title = "الاستفادات من المشاريع (${benefits.size})") {
                    if (benefits.isEmpty()) {
                        Text(
                            text = "لم تستفد من أي مشروع بعد",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    } else {
                        benefits.forEachIndexed { idx, b ->
                            DetailKv(
                                label = CampLogic.formatDisplayDate(b.project.date),
                                value = "${b.project.name} (${if (b.entry.got) "تم التسليم" else "مرشح"})"
                            )
                            if (idx < benefits.lastIndex) HorizontalDivider()
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("حذف سجل الأسرة") },
            text = { Text("هل تريد حذف سجل «${family.name}» من قاعدة بيانات المخيم؟") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun DetailSectionCard(title: String, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun DetailKv(label: String, value: String, ltr: Boolean = false, bad: Boolean = false) {
    if (value.isBlank()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (ltr) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (bad) DangerRed else MaterialTheme.colorScheme.onSurface
                )
            }
        } else {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (bad) DangerRed else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FamilyFormDialog(
    initialFamily: Family?,
    prefillName: String?,
    prefillId: String?,
    existingFamilies: List<Family>,
    suggestedNextN: Int,
    onDismiss: () -> Unit,
    onSave: (Family, Boolean) -> Unit
) {
    val isNew = initialFamily == null
    var nText by remember { mutableStateOf((initialFamily?.n ?: suggestedNextN).toString()) }
    var name by remember { mutableStateOf(initialFamily?.name ?: prefillName.orEmpty()) }
    var nationalId by remember { mutableStateOf(initialFamily?.id ?: prefillId.orEmpty()) }
    var dob by remember { mutableStateOf(initialFamily?.dob.orEmpty()) }
    var sex by remember { mutableStateOf(initialFamily?.sex?.ifBlank { "ذكر" } ?: "ذكر") }
    var status by remember { mutableStateOf(initialFamily?.status?.ifBlank { "متزوج" } ?: "متزوج") }
    var wname by remember { mutableStateOf(initialFamily?.wname.orEmpty()) }
    var wid by remember { mutableStateOf(initialFamily?.wid.orEmpty()) }
    var wdob by remember { mutableStateOf(initialFamily?.wdob.orEmpty()) }
    var mText by remember { mutableStateOf((initialFamily?.m ?: 1).toString()) }
    var fText by remember { mutableStateOf((initialFamily?.f ?: 0).toString()) }
    var cat by remember { mutableStateOf(initialFamily?.cat.orEmpty()) }
    var note by remember { mutableStateOf(initialFamily?.note.orEmpty()) }
    var tel by remember { mutableStateOf(initialFamily?.tel.orEmpty()) }
    var tel2 by remember { mutableStateOf(initialFamily?.tel2.orEmpty()) }

    val kids = remember {
        mutableStateListOf<Kid>().apply {
            addAll(initialFamily?.kids.orEmpty())
        }
    }

    val customFieldPairs = remember {
        mutableStateListOf<Pair<String, String>>().apply {
            initialFamily?.customFields?.forEach { (k, v) -> add(k to v) }
        }
    }

    var errorText by remember { mutableStateOf<String?>(null) }
    var datePickerTarget by remember { mutableStateOf<Pair<String, (String) -> Unit>?>(null) }

    val mVal = CampLogic.digitsOnly(mText).toIntOrNull() ?: 0
    val fVal = CampLogic.digitsOnly(fText).toIntOrNull() ?: 0
    val totalSize = mVal + fVal

    BackHandler { onDismiss() }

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
                    title = { Text(if (isNew) "إضافة أسرة جديدة" else "تعديل بيانات الأسرة", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                        }
                    }
                )
            },
            bottomBar = {
                Surface(shadowElevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(50.dp)) {
                            Text("إلغاء")
                        }
                        Button(
                            onClick = {
                                val cleanName = name.trim()
                                val cleanN = CampLogic.digitsOnly(nText).toIntOrNull() ?: suggestedNextN
                                val cleanId = CampLogic.digitsOnly(nationalId)
                                val cleanDob = CampLogic.parseDateInput(dob)
                                val cleanWId = CampLogic.digitsOnly(wid)
                                val cleanWDob = CampLogic.parseDateInput(wdob)

                                if (cleanName.isBlank()) {
                                    errorText = "يرجى إدخال اسم رب الأسرة رباعياً"
                                    return@Button
                                }
                                if (isNew && existingFamilies.any { it.n == cleanN }) {
                                    errorText = "رقم الأسرة ($cleanN) مستخدم مسبقاً"
                                    return@Button
                                }
                                if (!CampLogic.isValidDate(cleanDob) || !CampLogic.isValidDate(cleanWDob)) {
                                    errorText = "تاريخ الميلاد غير صالح (استخدم الصيغة YYYY-MM-DD)"
                                    return@Button
                                }
                                if (cleanId.isNotEmpty()) {
                                    val dup = CampLogic.findDuplicateNationalId(cleanId, initialFamily?.n, existingFamilies)
                                    if (dup != null) {
                                        errorText = "رقم الهوية مكرر لدى: $dup"
                                        return@Button
                                    }
                                }
                                val cleanedKids = kids.map { k ->
                                    Kid(
                                        name = CampLogic.completeKidName(k.name, cleanName, sex),
                                        id = CampLogic.digitsOnly(k.id),
                                        dob = CampLogic.parseDateInput(k.dob),
                                        sex = k.sex
                                    )
                                }.filter { it.name.isNotBlank() || it.id.isNotBlank() || it.dob.isNotBlank() }

                                val cleanedCustom = customFieldPairs
                                    .mapNotNull { (k, v) ->
                                        val ck = k.trim().take(100)
                                        val cv = v.trim().take(300)
                                        if (ck.isBlank() || cv.isBlank()) null else ck to cv
                                    }
                                    .toMap()

                                val safeNewDocId = if (existingFamilies.any { it.docId == cleanN.toString() }) {
                                    "fam_${cleanN}_${System.currentTimeMillis()}"
                                } else {
                                    cleanN.toString()
                                }
                                val familyObj = Family(
                                    docId = if (isNew) safeNewDocId else initialFamily?.docId?.ifBlank { cleanN.toString() }.orEmpty(),
                                    n = cleanN,
                                    name = cleanName,
                                    id = cleanId,
                                    dob = cleanDob,
                                    sex = sex,
                                    status = status,
                                    wname = wname.trim(),
                                    wid = cleanWId,
                                    wdob = cleanWDob,
                                    m = mVal,
                                    f = fVal,
                                    size = totalSize,
                                    kids = cleanedKids,
                                    cat = cat.trim(),
                                    note = note.trim(),
                                    tel = CampLogic.digitsOnly(tel),
                                    tel2 = CampLogic.digitsOnly(tel2),
                                    schemaVersion = maxOf(initialFamily?.schemaVersion ?: 2, 2),
                                    customFields = cleanedCustom
                                )
                                onSave(familyObj, isNew)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("save_family_button")
                        ) {
                            Text("حفظ", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (errorText != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorText.orEmpty(),
                            color = DangerRed,
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nText,
                        onValueChange = { nText = it },
                        label = { Text("رقم الأسرة") },
                        enabled = isNew,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(105.dp)
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("اسم رب الأسرة رباعي *") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("family_name_input")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nationalId,
                        onValueChange = { nationalId = it },
                        label = { Text("رقم الهوية") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = dob,
                        onValueChange = { dob = it },
                        label = { Text("تاريخ الميلاد") },
                        placeholder = { Text("YYYY-MM-DD") },
                        trailingIcon = {
                            IconButton(onClick = { datePickerTarget = dob to { dob = it } }) {
                                Icon(Icons.Rounded.CalendarToday, contentDescription = "اختر التاريخ")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("الجنس والحالة الاجتماعية", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ذكر" to "ذكر", "انثى" to "أنثى").forEach { (code, label) ->
                        FilterChip(
                            selected = sex == code,
                            onClick = { sex = code },
                            label = { Text(label) }
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    CampLogic.DEFAULT_STATUSES.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st) }
                        )
                    }
                }

                OutlinedTextField(
                    value = wname,
                    onValueChange = { wname = it },
                    label = { Text("اسم الزوجة رباعي") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = wid,
                        onValueChange = { wid = it },
                        label = { Text("هوية الزوجة") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = wdob,
                        onValueChange = { wdob = it },
                        label = { Text("ميلاد الزوجة") },
                        trailingIcon = {
                            IconButton(onClick = { datePickerTarget = wdob to { wdob = it } }) {
                                Icon(Icons.Rounded.CalendarToday, contentDescription = "اختر التاريخ")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("أفراد الأسرة (المجموع: $totalSize)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = mText,
                        onValueChange = { mText = it },
                        label = { Text("ذكور") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fText,
                        onValueChange = { fText = it },
                        label = { Text("إناث") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Dynamic Kids Section
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("الأبناء (${kids.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { kids.add(Kid()) }) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("إضافة ابن/ابنة")
                    }
                }

                kids.forEachIndexed { idx, kid ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("الابن / الابنة ${idx + 1}", fontWeight = FontWeight.Bold)
                                IconButton(onClick = { kids.removeAt(idx) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "حذف", tint = DangerRed)
                                }
                            }
                            OutlinedTextField(
                                value = kid.name,
                                onValueChange = { v -> kids[idx] = kid.copy(name = v) },
                                label = { Text("الاسم (أو الاسم الأول ليُكمل تلقائياً)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = kid.id,
                                    onValueChange = { v -> kids[idx] = kid.copy(id = v) },
                                    label = { Text("الهوية") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = kid.dob,
                                    onValueChange = { v -> kids[idx] = kid.copy(dob = v) },
                                    label = { Text("الميلاد") },
                                    trailingIcon = {
                                        IconButton(onClick = { datePickerTarget = kid.dob to { d -> kids[idx] = kid.copy(dob = d) } }) {
                                            Icon(Icons.Rounded.CalendarToday, contentDescription = "اختر التاريخ")
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("ذكر" to "ذكر", "انثى" to "أنثى").forEach { (c, l) ->
                                    FilterChip(
                                        selected = kid.sex == c,
                                        onClick = { kids[idx] = kid.copy(sex = c) },
                                        label = { Text(l) }
                                    )
                                }
                            }
                        }
                    }
                }

                Text("الفئة والملاحظات", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    val activeCats = CampLogic.catsOf(Family(cat = cat)).toSet()
                    CampLogic.DEFAULT_CATEGORIES.forEach { suggestion ->
                        val isSelected = suggestion in activeCats
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                val mutable = activeCats.toMutableSet()
                                if (isSelected) mutable.remove(suggestion) else mutable.add(suggestion)
                                cat = mutable.joinToString("، ")
                            },
                            label = { Text(suggestion) }
                        )
                    }
                }
                OutlinedTextField(
                    value = cat,
                    onValueChange = { cat = it },
                    label = { Text("الفئات (مفصولة بفاصلة)") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("ملاحظات وتفاصيل الحالة") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = tel,
                        onValueChange = { tel = it },
                        label = { Text("رقم الهاتف") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = tel2,
                        onValueChange = { tel2 = it },
                        label = { Text("رقم بديل") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Extensible Custom Fields Section
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("حقول إضافية مخصصة (${customFieldPairs.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { customFieldPairs.add("" to "") }) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("إضافة حقل")
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    listOf("رقم الخيمة", "المنطقة / المربع", "اسم المندوب").forEach { presetKey ->
                        val exists = customFieldPairs.any { it.first.trim() == presetKey }
                        FilterChip(
                            selected = exists,
                            onClick = {
                                if (!exists) customFieldPairs.add(presetKey to "")
                            },
                            label = { Text("+ $presetKey") }
                        )
                    }
                }
                customFieldPairs.forEachIndexed { idx, (k, v) ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = k,
                            onValueChange = { nk -> customFieldPairs[idx] = nk to v },
                            label = { Text("اسم الحقل") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = v,
                            onValueChange = { nv -> customFieldPairs[idx] = k to nv },
                            label = { Text("القيمة") },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f)
                        )
                        IconButton(onClick = { customFieldPairs.removeAt(idx) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "حذف الحقل", tint = DangerRed)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    datePickerTarget?.let { (initialIso, onPicked) ->
        val pickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { datePickerTarget = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            onPicked(sdf.format(Date(millis)))
                        }
                        datePickerTarget = null
                    }
                ) { Text("تأكيد") }
            },
            dismissButton = {
                TextButton(onClick = { datePickerTarget = null }) { Text("إلغاء") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
