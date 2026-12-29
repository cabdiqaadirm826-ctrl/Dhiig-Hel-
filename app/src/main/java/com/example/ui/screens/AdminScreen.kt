package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AuditLog
import com.example.data.model.BloodRequest
import com.example.data.model.DonorProfile
import com.example.data.model.Hospital
import com.example.data.model.LocationCatalog
import com.example.data.model.LocationEntry
import com.example.data.model.ReportItem
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.BloodGroupBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.RequestStatusBadge
import com.example.ui.components.SimpleDropdownField
import com.example.ui.components.UrgencyBadge
import com.example.ui.components.VerifiedBadge
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.SuccessGreen

@Composable
fun AdminScreen(
    usersState: UiState<List<UserProfile>>,
    donorsState: UiState<List<DonorProfile>>,
    hospitalsState: UiState<List<Hospital>>,
    requestsState: UiState<List<BloodRequest>>,
    reportsState: UiState<List<ReportItem>>,
    auditLogsState: UiState<List<AuditLog>>,
    locationsState: UiState<List<LocationEntry>>,
    onBack: () -> Unit,
    onUpdateRequestStatus: (BloodRequest, String, Boolean) -> Unit,
    onSetDonorVerified: (String, Boolean) -> Unit,
    onUpdateHospitalStatus: (Hospital, String, Boolean) -> Unit,
    onResolveReport: (ReportItem, String) -> Unit,
    onAddLocation: (String, String, String, String, String) -> Unit,
) {
    BackHandler(onBack = onBack)
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        strings.adminOverviewTab,
        strings.adminRequestsTab,
        strings.adminDonorsTab,
        strings.adminHospitalsTab,
        strings.adminReportsTab,
        strings.adminLocationsTab,
        strings.adminAuditTab,
    )

    val users = (usersState as? UiState.Success)?.data ?: emptyList()
    val donors = (donorsState as? UiState.Success)?.data ?: emptyList()
    val hospitals = (hospitalsState as? UiState.Success)?.data ?: emptyList()
    val requests = (requestsState as? UiState.Success)?.data ?: emptyList()
    val reports = (reportsState as? UiState.Success)?.data ?: emptyList()
    val logs = (auditLogsState as? UiState.Success)?.data ?: emptyList()
    val customLocations = (locationsState as? UiState.Success)?.data ?: emptyList()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text(strings.adminTitle, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(tabs.indices.toList()) { idx ->
                    FilterChip(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        label = { Text(tabs[idx]) },
                        modifier = Modifier.testTag("admin_tab_$idx"),
                    )
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (selectedTab) {
                    0 -> {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    AdminStatBox("Users", users.size.toString(), Modifier.weight(1f))
                                    AdminStatBox(strings.adminDonorsTab, donors.size.toString(), Modifier.weight(1f))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    AdminStatBox(strings.adminHospitalsTab, hospitals.size.toString(), Modifier.weight(1f))
                                    AdminStatBox(strings.adminRequestsTab, requests.size.toString(), Modifier.weight(1f))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    AdminStatBox("Pending", requests.count { it.status == "submitted" }.toString(), Modifier.weight(1f))
                                    AdminStatBox("Fulfilled", requests.count { it.status == "fulfilled" }.toString(), Modifier.weight(1f))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    AdminStatBox(strings.adminReportsTab, reports.count { it.status == "open" }.toString(), Modifier.weight(1f))
                                    AdminStatBox(strings.adminAuditTab, logs.size.toString(), Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    1 -> {
                        if (requests.isEmpty()) item { EmptyStateCard(strings.adminRequestsTab, strings.noActiveRequestsTitle) }
                        items(requests, key = { it.id }) { req ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        BloodGroupBadge(req.bloodGroup, size = 44.dp)
                                        Column(Modifier.weight(1f)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                UrgencyBadge(req.urgencyLevel)
                                                RequestStatusBadge(req.status)
                                            }
                                            Text("${req.patientDisplayName} • ${req.facilityName}", style = MaterialTheme.typography.titleSmall)
                                            Text(LocationCatalog.formatLocation(req.cityId, req.regionId, req.countryCode, req.districtId, strings.language), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        if (req.status in listOf("submitted", "under_review")) {
                                            Button(
                                                onClick = { onUpdateRequestStatus(req, "approved", true) },
                                                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                                                modifier = Modifier.weight(1f),
                                            ) { Text(strings.approveButton) }
                                            OutlinedButton(
                                                onClick = { onUpdateRequestStatus(req, "rejected", false) },
                                                modifier = Modifier.weight(1f),
                                            ) { Text(strings.rejectButton) }
                                        } else if (req.status == "approved") {
                                            Button(
                                                onClick = { onUpdateRequestStatus(req, "matching_donors_notified", true) },
                                                modifier = Modifier.weight(1f),
                                            ) { Text(strings.notifyDonorsButton) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    2 -> {
                        if (donors.isEmpty()) item { EmptyStateCard(strings.adminDonorsTab, strings.noDonorsFoundTitle) }
                        items(donors, key = { it.id }) { donor ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    BloodGroupBadge(donor.bloodGroup, size = 44.dp)
                                    Column(Modifier.weight(1f)) {
                                        Text(donor.displayName, style = MaterialTheme.typography.titleSmall)
                                        Text("${donor.phone} • ${donor.cityId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        VerifiedBadge(donor.verified)
                                    }
                                    if (!donor.verified) {
                                        Button(onClick = { onSetDonorVerified(donor.userId, true) }) {
                                            Text(strings.verifyButton)
                                        }
                                    } else {
                                        OutlinedButton(onClick = { onSetDonorVerified(donor.userId, false) }) {
                                            Text(strings.suspendButton)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    3 -> {
                        if (hospitals.isEmpty()) item { EmptyStateCard(strings.adminHospitalsTab, strings.noHospitalsFound) }
                        items(hospitals, key = { it.id }) { h ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(h.name, style = MaterialTheme.typography.titleSmall)
                                            Text("${h.contactPerson} • ${h.phone}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        VerifiedBadge(h.verificationStatus == "verified")
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onUpdateHospitalStatus(h, "verified", true) },
                                            colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                                            modifier = Modifier.weight(1f),
                                        ) { Text(strings.verifyButton) }
                                        OutlinedButton(
                                            onClick = { onUpdateHospitalStatus(h, "suspended", false) },
                                            modifier = Modifier.weight(1f),
                                        ) { Text(strings.suspendButton) }
                                    }
                                }
                            }
                        }
                    }
                    4 -> {
                        if (reports.isEmpty()) item { EmptyStateCard(strings.adminReportsTab, "0 open reports") }
                        items(reports, key = { it.id }) { rep ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("${rep.targetType} • ${rep.reason} (${rep.status})", style = MaterialTheme.typography.titleSmall)
                                    Text(rep.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (rep.status == "open") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(onClick = { onResolveReport(rep, "resolved") }, modifier = Modifier.weight(1f)) { Text(strings.resolveButton) }
                                            OutlinedButton(onClick = { onResolveReport(rep, "dismissed") }, modifier = Modifier.weight(1f)) { Text(strings.dismissButton) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    5 -> {
                        item {
                            AddLocationForm(onAdd = onAddLocation)
                        }
                        items(customLocations, key = { it.id }) { loc ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(Modifier.padding(12.dp)) {
                                    Text("${loc.nameSo} / ${loc.nameEn}", style = MaterialTheme.typography.titleSmall)
                                    Text("${loc.countryCode} • ${loc.level}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    6 -> {
                        if (logs.isEmpty()) item { EmptyStateCard(strings.adminAuditTab, "No audit events yet") }
                        items(logs, key = { it.id }) { log ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("${log.action} • ${log.entityType}", style = MaterialTheme.typography.labelLarge)
                                    Text(log.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun AdminStatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AddLocationForm(onAdd: (String, String, String, String, String) -> Unit) {
    val strings = LocalAppStrings.current
    var countryCode by remember { mutableStateOf("SO") }
    var level by remember { mutableStateOf("district") }
    var nameSo by remember { mutableStateOf("") }
    var nameEn by remember { mutableStateOf("") }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(strings.addLocationButton, style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SimpleDropdownField(
                    label = strings.countryLabel,
                    selectedLabel = countryCode,
                    options = listOf("SO" to "Somalia (SO)", "SL" to "Somaliland (SL)"),
                    onSelect = { countryCode = it },
                    modifier = Modifier.weight(1f),
                )
                SimpleDropdownField(
                    label = "Level",
                    selectedLabel = level,
                    options = listOf("region" to "Region", "city" to "City", "district" to "District"),
                    onSelect = { level = it },
                    modifier = Modifier.weight(1f),
                )
            }
            OutlinedTextField(value = nameSo, onValueChange = { nameSo = it }, label = { Text(strings.nameSoLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = nameEn, onValueChange = { nameEn = it }, label = { Text(strings.nameEnLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(
                onClick = {
                    if (nameSo.trim().length >= 2 && nameEn.trim().length >= 2) {
                        onAdd(countryCode, level, "", nameSo, nameEn)
                        nameSo = ""
                        nameEn = ""
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(strings.addLocationButton) }
        }
    }
}
