package com.example.ui.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.prefs.LanguagePreferences
import com.example.data.remote.MusafirRepository
import com.example.data.remote.StorageRepository
import com.example.model.ActivityLog
import com.example.model.AppLanguage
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
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MusafirViewModel(
    private val repository: MusafirRepository,
    private val storageRepository: StorageRepository,
    private val languagePreferences: LanguagePreferences,
    val currentUserId: String
) : ViewModel() {

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _selectedTourId = MutableStateFlow<String?>(null)
    private val _inspectedPrivateDetails = MutableStateFlow<MembershipPrivateDetails?>(null)
    val inspectedPrivateDetails: StateFlow<MembershipPrivateDetails?> = _inspectedPrivateDetails.asStateFlow()

    init {
        viewModelScope.launch {
            val firebaseUser = Firebase.auth.currentUser
            if (firebaseUser != null && firebaseUser.uid == currentUserId) {
                val lang = languagePreferences.languageFlow.first().code
                repository.ensureUserAccount(firebaseUser, lang)
                    .onFailure { err ->
                        Log.w(TAG, "Failed to ensure user account", err)
                        _feedbackMessage.value = unwrapErrorMessage(err)
                    }
            }
        }
    }

    private fun <T> Flow<T>.safeStateIn(initial: T, label: String): StateFlow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Stream error in $label", root)
            _feedbackMessage.value = root.localizedMessage ?: "Failed to load $label"
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = initial
        )

    val currentUser: StateFlow<UserAccount?> = repository.observeCurrentUser(currentUserId)
        .safeStateIn(null, "profile")

    val clubs: StateFlow<List<Club>> = currentUser.flatMapLatest { account ->
        if (account?.parsedRole == UserRole.SUPER_ADMIN) {
            repository.observeAllClubsForSuperAdmin()
        } else {
            repository.observeActiveClubs()
        }
    }.safeStateIn(emptyList(), "clubs")

    val myMemberships: StateFlow<List<Membership>> = repository.observeMyMemberships(currentUserId)
        .safeStateIn(emptyList(), "my_memberships")

    val approvedMemberships: StateFlow<List<Membership>> = currentUser.flatMapLatest { account ->
        if (account?.isApprovedMemberOrAdmin == true) {
            repository.observeApprovedMemberships()
        } else {
            flowOf(emptyList())
        }
    }.safeStateIn(emptyList(), "memberships")

    val manageableMemberships: StateFlow<List<Membership>> = currentUser.flatMapLatest { account ->
        when (account?.parsedRole) {
            UserRole.SUPER_ADMIN -> repository.observeAllMembershipsForSuperAdmin()
            UserRole.CLUB_ADMIN -> repository.observeClubAdminMemberships(currentUserId)
            else -> flowOf(emptyList())
        }
    }.safeStateIn(emptyList(), "manageable_memberships")

    val allUsersForSuperAdmin: StateFlow<List<UserAccount>> = currentUser.flatMapLatest { account ->
        if (account?.parsedRole == UserRole.SUPER_ADMIN) {
            repository.observeAllUsersForSuperAdmin()
        } else {
            flowOf(emptyList())
        }
    }.safeStateIn(emptyList(), "users")

    val tours: StateFlow<List<Tour>> = currentUser.flatMapLatest { account ->
        if (account?.isApprovedMemberOrAdmin == true) {
            repository.observeTours()
        } else {
            flowOf(emptyList())
        }
    }.safeStateIn(emptyList(), "tours")

    val selectedTourParticipants: StateFlow<List<TourParticipant>> = _selectedTourId.flatMapLatest { tourId ->
        if (tourId.isNullOrBlank()) flowOf(emptyList()) else repository.observeTourParticipants(tourId)
    }.safeStateIn(emptyList(), "tour_participants")

    val activities: StateFlow<List<HumanitarianActivity>> = currentUser.flatMapLatest { account ->
        when (account?.parsedRole) {
            UserRole.SUPER_ADMIN -> repository.observeAllActivitiesForAdmin(currentUserId, isSuperAdmin = true)
            UserRole.CLUB_ADMIN -> repository.observeAllActivitiesForAdmin(currentUserId, isSuperAdmin = false)
            else -> repository.observePublishedActivities()
        }
    }.safeStateIn(emptyList(), "activities")

    val donations: StateFlow<List<Donation>> = repository.observePublishedDonations()
        .safeStateIn(emptyList(), "donations")

    val expenses: StateFlow<List<Expense>> = repository.observePublishedExpenses()
        .safeStateIn(emptyList(), "expenses")

    val notices: StateFlow<List<Notice>> = currentUser.flatMapLatest { account ->
        if (account?.isApprovedMemberOrAdmin == true) {
            repository.observePublishedNotices()
        } else {
            flowOf(emptyList())
        }
    }.safeStateIn(emptyList(), "notices")

    val galleryPhotos: StateFlow<List<GalleryPhoto>> = currentUser.flatMapLatest { account ->
        if (account?.isApprovedMemberOrAdmin == true) {
            repository.observePublishedGallery()
        } else {
            flowOf(emptyList())
        }
    }.safeStateIn(emptyList(), "gallery")

    val activityLogs: StateFlow<List<ActivityLog>> = currentUser.flatMapLatest { account ->
        when (account?.parsedRole) {
            UserRole.SUPER_ADMIN -> repository.observeActivityLogs(currentUserId, isSuperAdmin = true)
            UserRole.CLUB_ADMIN -> repository.observeActivityLogs(currentUserId, isSuperAdmin = false)
            else -> flowOf(emptyList())
        }
    }.safeStateIn(emptyList(), "activity_logs")

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun selectTourForParticipants(tourId: String?) {
        _selectedTourId.value = tourId
    }

    fun clearInspectedPrivateDetails() {
        _inspectedPrivateDetails.value = null
    }

    fun loadPrivateDetails(membershipId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.getMembershipPrivateDetails(membershipId)
                .onSuccess { _inspectedPrivateDetails.value = it }
                .onFailure { _feedbackMessage.value = unwrapErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            languagePreferences.setLanguage(language)
            repository.updateLanguagePreference(language.code)
        }
    }

    suspend fun uploadImageToCloud(uri: Uri, folder: String): Result<String> {
        return storageRepository.uploadImage(uri, folder)
    }

    fun initializeDefaultClub() {
        val me = currentUser.value ?: return
        createClub(
            clubId = "mymensingh_musafir_bikers",
            name = "Mymensingh Musafir Bikers",
            nameBn = "ময়মনসিংহ মুসাফির বাইকার্স",
            city = "Mymensingh",
            description = "Central founding club of Mymensingh Musafir Bikers (ESTD 2023).",
            descriptionBn = "ময়মনসিংহ মুসাফির বাইকার্স-এর কেন্দ্রীয় প্রতিষ্ঠাতা ক্লাব (স্থাপিত ২০২৩)।",
            adminUid = me.uid,
            adminName = me.displayName,
            adminEmail = me.email
        )
    }

    fun createClub(
        clubId: String = "",
        name: String,
        nameBn: String,
        city: String,
        description: String,
        descriptionBn: String,
        adminUid: String,
        adminName: String,
        adminEmail: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.createClub(clubId, name, nameBn, city, description, descriptionBn, adminUid, adminName, adminEmail)
                .onSuccess { _feedbackMessage.value = "Club saved: $name" }
                .onFailure { _feedbackMessage.value = unwrapErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun toggleClubActive(club: Club, active: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.toggleClubActive(club, active)
                .onFailure { _feedbackMessage.value = unwrapErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun submitMembership(
        club: Club,
        fullName: String,
        profilePhotoUri: Uri?,
        existingProfilePhotoUrl: String,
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
        bikePhotoUri: Uri?,
        existingBikePhotoUrl: String,
        privacyShowBloodGroup: Boolean,
        privacyShowBikeReg: Boolean,
        privacyShowContactToClub: Boolean,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            var finalProfileUrl = existingProfilePhotoUrl
            var finalBikeUrl = existingBikePhotoUrl

            if (profilePhotoUri != null) {
                val up = storageRepository.uploadImage(profilePhotoUri, "profiles")
                if (up.isSuccess) {
                    finalProfileUrl = up.getOrThrow()
                } else {
                    _feedbackMessage.value = "Photo upload failed (check Firebase Storage rules); saving form data..."
                }
            }
            if (bikePhotoUri != null) {
                val up = storageRepository.uploadImage(bikePhotoUri, "bikes")
                if (up.isSuccess) {
                    finalBikeUrl = up.getOrThrow()
                }
            }

            repository.submitMemberRegistration(
                club = club,
                fullName = fullName,
                profilePhotoUrl = finalProfileUrl,
                dateOfBirth = dateOfBirth,
                gender = gender,
                bloodGroup = bloodGroup,
                presentAddress = presentAddress,
                permanentAddress = permanentAddress,
                occupation = occupation,
                mobileNumber = mobileNumber,
                whatsappNumber = whatsappNumber,
                email = email,
                facebookProfileLink = facebookProfileLink,
                emergencyContactName = emergencyContactName,
                emergencyContactRelationship = emergencyContactRelationship,
                emergencyContactPhone = emergencyContactPhone,
                bikeBrandModel = bikeBrandModel,
                bikeCc = bikeCc,
                registrationNumber = registrationNumber,
                bikePhotoUrl = finalBikeUrl,
                privacyShowBloodGroup = privacyShowBloodGroup,
                privacyShowBikeReg = privacyShowBikeReg,
                privacyShowContactToClub = privacyShowContactToClub
            ).onSuccess {
                _feedbackMessage.value = "Registration saved!"
                onComplete()
            }.onFailure {
                _feedbackMessage.value = unwrapErrorMessage(it)
            }
            _isBusy.value = false
        }
    }

    fun reviewMembership(membership: Membership, approve: Boolean) {
        val isSuper = currentUser.value?.parsedRole == UserRole.SUPER_ADMIN
        viewModelScope.launch {
            _isBusy.value = true
            repository.reviewMembership(membership, approve, isSuper)
                .onSuccess { _feedbackMessage.value = if (approve) "Approved ${membership.fullName}" else "Rejected ${membership.fullName}" }
                .onFailure { _feedbackMessage.value = unwrapErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun createTour(
        club: Club,
        title: String,
        destination: String,
        tourDate: String,
        description: String,
        status: String,
        photoUri: Uri?
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val photos = mutableListOf<String>()
            if (photoUri != null) {
                storageRepository.uploadImage(photoUri, "tours").onSuccess { photos.add(it) }
            }
            repository.createTour(club, title, destination, tourDate, description, status, photos)
                .onSuccess { _feedbackMessage.value = "Tour created!" }
                .onFailure { _feedbackMessage.value = unwrapErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun addTourPhoto(tour: Tour, photoUri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            storageRepository.uploadImage(photoUri, "tours")
                .onSuccess { url ->
                    repository.addTourPhoto(tour, url)
                        .onSuccess { _feedbackMessage.value = "Tour photo uploaded!" }
                        .onFailure { _feedbackMessage.value = unwrapErrorMessage(it) }
                }
                .onFailure { _feedbackMessage.value = unwrapErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun markTourCompleted(tour: Tour) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateTourStatus(tour, "completed")
                .onFailure { _feedbackMessage.value = unwrapErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun joinTour(tour: Tour) {
        val myMembership = myMemberships.value.firstOrNull { it.status == "approved" }
        val user = currentUser.value
        val fullName = myMembership?.fullName ?: user?.displayName ?: "Member"
        val bike = myMembership?.bikeBrandModel ?: "Touring Motorcycle"
        val cc = myMembership?.bikeCc ?: "150cc"
        viewModelScope.launch {
            _isBusy.value = true
            repository.joinTour(tour, fullName, bike, cc)
                .onSuccess { _feedbackMessage.value = "Joined ${tour.title}!" }
                .onFailure { _feedbackMessage.value = unwrapErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun createActivity(
        club: Club,
        title: String,
        description: String,
        activityDate: String,
        location: String,
        beneficiaryCount: Long,
        photoUri: Uri?,
        isPublished: Boolean,
        status: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val photos = mutableListOf<String>()
            if (photoUri != null) {
                storageRepository.uploadImage(photoUri, "humanitarian").onSuccess { photos.add(it) }
            }
            repository.createHumanitarianActivity(
                club, title, description, activityDate, location, beneficiaryCount,
                photos, emptyList(), isPublished, status
            ).onSuccess { _feedbackMessage.value = "Activity saved!" }
                .onFailure { _feedbackMessage.value = unwrapErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun toggleActivityPublish(activity: HumanitarianActivity) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateActivityPublishOrStatus(activity, !activity.isPublished, activity.status)
                .onFailure { _feedbackMessage.value = unwrapErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun recordDonation(
        activity: HumanitarianActivity,
        donorName: String,
        isAnonymous: Boolean,
        amount: Double,
        donationDate: String,
        paymentMethod: String,
        referenceNote: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.recordDonation(activity, donorName, isAnonymous, amount, donationDate, paymentMethod, referenceNote)
                .onSuccess { _feedbackMessage.value = "Donation recorded!" }
                .onFailure { _feedbackMessage.value = unwrapErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun recordExpense(
        activity: HumanitarianActivity,
        category: String,
        description: String,
        amount: Double,
        expenseDate: String,
        receiptUri: Uri?
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            var receiptUrl = ""
            if (receiptUri != null) {
                storageRepository.uploadImage(receiptUri, "receipts")
                    .onSuccess { receiptUrl = it }
            }
            repository.recordExpense(activity, category, description, amount, expenseDate, receiptUrl)
                .onSuccess { _feedbackMessage.value = "Expense recorded!" }
                .onFailure { _feedbackMessage.value = unwrapErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun publishNotice(club: Club?, title: String, body: String, priority: String) {
        val me = currentUser.value ?: return
        val clubId = club?.id ?: "all"
        val clubName = club?.name ?: "Mymensingh Musafir Bikers"
        val clubAdminUid = club?.adminUid ?: me.uid
        viewModelScope.launch {
            _isBusy.value = true
            repository.publishNotice(clubId, clubName, clubAdminUid, title, body, priority)
                .onSuccess { _feedbackMessage.value = "Notice published!" }
                .onFailure { _feedbackMessage.value = unwrapErrorMessage(it) }
            _isBusy.value = false
        }
    }

    fun uploadGalleryPhoto(
        club: Club,
        eventTitle: String,
        eventDate: String,
        caption: String,
        category: String,
        photoUri: Uri
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            storageRepository.uploadImage(photoUri, "gallery")
                .onSuccess { url ->
                    repository.addGalleryPhoto(club, eventTitle, eventDate, caption, url, category)
                        .onSuccess { _feedbackMessage.value = "Gallery photo published!" }
                        .onFailure { _feedbackMessage.value = unwrapErrorMessage(it) }
                }
                .onFailure { _feedbackMessage.value = unwrapErrorMessage(it) }
            _isBusy.value = false
        }
    }

    private fun unwrapErrorMessage(error: Throwable): String {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        return (firestoreError ?: error).localizedMessage ?: "Operation failed"
    }

    private companion object {
        const val TAG = "MusafirVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
