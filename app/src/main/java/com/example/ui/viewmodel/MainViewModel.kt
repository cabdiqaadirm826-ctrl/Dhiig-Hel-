package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AppNotification
import com.example.data.model.AuditLog
import com.example.data.model.BloodRequest
import com.example.data.model.DonationRecord
import com.example.data.model.DonorDirectoryEntry
import com.example.data.model.DonorProfile
import com.example.data.model.DonorResponse
import com.example.data.model.Hospital
import com.example.data.model.LocationEntry
import com.example.data.model.ReportItem
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.DhiigHelRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: DhiigHelRepository,
    val currentUserId: String,
    initialLanguageCode: String,
) : ViewModel() {

    private companion object {
        const val TAG = "DhiigHelVM"
        const val STOP_TIMEOUT_MS = 5000L
    }

    private fun <T> Flow<T>.asUiState(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val isAdmin: StateFlow<Boolean> = repository.observeIsAdmin(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val userProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).asUiState("user_profile")

    val myDonorProfile: StateFlow<UiState<DonorProfile?>> =
        repository.observeMyDonorProfile(currentUserId).asUiState("donor_profile")

    val donorDirectory: StateFlow<UiState<List<DonorDirectoryEntry>>> =
        repository.observePublicDonorDirectory(currentUserId).asUiState("donor_directory")

    val myRequests: StateFlow<UiState<List<BloodRequest>>> =
        repository.observeMyRequests(currentUserId).asUiState("my_requests")

    val activeEmergencyRequests: StateFlow<UiState<List<BloodRequest>>> =
        repository.observeActiveEmergencyRequests(currentUserId).asUiState("active_requests")

    val myResponses: StateFlow<UiState<List<DonorResponse>>> =
        repository.observeMyResponses(currentUserId).asUiState("my_responses")

    val incomingResponses: StateFlow<UiState<List<DonorResponse>>> =
        repository.observeResponsesForMyRequests(currentUserId).asUiState("incoming_responses")

    val donationHistory: StateFlow<UiState<List<DonationRecord>>> =
        repository.observeDonationHistory(currentUserId).asUiState("donation_history")

    val verifiedHospitals: StateFlow<UiState<List<Hospital>>> =
        repository.observeVerifiedHospitals(currentUserId).asUiState("verified_hospitals")

    val myHospitals: StateFlow<UiState<List<Hospital>>> =
        repository.observeMyHospitals(currentUserId).asUiState("my_hospitals")

    val notifications: StateFlow<UiState<List<AppNotification>>> =
        repository.observeNotifications(currentUserId).asUiState("notifications")

    val customLocations: StateFlow<UiState<List<LocationEntry>>> =
        repository.observeCustomLocations(currentUserId).asUiState("locations")

    // Admin streams (active only when isAdmin == true)
    val adminUsers: StateFlow<UiState<List<UserProfile>>> = isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllUsersAdmin(currentUserId) else flowOf(emptyList())
        }.asUiState("admin_users")

    val adminDonors: StateFlow<UiState<List<DonorProfile>>> = isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllDonorsAdmin(currentUserId) else flowOf(emptyList())
        }.asUiState("admin_donors")

    val adminHospitals: StateFlow<UiState<List<Hospital>>> = isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllHospitalsAdmin(currentUserId) else flowOf(emptyList())
        }.asUiState("admin_hospitals")

    val adminRequests: StateFlow<UiState<List<BloodRequest>>> = isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllRequestsAdmin(currentUserId) else flowOf(emptyList())
        }.asUiState("admin_requests")

    val adminReports: StateFlow<UiState<List<ReportItem>>> = isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllReportsAdmin(currentUserId) else flowOf(emptyList())
        }.asUiState("admin_reports")

    val adminAuditLogs: StateFlow<UiState<List<AuditLog>>> = isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAuditLogsAdmin(currentUserId) else flowOf(emptyList())
        }.asUiState("admin_audit_logs")

    init {
        viewModelScope.launch {
            repository.ensureUserProfileExists(initialLanguageCode)
        }
    }

    fun clearFeedback() {
        _actionMessage.value = null
        _actionError.value = null
    }

    private fun runMutation(successMessage: String? = null, onSuccess: () -> Unit = {}, block: suspend () -> Result<*>) {
        viewModelScope.launch {
            _isBusy.value = true
            _actionError.value = null
            val result = block()
            _isBusy.value = false
            result.onSuccess {
                if (successMessage != null) _actionMessage.value = successMessage
                onSuccess()
            }.onFailure { err ->
                _actionError.value = err.localizedMessage ?: "Operation failed"
            }
        }
    }

    fun saveUserProfile(
        fullName: String,
        phone: String,
        accountType: String,
        preferredLanguage: String,
        countryCode: String,
        regionId: String,
        cityId: String,
        districtId: String,
        showDisplayName: Boolean,
        successMsg: String,
    ) = runMutation(successMsg) {
        repository.updateUserProfile(
            fullName, phone, accountType, preferredLanguage,
            countryCode, regionId, cityId, districtId, showDisplayName
        )
    }

    fun requestAccountDeletion(successMsg: String) = runMutation(successMsg) {
        repository.requestAccountDeletion()
    }

    fun saveDonorProfile(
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
        successMsg: String,
        onDone: () -> Unit = {},
    ) = runMutation(successMsg, onDone) {
        repository.saveDonorProfile(
            displayName, phone, bloodGroup, countryCode, regionId, cityId, districtId,
            ageYears, lastDonationDate, eligibilityNotes, availabilityStatus,
            consentActive, shareContactAfterAccept
        )
    }

    fun logDonation(
        bloodGroup: String,
        facilityName: String,
        cityName: String,
        donationDate: String,
        unitsDonated: Long,
        notes: String,
        successMsg: String,
        onDone: () -> Unit = {},
    ) = runMutation(successMsg, onDone) {
        repository.logDonation(bloodGroup, facilityName, cityName, donationDate, unitsDonated, notes)
    }

    fun submitBloodRequest(
        patientDisplayName: String,
        bloodGroup: String,
        unitsRequired: Long,
        facilityName: String,
        countryCode: String,
        regionId: String,
        cityId: String,
        districtId: String,
        contactPhone: String,
        urgencyLevel: String,
        requiredDate: String,
        additionalInfo: String,
        hospitalId: String = "",
        successMsg: String,
        onDone: () -> Unit = {},
    ) = runMutation(successMsg, onDone) {
        repository.submitBloodRequest(
            patientDisplayName, bloodGroup, unitsRequired, facilityName,
            countryCode, regionId, cityId, districtId, contactPhone,
            urgencyLevel, requiredDate, additionalInfo, hospitalId
        )
    }

    fun cancelRequest(requestId: String, successMsg: String) = runMutation(successMsg) {
        repository.cancelBloodRequest(requestId)
    }

    fun markFulfilled(requestId: String, successMsg: String) = runMutation(successMsg) {
        repository.markBloodRequestFulfilled(requestId)
    }

    fun respondToRequest(
        request: BloodRequest,
        donorDisplayName: String,
        donorBloodGroup: String,
        accept: Boolean,
        message: String,
        consentShareContact: Boolean,
        successMsg: String,
    ) = runMutation(successMsg) {
        repository.respondToBloodRequest(
            request, donorDisplayName, donorBloodGroup, accept, message, consentShareContact
        )
    }

    fun registerHospital(
        name: String,
        registrationNumber: String,
        contactPerson: String,
        phone: String,
        email: String,
        countryCode: String,
        regionId: String,
        cityId: String,
        districtId: String,
        address: String,
        successMsg: String,
        onDone: () -> Unit = {},
    ) = runMutation(successMsg, onDone) {
        repository.registerHospital(
            name, registrationNumber, contactPerson, phone, email,
            countryCode, regionId, cityId, districtId, address
        )
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { repository.markNotificationRead(id) }
    }

    fun markAllNotificationsRead(list: List<AppNotification>) {
        viewModelScope.launch {
            list.filter { !it.read }.forEach { repository.markNotificationRead(it.id) }
        }
    }

    fun submitReport(targetType: String, targetId: String, reason: String, description: String, successMsg: String) =
        runMutation(successMsg) {
            repository.submitReport(targetType, targetId, reason, description)
        }

    // Admin mutations
    fun adminUpdateRequestStatus(request: BloodRequest, status: String, activeMatch: Boolean, successMsg: String) =
        runMutation(successMsg) {
            repository.adminUpdateRequestStatus(request, status, activeMatch)
        }

    fun adminSetDonorVerified(donorUserId: String, verified: Boolean, successMsg: String) =
        runMutation(successMsg) {
            repository.adminSetDonorVerified(donorUserId, verified)
        }

    fun adminUpdateHospitalStatus(hospital: Hospital, status: String, active: Boolean, successMsg: String) =
        runMutation(successMsg) {
            repository.adminUpdateHospitalVerification(hospital, status, active)
        }

    fun adminResolveReport(report: ReportItem, status: String, successMsg: String) =
        runMutation(successMsg) {
            repository.adminResolveReport(report, status)
        }

    fun adminAddLocation(countryCode: String, level: String, parentId: String, nameSo: String, nameEn: String, successMsg: String) =
        runMutation(successMsg) {
            repository.adminAddLocation(countryCode, level, parentId, nameSo, nameEn)
        }
}
