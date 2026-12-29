package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AdminUser
import com.example.data.model.AppNotification
import com.example.data.model.AuditLog
import com.example.data.model.BloodRequest
import com.example.data.model.DonationRecord
import com.example.data.model.DonorDirectoryEntry
import com.example.data.model.DonorProfile
import com.example.data.model.DonorResponse
import com.example.data.model.Hospital
import com.example.data.model.LocationCatalog
import com.example.data.model.LocationEntry
import com.example.data.model.ReportItem
import com.example.data.model.UserProfile
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val BOOTSTRAPPED_ADMIN_EMAIL = "cabdiqaadirm826@gmail.com"

class DhiigHelRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun currentEmail(): String = auth.currentUser?.email ?: ""

    private fun <T> Flow<T>.logAndRethrow(op: OperationType, path: String, expectedUid: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val ex = firestoreError ?: (error as? Exception)
            if (ex != null && auth.currentUser?.uid == expectedUid) {
                handleFirestoreError(ex, op, path)
            }
            throw error
        }

    // -------------------------------------------------------------------------
    // User Profile & Bootstrap
    // -------------------------------------------------------------------------
    suspend fun ensureUserProfileExists(preferredLanguage: String = "so"): Result<Unit> {
        var path = "users/unknown"
        return try {
            val user = auth.currentUser ?: error("Not signed in")
            val uid = user.uid
            val ref = db.collection("users").document(uid)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeName = (user.displayName ?: "DHIIG HEL User").trim().take(120).ifBlank { "DHIIG HEL User" }
                val payload = mapOf(
                    "userId" to uid,
                    "fullName" to safeName,
                    "email" to (user.email ?: "").take(160),
                    "accountType" to "patient",
                    "preferredLanguage" to if (preferredLanguage in listOf("so", "en")) preferredLanguage else "so",
                    "countryCode" to "SO",
                    "regionId" to "benadir",
                    "cityId" to "mogadishu",
                    "accountStatus" to "active",
                    "showDisplayName" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != "" }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { it.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.GET, "users/$uid", uid)

    fun observeIsAdmin(uid: String): Flow<Boolean> {
        val emailVerified = auth.currentUser?.isEmailVerified == true
        val emailMatches = auth.currentUser?.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
        return db.collection("admin_users").document(uid)
            .snapshots()
            .map { snap ->
                val adminDoc = snap.toObject(AdminUser::class.java, ServerTimestampBehavior.ESTIMATE)
                (emailMatches && emailVerified) || (adminDoc?.active == true)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emailMatches && emailVerified)
            }
    }

    suspend fun updateUserProfile(
        fullName: String,
        phone: String,
        accountType: String,
        preferredLanguage: String,
        countryCode: String,
        regionId: String,
        cityId: String,
        districtId: String,
        showDisplayName: Boolean,
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val cleanName = fullName.trim()
            require(cleanName.length in 2..120) { "Name must be 2–120 characters" }
            val safeRole = if (accountType in listOf("donor", "patient", "hospital")) accountType else "patient"
            val ref = db.collection("users").document(uid)
            path = ref.path
            val payload = mutableMapOf<String, Any>(
                "fullName" to cleanName,
                "accountType" to safeRole,
                "preferredLanguage" to if (preferredLanguage in listOf("so", "en")) preferredLanguage else "so",
                "countryCode" to countryCode,
                "regionId" to regionId,
                "cityId" to cityId,
                "showDisplayName" to showDisplayName,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (phone.trim().isNotEmpty()) payload["phone"] = phone.trim().take(32)
            if (districtId.isNotEmpty()) payload["districtId"] = districtId.take(80)
            ref.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun requestAccountDeletion(): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "accountStatus" to "deletion_requested",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Donor Profile & Privacy-Safe Directory
    // -------------------------------------------------------------------------
    fun observeMyDonorProfile(uid: String): Flow<DonorProfile?> =
        db.collection("donor_profiles").document(uid)
            .snapshots()
            .map { it.toObject(DonorProfile::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.GET, "donor_profiles/$uid", uid)

    fun observePublicDonorDirectory(uid: String): Flow<List<DonorDirectoryEntry>> =
        db.collection("donor_directory")
            .whereEqualTo("consentActive", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(DonorDirectoryEntry::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareByDescending<DonorDirectoryEntry> { it.verified }
                            .thenByDescending { it.availabilityStatus == "available" }
                            .thenByDescending { it.updatedAt ?: Timestamp(0, 0) }
                    )
            }
            .logAndRethrow(OperationType.LIST, "donor_directory", uid)

    suspend fun saveDonorProfile(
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
    ): Result<Unit> {
        var path = "donor_profiles/unknown"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim()
            require(cleanName.length in 2..100) { "Display name must be 2–100 characters" }
            if (ageYears != null) require(ageYears in 16..75) { "Age must be between 16 and 75" }
            val profileRef = db.collection("donor_profiles").document(uid)
            val dirRef = db.collection("donor_directory").document(uid)
            path = profileRef.path

            val existing = profileRef.get().await()
            val safeAvail = if (availabilityStatus in listOf("available", "busy", "temporarily_unavailable")) availabilityStatus else "available"
            val batch = db.batch()

            if (!existing.exists()) {
                val createMap = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "bloodGroup" to bloodGroup,
                    "countryCode" to countryCode,
                    "regionId" to regionId,
                    "cityId" to cityId,
                    "availabilityStatus" to safeAvail,
                    "consentActive" to consentActive,
                    "shareContactAfterAccept" to shareContactAfterAccept,
                    "verified" to false,
                    "totalDonations" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (phone.trim().isNotEmpty()) createMap["phone"] = phone.trim().take(32)
                if (currentEmail().isNotEmpty()) createMap["email"] = currentEmail().take(160)
                if (districtId.isNotEmpty()) createMap["districtId"] = districtId.take(80)
                if (ageYears != null) createMap["ageYears"] = ageYears.toLong()
                if (lastDonationDate.trim().isNotEmpty()) createMap["lastDonationDate"] = lastDonationDate.trim().take(20)
                if (eligibilityNotes.trim().isNotEmpty()) createMap["eligibilityNotes"] = eligibilityNotes.trim().take(500)
                batch.set(profileRef, createMap)
            } else {
                val updateMap = mutableMapOf<String, Any>(
                    "displayName" to cleanName,
                    "bloodGroup" to bloodGroup,
                    "countryCode" to countryCode,
                    "regionId" to regionId,
                    "cityId" to cityId,
                    "availabilityStatus" to safeAvail,
                    "consentActive" to consentActive,
                    "shareContactAfterAccept" to shareContactAfterAccept,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (phone.trim().isNotEmpty()) updateMap["phone"] = phone.trim().take(32)
                if (districtId.isNotEmpty()) updateMap["districtId"] = districtId.take(80)
                if (ageYears != null) updateMap["ageYears"] = ageYears.toLong()
                if (lastDonationDate.trim().isNotEmpty()) updateMap["lastDonationDate"] = lastDonationDate.trim().take(20)
                if (eligibilityNotes.trim().isNotEmpty()) updateMap["eligibilityNotes"] = eligibilityNotes.trim().take(500)
                batch.update(profileRef, updateMap)
            }

            val dirExists = dirRef.get().await().exists()
            if (!dirExists) {
                val dirCreate = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "bloodGroup" to bloodGroup,
                    "countryCode" to countryCode,
                    "regionId" to regionId,
                    "cityId" to cityId,
                    "availabilityStatus" to safeAvail,
                    "verified" to false,
                    "consentActive" to consentActive,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (districtId.isNotEmpty()) dirCreate["districtId"] = districtId.take(80)
                batch.set(dirRef, dirCreate)
            } else {
                val dirUpdate = mutableMapOf<String, Any>(
                    "displayName" to cleanName,
                    "bloodGroup" to bloodGroup,
                    "countryCode" to countryCode,
                    "regionId" to regionId,
                    "cityId" to cityId,
                    "availabilityStatus" to safeAvail,
                    "consentActive" to consentActive,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (districtId.isNotEmpty()) dirUpdate["districtId"] = districtId.take(80)
                batch.update(dirRef, dirUpdate)
            }

            // Update account type to donor
            batch.update(
                db.collection("users").document(uid),
                mapOf("accountType" to "donor", "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
            createSelfNotification(
                uid = uid,
                type = "security_alert",
                titleSo = "Xogta deeq-bixiyaha waa la keydiyay",
                titleEn = "Donor profile saved",
                bodySo = "Nooca dhiiggaaga ($bloodGroup) waa la cusbooneysiiyay. Fadlan sug xaqiijin.",
                bodyEn = "Your blood group ($bloodGroup) profile is updated. Verification may follow.",
                relatedId = uid,
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Donation History
    // -------------------------------------------------------------------------
    fun observeDonationHistory(uid: String): Flow<List<DonationRecord>> =
        db.collection("users").document(uid).collection("donation_history")
            .snapshots()
            .map { snap ->
                snap.toObjects(DonationRecord::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.donationDate }
            }
            .logAndRethrow(OperationType.LIST, "users/$uid/donation_history", uid)

    suspend fun logDonation(
        bloodGroup: String,
        facilityName: String,
        cityName: String,
        donationDate: String,
        unitsDonated: Long,
        notes: String,
    ): Result<Unit> {
        var path = "users/unknown/donation_history"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("donation_history").document()
            path = ref.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "bloodGroup" to bloodGroup,
                "facilityName" to facilityName.trim().take(160),
                "cityName" to cityName.trim().take(80),
                "donationDate" to donationDate.trim().take(30),
                "unitsDonated" to unitsDonated.coerceIn(1L, 5L),
                "verified" to false,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            if (notes.trim().isNotEmpty()) payload["notes"] = notes.trim().take(500)
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Blood Requests & Private Contact Isolation
    // -------------------------------------------------------------------------
    fun observeMyRequests(uid: String): Flow<List<BloodRequest>> =
        db.collection("blood_requests")
            .whereEqualTo("requesterUserId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(BloodRequest::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logAndRethrow(OperationType.LIST, "blood_requests", uid)

    fun observeActiveEmergencyRequests(uid: String): Flow<List<BloodRequest>> =
        db.collection("blood_requests")
            .whereEqualTo("activeMatch", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(BloodRequest::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareBy<BloodRequest> {
                            when (it.urgencyLevel) {
                                "critical" -> 0
                                "urgent" -> 1
                                else -> 2
                            }
                        }.thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                    )
            }
            .logAndRethrow(OperationType.LIST, "blood_requests", uid)

    suspend fun submitBloodRequest(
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
    ): Result<String> {
        var path = "blood_requests"
        return try {
            val uid = requireUserId()
            val cleanPatient = patientDisplayName.trim()
            val cleanFacility = facilityName.trim()
            val cleanPhone = contactPhone.trim()
            require(cleanPatient.length in 2..120) { "Patient name required" }
            require(cleanFacility.length in 2..160) { "Facility name required" }
            require(cleanPhone.length in 6..32) { "Valid phone number required" }

            val reqRef = db.collection("blood_requests").document()
            val contactRef = reqRef.collection("private").document("contact")
            path = reqRef.path

            val safeUrgency = if (urgencyLevel in listOf("critical", "urgent", "normal")) urgencyLevel else "urgent"
            val reqPayload = mutableMapOf<String, Any>(
                "requesterUserId" to uid,
                "patientDisplayName" to cleanPatient,
                "bloodGroup" to bloodGroup,
                "unitsRequired" to unitsRequired.coerceIn(1L, 20L),
                "facilityName" to cleanFacility,
                "countryCode" to countryCode,
                "regionId" to regionId,
                "cityId" to cityId,
                "contactHint" to LocationCatalog.maskPhone(cleanPhone),
                "urgencyLevel" to safeUrgency,
                "requiredDate" to requiredDate.trim().take(30),
                "status" to "submitted",
                "activeMatch" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (hospitalId.isNotBlank()) reqPayload["hospitalId"] = hospitalId.take(128)
            if (districtId.isNotBlank()) reqPayload["districtId"] = districtId.take(80)
            if (additionalInfo.trim().isNotEmpty()) reqPayload["additionalInfo"] = additionalInfo.trim().take(1500)

            val contactPayload = mapOf(
                "requesterUserId" to uid,
                "contactPhone" to cleanPhone,
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            val batch = db.batch()
            batch.set(reqRef, reqPayload)
            batch.set(contactRef, contactPayload)
            batch.commit().await()

            createSelfNotification(
                uid = uid,
                type = "request_status_update",
                titleSo = "Codsigaaga dhiigga waa la diray",
                titleEn = "Blood request submitted",
                bodySo = "Codsi $bloodGroup ($cleanFacility) wuxuu sugayaa dib-u-eegis.",
                bodyEn = "Request for $bloodGroup ($cleanFacility) is awaiting review.",
                relatedId = reqRef.id,
            )
            Result.success(reqRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelBloodRequest(requestId: String): Result<Unit> {
        var path = "blood_requests/$requestId"
        return try {
            requireUserId()
            db.collection("blood_requests").document(requestId).update(
                mapOf(
                    "status" to "cancelled",
                    "activeMatch" to false,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markBloodRequestFulfilled(requestId: String): Result<Unit> {
        var path = "blood_requests/$requestId"
        return try {
            requireUserId()
            db.collection("blood_requests").document(requestId).update(
                mapOf(
                    "status" to "fulfilled",
                    "activeMatch" to false,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Donor Responses
    // -------------------------------------------------------------------------
    fun observeMyResponses(uid: String): Flow<List<DonorResponse>> =
        db.collection("donor_responses")
            .whereEqualTo("donorUserId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(DonorResponse::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logAndRethrow(OperationType.LIST, "donor_responses", uid)

    fun observeResponsesForMyRequests(uid: String): Flow<List<DonorResponse>> =
        db.collection("donor_responses")
            .whereEqualTo("requesterUserId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(DonorResponse::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logAndRethrow(OperationType.LIST, "donor_responses", uid)

    suspend fun respondToBloodRequest(
        request: BloodRequest,
        donorDisplayName: String,
        donorBloodGroup: String,
        accept: Boolean,
        message: String,
        consentShareContact: Boolean,
    ): Result<Unit> {
        var path = "donor_responses"
        return try {
            val uid = requireUserId()
            val responseId = "${request.id}_$uid"
            val ref = db.collection("donor_responses").document(responseId)
            path = ref.path
            val status = if (accept) "accepted" else "declined"
            val exists = ref.get().await().exists()
            if (!exists) {
                val payload = mutableMapOf<String, Any>(
                    "requestId" to request.id,
                    "requesterUserId" to request.requesterUserId,
                    "donorUserId" to uid,
                    "donorDisplayName" to donorDisplayName.trim().take(100).ifBlank { "Donor" },
                    "bloodGroup" to donorBloodGroup,
                    "responseStatus" to status,
                    "consentShareContact" to (accept && consentShareContact),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (message.trim().isNotEmpty()) payload["message"] = message.trim().take(500)
                ref.set(payload).await()
            } else {
                val update = mutableMapOf<String, Any>(
                    "responseStatus" to status,
                    "consentShareContact" to (accept && consentShareContact),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (message.trim().isNotEmpty()) update["message"] = message.trim().take(500)
                ref.update(update).await()
            }

            if (accept && request.status in listOf("approved", "matching_donors_notified")) {
                db.collection("blood_requests").document(request.id).update(
                    mapOf("status" to "donor_responded", "updatedAt" to FieldValue.serverTimestamp())
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Hospitals
    // -------------------------------------------------------------------------
    fun observeVerifiedHospitals(uid: String): Flow<List<Hospital>> =
        db.collection("hospitals")
            .whereEqualTo("verificationStatus", "verified")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(Hospital::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.name.lowercase() }
            }
            .logAndRethrow(OperationType.LIST, "hospitals", uid)

    fun observeMyHospitals(uid: String): Flow<List<Hospital>> =
        db.collection("hospitals")
            .whereEqualTo("ownerUserId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Hospital::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logAndRethrow(OperationType.LIST, "hospitals", uid)

    suspend fun registerHospital(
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
    ): Result<Unit> {
        var path = "hospitals"
        return try {
            val uid = requireUserId()
            val ref = db.collection("hospitals").document()
            path = ref.path
            val payload = mutableMapOf<String, Any>(
                "ownerUserId" to uid,
                "name" to name.trim().take(160),
                "contactPerson" to contactPerson.trim().take(120),
                "phone" to phone.trim().take(32),
                "countryCode" to countryCode,
                "regionId" to regionId,
                "cityId" to cityId,
                "address" to address.trim().take(240),
                "verificationStatus" to "pending",
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (registrationNumber.trim().isNotEmpty()) payload["registrationNumber"] = registrationNumber.trim().take(80)
            if (email.trim().isNotEmpty()) payload["email"] = email.trim().take(160)
            if (districtId.isNotEmpty()) payload["districtId"] = districtId.take(80)
            ref.set(payload).await()
            createSelfNotification(
                uid = uid,
                type = "hospital_verification",
                titleSo = "Isbitaalka waa la diiwaangeliyay",
                titleEn = "Hospital submitted",
                bodySo = "${name.trim()} wuxuu sugayaa xaqiijinta maamulka.",
                bodyEn = "${name.trim()} is awaiting admin verification.",
                relatedId = ref.id,
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Notifications
    // -------------------------------------------------------------------------
    fun observeNotifications(uid: String): Flow<List<AppNotification>> =
        db.collection("users").document(uid).collection("notifications")
            .snapshots()
            .map { snap ->
                snap.toObjects(AppNotification::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logAndRethrow(OperationType.LIST, "users/$uid/notifications", uid)

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        var path = "users/unknown/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("notifications").document(notificationId)
            path = ref.path
            ref.update(mapOf("read" to true)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun createSelfNotification(
        uid: String,
        type: String,
        titleSo: String,
        titleEn: String,
        bodySo: String,
        bodyEn: String,
        relatedId: String,
    ) {
        try {
            db.collection("users").document(uid).collection("notifications").document().set(
                mapOf(
                    "userId" to uid,
                    "type" to type,
                    "titleSo" to titleSo.take(140),
                    "titleEn" to titleEn.take(140),
                    "bodySo" to bodySo.take(400),
                    "bodyEn" to bodyEn.take(400),
                    "relatedId" to relatedId.take(128),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } catch (_: Exception) {
            // Non-blocking notification failure
        }
    }

    // -------------------------------------------------------------------------
    // Reports
    // -------------------------------------------------------------------------
    suspend fun submitReport(
        targetType: String,
        targetId: String,
        reason: String,
        description: String,
    ): Result<Unit> {
        var path = "reports"
        return try {
            val uid = requireUserId()
            val ref = db.collection("reports").document()
            path = ref.path
            ref.set(
                mapOf(
                    "reporterUserId" to uid,
                    "targetType" to targetType,
                    "targetId" to targetId.take(128),
                    "reason" to reason.trim().take(100),
                    "description" to description.trim().take(1500),
                    "status" to "open",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Locations (Custom Admin-Managed)
    // -------------------------------------------------------------------------
    fun observeCustomLocations(uid: String): Flow<List<LocationEntry>> =
        db.collection("locations")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snap -> snap.toObjects(LocationEntry::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.LIST, "locations", uid)

    // -------------------------------------------------------------------------
    // Admin Oversight Streams & Mutations
    // -------------------------------------------------------------------------
    fun observeAllUsersAdmin(uid: String): Flow<List<UserProfile>> =
        db.collection("users")
            .snapshots()
            .map { snap -> snap.toObjects(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.LIST, "users", uid)

    fun observeAllDonorsAdmin(uid: String): Flow<List<DonorProfile>> =
        db.collection("donor_profiles")
            .snapshots()
            .map { snap -> snap.toObjects(DonorProfile::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.LIST, "donor_profiles", uid)

    fun observeAllHospitalsAdmin(uid: String): Flow<List<Hospital>> =
        db.collection("hospitals")
            .snapshots()
            .map { snap ->
                snap.toObjects(Hospital::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logAndRethrow(OperationType.LIST, "hospitals", uid)

    fun observeAllRequestsAdmin(uid: String): Flow<List<BloodRequest>> =
        db.collection("blood_requests")
            .snapshots()
            .map { snap ->
                snap.toObjects(BloodRequest::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logAndRethrow(OperationType.LIST, "blood_requests", uid)

    fun observeAllReportsAdmin(uid: String): Flow<List<ReportItem>> =
        db.collection("reports")
            .snapshots()
            .map { snap ->
                snap.toObjects(ReportItem::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logAndRethrow(OperationType.LIST, "reports", uid)

    fun observeAuditLogsAdmin(uid: String): Flow<List<AuditLog>> =
        db.collection("audit_logs")
            .limit(100)
            .snapshots()
            .map { snap ->
                snap.toObjects(AuditLog::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logAndRethrow(OperationType.LIST, "audit_logs", uid)

    private suspend fun writeAuditLog(action: String, entityType: String, entityId: String, summary: String) {
        val uid = requireUserId()
        db.collection("audit_logs").document().set(
            mutableMapOf<String, Any>(
                "actorUserId" to uid,
                "action" to action.take(80),
                "entityType" to entityType.take(60),
                "entityId" to entityId.take(128),
                "summary" to summary.take(400),
                "createdAt" to FieldValue.serverTimestamp(),
            ).apply {
                if (currentEmail().isNotEmpty()) put("actorEmail", currentEmail().take(160))
            }
        ).await()
    }

    suspend fun adminUpdateRequestStatus(request: BloodRequest, newStatus: String, activeMatch: Boolean): Result<Unit> {
        val path = "blood_requests/${request.id}"
        return try {
            requireUserId()
            db.collection("blood_requests").document(request.id).update(
                mapOf(
                    "status" to newStatus,
                    "activeMatch" to activeMatch,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            writeAuditLog("update_request_status", "blood_request", request.id, "Status -> $newStatus (${request.bloodGroup})")
            try {
                db.collection("users").document(request.requesterUserId).collection("notifications").document().set(
                    mapOf(
                        "userId" to request.requesterUserId,
                        "type" to when (newStatus) {
                            "approved" -> "request_approved"
                            "rejected" -> "request_rejected"
                            else -> "request_status_update"
                        },
                        "titleSo" to "Xaaladda codsigaaga way isbeddeshay",
                        "titleEn" to "Request status updated",
                        "bodySo" to "Codsigaaga ${request.bloodGroup} hadda waa: $newStatus",
                        "bodyEn" to "Your ${request.bloodGroup} request is now: $newStatus",
                        "relatedId" to request.id,
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } catch (_: Exception) { }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSetDonorVerified(donorUserId: String, verified: Boolean): Result<Unit> {
        val path = "donor_profiles/$donorUserId"
        return try {
            requireUserId()
            val batch = db.batch()
            batch.update(
                db.collection("donor_profiles").document(donorUserId),
                mapOf("verified" to verified, "updatedAt" to FieldValue.serverTimestamp())
            )
            val dirRef = db.collection("donor_directory").document(donorUserId)
            if (dirRef.get().await().exists()) {
                batch.update(dirRef, mapOf("verified" to verified, "updatedAt" to FieldValue.serverTimestamp()))
            }
            batch.commit().await()
            writeAuditLog("verify_donor", "donor_profile", donorUserId, "Donor verified=$verified")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateHospitalVerification(hospital: Hospital, newStatus: String, active: Boolean): Result<Unit> {
        val path = "hospitals/${hospital.id}"
        return try {
            requireUserId()
            db.collection("hospitals").document(hospital.id).update(
                mapOf(
                    "verificationStatus" to newStatus,
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            writeAuditLog("verify_hospital", "hospital", hospital.id, "${hospital.name} -> $newStatus (active=$active)")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminResolveReport(report: ReportItem, status: String): Result<Unit> {
        val path = "reports/${report.id}"
        return try {
            requireUserId()
            db.collection("reports").document(report.id).update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            writeAuditLog("resolve_report", "report", report.id, "Report -> $status")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminAddLocation(
        countryCode: String,
        level: String,
        parentId: String,
        nameSo: String,
        nameEn: String,
    ): Result<Unit> {
        var path = "locations"
        return try {
            requireUserId()
            val ref = db.collection("locations").document()
            path = ref.path
            val payload = mutableMapOf<String, Any>(
                "countryCode" to countryCode,
                "level" to level,
                "nameSo" to nameSo.trim().take(100),
                "nameEn" to nameEn.trim().take(100),
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (parentId.isNotBlank()) payload["parentId"] = parentId.take(128)
            ref.set(payload).await()
            writeAuditLog("add_location", "location", ref.id, "Added $level: ${nameEn.trim()} ($countryCode)")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
