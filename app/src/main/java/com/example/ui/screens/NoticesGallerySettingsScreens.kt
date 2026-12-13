package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.ActivityLog
import com.example.model.AppLanguage
import com.example.model.Club
import com.example.model.GalleryPhoto
import com.example.model.Notice
import com.example.model.UserAccount
import com.example.model.UserRole
import com.example.ui.i18n.Strings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoticesScreen(
    strings: Strings,
    language: AppLanguage,
    currentUser: UserAccount?,
    clubs: List<Club>,
    notices: List<Notice>,
    onApplyMembershipClick: () -> Unit,
    onPublishNotice: (Club?, title: String, body: String, priority: String) -> Unit
) {
    if (currentUser?.isApprovedMemberOrAdmin != true) {
        MembersOnlyGateCard(strings = strings, onApplyClick = onApplyMembershipClick)
        return
    }

    val isAdmin = currentUser.parsedRole == UserRole.SUPER_ADMIN || currentUser.parsedRole == UserRole.CLUB_ADMIN
    var showPublishDialog by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            if (isAdmin) {
                FloatingActionButton(
                    onClick = { showPublishDialog = true },
                    modifier = Modifier.testTag("publish_notice_fab"),
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    Icon(Icons.Default.Add, contentDescription = strings.publishNotice)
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
                Text(strings.noticesTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            if (notices.isEmpty()) {
                item { EmptyStateView(icon = Icons.Default.Campaign, message = strings.noDataYet) }
            }
            items(notices, key = { it.id }) { notice ->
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
                            Text(notice.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                            StatusPill(
                                label = if (notice.priority == "urgent") strings.priorityUrgent else strings.priorityNormal,
                                containerColor = if (notice.priority == "urgent") MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (notice.priority == "urgent") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("${notice.clubName} • ${notice.authorName}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.height(8.dp))
                        Text(notice.body, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }

    if (showPublishDialog) {
        val isSuper = currentUser.parsedRole == UserRole.SUPER_ADMIN
        val activeClubs = clubs.filter { it.isActive }
        var selectedClub by remember { mutableStateOf<Club?>(if (isSuper) null else activeClubs.firstOrNull()) }
        var clubExpanded by remember { mutableStateOf(false) }
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        var priority by remember { mutableStateOf("normal") }

        AlertDialog(
            onDismissRequest = { showPublishDialog = false },
            title = { Text(strings.publishNotice) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExposedDropdownMenuBox(expanded = clubExpanded, onExpandedChange = { clubExpanded = !clubExpanded }) {
                        OutlinedTextField(
                            value = selectedClub?.let { if (language == AppLanguage.BANGLA) it.nameBn else it.name } ?: strings.allClubsOption,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(strings.selectClub) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = clubExpanded) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = clubExpanded, onDismissRequest = { clubExpanded = false }) {
                            if (isSuper) {
                                DropdownMenuItem(
                                    text = { Text(strings.allClubsOption) },
                                    onClick = { selectedClub = null; clubExpanded = false }
                                )
                            }
                            activeClubs.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text(if (language == AppLanguage.BANGLA) c.nameBn else c.name) },
                                    onClick = { selectedClub = c; clubExpanded = false }
                                )
                            }
                        }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(strings.noticeTitleLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text(strings.noticeBodyLabel) }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = priority == "normal", onClick = { priority = "normal" }, label = { Text(strings.priorityNormal) })
                        FilterChip(selected = priority == "urgent", onClick = { priority = "urgent" }, label = { Text(strings.priorityUrgent) })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank() && body.isNotBlank() && (isSuper || selectedClub != null)) {
                        onPublishNotice(selectedClub, title, body, priority)
                        showPublishDialog = false
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showPublishDialog = false }) { Text(strings.cancel) } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryScreen(
    strings: Strings,
    language: AppLanguage,
    currentUser: UserAccount?,
    clubs: List<Club>,
    photos: List<GalleryPhoto>,
    onApplyMembershipClick: () -> Unit,
    onUploadPhoto: (Club, eventTitle: String, eventDate: String, caption: String, category: String, photoUri: Uri) -> Unit
) {
    if (currentUser?.isApprovedMemberOrAdmin != true) {
        MembersOnlyGateCard(strings = strings, onApplyClick = onApplyMembershipClick)
        return
    }

    val isAdmin = currentUser.parsedRole == UserRole.SUPER_ADMIN || currentUser.parsedRole == UserRole.CLUB_ADMIN
    var selectedCategory by remember { mutableStateOf("all") }
    var showUploadDialog by remember { mutableStateOf(false) }
    var previewPhoto by remember { mutableStateOf<GalleryPhoto?>(null) }

    val filtered = remember(photos, selectedCategory) {
        if (selectedCategory == "all") photos else photos.filter { it.category == selectedCategory }
    }
    // Group by eventDate + eventTitle
    val grouped = remember(filtered) {
        filtered.groupBy { "${it.eventDate} — ${it.eventTitle}" }
    }

    Scaffold(
        floatingActionButton = {
            if (isAdmin && clubs.any { it.isActive }) {
                FloatingActionButton(
                    onClick = { showUploadDialog = true },
                    modifier = Modifier.testTag("upload_gallery_fab"),
                    containerColor = MaterialTheme.colorScheme.secondary
                ) {
                    Icon(Icons.Default.AddAPhoto, contentDescription = strings.uploadGalleryPhoto)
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
                Text(strings.galleryTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = selectedCategory == "all", onClick = { selectedCategory = "all" }, label = { Text("All") })
                    FilterChip(selected = selectedCategory == "tour", onClick = { selectedCategory = "tour" }, label = { Text(strings.categoryTour) })
                    FilterChip(selected = selectedCategory == "humanitarian", onClick = { selectedCategory = "humanitarian" }, label = { Text(strings.categoryHumanitarian) })
                    FilterChip(selected = selectedCategory == "meetup", onClick = { selectedCategory = "meetup" }, label = { Text(strings.categoryMeetup) })
                }
            }

            if (grouped.isEmpty()) {
                item { EmptyStateView(icon = Icons.Default.PhotoLibrary, message = strings.noDataYet) }
            }

            grouped.forEach { (eventHeader, eventPhotos) ->
                item(key = "header_$eventHeader") {
                    Text(
                        text = eventHeader,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                items(eventPhotos, key = { it.id }) { photo ->
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { previewPhoto = photo }
                    ) {
                        Column {
                            AsyncImage(
                                model = photo.imageUrl,
                                contentDescription = photo.caption.ifBlank { photo.eventTitle },
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp)
                            )
                            Column(modifier = Modifier.padding(12.dp)) {
                                if (photo.caption.isNotBlank()) {
                                    Text(photo.caption, style = MaterialTheme.typography.bodyMedium)
                                }
                                Text(
                                    text = "${photo.clubName} • ${photo.uploadedByName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    previewPhoto?.let { photo ->
        AlertDialog(
            onDismissRequest = { previewPhoto = null },
            title = { Text(photo.eventTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AsyncImage(
                        model = photo.imageUrl,
                        contentDescription = photo.eventTitle,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Text("${photo.eventDate} • ${photo.clubName}", style = MaterialTheme.typography.labelMedium)
                    if (photo.caption.isNotBlank()) Text(photo.caption)
                }
            },
            confirmButton = { Button(onClick = { previewPhoto = null }) { Text(strings.close) } }
        )
    }

    if (showUploadDialog) {
        val activeClubs = clubs.filter { it.isActive }
        var selectedClub by remember { mutableStateOf(activeClubs.firstOrNull()) }
        var clubExpanded by remember { mutableStateOf(false) }
        var eventTitle by remember { mutableStateOf("") }
        var eventDate by remember { mutableStateOf("2026-11-14") }
        var caption by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("tour") }
        var pickedUri by remember { mutableStateOf<Uri?>(null) }

        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) pickedUri = uri
        }

        AlertDialog(
            onDismissRequest = { showUploadDialog = false },
            title = { Text(strings.uploadGalleryPhoto) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExposedDropdownMenuBox(expanded = clubExpanded, onExpandedChange = { clubExpanded = !clubExpanded }) {
                        OutlinedTextField(
                            value = selectedClub?.let { if (language == AppLanguage.BANGLA) it.nameBn else it.name } ?: "",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(strings.selectClub) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = clubExpanded) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = clubExpanded, onDismissRequest = { clubExpanded = false }) {
                            activeClubs.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text(if (language == AppLanguage.BANGLA) c.nameBn else c.name) },
                                    onClick = { selectedClub = c; clubExpanded = false }
                                )
                            }
                        }
                    }
                    OutlinedTextField(value = eventTitle, onValueChange = { eventTitle = it }, label = { Text(strings.eventTitleLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = eventDate, onValueChange = { eventDate = it }, label = { Text(strings.eventDateLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = caption, onValueChange = { caption = it }, label = { Text(strings.photoCaption) }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = category == "tour", onClick = { category = "tour" }, label = { Text(strings.categoryTour) })
                        FilterChip(selected = category == "humanitarian", onClick = { category = "humanitarian" }, label = { Text(strings.categoryHumanitarian) })
                        FilterChip(selected = category == "meetup", onClick = { category = "meetup" }, label = { Text(strings.categoryMeetup) })
                    }
                    OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (pickedUri != null) "Photo Selected" else strings.selectPhoto)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val club = selectedClub
                    val uri = pickedUri
                    if (club != null && uri != null && eventTitle.isNotBlank()) {
                        onUploadPhoto(club, eventTitle, eventDate, caption, category, uri)
                        showUploadDialog = false
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showUploadDialog = false }) { Text(strings.cancel) } }
        )
    }
}

@Composable
fun SettingsScreen(
    strings: Strings,
    language: AppLanguage,
    currentUser: UserAccount?,
    activityLogs: List<ActivityLog>,
    onLanguageChange: (AppLanguage) -> Unit,
    onSignOutClick: () -> Unit
) {
    val context = LocalContext.current
    val isAdmin = currentUser?.parsedRole == UserRole.SUPER_ADMIN || currentUser?.parsedRole == UserRole.CLUB_ADMIN

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(strings.settingsTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

        // Language Selection
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.languageSetting, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onLanguageChange(AppLanguage.BANGLA) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = language == AppLanguage.BANGLA,
                            onClick = { onLanguageChange(AppLanguage.BANGLA) }
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(strings.banglaLabel)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onLanguageChange(AppLanguage.ENGLISH) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = language == AppLanguage.ENGLISH,
                            onClick = { onLanguageChange(AppLanguage.ENGLISH) }
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(strings.englishLabel)
                    }
                }
            }
        }

        // Backup & Recovery Plan
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Backup, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.backupAndSecurityTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(strings.backupPlanBody, style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val summary = "Firebase Project: musafir-bikers\nOrg: Mymensingh Musafir Bikers\nLogs count: ${activityLogs.size}\n${strings.backupPlanBody}"
                            clipboard.setPrimaryClip(ClipData.newPlainText("MusafirBackupPlan", summary))
                        }
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.exportBackupSummary)
                    }
                }
            }
        }

        // Immutable Audit Trail (Admin only)
        if (isAdmin) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("${strings.auditLogsTitle} (${activityLogs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
            if (activityLogs.isEmpty()) {
                item { EmptyStateView(icon = Icons.Default.Security, message = strings.noDataYet) }
            } else {
                items(activityLogs.take(25), key = { it.id }) { log ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(log.summary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            Text(
                                text = "${log.actorName} • ${log.actionType} (${log.targetCollection})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Sign Out
        item {
            Button(
                onClick = onSignOutClick,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(strings.signOut)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
