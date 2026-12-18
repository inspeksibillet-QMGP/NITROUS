package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.SafetyAiService
import com.example.data.auth.signOut
import com.example.data.firebase.configureAppCheck
import com.example.data.model.HazardReport
import com.example.data.model.WorkShift
import com.example.data.repository.SafetyCentralRepository
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HazardScannerScreen
import com.example.ui.screens.HealthReportScreen
import com.example.ui.screens.HistoryAndProfileScreen
import com.example.ui.theme.SiagaK3Theme
import com.example.ui.viewmodel.SiagaK3ViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class MainNavTab(
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    DASHBOARD(R.string.nav_dashboard, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
    SCANNER(R.string.nav_scanner, Icons.Rounded.CameraAlt, Icons.Outlined.CameraAlt, "nav_scanner"),
    HEALTH(R.string.nav_health, Icons.Rounded.HealthAndSafety, Icons.Outlined.HealthAndSafety, "nav_health"),
    HISTORY(R.string.nav_history, Icons.Rounded.Assignment, Icons.Outlined.Assignment, "nav_history")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure App Check with launch intent BEFORE setContent, ViewModels, or Firebase operations.
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            SiagaK3Theme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppContent()
                }
            }
        }
    }
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        val uid = user.uid
        key(uid) {
            SiagaK3MainShell(
                currentUserId = uid,
                userDisplayName = user.displayName ?: "Petugas K3",
                userEmail = user.email.orEmpty(),
                isEmailVerified = user.isEmailVerified
            )
        }
    }
}

@Composable
fun SiagaK3MainShell(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String,
    isEmailVerified: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: SiagaK3ViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                SiagaK3ViewModel(
                    repository = SafetyCentralRepository(db),
                    aiService = SafetyAiService(),
                    currentUserId = currentUserId,
                    userDisplayName = userDisplayName,
                    userEmail = userEmail,
                    isEmailVerified = isEmailVerified
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val accessRole by viewModel.accessRole.collectAsStateWithLifecycle()
    val adminMembersState by viewModel.adminMembersState.collectAsStateWithLifecycle()
    val allEmployeesState by viewModel.allEmployeesState.collectAsStateWithLifecycle()
    val hazardsState by viewModel.hazardReportsState.collectAsStateWithLifecycle()
    val healthState by viewModel.healthReportsState.collectAsStateWithLifecycle()
    val scanState by viewModel.scanState.collectAsStateWithLifecycle()
    val healthActionState by viewModel.healthActionState.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainNavTab.DASHBOARD) }
    var selectedHazard by remember { mutableStateOf<HazardReport?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedback) {
        val fb = feedback
        if (fb != null) {
            snackbarHostState.showSnackbar(fb.message)
            viewModel.clearFeedback()
        }
    }

    BackHandler(enabled = selectedHazard != null || currentTab != MainNavTab.DASHBOARD) {
        if (selectedHazard != null) {
            selectedHazard = null
        } else {
            currentTab = MainNavTab.DASHBOARD
        }
    }

    val profile = (profileState as? UiState.Success)?.data
    val defaultArea = profile?.workArea?.takeIf { it.isNotBlank() } ?: "Area Produksi Utama"
    val defaultShift = profile?.shiftEnum ?: WorkShift.PAGI

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(modifier = Modifier.navigationBarsPadding()) {
                        MainNavTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.titleRes)
                                    )
                                },
                                label = { Text(stringResource(tab.titleRes)) },
                                modifier = Modifier.testTag(tab.testTag)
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
                if (useRail) {
                    NavigationRail {
                        MainNavTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.titleRes)
                                    )
                                },
                                label = { Text(stringResource(tab.titleRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                when (currentTab) {
                    MainNavTab.DASHBOARD -> {
                        DashboardScreen(
                            userDisplayName = userDisplayName,
                            accessRole = accessRole,
                            profileState = profileState,
                            hazardsState = hazardsState,
                            healthState = healthState,
                            onOpenScanner = { currentTab = MainNavTab.SCANNER },
                            onOpenHealthForm = { currentTab = MainNavTab.HEALTH },
                            onOpenHistory = { currentTab = MainNavTab.HISTORY },
                            onSelectHazard = { report ->
                                selectedHazard = report
                                currentTab = MainNavTab.HISTORY
                            }
                        )
                    }

                    MainNavTab.SCANNER -> {
                        HazardScannerScreen(
                            defaultWorkArea = defaultArea,
                            scanState = scanState,
                            onAnalyzeImage = viewModel::analyzeImageForHazards,
                            onSaveScannedReport = viewModel::saveScannedHazardReport,
                            onSaveManualReport = viewModel::saveManualHazardReport,
                            onResetScan = viewModel::resetScan,
                            onNavigateToHistory = {
                                viewModel.resetScan()
                                currentTab = MainNavTab.HISTORY
                            }
                        )
                    }

                    MainNavTab.HEALTH -> {
                        HealthReportScreen(
                            defaultWorkArea = defaultArea,
                            defaultShift = defaultShift,
                            healthState = healthState,
                            actionState = healthActionState,
                            onRequestAiGuidance = viewModel::requestAiHealthGuidance,
                            onSubmitHealthReport = viewModel::submitHealthReport,
                            onMarkReviewed = viewModel::markHealthReviewed
                        )
                    }

                    MainNavTab.HISTORY -> {
                        HistoryAndProfileScreen(
                            currentUserId = currentUserId,
                            userDisplayName = userDisplayName,
                            userEmail = userEmail,
                            accessRole = accessRole,
                            isRootOwner = viewModel.isRootOwner,
                            hasCentralAdminAccess = viewModel.hasCentralAdminAccess,
                            profileState = profileState,
                            hazardsState = hazardsState,
                            adminMembersState = adminMembersState,
                            allEmployeesState = allEmployeesState,
                            selectedHazard = selectedHazard,
                            onSelectHazard = { selectedHazard = it },
                            onUpdateHazardStatus = viewModel::updateHazardStatus,
                            onDeleteHazard = viewModel::deleteHazardReport,
                            onSaveProfile = viewModel::saveEmployeeProfile,
                            onAddAdminMember = viewModel::addAdminMember,
                            onRemoveAdminMember = viewModel::removeAdminMember,
                            onShowMessage = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                            onSignOut = {
                                signOut(credentialManager = credentialManager, scope = scope)
                            }
                        )
                    }
                }
            }
        }
    }
}
