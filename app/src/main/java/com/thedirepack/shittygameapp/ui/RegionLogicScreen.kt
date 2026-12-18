package com.thedirepack.shittygameapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thedirepack.shittygameapp.R
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.game.RegionLogicViewModel
import com.thedirepack.shittygameapp.game.RegionLogicUiState
import com.thedirepack.shittygameapp.modes.regionlogic.REGION_LOGIC_SIZE

/**
 * Region Logic (`region_logic`) screen: a 4x4 Sudoku-style board with immutable clues,
 * derived conflict highlighting, and a digit pad. Cell selection and digit assignment go
 * through [RegionLogicViewModel], so clue cells refuse taps and conflicts recompute from
 * the rules layer.
 */
@Composable
fun RegionLogicScreen(
    viewModel: RegionLogicViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    val conflicts = uiState.conflictCells()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            ModeTopBar(
                title = stringResource(R.string.mode_region_logic_title),
                levelIndex = uiState.levelIndex,
                onBack = onBack,
                onRestart = viewModel::restartLevel,
                difficultyTier = uiState.difficultyTier,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.region_logic_clues, uiState.clueCells),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.region_logic_filled, uiState.filledCells),
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            RegionLogicBoard(
                uiState = uiState,
                conflicts = conflicts,
                onSelectCell = viewModel::selectCell,
            )

            if (uiState.outcome == Outcome.WON) {
                OutcomeBanner(
                    outcome = uiState.outcome,
                    onNextLevel = viewModel::nextLevel,
                    onRestart = viewModel::restartLevel,
                )
            } else {
                Text(
                    text = stringResource(R.string.region_logic_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                RegionLogicDigitPad(
                    onDigit = viewModel::assign,
                    onErase = viewModel::erase,
                )
            }
        }
    }
}

@Composable
private fun RegionLogicBoard(
    uiState: RegionLogicUiState,
    conflicts: Set<Int>,
    onSelectCell: (Int) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (row in 0 until REGION_LOGIC_SIZE) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (col in 0 until REGION_LOGIC_SIZE) {
                    val index = uiState.cellOf(row, col)
                    val value = uiState.state.valueAt(row, col)
                    val isClue = uiState.state.isClue(row, col)
                    val selected = uiState.isSelected(index)
                    val conflicting = index in conflicts
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                when {
                                    conflicting -> Color(0xFF5A1A1A)
                                    isClue -> Color(0xFF2C3440)
                                    selected -> Color(0xFF1F4B6B)
                                    else -> Color(0xFF1A2230)
                                },
                            )
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) Color(0xFF64B5F6) else Color(0xFF39465C),
                                shape = RoundedCornerShape(8.dp),
                            )
                            .clickable { onSelectCell(index) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (value != 0) {
                            Text(
                                text = value.toString(),
                                fontSize = 26.sp,
                                fontWeight = if (isClue) FontWeight.Bold else FontWeight.Medium,
                                color = when {
                                    conflicting -> Color(0xFFFF8A80)
                                    isClue -> Color(0xFFE3E9F2)
                                    else -> Color(0xFF90CAF9)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RegionLogicDigitPad(
    onDigit: (Int) -> Unit,
    onErase: () -> Unit,
) {
    // Digits 1..REGION_LOGIC_SIZE across rows of three, with erase beside the last row.
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        (1..REGION_LOGIC_SIZE).chunked(3).forEach { rowDigits ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowDigits.forEach { digit ->
                    Button(
                        onClick = { onDigit(digit) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(digit.toString(), fontSize = 20.sp)
                    }
                }
                if (rowDigits.last() == REGION_LOGIC_SIZE) {
                    OutlinedButton(
                        onClick = onErase,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.region_logic_erase))
                    }
                } else {
                    Box(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}