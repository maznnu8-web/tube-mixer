package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.SoundAndHapticManager
import com.example.data.TubeMixerRepository
import com.example.engine.PuzzleEngine
import com.example.model.AchievementItem
import com.example.model.AppDestination
import com.example.model.GameSessionState
import com.example.model.LevelRecord
import com.example.model.UiState
import com.example.model.UserProgress
import com.example.model.WinSummary
import com.example.ui.theme.LabThemeStyle
import com.example.ui.theme.TubeSkinStyle
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TubeMixerViewModel(
    private val repository: TubeMixerRepository,
    private val currentUserId: String,
    private val soundManager: SoundAndHapticManager,
) : ViewModel() {

    private val _destination = MutableStateFlow(AppDestination.HOME)
    val destination: StateFlow<AppDestination> = _destination.asStateFlow()

    private val _gameSession = MutableStateFlow(GameSessionState())
    val gameSession: StateFlow<GameSessionState> = _gameSession.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    val userProgressState: StateFlow<UiState<UserProgress>> = repository.observeUserProgress(currentUserId)
        .onEach { progress ->
            soundManager.soundEnabled = progress.soundEnabled
            soundManager.musicEnabled = progress.musicEnabled
            soundManager.vibrateEnabled = progress.vibrateEnabled
        }
        .map<UserProgress, UiState<UserProgress>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(UiState.Error(rootError.message ?: "Failed to load lab progress"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val levelRecords: StateFlow<Map<Int, LevelRecord>> = repository.observeLevelRecords(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyMap())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyMap(),
        )

    init {
        viewModelScope.launch {
            val result = repository.ensureUserProgressInitialized(currentUserId)
            result.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Unable to initialize cloud profile"
            }
        }
    }

    fun navigateTo(dest: AppDestination) {
        _destination.value = dest
    }

    fun navigateBack() {
        when (_destination.value) {
            AppDestination.GAME -> {
                _gameSession.update { it.copy(winSummary = null) }
                _destination.value = AppDestination.LEVEL_MAP
            }
            AppDestination.LEVEL_MAP,
            AppDestination.ACHIEVEMENTS,
            AppDestination.SETTINGS -> {
                _destination.value = AppDestination.HOME
            }
            AppDestination.HOME -> Unit
        }
    }

    fun startLevel(level: Int) {
        val clamped = level.coerceIn(1, 100)
        viewModelScope.launch {
            val generated = withContext(Dispatchers.Default) {
                PuzzleEngine.generateLevel(clamped)
            }
            _gameSession.value = GameSessionState(
                levelNumber = clamped,
                isDailyChallenge = false,
                tubes = generated.tubes,
                initialTubes = generated.tubes,
                parMoves = generated.parMoves,
            )
            _destination.value = AppDestination.GAME
        }
    }

    fun startDailyChallenge() {
        val today = todayDateKey()
        viewModelScope.launch {
            val generated = withContext(Dispatchers.Default) {
                PuzzleEngine.generateDailyPuzzle(today)
            }
            _gameSession.value = GameSessionState(
                levelNumber = 0,
                isDailyChallenge = true,
                dailyDateKey = today,
                tubes = generated.tubes,
                initialTubes = generated.tubes,
                parMoves = generated.parMoves,
            )
            _destination.value = AppDestination.GAME
        }
    }

    fun onTubeClick(index: Int) {
        val session = _gameSession.value
        if (session.winSummary != null) return
        if (index !in session.tubes.indices) return

        val selected = session.selectedTubeIndex
        if (selected == null) {
            if (session.tubes[index].isEmpty()) return
            soundManager.playSelect()
            soundManager.vibrateLight()
            _gameSession.update { it.copy(selectedTubeIndex = index, activeHint = null) }
            return
        }

        if (selected == index) {
            soundManager.playSelect()
            _gameSession.update { it.copy(selectedTubeIndex = null) }
            return
        }

        val updatedTubes = PuzzleEngine.pour(session.tubes, selected, index)
        if (updatedTubes == null) {
            soundManager.playError()
            soundManager.vibrateError()
            _gameSession.update {
                it.copy(
                    selectedTubeIndex = null,
                    errorShakeTubeIndex = index,
                    errorShakeTick = it.errorShakeTick + 1,
                )
            }
            return
        }

        soundManager.playPour()
        soundManager.vibrateLight()
        val nextMoves = session.moveCount + 1
        val nextHistory = session.historyStack + listOf(session.tubes)
        val won = PuzzleEngine.isSolved(updatedTubes)

        _gameSession.update {
            it.copy(
                tubes = updatedTubes,
                historyStack = nextHistory,
                selectedTubeIndex = null,
                moveCount = nextMoves,
                activeHint = null,
            )
        }

        if (won) {
            handleLevelWon(session, nextMoves)
        }
    }

    private fun handleLevelWon(session: GameSessionState, finalMoves: Int) {
        soundManager.playWin()
        soundManager.vibrateSuccess()
        val starsEarned = PuzzleEngine.calculateStars(finalMoves, session.parMoves)
        val estimatedCoins = if (session.isDailyChallenge) 150 else 100

        // Show Win Modal immediately with optimistic reward; refine if cloud transaction returns exact reward
        _gameSession.update {
            it.copy(
                winSummary = WinSummary(
                    levelNumber = session.levelNumber,
                    isDailyChallenge = session.isDailyChallenge,
                    moves = finalMoves,
                    starsEarned = starsEarned,
                    coinsRewarded = estimatedCoins,
                )
            )
        }

        viewModelScope.launch {
            val result = repository.recordLevelCompletion(
                userId = currentUserId,
                levelNumber = session.levelNumber,
                starsEarned = starsEarned,
                moves = finalMoves,
                isDailyChallenge = session.isDailyChallenge,
                todayDate = session.dailyDateKey.ifBlank { todayDateKey() },
                usedUndo = session.usedUndo,
            )
            result.onSuccess { actualReward ->
                _gameSession.update { current ->
                    val summary = current.winSummary ?: return@update current
                    current.copy(winSummary = summary.copy(coinsRewarded = actualReward))
                }
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Failed to sync progress to cloud"
            }
        }
    }

    fun undoMove() {
        val session = _gameSession.value
        if (session.winSummary != null || session.historyStack.isEmpty()) return
        soundManager.playSelect()
        soundManager.vibrateLight()
        _gameSession.update {
            it.copy(
                tubes = it.historyStack.last(),
                historyStack = it.historyStack.dropLast(1),
                moveCount = (it.moveCount - 1).coerceAtLeast(0),
                selectedTubeIndex = null,
                usedUndo = true,
                activeHint = null,
            )
        }
    }

    fun restartLevel() {
        val session = _gameSession.value
        if (session.initialTubes.isEmpty()) return
        soundManager.playSelect()
        _gameSession.update {
            it.copy(
                tubes = it.initialTubes,
                historyStack = emptyList(),
                selectedTubeIndex = null,
                moveCount = 0,
                usedUndo = false,
                activeHint = null,
                winSummary = null,
            )
        }
    }

    fun useHint() {
        val session = _gameSession.value
        if (session.winSummary != null) return
        viewModelScope.launch {
            val hint = withContext(Dispatchers.Default) {
                PuzzleEngine.findSmartHint(session.tubes)
            }
            if (hint != null) {
                soundManager.playSelect()
                _gameSession.update { it.copy(activeHint = hint, selectedTubeIndex = null) }
            } else {
                soundManager.playError()
                _snackbarMessage.value = "No valid moves remaining — try Undo or Restart!"
            }
        }
    }

    fun nextLevel() {
        val session = _gameSession.value
        if (session.isDailyChallenge || session.levelNumber >= 100) {
            dismissWinAndGoHome()
        } else {
            startLevel(session.levelNumber + 1)
        }
    }

    fun dismissWinAndGoHome() {
        _gameSession.update { it.copy(winSummary = null) }
        _destination.value = AppDestination.HOME
    }

    fun updateSettings(
        soundEnabled: Boolean? = null,
        musicEnabled: Boolean? = null,
        vibrateEnabled: Boolean? = null,
        theme: LabThemeStyle? = null,
        tubeSkin: TubeSkinStyle? = null,
    ) {
        val current = (userProgressState.value as? UiState.Success)?.data ?: UserProgress(userId = currentUserId)
        val nextSound = soundEnabled ?: current.soundEnabled
        val nextMusic = musicEnabled ?: current.musicEnabled
        val nextVibrate = vibrateEnabled ?: current.vibrateEnabled
        val nextTheme = theme ?: current.themeStyle
        val nextSkin = tubeSkin ?: current.skinStyle

        soundManager.soundEnabled = nextSound
        soundManager.musicEnabled = nextMusic
        soundManager.vibrateEnabled = nextVibrate

        viewModelScope.launch {
            val res = repository.updateSettings(
                userId = currentUserId,
                soundEnabled = nextSound,
                musicEnabled = nextMusic,
                vibrateEnabled = nextVibrate,
                theme = nextTheme,
                tubeSkin = nextSkin,
            )
            res.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Failed to save settings"
            }
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun buildAchievements(progress: UserProgress): List<AchievementItem> = listOf(
        AchievementItem(
            id = "first_solution",
            title = "First Solution",
            description = "Complete your very first sorted test tube stage.",
            current = progress.levelsCompletedCount.toInt(),
            target = 1,
        ),
        AchievementItem(
            id = "master_chemist",
            title = "Master Chemist",
            description = "Successfully sort 50 experiment levels.",
            current = progress.levelsCompletedCount.toInt(),
            target = 50,
        ),
        AchievementItem(
            id = "liquid_perfection",
            title = "Liquid Perfection",
            description = "Complete 10 levels without using any undo actions.",
            current = progress.noUndoWins.toInt(),
            target = 10,
        ),
        AchievementItem(
            id = "daily_scholar",
            title = "Daily Scholar",
            description = "Complete 7 daily challenges in the lab.",
            current = progress.dailyChallengesCompleted.toInt(),
            target = 7,
        ),
        AchievementItem(
            id = "star_collector",
            title = "Star Collector",
            description = "Earn 150 stars across experiment stages.",
            current = progress.stars.toInt(),
            target = 150,
        ),
        AchievementItem(
            id = "centurion",
            title = "Lab Centurion",
            description = "Master all 100 stages in the Tube Mixer lab.",
            current = progress.levelsCompletedCount.toInt(),
            target = 100,
        ),
    )

    private fun todayDateKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
