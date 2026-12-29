package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.LocationCatalog
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.CriticalRedBg
import com.example.ui.theme.CriticalRedBgDark
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.InfoBlueContainer
import com.example.ui.theme.InfoBlueContainerDark
import com.example.ui.theme.MedicalRed
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.theme.SuccessGreenContainerDark
import com.example.ui.theme.WarningOrange
import com.example.ui.theme.WarningOrangeContainer
import com.example.ui.theme.WarningOrangeContainerDark
import com.example.ui.theme.WarningOrangeText

@Composable
fun DhiigHelBrandLogo(
    modifier: Modifier = Modifier,
    iconSize: Dp = 36.dp,
    showSubtitle: Boolean = false,
) {
    val strings = LocalAppStrings.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(iconSize)
                .clip(RoundedCornerShape(10.dp))
                .background(MedicalRed),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.WaterDrop,
                contentDescription = strings.appName,
                tint = Color.White,
                modifier = Modifier.size(iconSize * 0.72f),
            )
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                tint = MedicalRed,
                modifier = Modifier
                    .size(iconSize * 0.30f)
                    .padding(top = 2.dp),
            )
        }
        Column {
            Text(
                text = strings.appName,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (showSubtitle) {
                Text(
                    text = strings.tagline,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun BloodGroupBadge(
    bloodGroup: String,
    modifier: Modifier = Modifier,
    size: Dp = 50.dp,
) {
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = bloodGroup,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    showVerifiedIcon: Boolean = false,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = containerColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (showVerifiedIcon) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(13.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun UrgencyBadge(urgency: String, modifier: Modifier = Modifier) {
    val strings = LocalAppStrings.current
    val dark = isSystemInDarkTheme()
    val (bg, fg) = when (urgency) {
        "critical" -> (if (dark) CriticalRedBgDark else CriticalRedBg) to MaterialTheme.colorScheme.primary
        "urgent" -> (if (dark) WarningOrangeContainerDark else WarningOrangeContainer) to (if (dark) WarningOrange else WarningOrangeText)
        else -> (if (dark) InfoBlueContainerDark else InfoBlueContainer) to InfoBlue
    }
    StatusPill(text = strings.urgencyLabel(urgency), containerColor = bg, contentColor = fg, modifier = modifier)
}

@Composable
fun RequestStatusBadge(status: String, modifier: Modifier = Modifier) {
    val strings = LocalAppStrings.current
    val dark = isSystemInDarkTheme()
    val (bg, fg) = when (status) {
        "approved", "fulfilled", "donor_responded" ->
            (if (dark) SuccessGreenContainerDark else SuccessGreenContainer) to (if (dark) Color(0xFF4ADE80) else SuccessGreen)
        "rejected", "cancelled" ->
            (if (dark) CriticalRedBgDark else CriticalRedBg) to MaterialTheme.colorScheme.error
        "matching_donors_notified", "under_review" ->
            (if (dark) InfoBlueContainerDark else InfoBlueContainer) to InfoBlue
        else ->
            (if (dark) WarningOrangeContainerDark else WarningOrangeContainer) to (if (dark) WarningOrange else WarningOrangeText)
    }
    StatusPill(text = strings.statusLabel(status), containerColor = bg, contentColor = fg, modifier = modifier)
}

@Composable
fun VerifiedBadge(verified: Boolean, modifier: Modifier = Modifier) {
    val strings = LocalAppStrings.current
    val dark = isSystemInDarkTheme()
    if (verified) {
        StatusPill(
            text = strings.verifiedBadge,
            containerColor = if (dark) SuccessGreenContainerDark else SuccessGreenContainer,
            contentColor = if (dark) Color(0xFF4ADE80) else SuccessGreen,
            showVerifiedIcon = true,
            modifier = modifier,
        )
    } else {
        StatusPill(
            text = strings.unverifiedBadge,
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier,
        )
    }
}

@Composable
fun MedicalDisclaimerCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Filled.LocalHospital,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun LocalArtImage(
    drawableRes: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(drawableRes) else null
    AsyncImage(
        model = drawableRes,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = contentScale,
        modifier = modifier,
    )
}

@Composable
fun EmptyStateCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    imageRes: Int? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (imageRes != null) {
                LocalArtImage(
                    drawableRes = imageRes,
                    contentDescription = title,
                    modifier = Modifier
                        .size(136.dp)
                        .clip(RoundedCornerShape(16.dp)),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                OutlinedButton(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun LanguageTogglePill(
    currentLanguage: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        AppLanguage.entries.forEach { lang ->
            val selected = lang == currentLanguage
            Surface(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onSelect(lang) }
                    .testTag("lang_${lang.code}_button"),
                shape = CircleShape,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
            ) {
                Text(
                    text = if (lang == AppLanguage.SOMALI) "SO" else "EN",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimpleDropdownField(
    label: String,
    selectedLabel: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "",
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .let { if (testTag.isNotEmpty()) it.testTag(testTag) else it },
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEach { (id, text) ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        onSelect(id)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
fun LocationCascadePicker(
    countryCode: String,
    regionId: String,
    cityId: String,
    districtId: String,
    includeAllOption: Boolean = false,
    onCountryChange: (String) -> Unit,
    onRegionChange: (String) -> Unit,
    onCityChange: (String) -> Unit,
    onDistrictChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val lang = strings.language

    val countryOptions = buildList {
        if (includeAllOption) add("" to strings.allCountries)
        LocationCatalog.countries.forEach { add(it.code to it.displayName(lang)) }
    }
    val regions = LocationCatalog.regionsFor(countryCode)
    val regionOptions = buildList {
        if (includeAllOption) add("" to strings.allRegions)
        regions.forEach { add(it.id to it.displayName(lang)) }
    }
    val cities = LocationCatalog.citiesFor(regionId)
    val cityOptions = buildList {
        if (includeAllOption) add("" to strings.allCities)
        cities.forEach { add(it.id to it.displayName(lang)) }
    }
    val districts = LocationCatalog.districtsFor(cityId)
    val districtOptions = buildList {
        add("" to strings.allDistricts)
        districts.forEach { add(it.id to it.displayName(lang)) }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            SimpleDropdownField(
                label = strings.countryLabel,
                selectedLabel = countryOptions.firstOrNull { it.first == countryCode }?.second ?: strings.allCountries,
                options = countryOptions,
                onSelect = { newCountry ->
                    onCountryChange(newCountry)
                    val firstRegion = LocationCatalog.regionsFor(newCountry).firstOrNull()?.id ?: ""
                    onRegionChange(if (includeAllOption) "" else firstRegion)
                    val firstCity = if (includeAllOption) "" else LocationCatalog.citiesFor(firstRegion).firstOrNull()?.id ?: ""
                    onCityChange(firstCity)
                    onDistrictChange("")
                },
                modifier = Modifier.weight(1f),
            )
            SimpleDropdownField(
                label = strings.regionLabel,
                selectedLabel = regionOptions.firstOrNull { it.first == regionId }?.second ?: strings.allRegions,
                options = regionOptions,
                onSelect = { newRegion ->
                    onRegionChange(newRegion)
                    val firstCity = if (includeAllOption) "" else LocationCatalog.citiesFor(newRegion).firstOrNull()?.id ?: ""
                    onCityChange(firstCity)
                    onDistrictChange("")
                },
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            SimpleDropdownField(
                label = strings.cityLabel,
                selectedLabel = cityOptions.firstOrNull { it.first == cityId }?.second ?: strings.allCities,
                options = cityOptions,
                onSelect = { newCity ->
                    onCityChange(newCity)
                    onDistrictChange("")
                },
                modifier = Modifier.weight(1f),
            )
            SimpleDropdownField(
                label = strings.districtLabel,
                selectedLabel = districtOptions.firstOrNull { it.first == districtId }?.second ?: strings.allDistricts,
                options = districtOptions,
                onSelect = onDistrictChange,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun ReportDialog(
    onDismiss: () -> Unit,
    onSubmit: (reason: String, description: String) -> Unit,
) {
    val strings = LocalAppStrings.current
    var reason by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.reportDialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(strings.reportReasonLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(strings.reportDescLabel) },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(reason.ifBlank { "Suspicious" }, description) },
                enabled = description.trim().length >= 5,
                modifier = Modifier.testTag("submit_report_button"),
            ) {
                Text(strings.submitReportButton)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancelAction) }
        },
    )
}
