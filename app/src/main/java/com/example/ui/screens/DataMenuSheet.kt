package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.excel.CampBackupImport
import com.example.data.model.AppUser
import com.example.data.model.AuditLog
import com.example.data.model.UserRole
import com.example.ui.theme.DangerRed
import com.example.ui.theme.FajrAmber
import com.example.ui.theme.FajrAmberContainer
import com.example.ui.theme.FajrPrimary
import com.example.ui.theme.FajrPrimaryContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.viewmodel.SyncBadgeState
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataMenuSheet(
    currentUser: AppUser,
    isAdmin: Boolean,
    syncBadge: SyncBadgeState,
    allFamiliesCount: Int,
    filteredFamiliesCount: Int,
    onDismiss: () -> Unit,
    onOpenUsersManagement: () -> Unit,
    onOpenAuditLogs: () -> Unit,
    onExportFamiliesExcel: (onlyFiltered: Boolean, includeKids: Boolean) -> Unit,
    onExportJsonBackup: () -> Unit,
    onImportFamiliesOrBackup: () -> Unit,
    onSignOut: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var onlyFiltered by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "البيانات والإدارة",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("الحساب", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(currentUser.email, fontWeight = FontWeight.Bold)
                        }
                    }
                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("الصلاحية", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(currentUser.userRole.labelAr, fontWeight = FontWeight.Bold, color = FajrPrimary)
                    }
                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("المزامنة", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(syncBadge.labelAr, fontWeight = FontWeight.SemiBold, color = SuccessGreen)
                    }
                }
            }

            if (isAdmin) {
                Button(
                    onClick = onOpenUsersManagement,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("manage_users_button")
                ) {
                    Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("إدارة المستخدمين والصلاحيات", fontWeight = FontWeight.Bold)
                }
            }

            OutlinedButton(
                onClick = onOpenAuditLogs,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("audit_log_button")
            ) {
                Icon(Icons.Rounded.History, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("سجل النشاط (من عدّل ماذا)")
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            Text("تصدير Excel لسجل الأسر", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !onlyFiltered,
                    onClick = { onlyFiltered = false },
                    label = { Text("كل الأسر ($allFamiliesCount)") }
                )
                FilterChip(
                    selected = onlyFiltered,
                    onClick = { onlyFiltered = true },
                    label = { Text("المعروضة حالياً ($filteredFamiliesCount)") }
                )
            }

            OutlinedButton(
                onClick = { onExportFamiliesExcel(onlyFiltered, true) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Rounded.FileDownload, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("ملف Excel مع الأبناء (ورقتان)")
            }
            OutlinedButton(
                onClick = { onExportFamiliesExcel(onlyFiltered, false) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Rounded.FileDownload, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("ملف Excel بدون الأبناء")
            }
            OutlinedButton(
                onClick = onExportJsonBackup,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Rounded.Backup, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("حفظ نسخة احتياطية كاملة (JSON)")
            }

            if (isAdmin) {
                OutlinedButton(
                    onClick = onImportFamiliesOrBackup,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.FileUpload, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("استيراد أسر أو نسخة احتياطية (JSON/CSV/XLSX)")
                }
            }

            Spacer(Modifier.height(4.dp))
            OutlinedButton(
                onClick = onSignOut,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("تسجيل الخروج", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminUsersDialog(
    users: List<AppUser>,
    currentUid: String,
    onDismiss: () -> Unit,
    onUpdateRole: (AppUser, UserRole) -> Unit
) {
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
                    title = { Text("إدارة المستخدمين والصلاحيات", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                        }
                    }
                )
            },
            containerColor = MaterialTheme.colorScheme.background
        ) { padding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Surface(
                        color = FajrPrimaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "أي مستخدم جديد يسجل الدخول بحساب Google يظهر هنا بحالة «بانتظار الموافقة». اختر له «موزّع» للمشاركة في تسليم المساعدات لحظياً، أو «مشاهد» للقراءة فقط، أو «مدير» للتحكم الكامل.",
                            style = MaterialTheme.typography.bodySmall,
                            color = FajrPrimary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                items(users, key = { it.uid }) { user ->
                    var menuOpen by remember { mutableStateOf(false) }
                    val isSelf = user.uid == currentUid
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(user.displayName.ifBlank { user.email }, fontWeight = FontWeight.Bold)
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(user.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (isSelf) {
                                Surface(color = SuccessGreenContainer, shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        text = "مدير (أنت)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SuccessGreen,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            } else {
                                Column(horizontalAlignment = Alignment.End) {
                                    OutlinedButton(onClick = { menuOpen = true }) {
                                        val badgeColor = when (user.userRole) {
                                            UserRole.ADMIN -> SuccessGreen
                                            UserRole.DISTRIBUTOR -> FajrPrimary
                                            UserRole.VIEWER -> FajrPrimary
                                            UserRole.PENDING -> FajrAmber
                                        }
                                        Text(
                                            text = when (user.userRole) {
                                                UserRole.ADMIN -> "مدير"
                                                UserRole.DISTRIBUTOR -> "موزّع (تسليم)"
                                                UserRole.VIEWER -> "مشاهد"
                                                UserRole.PENDING -> "بانتظار / موقوف"
                                            },
                                            color = badgeColor,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                        UserRole.entries.forEach { role ->
                                            DropdownMenuItem(
                                                text = { Text(role.labelAr) },
                                                onClick = {
                                                    menuOpen = false
                                                    if (role != user.userRole) {
                                                        onUpdateRole(user, role)
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuditLogDialog(
    logs: List<AuditLog>,
    onDismiss: () -> Unit
) {
    val formatter = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US) }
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
                    title = { Text("سجل النشاط", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                        }
                    }
                )
            },
            containerColor = MaterialTheme.colorScheme.background
        ) { padding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (logs.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "لا توجد عمليات مسجلة بعد.",
                                modifier = Modifier.padding(20.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(logs, key = { it.docId }) { log ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = buildString {
                                        append(log.action)
                                        if (log.target.isNotBlank()) append(": ${log.target}")
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = log.at?.toDate()?.let { formatter.format(it) } ?: "الآن",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Text(
                                            text = log.email,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = FajrPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ConfirmBackupImportDialog(
    backup: CampBackupImport,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تأكيد استيراد البيانات", fontWeight = FontWeight.Bold) },
        text = {
            Text(
                "سيتم استبدال البيانات السحابية الحالية بـ ${backup.families.size} أسرة" +
                    (backup.projects?.let { " و ${it.size} مشروع" }.orEmpty()) +
                    ". هل تريد المتابعة؟"
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = FajrAmber)
            ) { Text("استبدال واستيراد") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
