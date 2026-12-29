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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Hospital
import com.example.data.model.LocationCatalog
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LocationCascadePicker
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifiedBadge
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.InfoBlueContainer
import com.example.ui.theme.WarningOrangeContainer
import com.example.ui.theme.WarningOrangeText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HospitalsScreen(
    verifiedHospitalsState: UiState<List<Hospital>>,
    myHospitalsState: UiState<List<Hospital>>,
    isBusy: Boolean,
    onRegisterHospital: (
        name: String,
        regNumber: String,
        contactPerson: String,
        phone: String,
        email: String,
        countryCode: String,
        regionId: String,
        cityId: String,
        districtId: String,
        address: String,
        onDone: () -> Unit,
    ) -> Unit,
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showRegisterSheet by remember { mutableStateOf(false) }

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
                text = strings.hospitalsTitle,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text(strings.hospitalDirectoryTab) },
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text(strings.myHospitalTab) },
                )
            }

            val activeState = if (selectedTab == 0) verifiedHospitalsState else myHospitalsState
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (activeState) {
                    is UiState.Loading -> item { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                    is UiState.Error -> item { EmptyStateCard(strings.errorPrefix, activeState.message) }
                    is UiState.Success -> {
                        if (activeState.data.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    title = strings.noHospitalsFound,
                                    body = strings.pendingVerification,
                                    actionLabel = strings.registerHospitalButton,
                                    onAction = { showRegisterSheet = true },
                                )
                            }
                        } else {
                            items(activeState.data, key = { it.id }) { hospital ->
                                HospitalCard(hospital = hospital)
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showRegisterSheet = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("register_hospital_fab"),
        ) {
            Icon(Icons.Filled.Add, contentDescription = strings.registerHospitalButton)
        }
    }

    if (showRegisterSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showRegisterSheet = false },
            sheetState = sheetState,
        ) {
            RegisterHospitalSheet(
                isBusy = isBusy,
                onSubmit = { name, reg, person, phone, email, cc, regId, city, dist, addr ->
                    onRegisterHospital(name, reg, person, phone, email, cc, regId, city, dist, addr) {
                        showRegisterSheet = false
                        selectedTab = 1
                    }
                },
            )
        }
    }
}

@Composable
private fun HospitalCard(hospital: Hospital) {
    val strings = LocalAppStrings.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(InfoBlueContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.LocalHospital, contentDescription = null, tint = InfoBlue, modifier = Modifier.size(24.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(hospital.name, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VerifiedBadge(hospital.verificationStatus == "verified")
                        if (hospital.verificationStatus == "pending") {
                            StatusPill(strings.statusSubmitted, WarningOrangeContainer, WarningOrangeText)
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                Text(
                    "${hospital.address} — ${LocationCatalog.formatLocation(hospital.cityId, hospital.regionId, hospital.countryCode, hospital.districtId, strings.language)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.Phone, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                Text(
                    "${hospital.contactPerson} • ${hospital.phone}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun RegisterHospitalSheet(
    isBusy: Boolean,
    onSubmit: (String, String, String, String, String, String, String, String, String, String) -> Unit,
) {
    val strings = LocalAppStrings.current
    var name by remember { mutableStateOf("") }
    var regNumber by remember { mutableStateOf("") }
    var contactPerson by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("+252") }
    var email by remember { mutableStateOf("") }
    var countryCode by remember { mutableStateOf("SO") }
    var regionId by remember { mutableStateOf("benadir") }
    var cityId by remember { mutableStateOf("mogadishu") }
    var districtId by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(strings.registerHospitalButton, style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.hospitalNameLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = regNumber, onValueChange = { regNumber = it }, label = { Text(strings.regNumberLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = contactPerson, onValueChange = { contactPerson = it }, label = { Text(strings.contactPersonLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(strings.contactPhoneLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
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
        OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(strings.addressLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())

        if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)

        Button(
            onClick = {
                if (name.trim().length < 2 || contactPerson.trim().length < 2 || address.trim().length < 2) {
                    error = strings.validationRequired
                    return@Button
                }
                if (phone.trim().length < 6) {
                    error = strings.validationPhone
                    return@Button
                }
                error = null
                onSubmit(name, regNumber, contactPerson, phone, email, countryCode, regionId, cityId, districtId, address)
            },
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("submit_hospital_button"),
        ) {
            if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
            else Text(strings.submitHospitalButton)
        }
        Spacer(Modifier.height(24.dp))
    }
}
