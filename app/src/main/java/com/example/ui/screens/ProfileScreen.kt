package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.UserProfile
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.LocationCascadePicker
import com.example.ui.components.StatusPill
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppStrings

@Composable
fun ProfileScreen(
    userProfile: UserProfile?,
    userEmail: String,
    isAdmin: Boolean,
    currentLanguage: AppLanguage,
    darkModeEnabled: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onOpenDonorPortal: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    onSaveProfile: (String, String, String, String, String, String, String, Boolean) -> Unit,
    onRequestDeletion: () -> Unit,
    onSignOut: () -> Unit,
) {
    val strings = LocalAppStrings.current
    var showEditDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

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
                Text(
                    strings.profileTitle,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                )
            }

            // Header Card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(userProfile?.fullName?.ifBlank { userEmail } ?: userEmail, style = MaterialTheme.typography.titleMedium)
                            Text(userEmail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            StatusPill(
                                text = if (isAdmin) strings.roleAdmin else strings.roleLabelOf(userProfile?.accountType ?: "patient"),
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            // Portals
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column {
                        MenuRow(Icons.Filled.Edit, strings.editProfileTitle, { showEditDialog = true }, "edit_profile_row")
                        MenuRow(Icons.Filled.Favorite, strings.donorDashboardTitle, onOpenDonorPortal, "open_donor_portal_row")
                        if (isAdmin) {
                            MenuRow(Icons.Filled.AdminPanelSettings, strings.adminTitle, onOpenAdminPanel, "open_admin_row")
                        }
                    }
                }
            }

            // Settings
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(strings.languageLabel, style = MaterialTheme.typography.bodyLarge)
                            }
                            LanguageTogglePill(currentLanguage = currentLanguage, onSelect = onSelectLanguage)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(strings.darkModeLabel, style = MaterialTheme.typography.bodyLarge)
                            }
                            Switch(
                                checked = darkModeEnabled,
                                onCheckedChange = onToggleDarkMode,
                                modifier = Modifier.testTag("dark_mode_switch"),
                            )
                        }
                    }
                }
            }

            // Info & Privacy
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column {
                        MenuRow(Icons.Filled.Lock, strings.privacyPolicyTitle, { showPrivacyDialog = true }, "privacy_row")
                        MenuRow(Icons.Filled.Info, strings.aboutTitle, { showAboutDialog = true }, "about_row")
                        MenuRow(Icons.AutoMirrored.Filled.HelpOutline, strings.helpTitle, { showHelpDialog = true }, "help_row")
                        MenuRow(Icons.Filled.DeleteOutline, strings.deleteAccountRequest, { showDeleteConfirm = true }, "delete_account_row")
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("sign_out_button"),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(strings.signOutButton)
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showEditDialog) {
        var name by remember { mutableStateOf(userProfile?.fullName ?: "") }
        var phone by remember { mutableStateOf(userProfile?.phone ?: "") }
        var role by remember { mutableStateOf(userProfile?.accountType ?: "patient") }
        var country by remember { mutableStateOf(userProfile?.countryCode ?: "SO") }
        var region by remember { mutableStateOf(userProfile?.regionId ?: "benadir") }
        var city by remember { mutableStateOf(userProfile?.cityId ?: "mogadishu") }
        var district by remember { mutableStateOf(userProfile?.districtId ?: "") }
        var showName by remember { mutableStateOf(userProfile?.showDisplayName ?: true) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(strings.editProfileTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.displayNameLabel) }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(strings.contactPhoneLabel) }, singleLine = true)
                    LocationCascadePicker(
                        countryCode = country,
                        regionId = region,
                        cityId = city,
                        districtId = district,
                        onCountryChange = { country = it },
                        onRegionChange = { region = it },
                        onCityChange = { city = it },
                        onDistrictChange = { district = it },
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.trim().length >= 2) {
                            onSaveProfile(name, phone, role, country, region, city, district, showName)
                            showEditDialog = false
                        }
                    },
                ) { Text(strings.saveButton) }
            },
            dismissButton = { TextButton(onClick = { showEditDialog = false }) { Text(strings.cancelAction) } },
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text(strings.aboutTitle) },
            text = { Text("${strings.aboutBody}\n\n${strings.emergencyDisclaimerBody}") },
            confirmButton = { TextButton(onClick = { showAboutDialog = false }) { Text("OK") } },
        )
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            title = { Text(strings.helpTitle) },
            text = { Text(strings.helpBody) },
            confirmButton = { TextButton(onClick = { showHelpDialog = false }) { Text("OK") } },
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text(strings.privacyPolicyTitle) },
            text = { Text(strings.privacyPolicyBody) },
            confirmButton = { TextButton(onClick = { showPrivacyDialog = false }) { Text("OK") } },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(strings.deleteAccountRequest) },
            text = { Text(strings.deleteAccountConfirm) },
            confirmButton = {
                Button(
                    onClick = {
                        onRequestDeletion()
                        showDeleteConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text(strings.deleteAccountRequest) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text(strings.cancelAction) } },
        )
    }
}

@Composable
private fun MenuRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.bodyLarge)
        }
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
