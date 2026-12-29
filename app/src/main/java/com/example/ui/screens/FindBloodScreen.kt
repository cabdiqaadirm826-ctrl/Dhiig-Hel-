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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BloodGroups
import com.example.data.model.DonorDirectoryEntry
import com.example.data.model.LocationCatalog
import com.example.data.model.UiState
import com.example.ui.components.BloodGroupBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LocationCascadePicker
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifiedBadge
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.theme.WarningOrange
import com.example.ui.theme.WarningOrangeContainer

@Composable
fun FindBloodScreen(
    donorDirectoryState: UiState<List<DonorDirectoryEntry>>,
    onRequestBloodForGroup: (String) -> Unit,
) {
    val strings = LocalAppStrings.current

    var selectedBloodGroup by remember { mutableStateOf("") }
    var countryCode by remember { mutableStateOf("") }
    var regionId by remember { mutableStateOf("") }
    var cityId by remember { mutableStateOf("") }
    var districtId by remember { mutableStateOf("") }
    var onlyAvailable by remember { mutableStateOf(false) }
    var onlyVerified by remember { mutableStateOf(false) }

    val filteredDonors by remember(
        donorDirectoryState, selectedBloodGroup, countryCode, regionId, cityId, districtId, onlyAvailable, onlyVerified
    ) {
        derivedStateOf {
            val all = (donorDirectoryState as? UiState.Success)?.data ?: emptyList()
            all.filter { donor ->
                (selectedBloodGroup.isBlank() || donor.bloodGroup == selectedBloodGroup) &&
                    (countryCode.isBlank() || donor.countryCode == countryCode) &&
                    (regionId.isBlank() || donor.regionId == regionId) &&
                    (cityId.isBlank() || donor.cityId == cityId) &&
                    (districtId.isBlank() || donor.districtId == districtId) &&
                    (!onlyAvailable || donor.availabilityStatus == "available") &&
                    (!onlyVerified || donor.verified)
            }
        }
    }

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = strings.findBloodTitle,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                )
            }

            // Blood group selector strip
            item {
                Text(
                    text = strings.searchByBloodGroup,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedBloodGroup.isBlank(),
                            onClick = { selectedBloodGroup = "" },
                            label = { Text(strings.allBloodGroups) },
                            modifier = Modifier.testTag("filter_bg_all"),
                        )
                    }
                    items(BloodGroups.all) { bg ->
                        FilterChip(
                            selected = selectedBloodGroup == bg,
                            onClick = { selectedBloodGroup = if (selectedBloodGroup == bg) "" else bg },
                            label = { Text(bg, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.testTag("filter_bg_$bg"),
                        )
                    }
                }
            }

            // Cascading Somalia / Somaliland Location Filters
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LocationCascadePicker(
                            countryCode = countryCode,
                            regionId = regionId,
                            cityId = cityId,
                            districtId = districtId,
                            includeAllOption = true,
                            onCountryChange = { countryCode = it },
                            onRegionChange = { regionId = it },
                            onCityChange = { cityId = it },
                            onDistrictChange = { districtId = it },
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = onlyAvailable,
                                onClick = { onlyAvailable = !onlyAvailable },
                                label = { Text(strings.onlyAvailable) },
                                modifier = Modifier.testTag("filter_available_chip"),
                            )
                            FilterChip(
                                selected = onlyVerified,
                                onClick = { onlyVerified = !onlyVerified },
                                label = { Text(strings.onlyVerified) },
                                modifier = Modifier.testTag("filter_verified_chip"),
                            )
                        }
                    }
                }
            }

            // Privacy reminder
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = strings.donorPrivacyNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            when (donorDirectoryState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(36.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        EmptyStateCard(
                            title = strings.errorPrefix,
                            body = donorDirectoryState.message,
                        )
                    }
                }
                is UiState.Success -> {
                    item {
                        Text(
                            text = "${strings.searchResultsCount}: ${filteredDonors.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (filteredDonors.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = strings.noDonorsFoundTitle,
                                body = strings.noDonorsFoundBody,
                                imageRes = R.drawable.img_empty_search,
                                actionLabel = strings.heroCta,
                                onAction = { onRequestBloodForGroup(selectedBloodGroup.ifBlank { "O+" }) },
                            )
                        }
                    } else {
                        items(filteredDonors, key = { it.id }) { donor ->
                            DonorResultCard(
                                donor = donor,
                                onRequestMatch = { onRequestBloodForGroup(donor.bloodGroup) },
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun DonorResultCard(
    donor: DonorDirectoryEntry,
    onRequestMatch: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val (availBg, availFg) = when (donor.availabilityStatus) {
        "available" -> SuccessGreenContainer to SuccessGreen
        "busy" -> WarningOrangeContainer to Color(0xFF9A5B00)
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BloodGroupBadge(bloodGroup = donor.bloodGroup, size = 54.dp)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = donor.displayName,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = LocationCatalog.formatLocation(
                                donor.cityId, donor.regionId, donor.countryCode, donor.districtId, strings.language
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VerifiedBadge(donor.verified)
                        StatusPill(
                            text = strings.availabilityLabel(donor.availabilityStatus),
                            containerColor = availBg,
                            contentColor = availFg,
                        )
                    }
                }
            }
            Button(
                onClick = onRequestMatch,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(Icons.Filled.WaterDrop, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(strings.requestMatchButton)
            }
        }
    }
}
