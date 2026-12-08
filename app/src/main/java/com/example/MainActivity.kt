package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.audio.SoundAndHapticManager
import com.example.auth.signOutUser
import com.example.data.TubeMixerRepository
import com.example.model.AppDestination
import com.example.model.UiState
import com.example.model.UserProgress
import com.example.ui.components.AmbientBackground
import com.example.ui.screens.AchievementsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.GameplayScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LevelMapScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.LabThemeStyle
import com.example.ui.theme.PrimaryFixed
import com.example.ui.theme.TubeMixerTheme
import com.example.viewmodel.TubeMixerViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {

    private lateinit var soundManager: SoundAndHapticManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        soundManager = SoundAndHapticManager(applicationContext)
        enableEdgeToEdge()
        setContent {
            TubeMixerRoot(soundManager = soundManager)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::soundManager.isInitialized) {
            soundManager.release()
        }
    }
}

@Composable
private fun TubeMixerRoot(soundManager: SoundAndHapticManager) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, soundManager) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> soundManager.onForegroundChanged(true)
                Lifecycle.Event.ON_PAUSE -> soundManager.onForegroundChanged(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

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
        TubeMixerTheme(labTheme = LabThemeStyle.CLASSIC_LAB) {
            AuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            )
        }
    } else {
        val uid = user.uid
        key(uid) {
            val viewModel: TubeMixerViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        TubeMixerViewModel(
                            repository = TubeMixerRepository(db),
                            currentUserId = uid,
                            soundManager = soundManager,
                        )
                    }
                },
            )

            AuthenticatedTubeMixerShell(
                viewModel = viewModel,
                userDisplayName = user.displayName,
                userEmail = user.email,
            )
        }
    }
}

private enum class NavTab(
    val labelRes: Int,
    val icon: ImageVector,
    val destination: AppDestination,
) {
    PUZZLES(R.string.nav_puzzles, Icons.Filled.GridView, AppDestination.HOME),
    LAB(R.string.nav_lab, Icons.Filled.Science, AppDestination.LEVEL_MAP),
    RANK(R.string.nav_rank, Icons.Filled.MilitaryTech, AppDestination.ACHIEVEMENTS),
    PROFILE(R.string.nav_profile, Icons.Filled.Person, AppDestination.SETTINGS),
}

