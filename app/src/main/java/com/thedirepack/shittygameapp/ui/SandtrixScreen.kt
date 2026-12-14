package com.thedirepack.shittygameapp.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.thedirepack.shittygameapp.R
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.PixelGrid
import com.thedirepack.shittygameapp.game.SandtrixViewModel
import com.thedirepack.shittygameapp.modes.sandblocks.SandBlocksPieces

/** Dedicated screen for **Sandtrix** (endless fine-grained falling-sand tetrominoes). */
@Composable
fun SandtrixScreen(
    viewModel: SandtrixViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    val state = uiState.state
    val bitmap = remember(state.width, state.height) {
        Bitmap.createBitmap(state.width, state.height, Bitmap.Config.ARGB_8888)
    }
    val argb = remember(state.width, state.height) { IntArray(state.width * state.height) }
    var dragAccumX by remember { mutableFloatStateOf(0f) }
    var dragAccumY by remember { mutableFloatStateOf(0f) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color(0xFF141824),
        topBar = {
            ModeTopBar(
                title = stringResource(R.string.mode_sandtrix_title),
                levelIndex = uiState.runIndex,
                onBack = onBack,
                onRestart = viewModel::restartRun,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "${stringResource(R.string.sand_score, state.score)}  •  Best: ${uiState.bestScore}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Text(
                        text = "${stringResource(R.string.sand_clears, state.linesCleared)}  •  Speed Lv ${uiState.speedLevel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFB0BEC5),
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.sand_next),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFB0BEC5),
                    )
                    SandtrixNextPreview(
                        shapeIndex = state.nextShapeIndex,
                        colorId = state.nextColor.value,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(
                    modifier = Modifier
                        .aspectRatio(state.width.toFloat() / state.height.toFloat())
                        .fillMaxSize()
                        .clip(RoundedCornerShape(14.dp))
                        .pointerInput(state.outcome) {
                            if (state.outcome != Outcome.RUNNING) return@pointerInput
                            detectTapGestures { viewModel.rotate() }
                        }
                        .pointerInput(state.outcome) {
                            if (state.outcome != Outcome.RUNNING) return@pointerInput
                            detectDragGestures(
                                onDragStart = {
                                    dragAccumX = 0f
                                    dragAccumY = 0f
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragAccumX += dragAmount.x
                                    dragAccumY += dragAmount.y
                                    val stepPx = (size.width / (state.width / state.grainScale.toFloat())).coerceAtLeast(24f)
                                    while (dragAccumX >= stepPx) {
                                        viewModel.moveRight()
                                        dragAccumX -= stepPx
                                    }
                                    while (dragAccumX <= -stepPx) {
                                        viewModel.moveLeft()
                                        dragAccumX += stepPx
                                    }
                                    if (dragAccumY >= stepPx * 2.2f) {
                                        viewModel.hardDrop()
                                        dragAccumY = 0f
                                    }
                                },
                            )
                        },
                ) {
                    val flashOn = state.flashingIndices.isNotEmpty() && (state.flashTicksRemaining % 2 == 1)
                    renderSandtrixBuffer(
                        grid = state.grid,
                        flashingIndices = state.flashingIndices,
                        flashOn = flashOn,
                        outArgb = argb,
                    )
                    val active = state.activePiece
                    if (active != null) {
                        val baseArgb = ArtPalette.colorFor(active.color).toArgb()
                        for (cell in active.occupiedGrainCells(state.grainScale)) {
                            if (cell.row in 0 until state.height && cell.column in 0 until state.width) {
                                argb[cell.row * state.width + cell.column] =
                                    sandtrixGrainTint(baseArgb, cell.row, cell.column)
                            }
                        }
                    }
                    bitmap.setPixels(argb, 0, state.width, 0, 0, state.width, state.height)
                    drawImage(
                        image = bitmap.asImageBitmap(),
                        dstSize = IntSize(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1)),
                        filterQuality = FilterQuality.None,
                    )
                    drawRect(
                        color = Color(0xFF7986CB).copy(alpha = 0.65f),
                        style = Stroke(width = 4f),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = viewModel::moveLeft,
                    enabled = state.outcome == Outcome.RUNNING,
                    modifier = Modifier.weight(1f),
                ) { Text("◀") }
                FilledTonalButton(
                    onClick = viewModel::rotate,
                    enabled = state.outcome == Outcome.RUNNING,
                    modifier = Modifier.weight(1f),
                ) { Text("↻") }
                Button(
                    onClick = viewModel::hardDrop,
                    enabled = state.outcome == Outcome.RUNNING,
                    modifier = Modifier.weight(1f),
                ) { Text("▼") }
                FilledTonalButton(
                    onClick = viewModel::moveRight,
                    enabled = state.outcome == Outcome.RUNNING,
                    modifier = Modifier.weight(1f),
                ) { Text("▶") }
            }

            OutcomeBanner(
                outcome = state.outcome,
                onNextLevel = viewModel::restartRun,
                onRestart = viewModel::restartRun,
            )
        }
    }
}

private const val SANDTRIX_BG: Int = 0xFF0E1320.toInt()
private const val SANDTRIX_FLASH: Int = 0xFFFFFFFF.toInt()

private fun renderSandtrixBuffer(
    grid: PixelGrid,
    flashingIndices: Set<Int>,
    flashOn: Boolean,
    outArgb: IntArray,
) {
    val w = grid.width
    val h = grid.height
    val pixels = grid.pixels
    for (row in 0 until h) {
        val rowOff = row * w
        for (col in 0 until w) {
            val idx = rowOff + col
            val c = pixels[idx]
            outArgb[idx] = when {
                c == null -> SANDTRIX_BG
                flashOn && idx in flashingIndices -> SANDTRIX_FLASH
                else -> sandtrixGrainTint(ArtPalette.colorFor(c).toArgb(), row, col)
            }
        }
    }
}

private fun sandtrixGrainTint(argb: Int, row: Int, col: Int): Int {
    val hash = ((row * 73856093) xor (col * 19349663)) and 0xFF
    val delta = (hash % 19) - 9
    val r = (((argb ushr 16) and 0xFF) + delta).coerceIn(0, 255)
    val g = (((argb ushr 8) and 0xFF) + delta).coerceIn(0, 255)
    val b = ((argb and 0xFF) + delta).coerceIn(0, 255)
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
}

@Composable
private fun SandtrixNextPreview(shapeIndex: Int, colorId: Int) {
    Canvas(modifier = Modifier.size(30.dp)) {
        val cells = SandBlocksPieces.rotatedCells(shapeIndex, 0)
        val step = size.minDimension / 4f
        val color = ArtPalette.colorForIndex(colorId)
        for (cell in cells) {
            drawRoundRect(
                color = color,
                topLeft = Offset(cell.column * step + 1f, cell.row * step + 1f),
                size = Size(step - 2f, step - 2f),
                cornerRadius = CornerRadius(2f, 2f),
            )
        }
    }
}
