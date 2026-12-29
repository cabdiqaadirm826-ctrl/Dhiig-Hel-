package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.BloodGroups
import com.example.data.model.BloodRequest
import com.example.data.model.DonorProfile
import com.example.data.model.DonorResponse
import com.example.data.model.LocationCatalog
import com.example.data.model.UiState
import com.example.ui.components.BloodGroupBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LocationCascadePicker
import com.example.ui.components.MedicalDisclaimerCard
import com.example.ui.components.ReportDialog
import com.example.ui.components.RequestStatusBadge
import com.example.ui.components.SimpleDropdownField
import com.example.ui.components.UrgencyBadge
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.SuccessGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RequestsScreen(
    currentUserId: String,
    myRequestsState: UiState<List<BloodRequest>>,
    activeRequestsState: UiState<List<BloodRequest>>,
    myResponsesState: UiState<List<DonorResponse>>,
    incomingResponsesState: UiState<List<DonorResponse>>,
    myDonorProfile: DonorProfile?,
    openNewRequestSignal: String?,
    onConsumeNewRequestSignal: () -> Unit,
    isBusy: Boolean,
    onSubmitRequest: (
        patientName: String,
        bloodGroup: String,
        units: Long,
        facilityName: String,
        countryCode: String,
        regionId: String,
        cityId: String,
        districtId: String,
        phone: String,
        urgency: String,
        requiredDate: String,
        additionalInfo: String,
        onDone: () -> Unit,
    ) -> Unit,
    onCancelRequest: (String) -> Unit,
    onMarkFulfilled: (String) -> Unit,
    onRespondToRequest: (BloodRequest, Boolean, String, Boolean) -> Unit,
    onReportRequest: (String, String, String) -> Unit,
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showCreateSheet by remember(openNewRequestSignal) { mutableStateOf(openNewRequestSignal != null) }
    var prefillBloodGroup by remember(openNewRequestSignal) { mutableStateOf(openNewRequestSignal ?: "O+") }
    var reportingRequestId by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
        ) {
            Text(
                text = strings.navRequests,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text(strings.myRequestsTab, maxLines = 1) },
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text(strings.incomingRequestsTab, maxLines = 1) },
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text(strings.myResponsesTab, maxLines = 1) },
                )
            }

            when (selectedTab) {
                0 -> {
                    val incomingResponses = (incomingResponsesState as? UiState.Success)?.data ?: emptyList()
                    RequestsListBody(
                        state = myRequestsState,
                        emptyTitle = strings.noActiveRequestsTitle,
                        emptyBody = strings.emergencyDisclaimerBody,
                        onEmptyAction = { showCreateSheet = true },
                        itemContent = { req ->
                            val reqResponses = incomingResponses.filter { it.requestId == req.id }
                            MyRequestCard(
                                request = req,
                                responses = reqResponses,
                                onCancel = { onCancelRequest(req.id) },
                                onFulfill = { onMarkFulfilled(req.id) },
                            )
                        },
                    )
                }
                1 -> {
                    val myResponses = (myResponsesState as? UiState.Success)?.data ?: emptyList()
                    RequestsListBody(
                        state = activeRequestsState,
                        emptyTitle = strings.noActiveRequestsTitle,
                        emptyBody = strings.noActiveRequestsBody,
                        onEmptyAction = null,
                        itemContent = { req ->
                            val myResp = myResponses.firstOrNull { it.requestId == req.id }
                            IncomingRequestCard(
                                request = req,
                                isOwnRequest = req.requesterUserId == currentUserId,
                                existingResponseStatus = myResp?.responseStatus,
                                onAccept = { share ->
                                    onRespondToRequest(req, true, "", share)
                                },
                                onDecline = {
                                    onRespondToRequest(req, false, "", false)
                                },
                                onReport = { reportingRequestId = req.id },
                            )
                        },
                    )
                }
                2 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        when (myResponsesState) {
                            is UiState.Loading -> item { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                            is UiState.Error -> item { EmptyStateCard(strings.errorPrefix, myResponsesState.message) }
                            is UiState.Success -> {
                                if (myResponsesState.data.isEmpty()) {
                                    item { EmptyStateCard(strings.myResponsesTab, strings.noActiveRequestsBody) }
                                } else {
                                    items(myResponsesState.data, key = { it.id }) { resp ->
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(14.dp),
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                BloodGroupBadge(resp.bloodGroup)
                                                Column(Modifier.weight(1f)) {
                                                    Text(resp.donorDisplayName, style = MaterialTheme.typography.titleSmall)
                                                    Text(
                                                        resp.responseStatus.uppercase(Locale.US),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = if (resp.responseStatus == "accepted" || resp.responseStatus == "completed") SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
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

        FloatingActionButton(
            onClick = { showCreateSheet = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("new_blood_request_fab"),
        ) {
            Icon(Icons.Filled.Add, contentDescription = strings.emergencyRequestTitle)
        }
    }

    if (showCreateSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                showCreateSheet = false
                onConsumeNewRequestSignal()
            },
            sheetState = sheetState,
        ) {
            NewBloodRequestSheet(
                initialBloodGroup = prefillBloodGroup,
                initialCityId = myDonorProfile?.cityId ?: "mogadishu",
                initialRegionId = myDonorProfile?.regionId ?: "benadir",
                initialCountryCode = myDonorProfile?.countryCode ?: "SO",
                isBusy = isBusy,
                onSubmit = { pName, bg, units, fac, cc, reg, city, dist, phone, urg, date, info ->
                    onSubmitRequest(pName, bg, units, fac, cc, reg, city, dist, phone, urg, date, info) {
                        showCreateSheet = false
                        onConsumeNewRequestSignal()
                        selectedTab = 0
                    }
                },
            )
        }
    }

    if (reportingRequestId != null) {
        ReportDialog(
            onDismiss = { reportingRequestId = null },
            onSubmit = { reason, desc ->
                onReportRequest(reportingRequestId!!, reason, desc)
                reportingRequestId = null
            },
        )
    }
}

@Composable
private fun RequestsListBody(
    state: UiState<List<BloodRequest>>,
    emptyTitle: String,
    emptyBody: String,
    onEmptyAction: (() -> Unit)?,
    itemContent: @Composable (BloodRequest) -> Unit,
) {
    val strings = LocalAppStrings.current
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (state) {
            is UiState.Loading -> item { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            is UiState.Error -> item { EmptyStateCard(strings.errorPrefix, state.message) }
            is UiState.Success -> {
                if (state.data.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = emptyTitle,
                            body = emptyBody,
                            actionLabel = if (onEmptyAction != null) strings.heroCta else null,
                            onAction = onEmptyAction,
                        )
                    }
                } else {
                    items(state.data, key = { it.id }) { req -> itemContent(req) }
                }
            }
        }
    }
}

@Composable
private fun MyRequestCard(
    request: BloodRequest,
    responses: List<DonorResponse>,
    onCancel: () -> Unit,
    onFulfill: () -> Unit,
) {
    val strings = LocalAppStrings.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                BloodGroupBadge(request.bloodGroup)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        UrgencyBadge(request.urgencyLevel)
                        RequestStatusBadge(request.status)
                    }
                    Text(request.patientDisplayName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${request.facilityName} • ${request.unitsRequired} unit(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        LocationCatalog.formatLocation(request.cityId, request.regionId, request.countryCode, request.districtId, strings.language),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (responses.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "${strings.myResponsesTab}: ${responses.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                        responses.forEach { r ->
                            Text(
                                "• ${r.donorDisplayName} (${r.bloodGroup}) — ${r.responseStatus}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
            val terminal = request.status in listOf("fulfilled", "cancelled", "rejected")
            if (!terminal) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                        Text(strings.cancelAction)
                    }
                    if (request.status in listOf("approved", "matching_donors_notified", "donor_responded")) {
                        Button(
                            onClick = onFulfill,
                            colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(strings.markFulfilledAction)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IncomingRequestCard(
    request: BloodRequest,
    isOwnRequest: Boolean,
    existingResponseStatus: String?,
    onAccept: (Boolean) -> Unit,
    onDecline: () -> Unit,
    onReport: () -> Unit,
) {
    val strings = LocalAppStrings.current
    var shareContact by remember { mutableStateOf(true) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                BloodGroupBadge(request.bloodGroup)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        UrgencyBadge(request.urgencyLevel)
                        RequestStatusBadge(request.status)
                    }
                    Text(request.facilityName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${request.unitsRequired} unit(s) • ${request.requiredDate} • ${request.contactHint}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        LocationCatalog.formatLocation(request.cityId, request.regionId, request.countryCode, request.districtId, strings.language),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (request.additionalInfo.isNotBlank()) {
                Text(request.additionalInfo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!isOwnRequest) {
                if (existingResponseStatus != null) {
                    Text(
                        text = "${strings.myResponsesTab}: ${existingResponseStatus.uppercase(Locale.US)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (existingResponseStatus == "accepted") SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = shareContact, onCheckedChange = { shareContact = it })
                        Text(strings.consentShareContactLabel, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onDecline, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text(strings.declineRequestAction)
                        }
                        Button(
                            onClick = { onAccept(shareContact) },
                            colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                            modifier = Modifier.weight(1f).testTag("accept_request_button"),
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text(strings.acceptRequestAction)
                        }
                    }
                }
                TextButton(onClick = onReport) {
                    Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text(strings.reportAction)
                }
            }
        }
    }
}

@Composable
private fun NewBloodRequestSheet(
    initialBloodGroup: String,
    initialCountryCode: String,
    initialRegionId: String,
    initialCityId: String,
    isBusy: Boolean,
    onSubmit: (String, String, Long, String, String, String, String, String, String, String, String, String) -> Unit,
) {
    val strings = LocalAppStrings.current
    val defaultDate = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }

    var patientName by remember { mutableStateOf("") }
    var bloodGroup by remember { mutableStateOf(initialBloodGroup) }
    var unitsText by remember { mutableStateOf("1") }
    var facilityName by remember { mutableStateOf("") }
    var countryCode by remember { mutableStateOf(initialCountryCode) }
    var regionId by remember { mutableStateOf(initialRegionId) }
    var cityId by remember { mutableStateOf(initialCityId) }
    var districtId by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("+252") }
    var urgency by remember { mutableStateOf("urgent") }
    var requiredDate by remember { mutableStateOf(defaultDate) }
    var notes by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(strings.emergencyRequestTitle, style = MaterialTheme.typography.headlineSmall)
        MedicalDisclaimerCard(strings.emergencyDisclaimerTitle, strings.emergencyDisclaimerBody)

        OutlinedTextField(
            value = patientName,
            onValueChange = { patientName = it },
            label = { Text(strings.patientNameLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("request_patient_input"),
        )

        Text(strings.bloodGroupLabel, style = MaterialTheme.typography.labelMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(BloodGroups.all) { bg ->
                FilterChip(
                    selected = bloodGroup == bg,
                    onClick = { bloodGroup = bg },
                    label = { Text(bg, fontWeight = FontWeight.Bold) },
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = unitsText,
                onValueChange = { unitsText = it.filter(Char::isDigit).take(2) },
                label = { Text(strings.unitsRequiredLabel) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            SimpleDropdownField(
                label = strings.urgencyLevelLabel,
                selectedLabel = strings.urgencyLabel(urgency),
                options = listOf(
                    "critical" to strings.urgencyCritical,
                    "urgent" to strings.urgencyUrgent,
                    "normal" to strings.urgencyNormal,
                ),
                onSelect = { urgency = it },
                modifier = Modifier.weight(1f),
            )
        }

        OutlinedTextField(
            value = facilityName,
            onValueChange = { facilityName = it },
            label = { Text(strings.facilityNameLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("request_facility_input"),
        )

        LocationCascadePicker(
            countryCode = countryCode,
            regionId = regionId,
            cityId = cityId,
            districtId = districtId,
            onCountryChange = { countryCode = it },
            onRegionChange = { regionId = it },
            onCityChange = { cityId = it },
            onDistrictChange = { districtId = it },
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text(strings.contactPhoneLabel) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.weight(1.2f).testTag("request_phone_input"),
            )
            OutlinedTextField(
                value = requiredDate,
                onValueChange = { requiredDate = it },
                label = { Text(strings.requiredDateLabel) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text(strings.additionalInfoLabel) },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )

        if (validationError != null) {
            Text(validationError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Button(
            onClick = {
                if (patientName.trim().length < 2 || facilityName.trim().length < 2) {
                    validationError = strings.validationRequired
                    return@Button
                }
                if (phone.trim().length < 6) {
                    validationError = strings.validationPhone
                    return@Button
                }
                validationError = null
                onSubmit(
                    patientName,
                    bloodGroup,
                    (unitsText.toLongOrNull() ?: 1L).coerceIn(1L, 20L),
                    facilityName,
                    countryCode,
                    regionId,
                    cityId,
                    districtId,
                    phone,
                    urgency,
                    requiredDate.ifBlank { defaultDate },
                    notes,
                )
            },
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("submit_blood_request_button"),
        ) {
            if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
            else Text(strings.submitRequestButton)
        }
        Spacer(Modifier.height(24.dp))
    }
}
