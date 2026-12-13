package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.prefs.LanguagePreferences
import com.example.data.remote.MusafirRepository
import com.example.data.remote.StorageRepository
import com.example.data.remote.signOut
import com.example.model.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.screens.AuthAndPublicScreen
import com.example.ui.screens.ClubsScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.HumanitarianScreen
import com.example.ui.screens.MembersScreen
import com.example.ui.screens.NoticesScreen
import com.example.ui.screens.RegistrationScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ToursScreen
import com.example.ui.theme.MusafirBikersTheme
import com.example.ui.viewmodel.MusafirViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MusafirBikersTheme {
                AppContent()
            }
        }
    }
}

sealed class NavDestination(val route: String, val icon: ImageVector) {
    data object Home : NavDestination("home", Icons.Default.Home)
    data object Clubs : NavDestination("clubs", Icons.Default.TwoWheeler)
    data object Members : NavDestination("members", Icons.Default.Groups)
    data object Tours : NavDestination("tours", Icons.AutoMirrored.Filled.DirectionsBike)
    data object Gallery : NavDestination("gallery", Icons.Default.PhotoLibrary)
    data object Notices : NavDestination("notices", Icons.Default.Campaign)
    data object Humanitarian : NavDestination("humanitarian", Icons.Default.VolunteerActivism)
    data object Profile : NavDestination("profile", Icons.Default.Person)
    data object Settings : NavDestination("settings", Icons.Default.Settings)
}