@Composable
private fun AuthenticatedTubeMixerShell(
    viewModel: TubeMixerViewModel,
    userDisplayName: String?,
    userEmail: String?,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val progressState by viewModel.userProgressState.collectAsStateWithLifecycle()
    val levelRecords by viewModel.levelRecords.collectAsStateWithLifecycle()
    val destination by viewModel.destination.collectAsStateWithLifecycle()
    val gameSession by viewModel.gameSession.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    val activeProgress = (progressState as? UiState.Success)?.data ?: UserProgress()
    val activeLabTheme = activeProgress.themeStyle

    val activeTab = when (destination) {
        AppDestination.HOME -> NavTab.PUZZLES
        AppDestination.LEVEL_MAP, AppDestination.GAME -> NavTab.LAB
        AppDestination.ACHIEVEMENTS -> NavTab.RANK
        AppDestination.SETTINGS -> NavTab.PROFILE
    }

    val topTitle = when (destination) {
        AppDestination.HOME -> "TUBE MIXER"
        AppDestination.LEVEL_MAP -> "LEVELS"
        AppDestination.GAME -> if (gameSession.isDailyChallenge) "DAILY TEST" else "LEVEL ${gameSession.levelNumber}"
        AppDestination.ACHIEVEMENTS -> "ACHIEVEMENTS"
        AppDestination.SETTINGS -> "SETTINGS"
    }

    TubeMixerTheme(labTheme = activeLabTheme) {
        Box(modifier = Modifier.fillMaxSize()) {
            AmbientBackground(labTheme = activeLabTheme)

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 840.dp

                Row(modifier = Modifier.fillMaxSize()) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.92f),
                            modifier = Modifier.fillMaxHeight(),
                        ) {
                            Spacer(modifier = Modifier.height(16.dp))
                            NavTab.entries.forEach { tab ->
                                val selected = tab == activeTab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.navigateTo(tab.destination) },
                                    icon = {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = stringResource(tab.labelRes),
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(tab.labelRes),
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    },
                                    modifier = Modifier.testTag("rail_nav_${tab.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                        topBar = {
                            TubeMixerTopBar(
                                title = topTitle,
                                showBackButton = destination != AppDestination.HOME,
                                onBackClick = { viewModel.navigateBack() },
                                onSettingsClick = { viewModel.navigateTo(AppDestination.SETTINGS) },
                            )
                        },
                        bottomBar = {
                            if (!useRail) {
                                TubeMixerBottomBar(
                                    activeTab = activeTab,
                                    onSelectTab = { tab -> viewModel.navigateTo(tab.destination) },
                                )
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                        ) {
                            when (val state = progressState) {
                                is UiState.Loading -> {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        CircularProgressIndicator(
                                            color = MaterialTheme.colorScheme.secondary,
                                        )
                                    }
                                }

                                is UiState.Error -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(24.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Text(
                                                text = state.message,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.error,
                                                textAlign = TextAlign.Center,
                                            )
                                            Button(
                                                onClick = {
                                                    signOutUser(credentialManager, scope)
                                                },
                                            ) {
                                                Text(stringResource(R.string.sign_out))
                                            }
                                        }
                                    }
                                }

                                is UiState.Success -> {
                                    val progress = state.data
                                    when (destination) {
                                        AppDestination.HOME -> HomeScreen(
                                            progress = progress,
                                            onPlayCurrentLevel = { viewModel.startLevel(it) },
                                            onOpenLevelMap = { viewModel.navigateTo(AppDestination.LEVEL_MAP) },
                                            onOpenDailyTest = { viewModel.startDailyChallenge() },
                                            onOpenAchievements = { viewModel.navigateTo(AppDestination.ACHIEVEMENTS) },
                                            onOpenSettings = { viewModel.navigateTo(AppDestination.SETTINGS) },
                                        )

                                        AppDestination.LEVEL_MAP -> LevelMapScreen(
                                            progress = progress,
                                            levelRecords = levelRecords,
                                            onSelectLevel = { viewModel.startLevel(it) },
                                            onBack = { viewModel.navigateBack() },
                                        )

                                        AppDestination.GAME -> GameplayScreen(
                                            session = gameSession,
                                            tubeSkin = progress.skinStyle,
                                            onTubeClick = { viewModel.onTubeClick(it) },
                                            onUndo = { viewModel.undoMove() },
                                            onRestart = { viewModel.restartLevel() },
                                            onHint = { viewModel.useHint() },
                                            onNextLevel = { viewModel.nextLevel() },
                                            onMainMenu = { viewModel.dismissWinAndGoHome() },
                                            onBack = { viewModel.navigateBack() },
                                        )

                                        AppDestination.ACHIEVEMENTS -> AchievementsScreen(
                                            achievements = viewModel.buildAchievements(progress),
                                            onBack = { viewModel.navigateBack() },
                                        )

                                        AppDestination.SETTINGS -> SettingsScreen(
                                            progress = progress,
                                            userDisplayName = userDisplayName,
                                            userEmail = userEmail,
                                            onToggleSound = { viewModel.updateSettings(soundEnabled = it) },
                                            onToggleMusic = { viewModel.updateSettings(musicEnabled = it) },
                                            onToggleVibrate = { viewModel.updateSettings(vibrateEnabled = it) },
                                            onSelectTheme = { viewModel.updateSettings(theme = it) },
                                            onSelectTubeSkin = { viewModel.updateSettings(tubeSkin = it) },
                                            onSignOut = { signOutUser(credentialManager, scope) },
                                            onBack = { viewModel.navigateBack() },
                                        )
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

@Composable
private fun TubeMixerTopBar(
    title: String,
    showBackButton: Boolean,
    onBackClick: () -> Unit,
    onSettingsClick: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showBackButton) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier.testTag("top_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = PrimaryFixed,
                    )
                }
            } else {
                Spacer(modifier = Modifier.size(48.dp))
            }

            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = PrimaryFixed,
            )

            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier.testTag("top_settings_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = "Settings",
                    tint = PrimaryFixed,
                )
            }
        }
    }
}

@Composable
private fun TubeMixerBottomBar(
    activeTab: NavTab,
    onSelectTab: (NavTab) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.96f),
        tonalElevation = 8.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavTab.entries.forEach { tab ->
                val selected = tab == activeTab
                val contentColor = if (selected) {
                    MaterialTheme.colorScheme.onSecondary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .then(
                            if (selected) {
                                Modifier.background(MaterialTheme.colorScheme.secondary)
                            } else {
                                Modifier
                            }
                        )
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("bottom_nav_${tab.name.lowercase()}"),
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = stringResource(tab.labelRes),
                        tint = contentColor,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = stringResource(tab.labelRes),
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor,
                    )
                }
            }
        }
    }
}
