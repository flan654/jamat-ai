package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PsychologyAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PsychologyAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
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
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.UserCompanionSettings
import com.example.data.remote.OpenSourceAiService
import com.example.data.repository.BrainRepository
import com.example.data.repository.JamatRepository
import com.example.domain.JamatCompanionEngine
import com.example.ui.JamatViewModel
import com.example.ui.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.screens.JamatChatScreen
import com.example.ui.screens.KnowledgeBaseScreen
import com.example.ui.screens.MemoryControlScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.JamatTheme
import com.example.voice.VoiceAssistantHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

private enum class JamatRoute(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    CHAT("chat", R.string.nav_chat, Icons.Rounded.Forum, Icons.Outlined.Forum),
    MEMORY("memory", R.string.nav_memory, Icons.Rounded.PsychologyAlt, Icons.Outlined.PsychologyAlt),
    KB("kb", R.string.nav_kb, Icons.Rounded.MenuBook, Icons.Outlined.MenuBook),
    SETTINGS("settings", R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings)
}

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            JamatTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { })
    } else {
        key(user.uid) {
            JamatAppShell(currentUser = user)
        }
    }
}

@Composable
private fun JamatAppShell(currentUser: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: JamatViewModel = viewModel(
        key = currentUser.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val chatRepo = BrainRepository(db)
                val jamatRepo = JamatRepository(db)
                val aiService = OpenSourceAiService()
                val engine = JamatCompanionEngine(aiService = aiService)
                val voiceHelper = VoiceAssistantHelper(app)
                JamatViewModel(
                    appContext = app,
                    chatRepository = chatRepo,
                    jamatRepository = jamatRepo,
                    aiService = aiService,
                    companionEngine = engine,
                    voiceHelper = voiceHelper,
                    currentUserId = currentUser.uid
                )
            }
        }
    )

    val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val memoriesState by viewModel.memoriesState.collectAsStateWithLifecycle()
    val correctionsState by viewModel.correctionsState.collectAsStateWithLifecycle()
    val checkInLogsState by viewModel.checkInLogsState.collectAsStateWithLifecycle()
    val sharedKbState by viewModel.sharedKbState.collectAsStateWithLifecycle()
    val submissionsState by viewModel.submissionsState.collectAsStateWithLifecycle()
    val controls by viewModel.controls.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()

    when (val sState = settingsState) {
        UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return
        }
        is UiState.Error -> {
            // Fall through with safe conservative default if transient read error occurred, or allow onboarding
        }
        is UiState.Success -> {
            val loadedSettings = sState.data
            if (loadedSettings == null || !loadedSettings.onboardingCompleted) {
                OnboardingScreen(onComplete = viewModel::completeOnboarding)
                return
            }
        }
    }

    val activeSettings = (settingsState as? UiState.Success)?.data
        ?: UserCompanionSettings(userId = currentUser.uid, onboardingCompleted = true)
    val activeCheckIn = (checkInLogsState as? UiState.Success)?.data
        ?.firstOrNull { !it.responded && !it.dismissed }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val activeRoute = backStackEntry?.destination?.route ?: JamatRoute.CHAT.route

    BoxWithConstraints(modifier = Modifier.fillMaxSize().imePadding()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.statusBars,
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        JamatRoute.entries.forEach { dest ->
                            val selected = activeRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(JamatRoute.CHAT.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag("nav_${dest.route}")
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
                        JamatRoute.entries.forEach { dest ->
                            val selected = activeRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(JamatRoute.CHAT.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = JamatRoute.CHAT.route,
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 860.dp)
                        .align(Alignment.CenterVertically)
                ) {
                    composable(JamatRoute.CHAT.route) {
                        JamatChatScreen(
                            messagesState = messagesState,
                            settings = activeSettings,
                            controls = controls,
                            voiceState = voiceState,
                            activeCheckIn = activeCheckIn,
                            onSelectModel = viewModel::selectModel,
                            onChangeScript = { script ->
                                viewModel.updateSettings { it.copy(preferredScript = script.name) }
                            },
                            onSendPrompt = viewModel::sendPrompt,
                            onVerifyTurn = viewModel::verifyAssistantTurn,
                            onSubmitCorrection = viewModel::submitCorrection,
                            onConfirmMemory = viewModel::confirmSavePendingMemory,
                            onDismissMemory = viewModel::dismissPendingMemory,
                            onRespondCheckIn = viewModel::respondToCheckIn,
                            onDismissCheckIn = viewModel::dismissCheckIn,
                            onClearChat = viewModel::clearChat,
                            onStartVoiceInput = viewModel::startVoiceListening,
                            onStopVoiceInput = viewModel::stopVoiceListening,
                            onConsumeVoiceDraft = viewModel::clearVoiceDraft,
                            onSpeakText = viewModel::speakMessage,
                            onStopSpeaking = viewModel::stopSpeaking,
                            onDismissBanners = viewModel::dismissBanners
                        )
                    }
                    composable(JamatRoute.MEMORY.route) {
                        MemoryControlScreen(
                            settings = activeSettings,
                            memoriesState = memoriesState,
                            correctionsState = correctionsState,
                            onToggleMemoryEnabled = { enabled ->
                                viewModel.updateSettings { it.copy(memoryEnabled = enabled) }
                            },
                            onToggleLearningEnabled = { enabled ->
                                viewModel.updateSettings { it.copy(learningEnabled = enabled) }
                            },
                            onAddMemory = viewModel::addManualMemory,
                            onUpdateMemory = viewModel::updateMemory,
                            onDeleteMemory = viewModel::deleteMemory,
                            onClearAllMemories = viewModel::clearAllMemories,
                            onUpdateCorrection = viewModel::updateCorrection,
                            onDeleteCorrection = viewModel::deleteCorrection,
                            onBuildExportJson = viewModel::buildExportJson
                        )
                    }
                    composable(JamatRoute.KB.route) {
                        KnowledgeBaseScreen(
                            sharedKbState = sharedKbState,
                            submissionsState = submissionsState,
                            isAdmin = controls.isAdmin,
                            diagnosticResults = controls.diagnosticResults,
                            onImportJson = viewModel::importLicensedKbJson,
                            onReviewSubmission = viewModel::reviewSubmission,
                            onToggleSharedStatus = viewModel::toggleSharedEntryStatus,
                            onRunDiagnostics = viewModel::runDiagnosticSuite
                        )
                    }
                    composable(JamatRoute.SETTINGS.route) {
                        SettingsScreen(
                            currentUser = currentUser,
                            settings = activeSettings,
                            voiceState = voiceState,
                            checkInLogsState = checkInLogsState,
                            onUpdateSettings = viewModel::updateSettings,
                            onPreviewCheckIn = viewModel::triggerPreviewCheckIn,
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