@Composable
fun AppContent() {
    val context = LocalContext.current
    val languagePrefs = remember(context) { LanguagePreferences(context.applicationContext) }
    val language by languagePrefs.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.BANGLA)
    val scope = rememberCoroutineScope()

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    if (currentUser == null) {
        AuthAndPublicScreen(
            language = language,
            onLanguageChange = { newLang ->
                scope.launch { languagePrefs.setLanguage(newLang) }
            },
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        val uid = currentUser!!.uid
        key(uid) {
            val viewModel: MusafirViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        MusafirViewModel(
                            repository = MusafirRepository(db),
                            storageRepository = StorageRepository(app),
                            languagePreferences = LanguagePreferences(app),
                            currentUserId = uid
                        )
                    }
                }
            )
            MainDashboard(
                viewModel = viewModel,
                language = language
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainDashboard(
    viewModel: MusafirViewModel,
    language: AppLanguage
) {
    val strings = AppStrings.get(language)
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }

    var currentRoute by rememberSaveable { mutableStateOf(NavDestination.Home.route) }

    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val clubs by viewModel.clubs.collectAsStateWithLifecycle()
    val approvedMembers by viewModel.approvedMemberships.collectAsStateWithLifecycle()
    val myMemberships by viewModel.myMemberships.collectAsStateWithLifecycle()
    val manageableMembers by viewModel.manageableMemberships.collectAsStateWithLifecycle()
    val allUsers by viewModel.allUsersForSuperAdmin.collectAsStateWithLifecycle()
    val tours by viewModel.tours.collectAsStateWithLifecycle()
    val selectedTourParticipants by viewModel.selectedTourParticipants.collectAsStateWithLifecycle()
    val activities by viewModel.activities.collectAsStateWithLifecycle()
    val donations by viewModel.donations.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val notices by viewModel.notices.collectAsStateWithLifecycle()
    val galleryPhotos by viewModel.galleryPhotos.collectAsStateWithLifecycle()
    val activityLogs by viewModel.activityLogs.collectAsStateWithLifecycle()
    val inspectedPrivateDetails by viewModel.inspectedPrivateDetails.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()

    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    // BackHandler returns secondary tabs to Home
    BackHandler(enabled = currentRoute != NavDestination.Home.route) {
        currentRoute = NavDestination.Home.route
    }

    val allMenuDestinations = listOf(
        NavDestination.Home to strings.menuHome,
        NavDestination.Clubs to strings.menuClubs,
        NavDestination.Members to strings.menuMembers,
        NavDestination.Tours to strings.menuTours,
        NavDestination.Gallery to strings.menuGallery,
        NavDestination.Notices to strings.menuNotices,
        NavDestination.Humanitarian to strings.menuHumanitarian,
        NavDestination.Profile to strings.menuProfile,
        NavDestination.Settings to strings.menuSettings
    )

    val bottomBarDestinations = listOf(
        NavDestination.Home to strings.menuHome,
        NavDestination.Tours to strings.menuTours,
        NavDestination.Humanitarian to strings.menuHumanitarian,
        NavDestination.Notices to strings.menuNotices
    )

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(shape = CircleShape, modifier = Modifier.size(52.dp)) {
                            Image(
                                painter = painterResource(id = R.drawable.musafir_logo),
                                contentDescription = strings.orgName,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(strings.appTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(strings.orgName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(bottom = 8.dp))
                    allMenuDestinations.forEach { (dest, label) ->
                        NavigationDrawerItem(
                            icon = { Icon(dest.icon, contentDescription = null) },
                            label = { Text(label) },
                            selected = currentRoute == dest.route,
                            onClick = {
                                currentRoute = dest.route
                                scope.launch { drawerState.close() }
                            },
                            modifier = Modifier
                                .padding(horizontal = 12.dp)
                                .testTag("drawer_${dest.route}")
                        )
                    }
                }
            }
        }
    ) {
        androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 840.dp
            Row(modifier = Modifier.fillMaxSize()) {
                if (isWideScreen) {
                    NavigationRail {
                        Spacer(Modifier.height(16.dp))
                        allMenuDestinations.forEach { (dest, label) ->
                            NavigationRailItem(
                                selected = currentRoute == dest.route,
                                onClick = { currentRoute = dest.route },
                                icon = { Icon(dest.icon, contentDescription = label) },
                                label = { Text(label, maxLines = 1) }
                            )
                        }
                    }
                }

                Scaffold(
                    modifier = Modifier.weight(1f),
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            navigationIcon = {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("open_drawer_button")
                                ) {
                                    Icon(Icons.Default.Menu, contentDescription = "Menu")
                                }
                            },
                            title = {
                                val title = allMenuDestinations.firstOrNull { it.first.route == currentRoute }?.second ?: strings.appTitle
                                Text(title, maxLines = 1)
                            },
                            actions = {
                                TextButton(
                                    onClick = {
                                        val nextLang = if (language == AppLanguage.BANGLA) AppLanguage.ENGLISH else AppLanguage.BANGLA
                                        viewModel.setLanguage(nextLang)
                                    },
                                    modifier = Modifier.testTag("topbar_language_toggle")
                                ) {
                                    Icon(Icons.Default.Language, contentDescription = strings.languageSetting, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (language == AppLanguage.BANGLA) "EN" else "বাং")
                                }
                            }
                        )
                    },
                    bottomBar = {
                        if (!isWideScreen) {
                            NavigationBar(windowInsets = WindowInsets.navigationBars) {
                                bottomBarDestinations.forEach { (dest, label) ->
                                    NavigationBarItem(
                                        selected = currentRoute == dest.route,
                                        onClick = { currentRoute = dest.route },
                                        icon = { Icon(dest.icon, contentDescription = label) },
                                        label = { Text(label, maxLines = 1) },
                                        modifier = Modifier.testTag("bottom_${dest.route}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            if (isBusy) {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                            when (currentRoute) {
                                NavDestination.Home.route -> HomeScreen(
                                    strings = strings,
                                    currentUser = currentUser,
                                    clubs = clubs,
                                    approvedMembers = approvedMembers,
                                    myMemberships = myMemberships,
                                    tours = tours,
                                    activities = activities,
                                    notices = notices,
                                    onNavigateToRoute = { currentRoute = it }
                                )
                                NavDestination.Clubs.route -> ClubsScreen(
                                    strings = strings,
                                    language = language,
                                    currentUser = currentUser,
                                    clubs = clubs,
                                    allUsers = allUsers,
                                    onInitDefaultClub = { viewModel.initializeDefaultClub() },
                                    onCreateClub = { nameEn, nameBn, city, descEn, descBn, adminUid, adminName, adminEmail ->
                                        viewModel.createClub("", nameEn, nameBn, city, descEn, descBn, adminUid, adminName, adminEmail)
                                    },
                                    onToggleActive = { club, active -> viewModel.toggleClubActive(club, active) }
                                )
                                NavDestination.Members.route -> MembersScreen(
                                    strings = strings,
                                    currentUser = currentUser,
                                    approvedMembers = approvedMembers,
                                    manageableMembers = manageableMembers,
                                    inspectedPrivateDetails = inspectedPrivateDetails,
                                    onApplyMembershipClick = { currentRoute = NavDestination.Profile.route },
                                    onReviewMembership = { member, approve -> viewModel.reviewMembership(member, approve) },
                                    onInspectPrivateDetails = { membershipId -> viewModel.loadPrivateDetails(membershipId) },
                                    onClearPrivateDetails = { viewModel.clearInspectedPrivateDetails() }
                                )
                                NavDestination.Tours.route -> ToursScreen(
                                    strings = strings,
                                    language = language,
                                    currentUser = currentUser,
                                    clubs = clubs,
                                    tours = tours,
                                    selectedTourParticipants = selectedTourParticipants,
                                    onApplyMembershipClick = { currentRoute = NavDestination.Profile.route },
                                    onSelectTourForParticipants = { viewModel.selectTourForParticipants(it) },
                                    onCreateTour = { club, title, dest, date, desc, status, uri ->
                                        viewModel.createTour(club, title, dest, date, desc, status, uri)
                                    },
                                    onJoinTour = { viewModel.joinTour(it) },
                                    onAddTourPhoto = { tour, uri -> viewModel.addTourPhoto(tour, uri) },
                                    onMarkTourCompleted = { viewModel.markTourCompleted(it) }
                                )
                                NavDestination.Gallery.route -> GalleryScreen(
                                    strings = strings,
                                    language = language,
                                    currentUser = currentUser,
                                    clubs = clubs,
                                    photos = galleryPhotos,
                                    onApplyMembershipClick = { currentRoute = NavDestination.Profile.route },
                                    onUploadPhoto = { club, eventTitle, eventDate, caption, category, uri ->
                                        viewModel.uploadGalleryPhoto(club, eventTitle, eventDate, caption, category, uri)
                                    }
                                )
                                NavDestination.Notices.route -> NoticesScreen(
                                    strings = strings,
                                    language = language,
                                    currentUser = currentUser,
                                    clubs = clubs,
                                    notices = notices,
                                    onApplyMembershipClick = { currentRoute = NavDestination.Profile.route },
                                    onPublishNotice = { club, title, body, priority ->
                                        viewModel.publishNotice(club, title, body, priority)
                                    }
                                )
                                NavDestination.Humanitarian.route -> HumanitarianScreen(
                                    strings = strings,
                                    language = language,
                                    currentUser = currentUser,
                                    clubs = clubs,
                                    activities = activities,
                                    donations = donations,
                                    expenses = expenses,
                                    onCreateActivity = { club, title, desc, date, loc, benCount, uri, pub, status ->
                                        viewModel.createActivity(club, title, desc, date, loc, benCount, uri, pub, status)
                                    },
                                    onTogglePublish = { viewModel.toggleActivityPublish(it) },
                                    onRecordDonation = { act, donor, anon, amt, date, method, note ->
                                        viewModel.recordDonation(act, donor, anon, amt, date, method, note)
                                    },
                                    onRecordExpense = { act, cat, desc, amt, date, uri ->
                                        viewModel.recordExpense(act, cat, desc, amt, date, uri)
                                    }
                                )
                                NavDestination.Profile.route -> RegistrationScreen(
                                    strings = strings,
                                    language = language,
                                    currentUser = currentUser,
                                    clubs = clubs,
                                    myMemberships = myMemberships,
                                    myPrivateDetails = inspectedPrivateDetails,
                                    isBusy = isBusy,
                                    onLoadMyPrivateDetails = { viewModel.loadPrivateDetails(it) },
                                    onSubmit = { club, fullName, pUri, exPUrl, dob, gender, blood, pres, perm, occ, mob, wa, email, fb, eName, eRel, ePhone, bModel, bCc, bReg, bUri, exBUrl, sBlood, sReg, sContact ->
                                        viewModel.submitMembership(
                                            club, fullName, pUri, exPUrl, dob, gender, blood, pres, perm, occ,
                                            mob, wa, email, fb, eName, eRel, ePhone, bModel, bCc, bReg, bUri, exBUrl,
                                            sBlood, sReg, sContact
                                        )
                                    }
                                )
                                NavDestination.Settings.route -> SettingsScreen(
                                    strings = strings,
                                    language = language,
                                    currentUser = currentUser,
                                    activityLogs = activityLogs,
                                    onLanguageChange = { viewModel.setLanguage(it) },
                                    onSignOutClick = {
                                        signOut(credentialManager, scope)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
