package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.model.UserRole
import com.example.ui.i18n.Strings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClubsScreen(
    strings: Strings,
    language: AppLanguage,
    currentUser: UserAccount?,
    clubs: List<Club>,
    allUsers: List<UserAccount>,
    onInitDefaultClub: () -> Unit,
    onCreateClub: (name: String, nameBn: String, city: String, desc: String, descBn: String, adminUid: String, adminName: String, adminEmail: String) -> Unit,
    onToggleActive: (Club, Boolean) -> Unit
) {
    val isSuperAdmin = currentUser?.parsedRole == UserRole.SUPER_ADMIN
    var showCreateDialog by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            if (isSuperAdmin) {
                FloatingActionButton(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.testTag("create_club_fab"),
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    Icon(Icons.Default.Add, contentDescription = strings.createClub)
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = strings.clubsTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            if (clubs.isEmpty() && isSuperAdmin) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = strings.noClubsYet,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = onInitDefaultClub,
                                modifier = Modifier.testTag("init_default_club_button")
                            ) {
                                Text(strings.initDefaultClub)
                            }
                        }
                    }
                }
            } else if (clubs.isEmpty()) {
                item {
                    EmptyStateView(icon = Icons.Default.Groups, message = strings.noClubsYet)
                }
            }

            items(clubs, key = { it.id }) { club ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (language == AppLanguage.BANGLA) club.nameBn else club.name,
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = if (language == AppLanguage.BANGLA) club.name else club.nameBn,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                label = if (club.isActive) strings.activeLabel else strings.inactiveLabel,
                                containerColor = if (club.isActive) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (club.isActive) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (language == AppLanguage.BANGLA) club.descriptionBn else club.description,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.LocationCity, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                                Spacer(Modifier.width(4.dp))
                                Text(club.city, style = MaterialTheme.typography.labelMedium)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(4.dp))
                                Text("${strings.clubAdminLabel}: ${club.adminName}", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        if (isSuperAdmin) {
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = { onToggleActive(club, !club.isActive) },
                                modifier = Modifier.testTag("toggle_club_${club.id}")
                            ) {
                                Text(if (club.isActive) strings.deactivate else strings.activate)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog && currentUser != null) {
        var nameEn by remember { mutableStateOf("") }
        var nameBn by remember { mutableStateOf("") }
        var city by remember { mutableStateOf("") }
        var descEn by remember { mutableStateOf("") }
        var descBn by remember { mutableStateOf("") }
        var selectedAdmin by remember { mutableStateOf(currentUser) }
        var adminMenuExpanded by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(strings.createClub) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(value = nameEn, onValueChange = { nameEn = it }, label = { Text(strings.clubNameEn) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = nameBn, onValueChange = { nameBn = it }, label = { Text(strings.clubNameBn) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text(strings.clubCity) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = descEn, onValueChange = { descEn = it }, label = { Text(strings.clubDescEn) }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = descBn, onValueChange = { descBn = it }, label = { Text(strings.clubDescBn) }, modifier = Modifier.fillMaxWidth())

                    ExposedDropdownMenuBox(
                        expanded = adminMenuExpanded,
                        onExpandedChange = { adminMenuExpanded = !adminMenuExpanded }
                    ) {
                        OutlinedTextField(
                            value = "${selectedAdmin.displayName} (${selectedAdmin.email})",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(strings.selectClubAdmin) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = adminMenuExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = adminMenuExpanded,
                            onDismissRequest = { adminMenuExpanded = false }
                        ) {
                            val candidates = if (allUsers.isNotEmpty()) allUsers else listOf(currentUser)
                            candidates.forEach { userOption ->
                                DropdownMenuItem(
                                    text = { Text("${userOption.displayName} (${userOption.email})") },
                                    onClick = {
                                        selectedAdmin = userOption
                                        adminMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (nameEn.isNotBlank() && city.isNotBlank()) {
                            onCreateClub(
                                nameEn,
                                nameBn.ifBlank { nameEn },
                                city,
                                descEn.ifBlank { nameEn },
                                descBn.ifBlank { nameBn.ifBlank { nameEn } },
                                selectedAdmin.uid,
                                selectedAdmin.displayName,
                                selectedAdmin.email
                            )
                            showCreateDialog = false
                        }
                    },
                    modifier = Modifier.testTag("confirm_create_club_button")
                ) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
fun MembersScreen(
    strings: Strings,
    currentUser: UserAccount?,
    approvedMembers: List<Membership>,
    manageableMembers: List<Membership>,
    inspectedPrivateDetails: MembershipPrivateDetails?,
    onApplyMembershipClick: () -> Unit,
    onReviewMembership: (Membership, Boolean) -> Unit,
    onInspectPrivateDetails: (String) -> Unit,
    onClearPrivateDetails: () -> Unit
) {
    if (currentUser?.isApprovedMemberOrAdmin != true) {
        MembersOnlyGateCard(strings = strings, onApplyClick = onApplyMembershipClick)
        return
    }

    val isAdmin = currentUser.parsedRole == UserRole.SUPER_ADMIN || currentUser.parsedRole == UserRole.CLUB_ADMIN
    var selectedTab by remember { mutableIntStateOf(0) }
    val pendingList = manageableMembers.filter { it.status == "pending" }

    Column(modifier = Modifier.fillMaxSize()) {
        if (isAdmin) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("${strings.membersDirectory} (${approvedMembers.size})") },
                    modifier = Modifier.testTag("members_directory_tab")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("${strings.pendingApprovals} (${pendingList.size})") },
                    modifier = Modifier.testTag("members_pending_tab")
                )
            }
        }

        val itemsToShow = if (isAdmin && selectedTab == 1) pendingList else approvedMembers
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (itemsToShow.isEmpty()) {
                item {
                    EmptyStateView(icon = Icons.Default.Person, message = strings.noDataYet)
                }
            }
            items(itemsToShow, key = { it.id }) { member ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (member.profilePhotoUrl.isNotBlank()) {
                                AsyncImage(
                                    model = member.profilePhotoUrl,
                                    contentDescription = member.fullName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                Surface(
                                    modifier = Modifier.size(52.dp),
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.padding(12.dp))
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(member.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("${member.clubName} • ${member.occupation}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.TwoWheeler, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(4.dp))
                                    Text("${member.bikeBrandModel} (${member.bikeCc})", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }

                        if (member.bloodGroup.isNotBlank() || member.bikeRegNumberPublic.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (member.bloodGroup.isNotBlank()) {
                                    StatusPill(
                                        label = "${strings.bloodGroup}: ${member.bloodGroup}",
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (member.bikeRegNumberPublic.isNotBlank()) {
                                    StatusPill(
                                        label = member.bikeRegNumberPublic,
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (isAdmin) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onInspectPrivateDetails(member.id) },
                                    modifier = Modifier.testTag("inspect_member_${member.id}")
                                ) {
                                    Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.viewPrivateDetails)
                                }
                                if (member.status == "pending") {
                                    Button(
                                        onClick = { onReviewMembership(member, true) },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                                        modifier = Modifier.testTag("approve_member_${member.id}")
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(strings.approve)
                                    }
                                    OutlinedButton(
                                        onClick = { onReviewMembership(member, false) },
                                        modifier = Modifier.testTag("reject_member_${member.id}")
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(strings.reject)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (inspectedPrivateDetails != null) {
        AlertDialog(
            onDismissRequest = onClearPrivateDetails,
            title = { Text(strings.privateDetailsTitle) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("${strings.dateOfBirth}: ${inspectedPrivateDetails.dateOfBirth} (${inspectedPrivateDetails.calculatedAge} ${strings.yearsOld})")
                    Text("${strings.gender}: ${inspectedPrivateDetails.gender}")
                    Text("${strings.bloodGroup}: ${inspectedPrivateDetails.bloodGroup}")
                    Text("${strings.mobileNumber}: ${inspectedPrivateDetails.mobileNumber}")
                    Text("${strings.whatsappNumber}: ${inspectedPrivateDetails.whatsappNumber}")
                    Text("${strings.emailLabel}: ${inspectedPrivateDetails.email}")
                    if (inspectedPrivateDetails.facebookProfileLink.isNotBlank()) {
                        Text("${strings.facebookLink}: ${inspectedPrivateDetails.facebookProfileLink}")
                    }
                    Text("${strings.presentAddress}: ${inspectedPrivateDetails.presentAddress}")
                    Text("${strings.permanentAddress}: ${inspectedPrivateDetails.permanentAddress}")
                    Text("${strings.emergencyContactName}: ${inspectedPrivateDetails.emergencyContactName} (${inspectedPrivateDetails.emergencyContactRelationship}) - ${inspectedPrivateDetails.emergencyContactPhone}")
                    Text("${strings.bikeRegNumber}: ${inspectedPrivateDetails.registrationNumber}")
                }
            },
            confirmButton = {
                Button(onClick = onClearPrivateDetails) { Text(strings.close) }
            }
        )
    }
}
