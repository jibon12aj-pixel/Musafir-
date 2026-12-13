package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.AppLanguage
import com.example.model.Club
import com.example.model.Donation
import com.example.model.Expense
import com.example.model.HumanitarianActivity
import com.example.model.UserAccount
import com.example.model.UserRole
import com.example.ui.i18n.Strings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HumanitarianScreen(
    strings: Strings,
    language: AppLanguage,
    currentUser: UserAccount?,
    clubs: List<Club>,
    activities: List<HumanitarianActivity>,
    donations: List<Donation>,
    expenses: List<Expense>,
    onCreateActivity: (Club, title: String, desc: String, date: String, location: String, beneficiaries: Long, photoUri: Uri?, isPublished: Boolean, status: String) -> Unit,
    onTogglePublish: (HumanitarianActivity) -> Unit,
    onRecordDonation: (HumanitarianActivity, donorName: String, isAnonymous: Boolean, amount: Double, date: String, method: String, note: String) -> Unit,
    onRecordExpense: (HumanitarianActivity, category: String, desc: String, amount: Double, date: String, receiptUri: Uri?) -> Unit
) {
    val isAdmin = currentUser?.parsedRole == UserRole.SUPER_ADMIN || currentUser?.parsedRole == UserRole.CLUB_ADMIN
    var filterStatus by remember { mutableStateOf("all") }
    var selectedActivity by remember { mutableStateOf<HumanitarianActivity?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var donationTarget by remember { mutableStateOf<HumanitarianActivity?>(null) }
    var expenseTarget by remember { mutableStateOf<HumanitarianActivity?>(null) }

    val filtered = remember(activities, filterStatus) {
        when (filterStatus) {
            "ongoing" -> activities.filter { it.status == "ongoing" }
            "completed" -> activities.filter { it.status == "completed" }
            else -> activities
        }
    }

    Scaffold(
        floatingActionButton = {
            if (isAdmin && clubs.any { it.isActive }) {
                FloatingActionButton(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.testTag("create_activity_fab"),
                    containerColor = MaterialTheme.colorScheme.tertiary
                ) {
                    Icon(Icons.Default.Add, contentDescription = strings.createActivity)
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.humanitarianTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    StatusPill(
                        label = strings.publicAccessBadge,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.tertiary
                    )
                }
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.small
                ) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.beneficiaryPrivacyNote, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = filterStatus == "all", onClick = { filterStatus = "all" }, label = { Text("All (${activities.size})") })
                    FilterChip(selected = filterStatus == "ongoing", onClick = { filterStatus = "ongoing" }, label = { Text(strings.tourStatusOngoing) })
                    FilterChip(selected = filterStatus == "completed", onClick = { filterStatus = "completed" }, label = { Text(strings.tourStatusCompleted) })
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateView(icon = Icons.Default.VolunteerActivism, message = strings.noDataYet)
                }
            }

            items(filtered, key = { it.id }) { activity ->
                val balance = activity.totalDonations - activity.totalExpenses
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedActivity = activity }
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(activity.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                            StatusPill(
                                label = if (activity.isPublished) strings.publishedLabel else strings.draftLabel,
                                containerColor = if (activity.isPublished) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (activity.isPublished) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.secondary)
                                Spacer(Modifier.width(4.dp))
                                Text(activity.activityDate, style = MaterialTheme.typography.labelMedium)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Place, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(4.dp))
                                Text(activity.location, style = MaterialTheme.typography.labelMedium)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.People, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.tertiary)
                                Spacer(Modifier.width(4.dp))
                                Text("${activity.beneficiaryCount}", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(activity.description, style = MaterialTheme.typography.bodyMedium, maxLines = 3)

                        if (activity.photoUrls.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(activity.photoUrls) { url ->
                                    AsyncImage(
                                        model = url,
                                        contentDescription = activity.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(104.dp, 76.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(strings.donationsReceived, style = MaterialTheme.typography.labelSmall)
                                    Text(formatBdt(activity.totalDonations), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                                }
                                Column {
                                    Text(strings.totalExpensesLabel, style = MaterialTheme.typography.labelSmall)
                                    Text(formatBdt(activity.totalExpenses), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                                Column {
                                    Text(strings.remainingBalance, style = MaterialTheme.typography.labelSmall)
                                    Text(formatBdt(balance), fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        if (isAdmin) {
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { donationTarget = activity }) { Text(strings.recordDonation) }
                                OutlinedButton(onClick = { expenseTarget = activity }) { Text(strings.recordExpense) }
                            }
                        }
                    }
                }
            }
        }
    }

    // Detail Dialog with Expense Breakdown, Receipts & Donation Ledger
    selectedActivity?.let { activity ->
        val actDonations = donations.filter { it.activityId == activity.id }
        val actExpenses = expenses.filter { it.activityId == activity.id }
        AlertDialog(
            onDismissRequest = { selectedActivity = null },
            title = { Text(activity.title) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("${activity.location} • ${activity.activityDate}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    Text("${strings.beneficiariesCountLabel}: ${activity.beneficiaryCount}", fontWeight = FontWeight.Bold)
                    Text(activity.description, style = MaterialTheme.typography.bodyMedium)

                    HorizontalDivider()
                    Text(strings.expenseBreakdown, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (actExpenses.isEmpty()) {
                        Text(strings.noDataYet, style = MaterialTheme.typography.bodyMedium)
                    } else {
                        actExpenses.forEach { exp ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${exp.category}: ${exp.description}", style = MaterialTheme.typography.bodyMedium)
                                    Text(exp.expenseDate, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(formatBdt(exp.amount), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }

                    if (activity.receiptUrls.isNotEmpty()) {
                        HorizontalDivider()
                        Text(strings.receiptsAndDocs, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(activity.receiptUrls) { url ->
                                AsyncImage(
                                    model = url,
                                    contentDescription = strings.receiptsAndDocs,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(100.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            }
                        }
                    }

                    HorizontalDivider()
                    Text(strings.donationLedger, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (actDonations.isEmpty()) {
                        Text(strings.noDataYet, style = MaterialTheme.typography.bodyMedium)
                    } else {
                        actDonations.forEach { don ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(don.donorDisplayName, style = MaterialTheme.typography.bodyMedium)
                                    Text("${don.paymentMethod} • ${don.donationDate}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(formatBdt(don.amount), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isAdmin && !activity.isPublished) {
                        OutlinedButton(onClick = {
                            onTogglePublish(activity)
                            selectedActivity = null
                        }) { Text(strings.publishNow) }
                    }
                    Button(onClick = { selectedActivity = null }) { Text(strings.close) }
                }
            }
        )
    }

    if (showCreateDialog) {
        val activeClubs = clubs.filter { it.isActive }
        var selectedClub by remember { mutableStateOf(activeClubs.firstOrNull()) }
        var clubExpanded by remember { mutableStateOf(false) }
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var date by remember { mutableStateOf("2026-11-15") }
        var location by remember { mutableStateOf("") }
        var beneficiaries by remember { mutableStateOf("100") }
        var isPublished by remember { mutableStateOf(true) }
        var photoUri by remember { mutableStateOf<Uri?>(null) }

        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) photoUri = uri
        }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(strings.createActivity) },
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
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(strings.activityTitle) }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text(strings.activityDesc) }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text(strings.activityDate) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text(strings.activityLocation) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = beneficiaries, onValueChange = { beneficiaries = it.filter { ch -> ch.isDigit() } }, label = { Text(strings.beneficiariesCountLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(strings.publishImmediately, modifier = Modifier.weight(1f))
                        Switch(checked = isPublished, onCheckedChange = { isPublished = it })
                    }
                    OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (photoUri != null) "Photo Ready" else strings.selectPhoto)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val club = selectedClub
                    val count = beneficiaries.toLongOrNull() ?: 0L
                    if (club != null && title.isNotBlank() && desc.isNotBlank() && location.isNotBlank()) {
                        onCreateActivity(club, title, desc, date, location, count, photoUri, isPublished, "ongoing")
                        showCreateDialog = false
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text(strings.cancel) } }
        )
    }

    donationTarget?.let { activity ->
        var donorName by remember { mutableStateOf("") }
        var isAnon by remember { mutableStateOf(false) }
        var amount by remember { mutableStateOf("") }
        var date by remember { mutableStateOf("2026-11-14") }
        var method by remember { mutableStateOf("bKash") }
        var note by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { donationTarget = null },
            title = { Text(strings.recordDonation) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(strings.anonymousDonor)
                        Switch(checked = isAnon, onCheckedChange = { isAnon = it })
                    }
                    if (!isAnon) {
                        OutlinedTextField(value = donorName, onValueChange = { donorName = it }, label = { Text(strings.donorName) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text(strings.amountBdt) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text(strings.activityDate) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = method, onValueChange = { method = it }, label = { Text(strings.paymentMethod) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(strings.referenceNote) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amount.toDoubleOrNull() ?: 0.0
                    if (amt > 0 && (isAnon || donorName.isNotBlank())) {
                        onRecordDonation(activity, donorName, isAnon, amt, date, method, note)
                        donationTarget = null
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { donationTarget = null }) { Text(strings.cancel) } }
        )
    }

    expenseTarget?.let { activity ->
        var category by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        var date by remember { mutableStateOf("2026-11-14") }
        var receiptUri by remember { mutableStateOf<Uri?>(null) }

        val receiptPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) receiptUri = uri
        }

        AlertDialog(
            onDismissRequest = { expenseTarget = null },
            title = { Text(strings.recordExpense) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text(strings.expenseCategory) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text(strings.expenseDesc) }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text(strings.amountBdt) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text(strings.activityDate) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(onClick = { receiptPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (receiptUri != null) "Receipt Selected" else strings.uploadReceipt)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amount.toDoubleOrNull() ?: 0.0
                    if (amt > 0 && category.isNotBlank() && desc.isNotBlank()) {
                        onRecordExpense(activity, category, desc, amt, date, receiptUri)
                        expenseTarget = null
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { expenseTarget = null }) { Text(strings.cancel) } }
        )
    }
}
