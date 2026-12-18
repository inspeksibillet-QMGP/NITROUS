package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AdminMember
import com.example.data.model.AdminRole
import com.example.data.model.EmployeeProfile
import com.example.data.model.HazardReport
import com.example.data.model.HazardStatus
import com.example.data.model.UserAccessRole
import com.example.data.model.WorkShift
import com.example.data.repository.SafetyCentralRepository
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorNoticeCard
import com.example.ui.components.HazardStatusBadge
import com.example.ui.components.RiskLevelBadge
import com.example.ui.components.UserAccessRoleBadge
import com.example.ui.components.formatTimestampId
import com.example.ui.viewmodel.UiState

enum class HistorySectionTab(val label: String) {
    HAZARDS("Daftar Bahaya"),
    PROFILE("Profil & Akses"),
    ADMIN("Owner & Admin")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryAndProfileScreen(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String,
    accessRole: UserAccessRole,
    isRootOwner: Boolean,
    hasCentralAdminAccess: Boolean,
    profileState: UiState<EmployeeProfile?>,
    hazardsState: UiState<List<HazardReport>>,
    adminMembersState: UiState<List<AdminMember>>,
    allEmployeesState: UiState<List<EmployeeProfile>>,
    selectedHazard: HazardReport?,
    onSelectHazard: (HazardReport?) -> Unit,
    onUpdateHazardStatus: (String, HazardStatus, HazardStatus, String?) -> Unit,
    onDeleteHazard: (String) -> Unit,
    onSaveProfile: (String, String, String, String, WorkShift) -> Unit,
    onAddAdminMember: (String, String, String?, AdminRole) -> Unit,
    onRemoveAdminMember: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSection by remember { mutableStateOf(HistorySectionTab.HAZARDS) }
    var statusFilter by remember { mutableStateOf<HazardStatus?>(null) }
    var showAddAdminSheet by remember { mutableStateOf(false) }

    val availableTabs = if (hasCentralAdminAccess) {
        HistorySectionTab.entries
    } else {
        listOf(HistorySectionTab.HAZARDS, HistorySectionTab.PROFILE)
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 640.dp)) {
                Text(
                    text = "Pusat Laporan & Akses",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    availableTabs.forEach { tab ->
                        FilterChip(
                            selected = activeSection == tab,
                            onClick = { activeSection = tab },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag("history_tab_${tab.name.lowercase()}")
                        )
                    }
                }
            }
        }

        when (activeSection) {
            HistorySectionTab.HAZARDS -> {
                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxWidth()
                    ) {
                        FilterChip(
                            selected = statusFilter == null,
                            onClick = { statusFilter = null },
                            label = { Text("Semua") }
                        )
                        HazardStatus.entries.forEach { st ->
                            FilterChip(
                                selected = statusFilter == st,
                                onClick = { statusFilter = st },
                                label = { Text(st.label) }
                            )
                        }
                    }
                }

                when (hazardsState) {
                    is UiState.Loading -> {
                        item {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(24.dp)) {
                                CircularProgressIndicator()
                            }
                        }
                    }

                    is UiState.Error -> {
                        item {
                            Box(modifier = Modifier.widthIn(max = 640.dp)) {
                                ErrorNoticeCard(message = hazardsState.message)
                            }
                        }
                    }

                    is UiState.Success -> {
                        val filtered = if (statusFilter == null) {
                            hazardsState.data
                        } else {
                            hazardsState.data.filter { it.statusEnum == statusFilter }
                        }
                        if (filtered.isEmpty()) {
                            item {
                                Box(modifier = Modifier.widthIn(max = 640.dp)) {
                                    EmptyStateCard(
                                        icon = Icons.Rounded.Shield,
                                        title = "Belum Ada Laporan Sesuai Filter",
                                        description = "Pindai area kerja dengan Kamera K3 atau ubah filter status di atas."
                                    )
                                }
                            }
                        } else {
                            items(filtered, key = { it.id }) { report ->
                                HazardSummaryRowCard(
                                    report = report,
                                    onClick = { onSelectHazard(report) },
                                    modifier = Modifier.widthIn(max = 640.dp)
                                )
                            }
                        }
                    }
                }
            }

            HistorySectionTab.PROFILE -> {
                item {
                    val profile = (profileState as? UiState.Success)?.data
                    EmployeeProfileCard(
                        currentUserId = currentUserId,
                        userDisplayName = userDisplayName,
                        userEmail = userEmail,
                        accessRole = accessRole,
                        profile = profile,
                        onSaveProfile = onSaveProfile,
                        onUidCopied = { onShowMessage("ID Pengguna (UID) berhasil disalin.") },
                        onSignOut = onSignOut,
                        modifier = Modifier.widthIn(max = 640.dp)
                    )
                }
            }

            HistorySectionTab.ADMIN -> {
                item {
                    OwnerAdminManagementHeader(
                        ownerEmail = SafetyCentralRepository.ROOT_OWNER_EMAIL,
                        canManageAdmins = isRootOwner,
                        onOpenAddAdmin = { showAddAdminSheet = true },
                        modifier = Modifier.widthIn(max = 640.dp)
                    )
                }

                item {
                    Text(
                        text = "Administrator APK Terdaftar (Email)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    )
                }

                items(SafetyCentralRepository.DESIGNATED_ADMIN_EMAILS, key = { it }) { adminEmail ->
                    DesignatedAdminCard(
                        email = adminEmail,
                        modifier = Modifier.widthIn(max = 640.dp)
                    )
                }

                item {
                    Text(
                        text = "Administrator Tambahan (Berdasarkan UID)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    )
                }

                when (adminMembersState) {
                    is UiState.Loading -> {
                        item {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(24.dp)) {
                                CircularProgressIndicator()
                            }
                        }
                    }

                    is UiState.Error -> {
                        item {
                            Box(modifier = Modifier.widthIn(max = 640.dp)) {
                                ErrorNoticeCard(message = adminMembersState.message)
                            }
                        }
                    }

                    is UiState.Success -> {
                        if (adminMembersState.data.isEmpty()) {
                            item {
                                Box(modifier = Modifier.widthIn(max = 640.dp)) {
                                    EmptyStateCard(
                                        icon = Icons.Rounded.AdminPanelSettings,
                                        title = "Belum Ada Administrator UID Tambahan",
                                        description = if (isRootOwner) {
                                            "Ketuk Tambah Owner / Administrator di atas untuk menunjuk administrator tambahan dari daftar karyawan."
                                        } else {
                                            "Penambahan atau pencabutan admin tambahan dikelola oleh Owner Utama."
                                        }
                                    )
                                }
                            }
                        } else {
                            items(adminMembersState.data, key = { it.uid }) { member ->
                                AdminMemberCard(
                                    member = member,
                                    canRemove = isRootOwner,
                                    onRemove = { onRemoveAdminMember(member.uid) },
                                    modifier = Modifier.widthIn(max = 640.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (selectedHazard != null) {
        HazardDetailBottomSheet(
            report = selectedHazard,
            isPrivilegedUser = accessRole != UserAccessRole.EMPLOYEE,
            onDismiss = { onSelectHazard(null) },
            onUpdateStatus = { newStatus, resolutionNote ->
                onUpdateHazardStatus(
                    selectedHazard.id,
                    selectedHazard.statusEnum,
                    newStatus,
                    resolutionNote
                )
                onSelectHazard(null)
            },
            onDelete = {
                onDeleteHazard(selectedHazard.id)
                onSelectHazard(null)
            }
        )
    }

    if (showAddAdminSheet) {
        val employees = (allEmployeesState as? UiState.Success)?.data.orEmpty()
            .filter { it.userId != currentUserId }
        AddAdminBottomSheet(
            employees = employees,
            onDismiss = { showAddAdminSheet = false },
            onSubmit = { uid, name, email, role ->
                onAddAdminMember(uid, name, email, role)
                showAddAdminSheet = false
            }
        )
    }
}

@Composable
private fun OwnerAdminManagementHeader(
    ownerEmail: String,
    canManageAdmins: Boolean,
    onOpenAddAdmin: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = "Owner Utama",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .padding(10.dp)
                            .size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Owner Utama Pusat",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = ownerEmail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                UserAccessRoleBadge(role = UserAccessRole.OWNER)
            }

            Text(
                text = if (canManageAdmins) {
                    "Sebagai Owner, Anda dapat melihat seluruh laporan bahaya & kesehatan karyawan serta menunjuk Co-Owner atau Administrator K3."
                } else {
                    "Sebagai Administrator APK, Anda memiliki akses penuh untuk memantau seluruh laporan bahaya & kesehatan karyawan di database pusat."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (canManageAdmins) {
                Button(
                    onClick = onOpenAddAdmin,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("add_admin_button")
                ) {
                    Icon(Icons.Rounded.PersonAdd, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Tambah Owner / Administrator")
                }
            }
        }
    }
}

@Composable
private fun DesignatedAdminCard(
    email: String,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = MaterialTheme.shapes.small
            ) {
                Icon(
                    imageVector = Icons.Rounded.AdminPanelSettings,
                    contentDescription = "Administrator APK",
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier
                        .padding(8.dp)
                        .size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = email,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Akses Administrator APK Aktif (Verifikasi Google)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            UserAccessRoleBadge(role = UserAccessRole.ADMIN)
        }
    }
}

@Composable
private fun AdminMemberCard(
    member: AdminMember,
    canRemove: Boolean,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = MaterialTheme.shapes.small
            ) {
                Icon(
                    imageVector = Icons.Rounded.AdminPanelSettings,
                    contentDescription = member.roleEnum.label,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier
                        .padding(8.dp)
                        .size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = member.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${member.roleEnum.label} • UID: ${member.uid.take(10)}...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!member.email.isNullOrBlank()) {
                    Text(
                        text = member.email,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (canRemove) {
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.testTag("remove_admin_${member.uid}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Cabut akses administrator",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddAdminBottomSheet(
    employees: List<EmployeeProfile>,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String?, AdminRole) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var targetUid by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(AdminRole.ADMIN) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Text(
                text = "Tambah Owner / Administrator",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            if (employees.isNotEmpty()) {
                Text(
                    text = "Pilih dari Karyawan Terdaftar:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                employees.take(6).forEach { emp ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable {
                                targetUid = emp.userId
                                displayName = emp.fullName
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = emp.fullName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${emp.employeeCode} • ${emp.department}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "Pilih",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                HorizontalDivider()
            }

            OutlinedTextField(
                value = targetUid,
                onValueChange = { targetUid = it.trim().take(128) },
                label = { Text("User ID (UID) Karyawan *") },
                placeholder = { Text("Tempel UID dari menu Profil Karyawan") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_uid_input")
            )

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it.take(80) },
                label = { Text("Nama Lengkap *") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_name_input")
            )

            OutlinedTextField(
                value = email,
                onValueChange = { email = it.take(120) },
                label = { Text("Email Kerja (Opsional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Pilih Peran",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AdminRole.entries.forEach { role ->
                    FilterChip(
                        selected = selectedRole == role,
                        onClick = { selectedRole = role },
                        label = { Text(role.label) }
                    )
                }
            }

            Button(
                onClick = {
                    onSubmit(
                        targetUid,
                        displayName,
                        email.takeIf { it.isNotBlank() },
                        selectedRole
                    )
                },
                enabled = targetUid.isNotBlank() && displayName.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("confirm_add_admin_button")
            ) {
                Text("Simpan Akses ${selectedRole.label}")
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmployeeProfileCard(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String,
    accessRole: UserAccessRole,
    profile: EmployeeProfile?,
    onSaveProfile: (String, String, String, String, WorkShift) -> Unit,
    onUidCopied: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var fullName by remember(profile, userDisplayName) {
        mutableStateOf(profile?.fullName?.ifBlank { userDisplayName } ?: userDisplayName)
    }
    var employeeCode by remember(profile) {
        mutableStateOf(profile?.employeeCode ?: "EMP-${currentUserId.take(6).uppercase()}")
    }
    var department by remember(profile) {
        mutableStateOf(profile?.department ?: "Produksi & HSE")
    }
    var workArea by remember(profile) {
        mutableStateOf(profile?.workArea ?: "Area Produksi Utama")
    }
    var shift by remember(profile) {
        mutableStateOf(profile?.shiftEnum ?: WorkShift.PAGI)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = "Profil Karyawan",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .padding(10.dp)
                            .size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = fullName.ifBlank { "Karyawan K3" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (userEmail.isNotBlank()) {
                        Text(
                            text = userEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                UserAccessRoleBadge(role = accessRole)
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ID Pengguna (UID) untuk Akses Admin",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = currentUserId,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    IconButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("UID Siaga K3", currentUserId))
                            onUidCopied()
                        },
                        modifier = Modifier.testTag("copy_uid_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Salin ID Pengguna"
                        )
                    }
                }
            }

            HorizontalDivider()

            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it.take(80) },
                label = { Text("Nama Lengkap") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = employeeCode,
                onValueChange = { employeeCode = it.take(30) },
                label = { Text("NIK / Kode Karyawan") },
                leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = department,
                onValueChange = { department = it.take(60) },
                label = { Text("Departemen / Divisi") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = workArea,
                onValueChange = { workArea = it.take(80) },
                label = { Text("Area Kerja Default") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Shift Default",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WorkShift.entries.forEach { s ->
                    FilterChip(
                        selected = shift == s,
                        onClick = { shift = s },
                        label = { Text(s.label) }
                    )
                }
            }

            Button(
                onClick = { onSaveProfile(fullName, employeeCode, department, workArea, shift) },
                enabled = fullName.isNotBlank() && employeeCode.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_profile_button")
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Simpan Profil ke Database Pusat")
            }

            OutlinedButton(
                onClick = onSignOut,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.sign_out))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HazardDetailBottomSheet(
    report: HazardReport,
    isPrivilegedUser: Boolean,
    onDismiss: () -> Unit,
    onUpdateStatus: (HazardStatus, String?) -> Unit,
    onDelete: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var resolutionNote by remember(report.id) {
        mutableStateOf(report.resolutionNote.orEmpty())
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                RiskLevelBadge(riskLevel = report.riskLevelEnum)
                HazardStatusBadge(status = report.statusEnum)
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Hapus laporan bahaya",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            Text(
                text = report.hazardTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "${report.areaName} • ${report.categoryEnum.label} • ${report.sourceTypeEnum.label}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = "Dilaporkan oleh ${report.reporterName} • ${formatTimestampId(report.createdAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider()

            if (report.detectedHazards.isNotEmpty()) {
                Text("Sumber Bahaya Teridentifikasi:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                report.detectedHazards.forEach { item ->
                    Text("• $item", style = MaterialTheme.typography.bodySmall)
                }
            }

            Text("Evaluasi APD:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Text(report.ppeCompliance, style = MaterialTheme.typography.bodySmall)

            Text("Tindakan Pengendalian K3:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Text(report.recommendedAction, style = MaterialTheme.typography.bodySmall)

            if (!report.notes.isNullOrBlank()) {
                Text("Catatan Lapangan:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text(report.notes, style = MaterialTheme.typography.bodySmall)
            }

            if (report.statusEnum != HazardStatus.RESOLVED || isPrivilegedUser) {
                HorizontalDivider()
                OutlinedTextField(
                    value = resolutionNote,
                    onValueChange = { resolutionNote = it.take(500) },
                    label = { Text("Catatan Tindak Lanjut / Perbaikan") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (report.statusEnum == HazardStatus.OPEN || isPrivilegedUser) {
                        OutlinedButton(
                            onClick = {
                                onUpdateStatus(
                                    if (report.statusEnum == HazardStatus.RESOLVED) HazardStatus.OPEN else HazardStatus.IN_PROGRESS,
                                    resolutionNote.takeIf { it.isNotBlank() }
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text(if (report.statusEnum == HazardStatus.RESOLVED) "Buka Kembali" else "Tangani")
                        }
                    }
                    if (report.statusEnum != HazardStatus.RESOLVED) {
                        Button(
                            onClick = {
                                onUpdateStatus(
                                    HazardStatus.RESOLVED,
                                    resolutionNote.takeIf { it.isNotBlank() }
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Tandai Selesai")
                        }
                    }
                }
            } else if (!report.resolutionNote.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Catatan Penyelesaian",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(report.resolutionNote, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
