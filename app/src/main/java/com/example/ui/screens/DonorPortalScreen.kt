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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import com.example.data.model.DonationRecord
import com.example.data.model.DonorProfile
import com.example.data.model.UiState
import com.example.ui.components.BloodGroupBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LocationCascadePicker
import com.example.ui.components.MedicalDisclaimerCard
import com.example.ui.components.SimpleDropdownField
import com.example.ui.components.VerifiedBadge
import com.example.ui.i18n.LocalAppStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DonorPortalScreen(
    existingProfile: DonorProfile?,
    defaultName: String,
    donationHistoryState: UiState<List<DonationRecord>>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSaveDonorProfile: (
        displayName: String,
        phone: String,
        bloodGroup: String,
        countryCode: String,
        regionId: String,
        cityId: String,
        districtId: String,
        ageYears: Int?,
        lastDonationDate: String,
        eligibilityNotes: String,
        availabilityStatus: String,
        consentActive: Boolean,
        shareContactAfterAccept: Boolean,
    ) -> Unit,
    onLogDonation: (String, String, String, String, Long, String) -> Unit,
) {
    BackHandler(onBack = onBack)
    val strings = LocalAppStrings.current

    var displayName by remember(existingProfile?.displayName, defaultName) {
        mutableStateOf(existingProfile?.displayName?.ifBlank { defaultName } ?: defaultName)
    }
    var phone by remember(existingProfile?.phone) { mutableStateOf(existingProfile?.phone ?: "+252") }
    var bloodGroup by remember(existingProfile?.bloodGroup) { mutableStateOf(existingProfile?.bloodGroup ?: "O+") }
    var countryCode by remember(existingProfile?.countryCode) { mutableStateOf(existingProfile?.countryCode ?: "SO") }
    var regionId by remember(existingProfile?.regionId) { mutableStateOf(existingProfile?.regionId ?: "benadir") }
    var cityId by remember(existingProfile?.cityId) { mutableStateOf(existingProfile?.cityId ?: "mogadishu") }
    var districtId by remember(existingProfile?.districtId) { mutableStateOf(existingProfile?.districtId ?: "") }
    var ageText by remember(existingProfile?.ageYears) { mutableStateOf(existingProfile?.ageYears?.toString() ?: "") }
    var lastDonation by remember(existingProfile?.lastDonationDate) { mutableStateOf(existingProfile?.lastDonationDate ?: "") }
    var notes by remember(existingProfile?.eligibilityNotes) { mutableStateOf(existingProfile?.eligibilityNotes ?: "") }
    var availability by remember(existingProfile?.availabilityStatus) { mutableStateOf(existingProfile?.availabilityStatus ?: "available") }
    var consentReceive by remember(existingProfile?.consentActive) { mutableStateOf(existingProfile?.consentActive ?: true) }
    var shareContact by remember(existingProfile?.shareContactAfterAccept) { mutableStateOf(existingProfile?.shareContactAfterAccept ?: true) }
    var error by remember { mutableStateOf<String?>(null) }

    // Log donation state
    var showLogForm by remember { mutableStateOf(false) }
    var facilityName by remember { mutableStateOf("") }
    var cityLabel by remember { mutableStateOf("") }
    var donationDate by remember { mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())) }
    var unitsText by remember { mutableStateOf("1") }
    var logNotes by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (existingProfile == null) strings.donorRegistrationTitle else strings.donorDashboardTitle,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                    if (existingProfile != null) VerifiedBadge(existingProfile.verified)
                }
            }

            item {
                MedicalDisclaimerCard(strings.emergencyDisclaimerTitle, strings.medicalEligibilityNotice)
            }

            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it },
                            label = { Text(strings.displayNameLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("donor_name_input"),
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text(strings.contactPhoneLabel) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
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
                                value = ageText,
                                onValueChange = { ageText = it.filter(Char::isDigit).take(2) },
                                label = { Text(strings.ageLabel) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            SimpleDropdownField(
                                label = strings.availableLabel,
                                selectedLabel = strings.availabilityLabel(availability),
                                options = listOf(
                                    "available" to strings.availableLabel,
                                    "busy" to strings.busyLabel,
                                    "temporarily_unavailable" to strings.pausedLabel,
                                ),
                                onSelect = { availability = it },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        OutlinedTextField(
                            value = lastDonation,
                            onValueChange = { lastDonation = it },
                            label = { Text(strings.lastDonationLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text(strings.eligibilityNotesLabel) },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = consentReceive, onCheckedChange = { consentReceive = it })
                            Text(strings.consentReceiveLabel, style = MaterialTheme.typography.bodySmall)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = shareContact, onCheckedChange = { shareContact = it })
                            Text(strings.consentShareContactLabel, style = MaterialTheme.typography.bodySmall)
                        }

                        if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)

                        Button(
                            onClick = {
                                if (displayName.trim().length < 2) {
                                    error = strings.validationRequired
                                    return@Button
                                }
                                val age = ageText.toIntOrNull()
                                if (age != null && age !in 16..75) {
                                    error = strings.ageLabel
                                    return@Button
                                }
                                error = null
                                onSaveDonorProfile(
                                    displayName, phone, bloodGroup, countryCode, regionId, cityId, districtId,
                                    age, lastDonation, notes, availability, consentReceive, shareContact
                                )
                            },
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_donor_profile_button"),
                        ) {
                            if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                            else Text(strings.saveDonorProfileButton)
                        }
                    }
                }
            }

            // Donation History Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(strings.donationHistoryTitle, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    OutlinedButton(onClick = { showLogForm = !showLogForm }) {
                        Text(strings.addDonationTitle)
                    }
                }
            }

            if (showLogForm) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(value = facilityName, onValueChange = { facilityName = it }, label = { Text(strings.facilityNameLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = cityLabel, onValueChange = { cityLabel = it }, label = { Text(strings.cityLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(value = donationDate, onValueChange = { donationDate = it }, label = { Text(strings.donationDateLabel) }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = unitsText, onValueChange = { unitsText = it.filter(Char::isDigit).take(1) }, label = { Text(strings.unitsDonatedLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                            }
                            OutlinedTextField(value = logNotes, onValueChange = { logNotes = it }, label = { Text(strings.donationNotesLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Button(
                                onClick = {
                                    if (facilityName.trim().length >= 2 && cityLabel.trim().length >= 2) {
                                        onLogDonation(bloodGroup, facilityName, cityLabel, donationDate, (unitsText.toLongOrNull() ?: 1L).coerceIn(1L, 5L), logNotes)
                                        facilityName = ""
                                        cityLabel = ""
                                        logNotes = ""
                                        showLogForm = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(strings.logDonationButton)
                            }
                        }
                    }
                }
            }

            when (donationHistoryState) {
                is UiState.Loading -> item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                is UiState.Error -> item { EmptyStateCard(strings.errorPrefix, donationHistoryState.message) }
                is UiState.Success -> {
                    if (donationHistoryState.data.isEmpty()) {
                        item { EmptyStateCard(strings.donationHistoryTitle, strings.noDonationHistory) }
                    } else {
                        items(donationHistoryState.data, key = { it.id }) { rec ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    BloodGroupBadge(rec.bloodGroup, size = 44.dp)
                                    Column(Modifier.weight(1f)) {
                                        Text(rec.facilityName, style = MaterialTheme.typography.titleSmall)
                                        Text("${rec.cityName} • ${rec.donationDate} • ${rec.unitsDonated} unit(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    VerifiedBadge(rec.verified)
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}
