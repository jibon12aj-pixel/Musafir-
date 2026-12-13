package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.model.ActivityLog
import com.example.model.Club
import com.example.model.Donation
import com.example.model.Expense
import com.example.model.GalleryPhoto
import com.example.model.HumanitarianActivity
import com.example.model.Membership
import com.example.model.MembershipPrivateDetails
import com.example.model.Notice
import com.example.model.Tour
import com.example.model.TourParticipant
import com.example.model.UserAccount
import com.example.model.UserRole
import com.example.model.calculateAgeFromIsoDob
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class MusafirRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        auth = Firebase.auth
    )

    private fun requireUser(): FirebaseUser {
        return auth.currentUser
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun requireUserId(): String = requireUser().uid

    private fun <T> Flow<T>.catchFirestore(operationType: OperationType, path: String, expectedUid: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
                handleFirestoreError(exceptionToLog, operationType, path)
            }
            throw error
        }

    // --- USERS & AUTH ---

    suspend fun ensureUserAccount(user: FirebaseUser, preferredLang: String): Result<UserAccount> {
        val docRef = db.collection("users").document(user.uid)
        return try {
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (existing != null) return Result.success(existing)
            }
            val isJibon = user.email.equals(SUPER_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
            val role = if (isJibon) UserRole.SUPER_ADMIN.value else UserRole.PUBLIC_VISITOR.value
            val status = if (isJibon) "approved" else "none"
            val payload = mapOf(
                "uid" to user.uid,
                "displayName" to (user.displayName?.takeIf { it.isNotBlank() } ?: user.email?.substringBefore("@") ?: "Musafir Rider"),
                "email" to (user.email ?: ""),
                "photoUrl" to (user.photoUrl?.toString() ?: ""),
                "role" to role,
                "primaryClubId" to "",
                "membershipStatus" to status,
                "languagePref" to preferredLang,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            val created = docRef.get().await().toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UserAccount(
                    id = user.uid,
                    uid = user.uid,
                    displayName = payload["displayName"] as String,
                    email = payload["email"] as String,
                    role = role,
                    membershipStatus = status,
                    languagePref = preferredLang
                )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeCurrentUser(uid: String): Flow<UserAccount?> = flow {
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { it.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catchFirestore(OperationType.GET, path, uid)
        )
    }

    fun observeAllUsersForSuperAdmin(): Flow<List<UserAccount>> = flow {
        val uid = auth.currentUser?.uid.orEmpty()
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase() }
                }
                .catchFirestore(OperationType.LIST, "users", uid)
        )
    }

    suspend fun updateLanguagePreference(languageCode: String): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        return try {
            docRef.update(
                mapOf(
                    "languagePref" to languageCode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- CLUBS (MULTI-CLUB SYSTEM) ---

    fun observeActiveClubs(): Flow<List<Club>> = flow {
        val uid = auth.currentUser?.uid.orEmpty()
        emitAll(
            db.collection("clubs")
                .whereEqualTo("isActive", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Club::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .catchFirestore(OperationType.LIST, "clubs", uid)
        )
    }

    fun observeAllClubsForSuperAdmin(): Flow<List<Club>> = flow {
        val uid = auth.currentUser?.uid.orEmpty()
        emitAll(
            db.collection("clubs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Club::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catchFirestore(OperationType.LIST, "clubs", uid)
        )
    }

    suspend fun createClub(
        clubId: String,
        name: String,
        nameBn: String,
        city: String,
        description: String,
        descriptionBn: String,
        adminUid: String,
        adminName: String,
        adminEmail: String
    ): Result<String> {
        val actor = requireUser()
        val safeId = clubId.ifBlank { "club_${UUID.randomUUID().toString().take(8)}" }
        val docRef = db.collection("clubs").document(safeId)
        return try {
            val batch = db.batch()
            batch.set(
                docRef,
                mapOf(
                    "name" to name.trim(),
                    "nameBn" to nameBn.trim(),
                    "city" to city.trim(),
                    "description" to description.trim(),
                    "descriptionBn" to descriptionBn.trim(),
                    "adminUid" to adminUid.trim(),
                    "adminName" to adminName.trim(),
                    "adminEmail" to adminEmail.trim(),
                    "memberCount" to 0L,
                    "isActive" to true,
                    "createdBy" to actor.uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            // Promote assigned admin user if different from Super Admin
            if (adminUid.isNotBlank() && adminUid != actor.uid) {
                val adminUserRef = db.collection("users").document(adminUid)
                batch.update(
                    adminUserRef,
                    mapOf(
                        "role" to UserRole.CLUB_ADMIN.value,
                        "primaryClubId" to safeId,
                        "membershipStatus" to "approved",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val logRef = db.collection("activity_logs").document()
            batch.set(
                logRef,
                buildLogMap(
                    actor = actor,
                    clubId = safeId,
                    clubAdminUid = adminUid.ifBlank { actor.uid },
                    actionType = "club_created",
                    targetCollection = "clubs",
                    targetId = safeId,
                    summary = "Created club: $name ($city)"
                )
            )
            batch.commit().await()
            Result.success(safeId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleClubActive(club: Club, active: Boolean): Result<Unit> {
        val actor = requireUser()
        val docRef = db.collection("clubs").document(club.id)
        return try {
            val batch = db.batch()
            batch.update(
                docRef,
                mapOf(
                    "isActive" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("activity_logs").document(),
                buildLogMap(
                    actor = actor,
                    clubId = club.id,
                    clubAdminUid = club.adminUid,
                    actionType = if (active) "club_activated" else "club_deactivated",
                    targetCollection = "clubs",
                    targetId = club.id,
                    summary = "${if (active) "Activated" else "Deactivated"} club: ${club.name}"
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- MEMBERSHIPS & PRIVACY-ISOLATED REGISTRATION ---

    fun observeApprovedMemberships(): Flow<List<Membership>> = flow {
        val uid = auth.currentUser?.uid.orEmpty()
        emitAll(
            db.collection("memberships")
                .whereEqualTo("status", "approved")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Membership::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.fullName.lowercase() }
                }
                .catchFirestore(OperationType.LIST, "memberships", uid)
        )
    }

    fun observeMyMemberships(uid: String): Flow<List<Membership>> = flow {
        emitAll(
            db.collection("memberships")
                .whereEqualTo("uid", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Membership::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catchFirestore(OperationType.LIST, "memberships", uid)
        )
    }

    fun observeClubAdminMemberships(adminUid: String): Flow<List<Membership>> = flow {
        emitAll(
            db.collection("memberships")
                .whereEqualTo("clubAdminUid", adminUid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Membership::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catchFirestore(OperationType.LIST, "memberships", adminUid)
        )
    }

    fun observeAllMembershipsForSuperAdmin(): Flow<List<Membership>> = flow {
        val uid = auth.currentUser?.uid.orEmpty()
        emitAll(
            db.collection("memberships")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Membership::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catchFirestore(OperationType.LIST, "memberships", uid)
        )
    }

    suspend fun getMembershipPrivateDetails(membershipId: String): Result<MembershipPrivateDetails?> {
        val docRef = db.collection("memberships").document(membershipId)
            .collection("private").document("details")
        return try {
            val snap = docRef.get().await()
            val details = snap.toObject(MembershipPrivateDetails::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(details)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun submitMemberRegistration(
        club: Club,
        fullName: String,
        profilePhotoUrl: String,
        dateOfBirth: String,
        gender: String,
        bloodGroup: String,
        presentAddress: String,
        permanentAddress: String,
        occupation: String,
        mobileNumber: String,
        whatsappNumber: String,
        email: String,
        facebookProfileLink: String,
        emergencyContactName: String,
        emergencyContactRelationship: String,
        emergencyContactPhone: String,
        bikeBrandModel: String,
        bikeCc: String,
        registrationNumber: String,
        bikePhotoUrl: String,
        privacyShowBloodGroup: Boolean,
        privacyShowBikeReg: Boolean,
        privacyShowContactToClub: Boolean
    ): Result<String> {
        val actor = requireUser()
        val membershipId = "${club.id}_${actor.uid}"
        val membershipRef = db.collection("memberships").document(membershipId)
        val privateRef = membershipRef.collection("private").document("details")
        val age = calculateAgeFromIsoDob(dateOfBirth).toLong()
        if (age < 12L || age > 120L) {
            return Result.failure(IllegalArgumentException("Invalid date of birth (age must be 12-120)"))
        }

        return try {
            val existingSnap = membershipRef.get().await()
            val batch = db.batch()
            if (existingSnap.exists()) {
                // Update existing profile fields while keeping approval state
                batch.update(
                    membershipRef,
                    mapOf(
                        "fullName" to fullName.trim(),
                        "profilePhotoUrl" to profilePhotoUrl.trim(),
                        "occupation" to occupation.trim(),
                        "bloodGroup" to if (privacyShowBloodGroup) bloodGroup.trim() else "",
                        "bikeBrandModel" to bikeBrandModel.trim(),
                        "bikeCc" to bikeCc.trim(),
                        "bikePhotoUrl" to bikePhotoUrl.trim(),
                        "bikeRegNumberPublic" to if (privacyShowBikeReg) registrationNumber.trim() else "",
                        "privacyShowBloodGroup" to privacyShowBloodGroup,
                        "privacyShowBikeReg" to privacyShowBikeReg,
                        "privacyShowContactToClub" to privacyShowContactToClub,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    privateRef,
                    mapOf(
                        "dateOfBirth" to dateOfBirth.trim(),
                        "calculatedAge" to age,
                        "gender" to gender.trim(),
                        "bloodGroup" to bloodGroup.trim(),
                        "presentAddress" to presentAddress.trim(),
                        "permanentAddress" to permanentAddress.trim(),
                        "mobileNumber" to mobileNumber.trim(),
                        "whatsappNumber" to whatsappNumber.trim(),
                        "email" to email.trim(),
                        "facebookProfileLink" to facebookProfileLink.trim(),
                        "emergencyContactName" to emergencyContactName.trim(),
                        "emergencyContactRelationship" to emergencyContactRelationship.trim(),
                        "emergencyContactPhone" to emergencyContactPhone.trim(),
                        "registrationNumber" to registrationNumber.trim(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    membershipRef,
                    mapOf(
                        "uid" to actor.uid,
                        "clubId" to club.id,
                        "clubName" to club.name,
                        "clubAdminUid" to club.adminUid,
                        "fullName" to fullName.trim(),
                        "profilePhotoUrl" to profilePhotoUrl.trim(),
                        "occupation" to occupation.trim(),
                        "bloodGroup" to if (privacyShowBloodGroup) bloodGroup.trim() else "",
                        "bikeBrandModel" to bikeBrandModel.trim(),
                        "bikeCc" to bikeCc.trim(),
                        "bikePhotoUrl" to bikePhotoUrl.trim(),
                        "bikeRegNumberPublic" to if (privacyShowBikeReg) registrationNumber.trim() else "",
                        "privacyShowBloodGroup" to privacyShowBloodGroup,
                        "privacyShowBikeReg" to privacyShowBikeReg,
                        "privacyShowContactToClub" to privacyShowContactToClub,
                        "status" to "pending",
                        "role" to "member",
                        "reviewedByUid" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    privateRef,
                    mapOf(
                        "uid" to actor.uid,
                        "clubId" to club.id,
                        "clubAdminUid" to club.adminUid,
                        "dateOfBirth" to dateOfBirth.trim(),
                        "calculatedAge" to age,
                        "gender" to gender.trim(),
                        "bloodGroup" to bloodGroup.trim(),
                        "presentAddress" to presentAddress.trim(),
                        "permanentAddress" to permanentAddress.trim(),
                        "mobileNumber" to mobileNumber.trim(),
                        "whatsappNumber" to whatsappNumber.trim(),
                        "email" to email.trim(),
                        "facebookProfileLink" to facebookProfileLink.trim(),
                        "emergencyContactName" to emergencyContactName.trim(),
                        "emergencyContactRelationship" to emergencyContactRelationship.trim(),
                        "emergencyContactPhone" to emergencyContactPhone.trim(),
                        "registrationNumber" to registrationNumber.trim(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    db.collection("activity_logs").document(),
                    buildLogMap(
                        actor = actor,
                        clubId = club.id,
                        clubAdminUid = club.adminUid,
                        actionType = "membership_applied",
                        targetCollection = "memberships",
                        targetId = membershipId,
                        summary = "Applied for membership in ${club.name}"
                    )
                )
            }
            batch.commit().await()
            Result.success(membershipId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, membershipRef.path)
            Result.failure(e)
        }
    }

    suspend fun reviewMembership(
        membership: Membership,
        approve: Boolean,
        isSuperAdminCaller: Boolean
    ): Result<Unit> {
        val actor = requireUser()
        val membershipRef = db.collection("memberships").document(membership.id)
        val userRef = db.collection("users").document(membership.uid)
        val clubRef = db.collection("clubs").document(membership.clubId)
        val newStatus = if (approve) "approved" else "rejected"
        return try {
            val batch = db.batch()
            batch.update(
                membershipRef,
                mapOf(
                    "status" to newStatus,
                    "reviewedByUid" to actor.uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            // Only update user's role/membershipStatus if target isn't Super Admin (and respect Club Admin rule boundaries)
            if (membership.uid != actor.uid || isSuperAdminCaller) {
                val currentRole = if (isSuperAdminCaller) {
                    val targetUserSnap = userRef.get().await()
                    targetUserSnap.getString("role") ?: UserRole.PUBLIC_VISITOR.value
                } else {
                    UserRole.PUBLIC_VISITOR.value
                }
                val nextRole = when {
                    currentRole == UserRole.SUPER_ADMIN.value -> UserRole.SUPER_ADMIN.value
                    currentRole == UserRole.CLUB_ADMIN.value && isSuperAdminCaller -> UserRole.CLUB_ADMIN.value
                    approve -> UserRole.MEMBER.value
                    else -> UserRole.PUBLIC_VISITOR.value
                }
                batch.update(
                    userRef,
                    mapOf(
                        "role" to nextRole,
                        "primaryClubId" to membership.clubId,
                        "membershipStatus" to newStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            if (approve && membership.status != "approved") {
                batch.update(
                    clubRef,
                    mapOf(
                        "memberCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(
                db.collection("activity_logs").document(),
                buildLogMap(
                    actor = actor,
                    clubId = membership.clubId,
                    clubAdminUid = membership.clubAdminUid,
                    actionType = if (approve) "member_approved" else "member_rejected",
                    targetCollection = "memberships",
                    targetId = membership.id,
                    summary = "${if (approve) "Approved" else "Rejected"} member: ${membership.fullName}"
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, membershipRef.path)
            Result.failure(e)
        }
    }

    // --- TOURS & RIDES ---

    fun observeTours(): Flow<List<Tour>> = flow {
        val uid = auth.currentUser?.uid.orEmpty()
        emitAll(
            db.collection("tours")
                .whereIn("status", listOf("upcoming", "ongoing", "completed"))
                .snapshots()
                .map { snap ->
                    snap.toObjects(Tour::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.tourDate }
                }
                .catchFirestore(OperationType.LIST, "tours", uid)
        )
    }

    fun observeTourParticipants(tourId: String): Flow<List<TourParticipant>> = flow {
        val uid = auth.currentUser?.uid.orEmpty()
        val path = "tours/$tourId/participants"
        emitAll(
            db.collection("tours").document(tourId).collection("participants")
                .whereEqualTo("status", "registered")
                .snapshots()
                .map { snap ->
                    snap.toObjects(TourParticipant::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.fullName.lowercase() }
                }
                .catchFirestore(OperationType.LIST, path, uid)
        )
    }

    suspend fun createTour(
        club: Club,
        title: String,
        destination: String,
        tourDate: String,
        description: String,
        status: String,
        photoUrls: List<String>
    ): Result<String> {
        val actor = requireUser()
        val docRef = db.collection("tours").document()
        return try {
            val batch = db.batch()
            batch.set(
                docRef,
                mapOf(
                    "clubId" to club.id,
                    "clubName" to club.name,
                    "clubAdminUid" to club.adminUid,
                    "title" to title.trim(),
                    "destination" to destination.trim(),
                    "tourDate" to tourDate.trim(),
                    "description" to description.trim(),
                    "status" to status,
                    "photoUrls" to photoUrls.take(10),
                    "participantCount" to 0L,
                    "createdByUid" to actor.uid,
                    "createdByName" to (actor.displayName ?: "Admin"),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("activity_logs").document(),
                buildLogMap(
                    actor = actor,
                    clubId = club.id,
                    clubAdminUid = club.adminUid,
                    actionType = "tour_created",
                    targetCollection = "tours",
                    targetId = docRef.id,
                    summary = "Created tour: $title ($destination)"
                )
            )
            batch.commit().await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun addTourPhoto(tour: Tour, photoUrl: String): Result<Unit> {
        requireUser()
        val docRef = db.collection("tours").document(tour.id)
        val updated = (tour.photoUrls + photoUrl).distinct().take(10)
        return try {
            docRef.update(
                mapOf(
                    "photoUrls" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateTourStatus(tour: Tour, newStatus: String): Result<Unit> {
        requireUser()
        val docRef = db.collection("tours").document(tour.id)
        return try {
            docRef.update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun joinTour(
        tour: Tour,
        fullName: String,
        bikeBrandModel: String,
        bikeCc: String
    ): Result<Unit> {
        val actor = requireUser()
        val tourRef = db.collection("tours").document(tour.id)
        val partRef = tourRef.collection("participants").document(actor.uid)
        return try {
            val existing = partRef.get().await()
            val batch = db.batch()
            if (existing.exists() && existing.getString("status") == "registered") {
                return Result.success(Unit)
            } else if (existing.exists()) {
                batch.update(
                    partRef,
                    mapOf(
                        "status" to "registered",
                        "joinedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    partRef,
                    mapOf(
                        "uid" to actor.uid,
                        "tourId" to tour.id,
                        "clubId" to tour.clubId,
                        "fullName" to fullName.ifBlank { actor.displayName ?: "Member" },
                        "bikeBrandModel" to bikeBrandModel.ifBlank { "Touring Bike" },
                        "bikeCc" to bikeCc.ifBlank { "150cc" },
                        "status" to "registered",
                        "joinedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.update(
                tourRef,
                mapOf(
                    "participantCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, partRef.path)
            Result.failure(e)
        }
    }

    // --- HUMANITARIAN & DEVELOPMENT ACTIVITIES ---

    fun observePublishedActivities(): Flow<List<HumanitarianActivity>> = flow {
        val uid = auth.currentUser?.uid.orEmpty()
        emitAll(
            db.collection("activities")
                .whereEqualTo("isPublished", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(HumanitarianActivity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.activityDate }
                }
                .catchFirestore(OperationType.LIST, "activities", uid)
        )
    }

    fun observeAllActivitiesForAdmin(uid: String, isSuperAdmin: Boolean): Flow<List<HumanitarianActivity>> = flow {
        val query = if (isSuperAdmin) {
            db.collection("activities")
        } else {
            db.collection("activities").whereEqualTo("clubAdminUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(HumanitarianActivity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.activityDate }
                }
                .catchFirestore(OperationType.LIST, "activities", uid)
        )
    }

    fun observePublishedDonations(): Flow<List<Donation>> = flow {
        val uid = auth.currentUser?.uid.orEmpty()
        emitAll(
            db.collection("donations")
                .whereEqualTo("isPublished", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Donation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catchFirestore(OperationType.LIST, "donations", uid)
        )
    }

    fun observePublishedExpenses(): Flow<List<Expense>> = flow {
        val uid = auth.currentUser?.uid.orEmpty()
        emitAll(
            db.collection("expenses")
                .whereEqualTo("isPublished", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Expense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catchFirestore(OperationType.LIST, "expenses", uid)
        )
    }

    suspend fun createHumanitarianActivity(
        club: Club,
        title: String,
        description: String,
        activityDate: String,
        location: String,
        beneficiaryCount: Long,
        photoUrls: List<String>,
        receiptUrls: List<String>,
        isPublished: Boolean,
        status: String
    ): Result<String> {
        val actor = requireUser()
        val docRef = db.collection("activities").document()
        return try {
            val batch = db.batch()
            batch.set(
                docRef,
                mapOf(
                    "clubId" to club.id,
                    "clubName" to club.name,
                    "clubAdminUid" to club.adminUid,
                    "title" to title.trim(),
                    "description" to description.trim(),
                    "activityDate" to activityDate.trim(),
                    "location" to location.trim(),
                    "beneficiaryCount" to beneficiaryCount.coerceAtLeast(0L),
                    "photoUrls" to photoUrls.take(10),
                    "receiptUrls" to receiptUrls.take(10),
                    "totalDonations" to 0.0,
                    "totalExpenses" to 0.0,
                    "isPublished" to isPublished,
                    "status" to status,
                    "createdByUid" to actor.uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("activity_logs").document(),
                buildLogMap(
                    actor = actor,
                    clubId = club.id,
                    clubAdminUid = club.adminUid,
                    actionType = "activity_published",
                    targetCollection = "activities",
                    targetId = docRef.id,
                    summary = "Created humanitarian activity: $title (published=$isPublished)"
                )
            )
            batch.commit().await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateActivityPublishOrStatus(
        activity: HumanitarianActivity,
        isPublished: Boolean,
        status: String
    ): Result<Unit> {
        requireUser()
        val docRef = db.collection("activities").document(activity.id)
        return try {
            docRef.update(
                mapOf(
                    "isPublished" to isPublished,
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun recordDonation(
        activity: HumanitarianActivity,
        donorName: String,
        isAnonymous: Boolean,
        amount: Double,
        donationDate: String,
        paymentMethod: String,
        referenceNote: String
    ): Result<String> {
        val actor = requireUser()
        val donationRef = db.collection("donations").document()
        val activityRef = db.collection("activities").document(activity.id)
        val displayDonor = if (isAnonymous) "Anonymous / নাম প্রকাশে অনিচ্ছুক" else donorName.trim()
        return try {
            val batch = db.batch()
            batch.set(
                donationRef,
                mapOf(
                    "activityId" to activity.id,
                    "activityTitle" to activity.title,
                    "clubId" to activity.clubId,
                    "clubAdminUid" to activity.clubAdminUid,
                    "donorDisplayName" to displayDonor,
                    "isAnonymousDonor" to isAnonymous,
                    "amount" to amount,
                    "donationDate" to donationDate.trim(),
                    "paymentMethod" to paymentMethod.trim(),
                    "referenceNote" to referenceNote.trim(),
                    "recordedByUid" to actor.uid,
                    "isPublished" to activity.isPublished,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                activityRef,
                mapOf(
                    "totalDonations" to FieldValue.increment(amount),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("activity_logs").document(),
                buildLogMap(
                    actor = actor,
                    clubId = activity.clubId,
                    clubAdminUid = activity.clubAdminUid,
                    actionType = "donation_recorded",
                    targetCollection = "donations",
                    targetId = donationRef.id,
                    summary = "Recorded donation ৳$amount for ${activity.title}"
                )
            )
            batch.commit().await()
            Result.success(donationRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, donationRef.path)
            Result.failure(e)
        }
    }

    suspend fun recordExpense(
        activity: HumanitarianActivity,
        category: String,
        description: String,
        amount: Double,
        expenseDate: String,
        receiptUrl: String
    ): Result<String> {
        val actor = requireUser()
        val expenseRef = db.collection("expenses").document()
        val activityRef = db.collection("activities").document(activity.id)
        return try {
            val batch = db.batch()
            batch.set(
                expenseRef,
                mapOf(
                    "activityId" to activity.id,
                    "activityTitle" to activity.title,
                    "clubId" to activity.clubId,
                    "clubAdminUid" to activity.clubAdminUid,
                    "category" to category.trim(),
                    "description" to description.trim(),
                    "amount" to amount,
                    "expenseDate" to expenseDate.trim(),
                    "receiptUrl" to receiptUrl.trim(),
                    "recordedByUid" to actor.uid,
                    "isPublished" to activity.isPublished,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            val updates = mutableMapOf<String, Any>(
                "totalExpenses" to FieldValue.increment(amount),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (receiptUrl.isNotBlank()) {
                updates["receiptUrls"] = (activity.receiptUrls + receiptUrl.trim()).distinct().take(10)
            }
            batch.update(activityRef, updates)
            batch.set(
                db.collection("activity_logs").document(),
                buildLogMap(
                    actor = actor,
                    clubId = activity.clubId,
                    clubAdminUid = activity.clubAdminUid,
                    actionType = "expense_recorded",
                    targetCollection = "expenses",
                    targetId = expenseRef.id,
                    summary = "Recorded expense ৳$amount ($category) for ${activity.title}"
                )
            )
            batch.commit().await()
            Result.success(expenseRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, expenseRef.path)
            Result.failure(e)
        }
    }

    // --- NOTICES ---

    fun observePublishedNotices(): Flow<List<Notice>> = flow {
        val uid = auth.currentUser?.uid.orEmpty()
        emitAll(
            db.collection("notices")
                .whereEqualTo("isPublished", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Notice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catchFirestore(OperationType.LIST, "notices", uid)
        )
    }

    suspend fun publishNotice(
        clubId: String,
        clubName: String,
        clubAdminUid: String,
        title: String,
        body: String,
        priority: String
    ): Result<String> {
        val actor = requireUser()
        val docRef = db.collection("notices").document()
        return try {
            val batch = db.batch()
            batch.set(
                docRef,
                mapOf(
                    "clubId" to clubId,
                    "clubName" to clubName,
                    "clubAdminUid" to clubAdminUid.ifBlank { actor.uid },
                    "title" to title.trim(),
                    "body" to body.trim(),
                    "priority" to priority,
                    "authorUid" to actor.uid,
                    "authorName" to (actor.displayName ?: "Admin"),
                    "isPublished" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("activity_logs").document(),
                buildLogMap(
                    actor = actor,
                    clubId = clubId,
                    clubAdminUid = clubAdminUid.ifBlank { actor.uid },
                    actionType = "notice_published",
                    targetCollection = "notices",
                    targetId = docRef.id,
                    summary = "Published notice: $title"
                )
            )
            batch.commit().await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- PHOTO GALLERY ---

    fun observePublishedGallery(): Flow<List<GalleryPhoto>> = flow {
        val uid = auth.currentUser?.uid.orEmpty()
        emitAll(
            db.collection("gallery")
                .whereEqualTo("isPublished", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(GalleryPhoto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.eventDate }
                }
                .catchFirestore(OperationType.LIST, "gallery", uid)
        )
    }

    suspend fun addGalleryPhoto(
        club: Club,
        eventTitle: String,
        eventDate: String,
        caption: String,
        imageUrl: String,
        category: String
    ): Result<String> {
        val actor = requireUser()
        val docRef = db.collection("gallery").document()
        return try {
            val batch = db.batch()
            batch.set(
                docRef,
                mapOf(
                    "clubId" to club.id,
                    "clubName" to club.name,
                    "clubAdminUid" to club.adminUid,
                    "eventTitle" to eventTitle.trim(),
                    "eventDate" to eventDate.trim(),
                    "caption" to caption.trim(),
                    "imageUrl" to imageUrl.trim(),
                    "category" to category,
                    "uploadedByUid" to actor.uid,
                    "uploadedByName" to (actor.displayName ?: "Admin"),
                    "isPublished" to true,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("activity_logs").document(),
                buildLogMap(
                    actor = actor,
                    clubId = club.id,
                    clubAdminUid = club.adminUid,
                    actionType = "gallery_uploaded",
                    targetCollection = "gallery",
                    targetId = docRef.id,
                    summary = "Uploaded gallery photo for $eventTitle ($eventDate)"
                )
            )
            batch.commit().await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- AUDIT LOGS ---

    fun observeActivityLogs(uid: String, isSuperAdmin: Boolean): Flow<List<ActivityLog>> = flow {
        val query = if (isSuperAdmin) {
            db.collection("activity_logs")
        } else {
            db.collection("activity_logs").whereEqualTo("clubAdminUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(ActivityLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catchFirestore(OperationType.LIST, "activity_logs", uid)
        )
    }

    private fun buildLogMap(
        actor: FirebaseUser,
        clubId: String,
        clubAdminUid: String,
        actionType: String,
        targetCollection: String,
        targetId: String,
        summary: String
    ): Map<String, Any> = mapOf(
        "actorUid" to actor.uid,
        "actorName" to (actor.displayName ?: actor.email ?: "User"),
        "clubId" to clubId,
        "clubAdminUid" to clubAdminUid,
        "actionType" to actionType,
        "targetCollection" to targetCollection,
        "targetId" to targetId,
        "summary" to summary.take(500),
        "createdAt" to FieldValue.serverTimestamp()
    )

    companion object {
        const val SUPER_ADMIN_EMAIL = "jibon12aj@gmail.com"
    }
}
