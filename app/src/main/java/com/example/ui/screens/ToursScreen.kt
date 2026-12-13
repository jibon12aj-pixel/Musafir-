package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import com.example.model.Tour
import com.example.model.TourParticipant
import com.example.model.UserAccount
import com.example.model.UserRole
import com.example.ui.i18n.Strings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToursScreen(
    strings: Strings,
    language: AppLanguage,
    currentUser: UserAccount?,
    clubs: List<Club>,
    tours: List<Tour>,
    selectedTourParticipants: List<TourParticipant>,
    onApplyMembershipClick: () -> Unit,
    onSelectTourForParticipants: (String?) -> Unit,
    onCreateTour: (Club, title: String, destination: String, date: String, desc: String, status: String, photoUri: Uri?) -> Unit,
    onJoinTour: (Tour) -> Unit,
    onAddTourPhoto: (Tour, Uri) -> Unit,
    onMarkTourCompleted: (Tour) -> Unit
) {
    if (currentUser?.isApprovedMemberOrAdmin != true) {
        MembersOnlyGateCard(strings = strings, onApplyClick = onApplyMembershipClick)
        return
    }

    val isAdmin = currentUser.parsedRole == UserRole.SUPER_ADMIN || currentUser.parsedRole == UserRole.CLUB_ADMIN
    var selectedTab by remember { mutableIntStateOf(0) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var activeParticipantsTour by remember { mutableStateOf<Tour?>(null) }
    var photoTargetTour by remember { mutableStateOf<Tour?>(null) }

    val addPhotoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val target = photoTargetTour
        if (uri != null && target != null) {
            onAddTourPhoto(target, uri)
        }
        photoTargetTour = null
    }

    val upcomingList = tours.filter { it.status == "upcoming" || it.status == "ongoing" }
    val historyList = tours.filter { it.status == "completed" }

    Scaffold(
        floatingActionButton = {
            if (isAdmin && clubs.any { it.isActive }) {
                FloatingActionButton(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.testTag("create_tour_fab"),
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    Icon(Icons.Default.Add, contentDescription = strings.createTour)
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("${strings.upcomingAndOngoing} (${upcomingList.size})") },
                    modifier = Modifier.testTag("tours_upcoming_tab")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("${strings.tourHistory} (${historyList.size})") },
                    modifier = Modifier.testTag("tours_history_tab")
                )
            }

            val displayed = if (selectedTab == 0) upcomingList else historyList
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (displayed.isEmpty()) {
                    item {
                        EmptyStateView(icon = Icons.AutoMirrored.Filled.DirectionsBike, message = strings.noDataYet)
                    }
                }
                items(displayed, key = { it.id }) { tour ->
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
                                    Text(tour.title, style = MaterialTheme.typography.titleLarge)
                                    Text(tour.clubName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                }
                                StatusPill(
                                    label = when (tour.status) {
                                        "ongoing" -> strings.tourStatusOngoing
                                        "completed" -> strings.tourStatusCompleted
                                        else -> strings.tourStatusUpcoming
                                    },
                                    containerColor = if (tour.status == "completed") MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = if (tour.status == "completed") MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.tertiary
                                )
                            }

                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Place, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(4.dp))
                                    Text(tour.destination, style = MaterialTheme.typography.bodyMedium)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                                    Spacer(Modifier.width(4.dp))
                                    Text(tour.tourDate, style = MaterialTheme.typography.bodyMedium)
                                }
                            }

                            Spacer(Modifier.height(8.dp))
                            Text(tour.description, style = MaterialTheme.typography.bodyMedium)

                            if (tour.photoUrls.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(tour.photoUrls) { url ->
                                        AsyncImage(
                                            model = url,
                                            contentDescription = tour.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(110.dp, 82.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (tour.status != "completed") {
                                    Button(
                                        onClick = { onJoinTour(tour) },
                                        modifier = Modifier.testTag("join_tour_${tour.id}")
                                    ) {
                                        Text(strings.joinRide)
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        activeParticipantsTour = tour
                                        onSelectTourForParticipants(tour.id)
                                    },
                                    modifier = Modifier.testTag("participants_tour_${tour.id}")
                                ) {
                                    Icon(Icons.Default.Group, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("${strings.participantsLabel} (${tour.participantCount})")
                                }
                            }

                            if (isAdmin) {
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            photoTargetTour = tour
                                            addPhotoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        }
                                    ) {
                                        Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(strings.addTourPhoto)
                                    }
                                    if (tour.status != "completed") {
                                        OutlinedButton(onClick = { onMarkTourCompleted(tour) }) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(strings.markCompleted)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (activeParticipantsTour != null) {
        AlertDialog(
            onDismissRequest = {
                activeParticipantsTour = null
                onSelectTourForParticipants(null)
            },
            title = { Text("${activeParticipantsTour?.title} — ${strings.participantsLabel}") },
            text = {
                if (selectedTourParticipants.isEmpty()) {
                    Text(strings.noDataYet)
                } else {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        selectedTourParticipants.forEach { p ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(p.fullName, fontWeight = FontWeight.SemiBold)
                                Text("${p.bikeBrandModel} (${p.bikeCc})", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    activeParticipantsTour = null
                    onSelectTourForParticipants(null)
                }) {
                    Text(strings.close)
                }
            }
        )
    }

    if (showCreateDialog) {
        val activeClubs = clubs.filter { it.isActive }
        var selectedClub by remember { mutableStateOf(activeClubs.firstOrNull()) }
        var clubExpanded by remember { mutableStateOf(false) }
        var title by remember { mutableStateOf("") }
        var destination by remember { mutableStateOf("") }
        var date by remember { mutableStateOf("2026-12-01") }
        var description by remember { mutableStateOf("") }
        var pickedPhoto by remember { mutableStateOf<Uri?>(null) }

        val createPhotoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) pickedPhoto = uri
        }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(strings.createTour) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ExposedDropdownMenuBox(expanded = clubExpanded, onExpandedChange = { clubExpanded = !clubExpanded }) {
                        OutlinedTextField(
                            value = selectedClub?.let { if (language == AppLanguage.BANGLA) it.nameBn else it.name } ?: "",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(strings.selectClub) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = clubExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = clubExpanded, onDismissRequest = { clubExpanded = false }) {
                            activeClubs.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text(if (language == AppLanguage.BANGLA) c.nameBn else c.name) },
                                    onClick = {
                                        selectedClub = c
                                        clubExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(strings.tourTitle) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = destination, onValueChange = { destination = it }, label = { Text(strings.tourDestination) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text(strings.tourDate) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text(strings.tourDescription) }, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(onClick = {
                        createPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (pickedPhoto != null) "1 Photo Selected" else strings.addTourPhoto)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val club = selectedClub
                    if (club != null && title.isNotBlank() && destination.isNotBlank() && description.isNotBlank()) {
                        onCreateTour(club, title, destination, date, description, "upcoming", pickedPhoto)
                        showCreateDialog = false
                    }
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}
