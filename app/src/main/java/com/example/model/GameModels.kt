package com.example.model

import androidx.annotation.Keep
import com.example.ui.theme.LabThemeStyle
import com.example.ui.theme.LiquidColor
import com.example.ui.theme.TubeSkinStyle
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProgress(
    val userId: String = "",
    val coins: Long = 0L,
    val stars: Long = 0L,
    val unlockedLevel: Long = 1L,
    val levelsCompletedCount: Long = 0L,
    val noUndoWins: Long = 0L,
    val dailyChallengesCompleted: Long = 0L,
    val lastDailyDate: String = "",
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val vibrateEnabled: Boolean = true,
    val theme: String = LabThemeStyle.CLASSIC_LAB.id,
    val tubeSkin: String = TubeSkinStyle.GLASS.id,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val themeStyle: LabThemeStyle get() = LabThemeStyle.fromId(theme)
    val skinStyle: TubeSkinStyle get() = TubeSkinStyle.fromId(tubeSkin)
}

@Keep
@IgnoreExtraProperties
data class LevelRecord(
    @DocumentId val id: String = "",
    val levelNumber: Int = 1,
    val stars: Int = 1,
    val bestMoves: Int = 1,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AppDestination {
    HOME,
    LEVEL_MAP,
    GAME,
    ACHIEVEMENTS,
    SETTINGS,
}

data class HintMove(
    val from: Int,
    val to: Int,
)

data class WinSummary(
    val levelNumber: Int,
    val isDailyChallenge: Boolean,
    val moves: Int,
    val starsEarned: Int,
    val coinsRewarded: Int,
)

data class AchievementItem(
    val id: String,
    val title: String,
    val description: String,
    val current: Int,
    val target: Int,
) {
    val unlocked: Boolean get() = current >= target
    val progressLabel: String get() = "${current.coerceAtMost(target)} / $target"
}

data class GameSessionState(
    val levelNumber: Int = 1,
    val isDailyChallenge: Boolean = false,
    val dailyDateKey: String = "",
    val tubes: List<List<LiquidColor>> = emptyList(),
    val initialTubes: List<List<LiquidColor>> = emptyList(),
    val historyStack: List<List<List<LiquidColor>>> = emptyList(),
    val selectedTubeIndex: Int? = null,
    val moveCount: Int = 0,
    val parMoves: Int = 12,
    val usedUndo: Boolean = false,
    val activeHint: HintMove? = null,
    val errorShakeTubeIndex: Int? = null,
    val errorShakeTick: Int = 0,
    val winSummary: WinSummary? = null,
)
