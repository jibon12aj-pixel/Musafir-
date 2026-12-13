package com.example.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import java.util.Calendar

enum class AppLanguage(val code: String) {
    BANGLA("bn"),
    ENGLISH("en");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            if (code == ENGLISH.code) ENGLISH else BANGLA
    }
}

enum class UserRole(val value: String) {
    SUPER_ADMIN("super_admin"),
    CLUB_ADMIN("club_admin"),
    MEMBER("member"),
    PUBLIC_VISITOR("public_visitor");

    companion object {
        fun fromValue(value: String?): UserRole =
            entries.firstOrNull { it.value == value } ?: PUBLIC_VISITOR
    }
}

@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val role: String = UserRole.PUBLIC_VISITOR.value,
    val primaryClubId: String = "",
    val membershipStatus: String = "none",
    val languagePref: String = AppLanguage.BANGLA.code,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: UserRole get() = UserRole.fromValue(role)
    val isApprovedMemberOrAdmin: Boolean
        get() = membershipStatus == "approved" ||
            parsedRole == UserRole.SUPER_ADMIN ||
            parsedRole == UserRole.CLUB_ADMIN
}

@IgnoreExtraProperties
data class Club(
    @DocumentId val id: String = "",
    val name: String = "",
    val nameBn: String = "",
    val city: String = "",
    val description: String = "",
    val descriptionBn: String = "",
    val adminUid: String = "",
    val adminName: String = "",
    val adminEmail: String = "",
    val memberCount: Long = 0L,
    @get:PropertyName("isActive") @set:PropertyName("isActive")
    var isActive: Boolean = true,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class Membership(
    @DocumentId val id: String = "",
    val uid: String = "",
    val clubId: String = "",
    val clubName: String = "",
    val clubAdminUid: String = "",
    val fullName: String = "",
    val profilePhotoUrl: String = "",
    val occupation: String = "",
    val bloodGroup: String = "",
    val bikeBrandModel: String = "",
    val bikeCc: String = "",
    val bikePhotoUrl: String = "",
    val bikeRegNumberPublic: String = "",
    val privacyShowBloodGroup: Boolean = false,
    val privacyShowBikeReg: Boolean = false,
    val privacyShowContactToClub: Boolean = false,
    val status: String = "pending",
    val role: String = "member",
    val reviewedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class MembershipPrivateDetails(
    @DocumentId val id: String = "",
    val uid: String = "",
    val clubId: String = "",
    val clubAdminUid: String = "",
    val dateOfBirth: String = "",
    val calculatedAge: Long = 0L,
    val gender: String = "",
    val bloodGroup: String = "",
    val presentAddress: String = "",
    val permanentAddress: String = "",
    val mobileNumber: String = "",
    val whatsappNumber: String = "",
    val email: String = "",
    val facebookProfileLink: String = "",
    val emergencyContactName: String = "",
    val emergencyContactRelationship: String = "",
    val emergencyContactPhone: String = "",
    val registrationNumber: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class Tour(
    @DocumentId val id: String = "",
    val clubId: String = "",
    val clubName: String = "",
    val clubAdminUid: String = "",
    val title: String = "",
    val destination: String = "",
    val tourDate: String = "",
    val description: String = "",
    val status: String = "upcoming",
    val photoUrls: List<String> = emptyList(),
    val participantCount: Long = 0L,
    val createdByUid: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class TourParticipant(
    @DocumentId val id: String = "",
    val uid: String = "",
    val tourId: String = "",
    val clubId: String = "",
    val fullName: String = "",
    val bikeBrandModel: String = "",
    val bikeCc: String = "",
    val status: String = "registered",
    @ServerTimestamp val joinedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class HumanitarianActivity(
    @DocumentId val id: String = "",
    val clubId: String = "",
    val clubName: String = "",
    val clubAdminUid: String = "",
    val title: String = "",
    val description: String = "",
    val activityDate: String = "",
    val location: String = "",
    val beneficiaryCount: Long = 0L,
    val photoUrls: List<String> = emptyList(),
    val receiptUrls: List<String> = emptyList(),
    val totalDonations: Double = 0.0,
    val totalExpenses: Double = 0.0,
    @get:PropertyName("isPublished") @set:PropertyName("isPublished")
    var isPublished: Boolean = true,
    val status: String = "ongoing",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class Donation(
    @DocumentId val id: String = "",
    val activityId: String = "",
    val activityTitle: String = "",
    val clubId: String = "",
    val clubAdminUid: String = "",
    val donorDisplayName: String = "",
    @get:PropertyName("isAnonymousDonor") @set:PropertyName("isAnonymousDonor")
    var isAnonymousDonor: Boolean = false,
    val amount: Double = 0.0,
    val donationDate: String = "",
    val paymentMethod: String = "",
    val referenceNote: String = "",
    val recordedByUid: String = "",
    @get:PropertyName("isPublished") @set:PropertyName("isPublished")
    var isPublished: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val activityId: String = "",
    val activityTitle: String = "",
    val clubId: String = "",
    val clubAdminUid: String = "",
    val category: String = "",
    val description: String = "",
    val amount: Double = 0.0,
    val expenseDate: String = "",
    val receiptUrl: String = "",
    val recordedByUid: String = "",
    @get:PropertyName("isPublished") @set:PropertyName("isPublished")
    var isPublished: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class Notice(
    @DocumentId val id: String = "",
    val clubId: String = "",
    val clubName: String = "",
    val clubAdminUid: String = "",
    val title: String = "",
    val body: String = "",
    val priority: String = "normal",
    val authorUid: String = "",
    val authorName: String = "",
    @get:PropertyName("isPublished") @set:PropertyName("isPublished")
    var isPublished: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class GalleryPhoto(
    @DocumentId val id: String = "",
    val clubId: String = "",
    val clubName: String = "",
    val clubAdminUid: String = "",
    val eventTitle: String = "",
    val eventDate: String = "",
    val caption: String = "",
    val imageUrl: String = "",
    val category: String = "tour",
    val uploadedByUid: String = "",
    val uploadedByName: String = "",
    @get:PropertyName("isPublished") @set:PropertyName("isPublished")
    var isPublished: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class ActivityLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val clubId: String = "",
    val clubAdminUid: String = "",
    val actionType: String = "",
    val targetCollection: String = "",
    val targetId: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

fun calculateAgeFromIsoDob(dobIso: String): Int {
    val parts = dobIso.trim().split("-")
    if (parts.size != 3) return 0
    val year = parts[0].toIntOrNull() ?: return 0
    val month = parts[1].toIntOrNull() ?: return 0
    val day = parts[2].toIntOrNull() ?: return 0
    if (year < 1900 || month !in 1..12 || day !in 1..31) return 0
    val now = Calendar.getInstance()
    val currentYear = now.get(Calendar.YEAR)
    val currentMonth = now.get(Calendar.MONTH) + 1
    val currentDay = now.get(Calendar.DAY_OF_MONTH)
    var age = currentYear - year
    if (currentMonth < month || (currentMonth == month && currentDay < day)) {
        age -= 1
    }
    return age.coerceAtLeast(0)
}
