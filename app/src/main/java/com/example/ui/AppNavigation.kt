package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.core.PreferencesStore
import com.example.core.authStateFlow
import com.example.core.signOut
import com.example.data.model.ExperienceLevel
import com.example.data.model.InterviewRole
import com.example.data.model.UiState
import com.example.data.repository.CatalogRepository
import com.example.data.repository.InterviewRepository
import com.example.data.repository.ProfileRepository
import com.example.ui.theme.CoralError
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateSurface
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.InterviewSessionViewModel
import com.example.viewmodel.MainAppViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_PRACTICE = "practice"
const val ROUTE_HISTORY = "history"
const val ROUTE_PROFILE = "profile"
const val ROUTE_ADMIN = "admin"
const val ROUTE_SESSION = "session"
const val ROUTE_REPORT = "report"

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedShell(
                currentUserId = user.uid,
                userDisplayName = user.displayName ?: "Candidate",
                userEmail = user.email ?: ""
            )
        }
    }
}

@Composable
private fun AuthenticatedShell(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String
) {
    val mainViewModel: MainAppViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                MainAppViewModel(
                    currentUserId = currentUserId,
                    userDisplayName = userDisplayName,
                    userEmail = userEmail,
                    profileRepository = ProfileRepository(db),
                    catalogRepository = CatalogRepository(db),
                    interviewRepository = InterviewRepository(db),
                    preferencesStore = PreferencesStore(app)
                )
            }
        }
    )

    val sessionViewModel: InterviewSessionViewModel = viewModel(
        key = "session_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                InterviewSessionViewModel(
                    currentUserId = currentUserId,
                    catalogRepository = CatalogRepository(db),
                    interviewRepository = InterviewRepository(db),
                    profileRepository = ProfileRepository(db)
                )
            }
        }
    )

    val profileState by mainViewModel.profileState.collectAsStateWithLifecycle()
    val rolesState by mainViewModel.rolesState.collectAsStateWithLifecycle()
    val interviewsState by mainViewModel.interviewsState.collectAsStateWithLifecycle()
    val isAdmin by mainViewModel.isAdmin.collectAsStateWithLifecycle()
    val localSettings by mainViewModel.localSettings.collectAsStateWithLifecycle()
    val reportState by mainViewModel.reportState.collectAsStateWithLifecycle()
    val bannerMessage by mainViewModel.bannerMessage.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val roles = (rolesState as? UiState.Success)?.data.orEmpty()
    val sessions = (interviewsState as? UiState.Success)?.data.orEmpty()
    val kpis = remember(sessions, profile) { mainViewModel.computeDashboardKpis(sessions, profile) }

    var preselectedRole by remember { mutableStateOf<InterviewRole?>(null) }
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_DASHBOARD
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            mainViewModel.clearBanner()
        }
    }

    if (profile?.accountStatus == "suspended" && !isAdmin) {
        SuspendedAccountScreen(userEmail = userEmail)
        return
    }

    val tabs = remember(isAdmin) {
        buildList {
            add(NavTab(ROUTE_DASHBOARD, R.string.nav_dashboard, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard))
            add(NavTab(ROUTE_PRACTICE, R.string.nav_practice, Icons.Rounded.PlayCircle, Icons.Outlined.PlayCircle))
            add(NavTab(ROUTE_HISTORY, R.string.nav_history, Icons.Rounded.History, Icons.Outlined.History))
            add(NavTab(ROUTE_PROFILE, R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person))
            if (isAdmin) {
                add(NavTab(ROUTE_ADMIN, R.string.nav_admin, Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings))
            }
        }
    }

    val showChrome = currentRoute in tabs.map { it.route }

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showChrome && !useRail) {
                    NavigationBar(containerColor = SlateSurface) {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showChrome && useRail) {
                    NavigationRail(
                        containerColor = SlateSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) }
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_DASHBOARD
                        ) {
                            composable(ROUTE_DASHBOARD) {
                                DashboardScreen(
                                    profileState = profileState,
                                    interviewsState = interviewsState,
                                    roles = roles,
                                    kpis = kpis,
                                    onStartPracticeClick = { navigateTopTab(ROUTE_PRACTICE) },
                                    onQuickLaunchRole = { role ->
                                        preselectedRole = role
                                        navigateTopTab(ROUTE_PRACTICE)
                                    },
                                    onOpenReport = { sessionId ->
                                        mainViewModel.loadInterviewReport(sessionId)
                                        navController.navigate(ROUTE_REPORT)
                                    },
                                    onOpenHistory = { navigateTopTab(ROUTE_HISTORY) }
                                )
                            }

                            composable(ROUTE_PRACTICE) {
                                RoleSelectionScreen(
                                    rolesState = rolesState,
                                    profile = profile,
                                    preselectedRole = preselectedRole,
                                    onClearPreselected = { preselectedRole = null },
                                    onLaunchSession = { role, diff, company, lang, useAi, saveTranscripts, useCamera ->
                                        val exp = ExperienceLevel.fromWire(profile?.experienceLevel)
                                        sessionViewModel.startSession(
                                            role = role,
                                            difficulty = diff,
                                            experienceLevel = exp,
                                            companyFocus = company,
                                            language = lang,
                                            useAiGeneration = useAi,
                                            saveTranscriptConsent = saveTranscripts,
                                            useCameraPresence = useCamera,
                                            timerSeconds = localSettings.questionTimerSeconds,
                                            priorSessions = sessions
                                        )
                                        navController.navigate(ROUTE_SESSION)
                                    }
                                )
                            }

                            composable(ROUTE_HISTORY) {
                                HistoryScreen(
                                    interviewsState = interviewsState,
                                    onOpenReport = { sessionId ->
                                        mainViewModel.loadInterviewReport(sessionId)
                                        navController.navigate(ROUTE_REPORT)
                                    },
                                    onDeleteSession = { id, all ->
                                        mainViewModel.deleteInterview(id, all)
                                    }
                                )
                            }

                            composable(ROUTE_PROFILE) {
                                ProfilePrivacyScreen(
                                    profile = profile,
                                    roles = roles,
                                    localSettings = localSettings,
                                    isAdmin = isAdmin,
                                    onSaveProfile = { name, exp, roleId, lang, consent, cam ->
                                        mainViewModel.updateProfileAndPrivacy(name, exp, roleId, lang, consent, cam)
                                    },
                                    onUpdateAutoRead = mainViewModel::updateAutoRead,
                                    onUpdateTimer = mainViewModel::updateTimerSeconds
                                )
                            }

                            composable(ROUTE_ADMIN) {
                                if (isAdmin) {
                                    val adminViewModel: AdminViewModel = viewModel(
                                        key = "admin_$currentUserId",
                                        factory = viewModelFactory {
                                            initializer {
                                                val app = checkNotNull(this[APPLICATION_KEY])
                                                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                                AdminViewModel(
                                                    currentUserId = currentUserId,
                                                    catalogRepository = CatalogRepository(db),
                                                    profileRepository = ProfileRepository(db)
                                                )
                                            }
                                        }
                                    )
                                    AdminScreen(viewModel = adminViewModel)
                                }
                            }

                            composable(ROUTE_SESSION) {
                                InterviewSessionScreen(
                                    viewModel = sessionViewModel,
                                    autoReadQuestions = localSettings.autoReadQuestions,
                                    onCompleted = { completedSessionId ->
                                        mainViewModel.refreshProfileStats()
                                        mainViewModel.loadInterviewReport(completedSessionId)
                                        sessionViewModel.resetSession()
                                        navController.navigate(ROUTE_REPORT) {
                                            popUpTo(ROUTE_PRACTICE) { inclusive = false }
                                        }
                                    },
                                    onAbort = {
                                        navController.popBackStack()
                                    }
                                )
                            }

                            composable(ROUTE_REPORT) {
                                ReportScreen(
                                    reportState = reportState,
                                    allSessions = sessions,
                                    candidateName = profile?.displayName ?: userDisplayName,
                                    onBack = { navController.popBackStack() },
                                    onExportMessage = mainViewModel::showBanner
                                )
                            }
                        }
                    }

                    AppAttributionFooter()
                }
            }
        }
    }
}

@Composable
private fun SuspendedAccountScreen(userEmail: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    Scaffold(
        containerColor = ObsidianBg,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                StudioCard(
                    modifier = Modifier.widthIn(max = 460.dp),
                    borderColor = CoralError.copy(alpha = 0.5f)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Block,
                            contentDescription = null,
                            tint = CoralError,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "Account Suspended",
                            style = MaterialTheme.typography.headlineMedium,
                            color = CoralError
                        )
                        Text(
                            text = "Access for $userEmail has been suspended by an administrator. Contact your organization admin to reactivate your account.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(
                            onClick = { signOut(credentialManager, scope) },
                            colors = ButtonDefaults.buttonColors(containerColor = CoralError)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sign Out")
                        }
                    }
                }
            }
            AppAttributionFooter()
        }
    }
}
