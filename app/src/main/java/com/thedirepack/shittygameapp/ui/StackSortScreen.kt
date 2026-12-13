package com.thedirepack.shittygameapp.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
        containerColor = Color(0xFF101830),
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
                .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val indexedStacks = state.stacks.mapIndexed { idx, stack -> idx to stack }
            indexedStacks.chunked(4).forEach { rowStacks ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    rowStacks.forEach { (stackIndex, stack) ->
                        val isSelected = stackIndex == selected
                        val liftY by animateDpAsState(
                            targetValue = if (isSelected) (-18).dp else 0.dp,
                            label = "bottleLift",
                        )
                        val cd = stringResource(R.string.stack_cd, stackIndex + 1, stack.size)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .offset(y = liftY)
                                .semantics { contentDescription = cd }
                                .clickable(enabled = state.outcome == Outcome.RUNNING) {
                                    viewModel.tapStack(stackIndex)
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            // Narrow bottle rim / neck.
                            Box(
                                modifier = Modifier
                                    .width(34.dp)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                    .background(Color.White.copy(alpha = 0.22f))
                                    .border(
                                        width = 1.5.dp,
                                        color = if (isSelected) Color(0xFFFFD54F) else Color.White.copy(alpha = 0.65f),
                                        shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
                                    ),
                            )
                            // Glass bottle body with smooth layered liquid fills.
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 24.dp, bottomEnd = 24.dp))
                                    .background(Color.White.copy(alpha = 0.09f))
                                    .border(
                                        width = if (isSelected) 3.dp else 2.dp,
                                        color = if (isSelected) Color(0xFFFFD54F) else Color.White.copy(alpha = 0.65f),
                                        shape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                                    )
                                    .padding(horizontal = 4.dp, vertical = 5.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                for (slot in (state.capacity - 1) downTo 0) {
                                    val colorId = stack.getOrNull(slot)
                                    val isBottom = slot == 0
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(38.dp)
                                            .clip(
                                                RoundedCornerShape(
                                                    topStart = 4.dp,
                                                    topEnd = 4.dp,
                                                    bottomStart = if (isBottom) 18.dp else 4.dp,
                                                    bottomEnd = if (isBottom) 18.dp else 4.dp,
                                                ),
                                            )
                                            .background(
                                                if (colorId != null) ArtPalette.colorForIndex(colorId)
                                                else Color.Transparent,
                                            ),
                                    )
                                }
                            }
                        }
                    }
                    repeat(4 - rowStacks.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = viewModel::undo,
                    enabled = state.undoHistory.isNotEmpty() && state.outcome == Outcome.RUNNING,
                ) {
                    Text(stringResource(R.string.undo))
                }
                OutlinedButton(onClick = viewModel::restartLevel) {
                    Text(stringResource(R.string.restart), color = Color.White)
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
