package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val accountType: String = "patient",
    val preferredLanguage: String = "so",
    val countryCode: String = "SO",
    val regionId: String = "benadir",
    val cityId: String = "mogadishu",
    val districtId: String = "",
    val accountStatus: String = "active",
    val showDisplayName: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AdminUser(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val adminLevel: String = "moderator",
    val active: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DonorProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val phone: String = "",
    val email: String = "",
    val bloodGroup: String = "O+",
    val countryCode: String = "SO",
    val regionId: String = "benadir",
    val cityId: String = "mogadishu",
    val districtId: String = "",
    val ageYears: Long? = null,
    val eligibilityNotes: String = "",
    val lastDonationDate: String = "",
    val availabilityStatus: String = "available",
    val consentActive: Boolean = false,
    val shareContactAfterAccept: Boolean = false,
    val verified: Boolean = false,
    val totalDonations: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DonorDirectoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val bloodGroup: String = "O+",
    val countryCode: String = "SO",
    val regionId: String = "benadir",
    val cityId: String = "mogadishu",
    val districtId: String = "",
    val availabilityStatus: String = "available",
    val verified: Boolean = false,
    val consentActive: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Hospital(
    @DocumentId val id: String = "",
    val ownerUserId: String = "",
    val name: String = "",
    val registrationNumber: String = "",
    val contactPerson: String = "",
    val phone: String = "",
    val email: String = "",
    val countryCode: String = "SO",
    val regionId: String = "benadir",
    val cityId: String = "mogadishu",
    val districtId: String = "",
    val address: String = "",
    val verificationStatus: String = "pending",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BloodRequest(
    @DocumentId val id: String = "",
    val requesterUserId: String = "",
    val hospitalId: String = "",
    val patientDisplayName: String = "",
    val bloodGroup: String = "O+",
    val unitsRequired: Long = 1L,
    val facilityName: String = "",
    val countryCode: String = "SO",
    val regionId: String = "benadir",
    val cityId: String = "mogadishu",
    val districtId: String = "",
    val contactHint: String = "",
    val urgencyLevel: String = "urgent",
    val requiredDate: String = "",
    val additionalInfo: String = "",
    val status: String = "submitted",
    val activeMatch: Boolean = false,
    val reviewNotes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DonorResponse(
    @DocumentId val id: String = "",
    val requestId: String = "",
    val requesterUserId: String = "",
    val donorUserId: String = "",
    val donorDisplayName: String = "",
    val bloodGroup: String = "O+",
    val responseStatus: String = "accepted",
    val message: String = "",
    val consentShareContact: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DonationRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bloodGroup: String = "O+",
    val facilityName: String = "",
    val cityName: String = "",
    val donationDate: String = "",
    val unitsDonated: Long = 1L,
    val verified: Boolean = false,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = "request_status_update",
    val titleSo: String = "",
    val titleEn: String = "",
    val bodySo: String = "",
    val bodyEn: String = "",
    val relatedId: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ReportItem(
    @DocumentId val id: String = "",
    val reporterUserId: String = "",
    val targetType: String = "blood_request",
    val targetId: String = "",
    val reason: String = "",
    val description: String = "",
    val status: String = "open",
    val adminNotes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorUserId: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LocationEntry(
    @DocumentId val id: String = "",
    val countryCode: String = "SO",
    val level: String = "district",
    val parentId: String = "",
    val nameSo: String = "",
    val nameEn: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
