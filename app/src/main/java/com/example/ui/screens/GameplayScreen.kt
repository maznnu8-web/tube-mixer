package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.PuzzleEngine
import com.example.model.GameSessionState
import com.example.model.WinSummary
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPanel
import com.example.ui.components.StarRow
import com.example.ui.components.TestTubeItem
import com.example.ui.theme.TubeSkinStyle
import kotlin.math.ceil

@Composable
fun GameplayScreen(
    session: GameSessionState,
    tubeSkin: TubeSkinStyle,
    onTubeClick: (Int) -> Unit,
    onUndo: () -> Unit,
    onRestart: () -> Unit,
    onHint: () -> Unit,
    onNextLevel: () -> Unit,
    onMainMenu: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val liveStars = PuzzleEngine.calculateStars(session.moveCount.coerceAtLeast(1), session.parMoves)

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // HUD Top Bar
            GlassPanel(
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.experiment_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = if (session.isDailyChallenge) "Daily Test" else "Level ${session.levelNumber}",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = stringResource(R.string.moves_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = session.moveCount.toString(),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("move_counter_text"),
                            )
                        }

                        StarRow(
                            stars = liveStars,
                            maxStars = 3,
                            starSize = 18.dp,
                        )
                    }
                }
            }

            // Tubes Canvas Arena (Responsive to container dimensions)
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 700.dp)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                val totalTubes = session.tubes.size.coerceAtLeast(1)
                val rows = if (totalTubes <= 5 || maxWidth > 540.dp) 1 else 2
                val firstRowCount = if (rows == 1) totalTubes else ceil(totalTubes / 2.0).toInt()
                val maxPerRow = maxOf(firstRowCount, totalTubes - firstRowCount).coerceAtLeast(1)

                val spacingH = if (maxPerRow >= 6) 10.dp else 14.dp
                val availableWidthPerTube = (maxWidth - spacingH * (maxPerRow - 1)) / maxPerRow
                val tubeWidth = availableWidthPerTube.coerceIn(46.dp, 68.dp)

                val availableHeightPerRow = if (rows == 1) maxHeight - 28.dp else (maxHeight - 40.dp) / 2
                val tubeHeight = availableHeightPerRow.coerceIn(136.dp, 200.dp)

                Column(
                    verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (rows == 1) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(spacingH, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            session.tubes.forEachIndexed { index, segments ->
                                TestTubeItem(
                                    index = index,
                                    segments = segments,
                                    skin = tubeSkin,
                                    isSelected = session.selectedTubeIndex == index,
                                    isHintSource = session.activeHint?.from == index,
                                    isHintTarget = session.activeHint?.to == index,
                                    errorShakeTick = if (session.errorShakeTubeIndex == index) session.errorShakeTick else 0,
                                    tubeWidth = tubeWidth,
                                    tubeHeight = tubeHeight,
                                    onClick = { onTubeClick(index) },
                                )
                            }
                        }
                    } else {
                        val topTubes = session.tubes.subList(0, firstRowCount)
                        val bottomTubes = session.tubes.subList(firstRowCount, totalTubes)

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(spacingH, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            topTubes.forEachIndexed { localIdx, segments ->
                                val index = localIdx
                                TestTubeItem(
                                    index = index,
                                    segments = segments,
                                    skin = tubeSkin,
                                    isSelected = session.selectedTubeIndex == index,
                                    isHintSource = session.activeHint?.from == index,
                                    isHintTarget = session.activeHint?.to == index,
                                    errorShakeTick = if (session.errorShakeTubeIndex == index) session.errorShakeTick else 0,
                                    tubeWidth = tubeWidth,
                                    tubeHeight = tubeHeight,
                                    onClick = { onTubeClick(index) },
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(spacingH, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            bottomTubes.forEachIndexed { localIdx, segments ->
                                val index = firstRowCount + localIdx
                                TestTubeItem(
                                    index = index,
                                    segments = segments,
                                    skin = tubeSkin,
                                    isSelected = session.selectedTubeIndex == index,
                                    isHintSource = session.activeHint?.from == index,
                                    isHintTarget = session.activeHint?.to == index,
                                    errorShakeTick = if (session.errorShakeTubeIndex == index) session.errorShakeTick else 0,
                                    tubeWidth = tubeWidth,
                                    tubeHeight = tubeHeight,
                                    onClick = { onTubeClick(index) },
                                )
                            }
                        }
                    }
                }
            }

            // Game Controls Bar
            GlassPanel(
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GameControlButton(
                        icon = Icons.AutoMirrored.Filled.Undo,
                        label = stringResource(R.string.undo_label),
                        tint = if (session.historyStack.isNotEmpty()) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        },
                        enabled = session.historyStack.isNotEmpty(),
                        onClick = onUndo,
                        testTag = "control_undo_button",
                    )
                    GameControlButton(
                        icon = Icons.Filled.Refresh,
                        label = stringResource(R.string.restart_label),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        enabled = true,
                        onClick = onRestart,
                        testTag = "control_restart_button",
                    )
                    GameControlButton(
                        icon = Icons.Filled.Lightbulb,
                        label = stringResource(R.string.hint_label),
                        tint = MaterialTheme.colorScheme.secondary,
                        enabled = true,
                        onClick = onHint,
                        testTag = "control_hint_button",
                    )
                }
            }
        }

        // Win Modal Overlay
        val summary = session.winSummary
        if (summary != null) {
            WinModalOverlay(
                summary = summary,
                onNextLevel = onNextLevel,
                onReplay = onRestart,
                onMainMenu = onMainMenu,
            )
        }
    }
}

@Composable
private fun GameControlButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .testTag(testTag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(24.dp),
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
        )
    }
}

@Composable
private fun WinModalOverlay(
    summary: WinSummary,
    onNextLevel: () -> Unit,
    onReplay: () -> Unit,
    onMainMenu: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.82f))
            .clickable(enabled = false) {}
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        GlassPanel(
            shape = RoundedCornerShape(28.dp),
            borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.MilitaryTech,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(34.dp),
                    )
                }

                Text(
                    text = stringResource(R.string.experiment_success),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                StarRow(
                    stars = summary.starsEarned,
                    maxStars = 3,
                    starSize = 28.dp,
                )

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = stringResource(R.string.reward_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "+${summary.coinsRewarded} Coins",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = stringResource(R.string.moves_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = summary.moves.toString(),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (!summary.isDailyChallenge && summary.levelNumber < 100) {
                        Button(
                            onClick = onNextLevel,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("win_next_level_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.next_level),
                                style = MaterialTheme.typography.headlineSmall,
                            )
                        }
                    }

                    GlassCard(
                        shape = CircleShape,
                        borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onReplay)
                            .testTag("win_replay_button"),
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.replay_level),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    TextButton(
                        onClick = onMainMenu,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("win_main_menu_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.main_menu),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
