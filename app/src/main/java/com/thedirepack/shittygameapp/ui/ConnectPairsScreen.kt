package com.thedirepack.shittygameapp.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.thedirepack.shittygameapp.R
import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.game.ConnectPairsUiState
import com.thedirepack.shittygameapp.game.ConnectPairsViewModel

@Composable
fun ConnectPairsScreen(
    viewModel: ConnectPairsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color(0xFF0E1320),
        topBar = {
            ModeTopBar(
                title = stringResource(R.string.mode_connect_pairs_title),
                levelIndex = uiState.levelIndex,
                difficultyTier = uiState.difficultyTier,
                onBack = onBack,
                onRestart = viewModel::resetLevel,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Pairs: ${uiState.completedPairs}/${uiState.state.pairCount}  •  Board: ${uiState.coveragePercent}%",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Text(
                    text = "${uiState.state.width}×${uiState.state.height}",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFF90CAF9),
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                ConnectPairsBoardCanvas(
                    uiState = uiState,
                    onStartPath = viewModel::startPath,
                    onDragCell = viewModel::dragOverCell,
                    onErasePair = viewModel::erasePair,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF161E31)),
                )
            }

            if (uiState.outcome == Outcome.WON) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF1B5E20))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Board Connected!",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Button(onClick = viewModel::nextLevel) {
                        Text(stringResource(R.string.next_level))
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Drag matching dots to link pipes & fill the board",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFB0BEC5),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(onClick = viewModel::resetLevel) {
                        Text(stringResource(R.string.restart), color = Color.White)
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun ConnectPairsBoardCanvas(
    uiState: ConnectPairsUiState,
    onStartPath: (Int, Int) -> Unit,
    onDragCell: (Int, Int) -> Unit,
    onErasePair: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestState by rememberUpdatedState(uiState.state)

    Canvas(
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val st = latestState
                val cellW = size.width.toFloat() / st.width.coerceAtLeast(1)
                val cellH = size.height.toFloat() / st.height.coerceAtLeast(1)

                fun cellAt(pos: Offset): Int? {
                    val c = (pos.x / cellW).toInt()
                    val r = (pos.y / cellH).toInt()
                    if (c !in 0 until st.width || r !in 0 until st.height) return null
                    return r * st.width + c
                }

                val startCell = cellAt(down.position) ?: return@awaitEachGesture
                val endpointPair = st.endpoints[startCell]
                val activePair: Int = when {
                    endpointPair != null -> {
                        onStartPath(endpointPair, startCell)
                        endpointPair
                    }
                    else -> {
                        // Allow continuing from an existing path's head or erasing by tapping it
                        val headPair = st.paths.entries.firstOrNull { (_, path) ->
                            path.lastOrNull() == startCell
                        }?.key
                        if (headPair != null) {
                            headPair
                        } else {
                            val bodyPair = st.paths.entries.firstOrNull { (_, path) ->
                                startCell in path
                            }?.key
                            if (bodyPair != null) {
                                onErasePair(bodyPair)
                            }
                            return@awaitEachGesture
                        }
                    }
                }

                var lastCell = startCell
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull() ?: break
                    if (!change.pressed) break
                    change.consume()
                    val nextCell = cellAt(change.position) ?: continue
                    if (nextCell != lastCell) {
                        onDragCell(activePair, nextCell)
                        lastCell = nextCell
                    }
                }
            }
        },
    ) {
        val st = uiState.state
        val cellW = size.width / st.width.coerceAtLeast(1)
        val cellH = size.height / st.height.coerceAtLeast(1)
        val cellMin = minOf(cellW, cellH)

        fun cellCenter(cell: Int): Offset {
            val r = cell / st.width
            val c = cell % st.width
            return Offset((c + 0.5f) * cellW, (r + 0.5f) * cellH)
        }

        // Draw grid cells & walls
        for (r in 0 until st.height) {
            for (c in 0 until st.width) {
                val cell = r * st.width + c
                val tl = Offset(c * cellW + 2f, r * cellH + 2f)
                val sz = Size(cellW - 4f, cellH - 4f)
                val fill = when {
                    cell in st.blockedCells -> Color(0xFF2B354C)
                    cell in st.requiredCells -> Color(0xFF1B253B)
                    else -> Color(0xFF131A2B)
                }
                drawRoundRect(
                    color = fill,
                    topLeft = tl,
                    size = sz,
                    cornerRadius = CornerRadius(cellMin * 0.14f, cellMin * 0.14f),
                )
                if (cell in st.blockedCells) {
                    drawRoundRect(
                        color = Color(0xFF455370),
                        topLeft = tl,
                        size = sz,
                        cornerRadius = CornerRadius(cellMin * 0.14f, cellMin * 0.14f),
                        style = Stroke(width = 2f),
                    )
                }
            }
        }

        // Draw cell tint for covered paths
        for ((pairId, path) in st.paths) {
            val baseColor = ArtPalette.colorFor(ColorId(pairId + 1))
            for (cell in path) {
                val r = cell / st.width
                val c = cell % st.width
                drawRoundRect(
                    color = baseColor.copy(alpha = 0.22f),
                    topLeft = Offset(c * cellW + 3f, r * cellH + 3f),
                    size = Size(cellW - 6f, cellH - 6f),
                    cornerRadius = CornerRadius(cellMin * 0.14f, cellMin * 0.14f),
                )
            }
        }

        // Draw glowing pipe paths
        val pipeWidth = cellMin * 0.36f
        for ((pairId, path) in st.paths) {
            if (path.size < 2) continue
            val baseColor = ArtPalette.colorFor(ColorId(pairId + 1))
            val pipePath = androidx.compose.ui.graphics.Path().apply {
                val first = cellCenter(path.first())
                moveTo(first.x, first.y)
                for (i in 1 until path.size) {
                    val p = cellCenter(path[i])
                    lineTo(p.x, p.y)
                }
            }
            drawPath(
                path = pipePath,
                color = baseColor.copy(alpha = 0.35f),
                style = Stroke(width = pipeWidth * 1.4f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawPath(
                path = pipePath,
                color = baseColor,
                style = Stroke(width = pipeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawPath(
                path = pipePath,
                color = Color.White.copy(alpha = 0.35f),
                style = Stroke(width = pipeWidth * 0.28f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        // Draw endpoints
        val dotRadius = cellMin * 0.32f
        for ((cell, pairId) in st.endpoints) {
            val center = cellCenter(cell)
            val baseColor = ArtPalette.colorFor(ColorId(pairId + 1))
            drawCircle(
                color = Color.Black.copy(alpha = 0.35f),
                radius = dotRadius * 1.08f,
                center = center + Offset(0f, 3f),
            )
            drawCircle(
                color = baseColor,
                radius = dotRadius,
                center = center,
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.45f),
                radius = dotRadius * 0.34f,
                center = center - Offset(dotRadius * 0.25f, dotRadius * 0.25f),
            )
        }
    }
}
