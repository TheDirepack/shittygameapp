package com.thedirepack.shittygameapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.thedirepack.shittygameapp.R
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.game.StackSortViewModel

@Composable
fun StackSortScreen(
    viewModel: StackSortViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    val state = uiState.state
    val selected = uiState.selectedStackIndex

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            ModeTopBar(
                title = stringResource(R.string.mode_stack_sort_title),
                levelIndex = uiState.levelIndex,
                onBack = onBack,
                onRestart = viewModel::restartLevel,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (selected != null) {
                    stringResource(R.string.stack_selected, selected + 1)
                } else {
                    stringResource(R.string.stack_none_selected)
                },
                style = MaterialTheme.typography.titleMedium,
            )

            val indexedStacks = state.stacks.mapIndexed { idx, stack -> idx to stack }
            indexedStacks.chunked(4).forEach { rowStacks ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    rowStacks.forEach { (stackIndex, stack) ->
                        val isSelected = stackIndex == selected
                        val cd = stringResource(R.string.stack_cd, stackIndex + 1, stack.size)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp, topStart = 6.dp, topEnd = 6.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(
                                    width = if (isSelected) 3.dp else 1.5.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp, topStart = 6.dp, topEnd = 6.dp),
                                )
                                .semantics { contentDescription = cd }
                                .clickable(enabled = state.outcome == Outcome.RUNNING) {
                                    viewModel.tapStack(stackIndex)
                                }
                                .padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            for (slot in (state.capacity - 1) downTo 0) {
                                val colorId = stack.getOrNull(slot)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            if (colorId != null) ArtPalette.colorForIndex(colorId)
                                            else MaterialTheme.colorScheme.surface,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (colorId != null) {
                                        Text(
                                            text = colorId.toString(),
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    repeat(4 - rowStacks.size) {
                        Box(modifier = Modifier.weight(1f))
                    }
                }
            }

            Text(
                text = stringResource(R.string.stack_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = viewModel::undo,
                    enabled = state.undoHistory.isNotEmpty() && state.outcome == Outcome.RUNNING,
                ) {
                    Text(stringResource(R.string.undo))
                }
                OutlinedButton(onClick = viewModel::restartLevel) {
                    Text(stringResource(R.string.restart))
                }
            }

            OutcomeBanner(
                outcome = state.outcome,
                onNextLevel = viewModel::nextLevel,
                onRestart = viewModel::restartLevel,
            )
        }
    }
}
