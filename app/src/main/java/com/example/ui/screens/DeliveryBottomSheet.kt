package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.SupervisorAccount
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Family
import com.example.data.model.Project
import com.example.data.model.ProjectEntry
import com.example.data.model.RecipientType
import com.example.ui.theme.DangerRed
import com.example.ui.theme.FajrAmber
import com.example.ui.theme.FajrAmberContainer
import com.example.ui.theme.SuccessGreen
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DeliveryBottomSheet(
    project: Project,
    entry: ProjectEntry,
    family: Family?,
    initialRecipientType: RecipientType? = null,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmDelivery: (
        got: Boolean,
        recipientType: RecipientType,
        proxyName: String,
        proxyNationalId: String,
        proxyRelation: String,
        aidItem: String,
        quantity: Int,
        unit: String,
        notes: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val proxyFocusRequester = remember { FocusRequester() }
    val proxyBringIntoView = remember { BringIntoViewRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    var recipientType by remember(entry.docId, initialRecipientType) {
        mutableStateOf(
            initialRecipientType
                ?: if (entry.recipientType == RecipientType.PROXY.code) RecipientType.PROXY else RecipientType.SELF
        )
    }
    var proxyName by remember(entry.docId) { mutableStateOf(entry.proxyName) }
    var proxyNationalId by remember(entry.docId) { mutableStateOf(entry.proxyNationalId) }
    var proxyRelation by remember(entry.docId) { mutableStateOf(entry.proxyRelation) }
    var aidItem by remember(entry.docId) {
        mutableStateOf(entry.aidItem.ifBlank { project.type.ifBlank { "طرد غذائي" } })
    }
    var quantityText by remember(entry.docId) { mutableStateOf(entry.quantity.coerceAtLeast(1).toString()) }
    var unit by remember(entry.docId) { mutableStateOf(entry.unit.ifBlank { "طرد" }) }
    var notes by remember(entry.docId) { mutableStateOf(entry.notes) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val relationPresets = listOf("زوجة", "ابن", "ابنة", "أب", "أم", "أخ", "أخت", "قريب")

    LaunchedEffect(recipientType) {
        if (recipientType == RecipientType.PROXY) {
            delay(120)
            runCatching {
                proxyBringIntoView.bringIntoView()
                proxyFocusRequester.requestFocus()
                keyboardController?.show()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "توثيق تسليم المساعدة",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = family?.name ?: entry.familyName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "المشروع: ${project.name} · رقم الأسرة #${entry.familyN}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val deliverer = entry.deliveredByName.ifBlank { entry.deliveredByEmail }
                    if (entry.got && deliverer.isNotBlank()) {
                        Text(
                            text = "تم التسليم سابقاً بواسطة: $deliverer (${entry.gotAt})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = SuccessGreen
                        )
                    }
                }
            }

            if (errorMsg != null) {
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(10.dp)) {
                    Text(errorMsg.orEmpty(), color = DangerRed, modifier = Modifier.padding(10.dp))
                }
            }

            Text("من استلم المساعدة؟", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = recipientType == RecipientType.SELF,
                    onClick = { recipientType = RecipientType.SELF; errorMsg = null },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                    modifier = Modifier.testTag("recipient_self_button")
                ) {
                    Text("المستفيد نفسه", fontWeight = FontWeight.Bold)
                }
                SegmentedButton(
                    selected = recipientType == RecipientType.PROXY,
                    onClick = { recipientType = RecipientType.PROXY; errorMsg = null },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = { Icon(Icons.Rounded.SupervisorAccount, contentDescription = null) },
                    modifier = Modifier.testTag("recipient_proxy_button")
                ) {
                    Text("شخص آخر بالإنابة", fontWeight = FontWeight.Bold)
                }
            }

            if (recipientType == RecipientType.PROXY) {
                Surface(
                    color = FajrAmberContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(proxyBringIntoView)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("بيانات المستلم بالإنابة", fontWeight = FontWeight.Bold, color = FajrAmber)
                        OutlinedTextField(
                            value = proxyName,
                            onValueChange = { proxyName = it; errorMsg = null },
                            label = { Text("اسم المستلم بالإنابة *") },
                            placeholder = { Text("اكتب اسم من استلم بالإنابة") },
                            singleLine = true,
                            isError = errorMsg != null && proxyName.trim().isEmpty(),
                            trailingIcon = {
                                if (proxyName.isNotEmpty()) {
                                    IconButton(onClick = {
                                        proxyName = ""
                                        proxyFocusRequester.requestFocus()
                                    }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "مسح الاسم")
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(proxyFocusRequester)
                                .testTag("proxy_name_input")
                        )
                        val spouseName = family?.wname?.trim().orEmpty()
                        if (spouseName.isNotEmpty() && proxyName.trim() != spouseName) {
                            AssistChip(
                                onClick = {
                                    proxyName = spouseName
                                    if (proxyNationalId.isBlank() && !family?.wid.isNullOrBlank()) {
                                        proxyNationalId = family?.wid.orEmpty()
                                    }
                                    proxyRelation = "زوجة"
                                    errorMsg = null
                                },
                                leadingIcon = { Icon(Icons.Rounded.PersonAdd, contentDescription = null) },
                                label = { Text("تعبئة اسم الزوجة: $spouseName") },
                                modifier = Modifier.testTag("fill_spouse_proxy_chip")
                            )
                        }
                        OutlinedTextField(
                            value = proxyNationalId,
                            onValueChange = { proxyNationalId = it },
                            label = { Text("رقم هوية المستلم (اختياري)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Next
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            relationPresets.forEach { rel ->
                                FilterChip(
                                    selected = proxyRelation == rel,
                                    onClick = { proxyRelation = rel },
                                    label = { Text(rel) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = FajrAmberContainer
                                    )
                                )
                            }
                        }
                        OutlinedTextField(
                            value = proxyRelation,
                            onValueChange = { proxyRelation = it },
                            label = { Text("صلة القرابة") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            OutlinedTextField(
                value = aidItem,
                onValueChange = { aidItem = it },
                label = { Text("الصنف المسلَّم") },
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = quantityText,
                    onValueChange = { quantityText = it },
                    label = { Text("الكمية") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it },
                    label = { Text("الوحدة") },
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("ملاحظات التسليم (اختياري)") },
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    if (recipientType == RecipientType.PROXY && proxyName.trim().isEmpty()) {
                        errorMsg = "يرجى كتابة اسم الشخص المستلم بالإنابة"
                        return@Button
                    }
                    val qty = quantityText.toIntOrNull()?.coerceIn(1, 10000) ?: 1
                    onConfirmDelivery(
                        true,
                        recipientType,
                        proxyName,
                        proxyNationalId,
                        proxyRelation,
                        aidItem,
                        qty,
                        unit,
                        notes
                    )
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_delivery_button")
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (entry.got) "تحديث بيانات التسليم" else "اعتماد التسليم الآن",
                    fontWeight = FontWeight.Bold
                )
            }

            if (entry.got) {
                OutlinedButton(
                    onClick = {
                        onConfirmDelivery(false, RecipientType.SELF, "", "", "", aidItem, 1, unit, notes)
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Undo, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("إلغاء التسليم وإرجاع للحالة المنتظرة")
                }
            }
        }
    }
}
