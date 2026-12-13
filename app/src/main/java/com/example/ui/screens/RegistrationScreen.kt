package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.AppLanguage
import com.example.model.Club
import com.example.model.Membership
import com.example.model.MembershipPrivateDetails
import com.example.model.UserAccount
import com.example.model.calculateAgeFromIsoDob
import com.example.ui.i18n.Strings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegistrationScreen(
    strings: Strings,
    language: AppLanguage,
    currentUser: UserAccount?,
    clubs: List<Club>,
    myMemberships: List<Membership>,
    myPrivateDetails: MembershipPrivateDetails?,
    isBusy: Boolean,
    onLoadMyPrivateDetails: (String) -> Unit,
    onSubmit: (
        club: Club,
        fullName: String,
        profilePhotoUri: Uri?,
        existingProfileUrl: String,
        dob: String,
        gender: String,
        bloodGroup: String,
        presentAddress: String,
        permanentAddress: String,
        occupation: String,
        mobile: String,
        whatsapp: String,
        email: String,
        facebook: String,
        emergencyName: String,
        emergencyRelation: String,
        emergencyPhone: String,
        bikeModel: String,
        bikeCc: String,
        bikeReg: String,
        bikePhotoUri: Uri?,
        existingBikeUrl: String,
        showBloodGroup: Boolean,
        showBikeReg: Boolean,
        showContact: Boolean
    ) -> Unit
) {
    val existingMembership = myMemberships.firstOrNull()
    LaunchedEffect(existingMembership?.id) {
        existingMembership?.id?.let { onLoadMyPrivateDetails(it) }
    }

    val activeClubs = clubs.filter { it.isActive }
    var selectedClub by remember(activeClubs, existingMembership) {
        mutableStateOf(
            activeClubs.firstOrNull { it.id == existingMembership?.clubId }
                ?: activeClubs.firstOrNull()
        )
    }
    var clubDropdownExpanded by remember { mutableStateOf(false) }

    var fullName by remember(existingMembership, currentUser) {
        mutableStateOf(existingMembership?.fullName ?: currentUser?.displayName ?: "")
    }
    var profilePhotoUri by remember { mutableStateOf<Uri?>(null) }
    var bikePhotoUri by remember { mutableStateOf<Uri?>(null) }
    var dob by remember(myPrivateDetails) { mutableStateOf(myPrivateDetails?.dateOfBirth ?: "1998-01-15") }
    var gender by remember(myPrivateDetails) { mutableStateOf(myPrivateDetails?.gender?.ifBlank { "Male" } ?: "Male") }
    var bloodGroup by remember(myPrivateDetails) { mutableStateOf(myPrivateDetails?.bloodGroup?.ifBlank { "O+" } ?: "O+") }
    var presentAddress by remember(myPrivateDetails) { mutableStateOf(myPrivateDetails?.presentAddress ?: "") }
    var permanentAddress by remember(myPrivateDetails) { mutableStateOf(myPrivateDetails?.permanentAddress ?: "") }
    var occupation by remember(existingMembership) { mutableStateOf(existingMembership?.occupation ?: "") }
    var mobileNumber by remember(myPrivateDetails) { mutableStateOf(myPrivateDetails?.mobileNumber ?: "") }
    var whatsappNumber by remember(myPrivateDetails) { mutableStateOf(myPrivateDetails?.whatsappNumber ?: "") }
    var email by remember(myPrivateDetails, currentUser) {
        mutableStateOf(myPrivateDetails?.email?.ifBlank { currentUser?.email ?: "" } ?: (currentUser?.email ?: ""))
    }
    var facebookLink by remember(myPrivateDetails) { mutableStateOf(myPrivateDetails?.facebookProfileLink ?: "") }
    var emergencyName by remember(myPrivateDetails) { mutableStateOf(myPrivateDetails?.emergencyContactName ?: "") }
    var emergencyRelation by remember(myPrivateDetails) { mutableStateOf(myPrivateDetails?.emergencyContactRelationship ?: "") }
    var emergencyPhone by remember(myPrivateDetails) { mutableStateOf(myPrivateDetails?.emergencyContactPhone ?: "") }
    var bikeModel by remember(existingMembership) { mutableStateOf(existingMembership?.bikeBrandModel ?: "") }
    var bikeCc by remember(existingMembership) { mutableStateOf(existingMembership?.bikeCc ?: "") }
    var bikeReg by remember(myPrivateDetails) { mutableStateOf(myPrivateDetails?.registrationNumber ?: "") }

    var showBloodGroup by remember(existingMembership) { mutableStateOf(existingMembership?.privacyShowBloodGroup ?: false) }
    var showBikeReg by remember(existingMembership) { mutableStateOf(existingMembership?.privacyShowBikeReg ?: false) }
    var showContact by remember(existingMembership) { mutableStateOf(existingMembership?.privacyShowContactToClub ?: false) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showDobPicker by remember { mutableStateOf(false) }

    val profilePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) profilePhotoUri = uri
    }
    val bikePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) bikePhotoUri = uri
    }

    val computedAge = remember(dob) { calculateAgeFromIsoDob(dob) }
    val bloodGroups = listOf("A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.registrationTitle,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            if (existingMembership != null) {
                StatusPill(
                    label = when (existingMembership.status) {
                        "approved" -> strings.statusApproved
                        "rejected" -> strings.statusRejected
                        else -> strings.statusPending
                    },
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.secondary
                )
            }
        }

        if (activeClubs.isEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Text(
                    text = strings.noClubsYet,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            ExposedDropdownMenuBox(
                expanded = clubDropdownExpanded,
                onExpandedChange = { clubDropdownExpanded = !clubDropdownExpanded }
            ) {
                OutlinedTextField(
                    value = selectedClub?.let { if (language == AppLanguage.BANGLA) it.nameBn else it.name } ?: "",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(strings.selectClub) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = clubDropdownExpanded) },
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = clubDropdownExpanded,
                    onDismissRequest = { clubDropdownExpanded = false }
                ) {
                    activeClubs.forEach { club ->
                        DropdownMenuItem(
                            text = { Text(if (language == AppLanguage.BANGLA) club.nameBn else club.name) },
                            onClick = {
                                selectedClub = club
                                clubDropdownExpanded = false
                            }
                        )
                    }
                }
            }
        }

        // Photos row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val previewModel: Any? = profilePhotoUri ?: existingMembership?.profilePhotoUrl?.takeIf { it.isNotBlank() }
                    if (previewModel != null) {
                        AsyncImage(
                            model = previewModel,
                            contentDescription = strings.profilePhoto,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(40.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(strings.profilePhoto, style = MaterialTheme.typography.labelMedium)
                    OutlinedButton(
                        onClick = {
                            profilePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.testTag("pick_profile_photo_button")
                    ) {
                        Text(strings.selectPhoto)
                    }
                }
            }

            Card(modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val bikePreview: Any? = bikePhotoUri ?: existingMembership?.bikePhotoUrl?.takeIf { it.isNotBlank() }
                    if (bikePreview != null) {
                        AsyncImage(
                            model = bikePreview,
                            contentDescription = strings.bikePhoto,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    } else {
                        Icon(Icons.Default.TwoWheeler, contentDescription = null, modifier = Modifier.size(40.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(strings.bikePhoto, style = MaterialTheme.typography.labelMedium)
                    OutlinedButton(
                        onClick = {
                            bikePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.testTag("pick_bike_photo_button")
                    ) {
                        Text(strings.selectPhoto)
                    }
                }
            }
        }

        // Personal info
        OutlinedTextField(
            value = fullName,
            onValueChange = { fullName = it },
            label = { Text(strings.fullName) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("reg_full_name")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = dob,
                onValueChange = { dob = it },
                label = { Text(strings.dateOfBirth) },
                singleLine = true,
                trailingIcon = {
                    IconButton(onClick = { showDobPicker = true }) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = strings.pickDate)
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("reg_dob")
            )
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(strings.calculatedAge, style = MaterialTheme.typography.labelSmall)
                    Text(
                        text = "$computedAge ${strings.yearsOld}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Gender chips
        Text(strings.gender, style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Male" to strings.male, "Female" to strings.female, "Other" to strings.other).forEach { (value, label) ->
                FilterChip(
                    selected = gender == value,
                    onClick = { gender = value },
                    label = { Text(label) }
                )
            }
        }

        // Blood group chips
        Text(strings.bloodGroup, style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            bloodGroups.take(4).forEach { bg ->
                FilterChip(selected = bloodGroup == bg, onClick = { bloodGroup = bg }, label = { Text(bg) }, modifier = Modifier.weight(1f))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            bloodGroups.drop(4).forEach { bg ->
                FilterChip(selected = bloodGroup == bg, onClick = { bloodGroup = bg }, label = { Text(bg) }, modifier = Modifier.weight(1f))
            }
        }

        OutlinedTextField(value = occupation, onValueChange = { occupation = it }, label = { Text(strings.occupation) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = presentAddress, onValueChange = { presentAddress = it }, label = { Text(strings.presentAddress) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = permanentAddress, onValueChange = { permanentAddress = it }, label = { Text(strings.permanentAddress) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = mobileNumber, onValueChange = { mobileNumber = it }, label = { Text(strings.mobileNumber) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = whatsappNumber, onValueChange = { whatsappNumber = it }, label = { Text(strings.whatsappNumber) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text(strings.emailLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = facebookLink, onValueChange = { facebookLink = it }, label = { Text(strings.facebookLink) }, singleLine = true, modifier = Modifier.fillMaxWidth())

        // Emergency Contact
        OutlinedTextField(value = emergencyName, onValueChange = { emergencyName = it }, label = { Text(strings.emergencyContactName) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(value = emergencyRelation, onValueChange = { emergencyRelation = it }, label = { Text(strings.emergencyRelationship) }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = emergencyPhone, onValueChange = { emergencyPhone = it }, label = { Text(strings.emergencyPhone) }, singleLine = true, modifier = Modifier.weight(1f))
        }

        // Bike Info
        OutlinedTextField(value = bikeModel, onValueChange = { bikeModel = it }, label = { Text(strings.bikeBrandModel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(value = bikeCc, onValueChange = { bikeCc = it }, label = { Text(strings.bikeCc) }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = bikeReg, onValueChange = { bikeReg = it }, label = { Text(strings.bikeRegNumber) }, singleLine = true, modifier = Modifier.weight(1f))
        }

        // Privacy Controls
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            shape = MaterialTheme.shapes.medium
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.privacyControls, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text(strings.privacyGuaranteeNote, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(strings.showBloodGroupPublicly, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = showBloodGroup, onCheckedChange = { showBloodGroup = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(strings.showBikeRegPublicly, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = showBikeReg, onCheckedChange = { showBikeReg = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(strings.showContactToClub, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = showContact, onCheckedChange = { showContact = it })
                }
            }
        }

        if (!validationError.isNullOrBlank()) {
            Text(validationError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }

        Button(
            onClick = {
                val club = selectedClub
                if (club == null || fullName.isBlank() || computedAge < 12 || presentAddress.isBlank() ||
                    permanentAddress.isBlank() || occupation.isBlank() || mobileNumber.length < 6 ||
                    whatsappNumber.length < 6 || email.isBlank() || emergencyName.isBlank() ||
                    emergencyRelation.isBlank() || emergencyPhone.length < 6 || bikeModel.isBlank() ||
                    bikeCc.isBlank() || bikeReg.isBlank()
                ) {
                    validationError = strings.requiredFieldsMissing
                } else {
                    validationError = null
                    onSubmit(
                        club, fullName, profilePhotoUri, existingMembership?.profilePhotoUrl ?: "",
                        dob, gender, bloodGroup, presentAddress, permanentAddress, occupation,
                        mobileNumber, whatsappNumber, email, facebookLink, emergencyName,
                        emergencyRelation, emergencyPhone, bikeModel, bikeCc, bikeReg,
                        bikePhotoUri, existingMembership?.bikePhotoUrl ?: "",
                        showBloodGroup, showBikeReg, showContact
                    )
                }
            },
            enabled = !isBusy && selectedClub != null,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("submit_registration_button")
        ) {
            Text(if (existingMembership == null) strings.submitApplication else strings.updateProfile)
        }

        Spacer(Modifier.height(20.dp))
    }

    if (showDobPicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDobPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            dob = sdf.format(Date(millis))
                        }
                        showDobPicker = false
                    }
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showDobPicker = false }) { Text(strings.cancel) }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
