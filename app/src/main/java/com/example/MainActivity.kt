package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.AppPreferences
import com.example.data.model.UiState
import com.example.data.repository.DhiigHelRepository
import com.example.ui.auth.signOutUser
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DonorPortalScreen
import com.example.ui.screens.FindBloodScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.HospitalsScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RequestsScreen
import com.example.ui.theme.DhiigHelTheme
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private enum class SubRoute { NONE, DONOR_PORTAL, NOTIFICATIONS, ADMIN }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DhiigHelApp()
        }
    }
}

@Composable
private fun DhiigHelApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember(context) { AppPreferences(context.applicationContext) }

    val language by prefs.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.SOMALI)
    val darkMode by prefs.darkModeFlow.collectAsStateWithLifecycle(initialValue = false)

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    CompositionLocalProvider(LocalAppStrings provides stringsFor(language)) {
        DhiigHelTheme(darkTheme = darkMode) {
            val user = currentUser
            if (user == null) {
                AuthScreen(
                    currentLanguage = language,
                    onSelectLanguage = { lang -> scope.launch { prefs.setLanguage(lang) } },
                    onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                )
            } else {
                val uid = user.uid
                val email = user.email ?: ""
                key(uid) {
                    AuthenticatedShell(
                        currentUserId = uid,
                        userEmail = email,
                        language = language,
                        darkMode = darkMode,
                        onSelectLanguage = { lang -> scope.launch { prefs.setLanguage(lang) } },
                        onToggleDarkMode = { enabled -> scope.launch { prefs.setDarkMode(enabled) } },
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedShell(
    currentUserId: String,
    userEmail: String,
    language: AppLanguage,
    darkMode: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MainViewModel(DhiigHelRepository(db), currentUserId, language.code)
            }
        },
    )

    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val actionError by viewModel.actionError.collectAsStateWithLifecycle()

    val userProfileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val myDonorProfileState by viewModel.myDonorProfile.collectAsStateWithLifecycle()
    val donorDirectoryState by viewModel.donorDirectory.collectAsStateWithLifecycle()
    val myRequestsState by viewModel.myRequests.collectAsStateWithLifecycle()
    val activeRequestsState by viewModel.activeEmergencyRequests.collectAsStateWithLifecycle()
    val myResponsesState by viewModel.myResponses.collectAsStateWithLifecycle()
    val incomingResponsesState by viewModel.incomingResponses.collectAsStateWithLifecycle()
    val donationHistoryState by viewModel.donationHistory.collectAsStateWithLifecycle()
    val verifiedHospitalsState by viewModel.verifiedHospitals.collectAsStateWithLifecycle()
    val myHospitalsState by viewModel.myHospitals.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notifications.collectAsStateWithLifecycle()

    val adminUsersState by viewModel.adminUsers.collectAsStateWithLifecycle()
    val adminDonorsState by viewModel.adminDonors.collectAsStateWithLifecycle()
    val adminHospitalsState by viewModel.adminHospitals.collectAsStateWithLifecycle()
    val adminRequestsState by viewModel.adminRequests.collectAsStateWithLifecycle()
    val adminReportsState by viewModel.adminReports.collectAsStateWithLifecycle()
    val adminAuditLogsState by viewModel.adminAuditLogs.collectAsStateWithLifecycle()
    val customLocationsState by viewModel.customLocations.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var subRoute by remember { mutableStateOf(SubRoute.NONE) }
    var newRequestPrefill by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(actionMessage, actionError) {
        val msg = actionMessage ?: actionError
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val userProfile = (userProfileState as? UiState.Success)?.data
    val myDonorProfile = (myDonorProfileState as? UiState.Success)?.data
    val activeRequests = (activeRequestsState as? UiState.Success)?.data ?: emptyList()
    val donorDirList = (donorDirectoryState as? UiState.Success)?.data ?: emptyList()
    val verifiedHospList = (verifiedHospitalsState as? UiState.Success)?.data ?: emptyList()
    val donationsList = (donationHistoryState as? UiState.Success)?.data ?: emptyList()
    val notificationsList = (notificationsState as? UiState.Success)?.data ?: emptyList()

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (subRoute == SubRoute.NONE) {
                NavigationBar(
                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                ) {
                    val items = listOf(
                        Triple(strings.navHome, Icons.Filled.Home, Icons.Outlined.Home),
                        Triple(strings.navFind, Icons.Filled.Search, Icons.Outlined.Search),
                        Triple(strings.navRequests, Icons.Filled.WaterDrop, Icons.Outlined.WaterDrop),
                        Triple(strings.navHospitals, Icons.Filled.LocalHospital, Icons.Outlined.LocalHospital),
                        Triple(strings.navProfile, Icons.Filled.Person, Icons.Outlined.Person),
                    )
                    items.forEachIndexed { idx, (label, filled, outlined) ->
                        val selected = selectedTab == idx
                        NavigationBarItem(
                            selected = selected,
                            onClick = { selectedTab = idx },
                            icon = { Icon(if (selected) filled else outlined, contentDescription = label) },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier.testTag("nav_tab_$idx"),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (subRoute) {
                SubRoute.DONOR_PORTAL -> DonorPortalScreen(
                    existingProfile = myDonorProfile,
                    defaultName = userProfile?.fullName ?: "",
                    donationHistoryState = donationHistoryState,
                    isBusy = isBusy,
                    onBack = { subRoute = SubRoute.NONE },
                    onSaveDonorProfile = { name, phone, bg, cc, reg, city, dist, age, last, notes, avail, consent, share ->
                        viewModel.saveDonorProfile(
                            name, phone, bg, cc, reg, city, dist, age, last, notes, avail, consent, share,
                            strings.donorProfileSaved,
                        )
                    },
                    onLogDonation = { bg, fac, city, date, units, notes ->
                        viewModel.logDonation(bg, fac, city, date, units, notes, strings.saveButton)
                    },
                )
                SubRoute.NOTIFICATIONS -> NotificationsScreen(
                    notificationsState = notificationsState,
                    onBack = { subRoute = SubRoute.NONE },
                    onMarkRead = { viewModel.markNotificationRead(it) },
                    onMarkAllRead = { viewModel.markAllNotificationsRead(it) },
                )
                SubRoute.ADMIN -> AdminScreen(
                    usersState = adminUsersState,
                    donorsState = adminDonorsState,
                    hospitalsState = adminHospitalsState,
                    requestsState = adminRequestsState,
                    reportsState = adminReportsState,
                    auditLogsState = adminAuditLogsState,
                    locationsState = customLocationsState,
                    onBack = { subRoute = SubRoute.NONE },
                    onUpdateRequestStatus = { req, status, activeMatch ->
                        viewModel.adminUpdateRequestStatus(req, status, activeMatch, strings.statusLabel(status))
                    },
                    onSetDonorVerified = { donorUid, verified ->
                        viewModel.adminSetDonorVerified(donorUid, verified, if (verified) strings.verifiedBadge else strings.unverifiedBadge)
                    },
                    onUpdateHospitalStatus = { h, status, active ->
                        viewModel.adminUpdateHospitalStatus(h, status, active, status)
                    },
                    onResolveReport = { rep, status ->
                        viewModel.adminResolveReport(rep, status, status)
                    },
                    onAddLocation = { cc, level, parent, so, en ->
                        viewModel.adminAddLocation(cc, level, parent, so, en, strings.saveButton)
                    },
                )
                SubRoute.NONE -> when (selectedTab) {
                    0 -> HomeScreen(
                        activeDonorsCount = donorDirList.size,
                        activeRequests = activeRequests,
                        verifiedHospitalsCount = verifiedHospList.size,
                        myDonationsCount = donationsList.size,
                        unreadNotifications = notificationsList.count { !it.read },
                        isAdmin = isAdmin,
                        onOpenNotifications = { subRoute = SubRoute.NOTIFICATIONS },
                        onOpenFindBlood = { selectedTab = 1 },
                        onOpenNewRequest = {
                            newRequestPrefill = "O+"
                            selectedTab = 2
                        },
                        onOpenDonorPortal = { subRoute = SubRoute.DONOR_PORTAL },
                        onOpenHospitals = { selectedTab = 3 },
                        onOpenAdmin = { subRoute = SubRoute.ADMIN },
                        onViewAllRequests = { selectedTab = 2 },
                    )
                    1 -> FindBloodScreen(
                        donorDirectoryState = donorDirectoryState,
                        onRequestBloodForGroup = { bg ->
                            newRequestPrefill = bg
                            selectedTab = 2
                        },
                    )
                    2 -> RequestsScreen(
                        currentUserId = currentUserId,
                        myRequestsState = myRequestsState,
                        activeRequestsState = activeRequestsState,
                        myResponsesState = myResponsesState,
                        incomingResponsesState = incomingResponsesState,
                        myDonorProfile = myDonorProfile,
                        openNewRequestSignal = newRequestPrefill,
                        onConsumeNewRequestSignal = { newRequestPrefill = null },
                        isBusy = isBusy,
                        onSubmitRequest = { pName, bg, units, fac, cc, reg, city, dist, phone, urg, date, info, onDone ->
                            viewModel.submitBloodRequest(
                                pName, bg, units, fac, cc, reg, city, dist, phone, urg, date, info,
                                successMsg = strings.requestSubmittedSuccess,
                                onDone = onDone,
                            )
                        },
                        onCancelRequest = { viewModel.cancelRequest(it, strings.statusCancelled) },
                        onMarkFulfilled = { viewModel.markFulfilled(it, strings.statusFulfilled) },
                        onRespondToRequest = { req, accept, msg, share ->
                            viewModel.respondToRequest(
                                req,
                                donorDisplayName = myDonorProfile?.displayName ?: userProfile?.fullName ?: "Donor",
                                donorBloodGroup = myDonorProfile?.bloodGroup ?: req.bloodGroup,
                                accept = accept,
                                message = msg,
                                consentShareContact = share,
                                successMsg = if (accept) strings.acceptRequestAction else strings.declineRequestAction,
                            )
                        },
                        onReportRequest = { reqId, reason, desc ->
                            viewModel.submitReport("blood_request", reqId, reason, desc, strings.reportSubmittedSuccess)
                        },
                    )
                    3 -> HospitalsScreen(
                        verifiedHospitalsState = verifiedHospitalsState,
                        myHospitalsState = myHospitalsState,
                        isBusy = isBusy,
                        onRegisterHospital = { name, reg, person, phone, email, cc, regId, city, dist, addr, onDone ->
                            viewModel.registerHospital(
                                name, reg, person, phone, email, cc, regId, city, dist, addr,
                                strings.hospitalSavedSuccess,
                                onDone,
                            )
                        },
                    )
                    else -> ProfileScreen(
                        userProfile = userProfile,
                        userEmail = userEmail,
                        isAdmin = isAdmin,
                        currentLanguage = language,
                        darkModeEnabled = darkMode,
                        onSelectLanguage = { newLang ->
                            onSelectLanguage(newLang)
                            if (userProfile != null) {
                                viewModel.saveUserProfile(
                                    userProfile.fullName, userProfile.phone, userProfile.accountType,
                                    newLang.code, userProfile.countryCode, userProfile.regionId,
                                    userProfile.cityId, userProfile.districtId, userProfile.showDisplayName,
                                    strings.profileUpdated,
                                )
                            }
                        },
                        onToggleDarkMode = onToggleDarkMode,
                        onOpenDonorPortal = { subRoute = SubRoute.DONOR_PORTAL },
                        onOpenAdminPanel = { subRoute = SubRoute.ADMIN },
                        onSaveProfile = { name, phone, role, cc, reg, city, dist, show ->
                            viewModel.saveUserProfile(name, phone, role, language.code, cc, reg, city, dist, show, strings.profileUpdated)
                        },
                        onRequestDeletion = {
                            viewModel.requestAccountDeletion(strings.deleteAccountRequest)
                        },
                        onSignOut = {
                            signOutUser(credentialManager, scope)
                        },
                    )
                }
            }
        }
    }
}
