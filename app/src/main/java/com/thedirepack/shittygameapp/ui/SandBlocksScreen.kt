package com.thedirepack.shittygameapp.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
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
import com.thedirepack.shittygameapp.game.SandBlocksViewModel
import com.thedirepack.shittygameapp.game.SandSubMode
import com.thedirepack.shittygameapp.modes.sandblocks.SandBlocksPieces
import com.thedirepack.shittygameapp.modes.sandblocks.SandBlocksState
import com.thedirepack.shittygameapp.modes.sandblocks.SandDropPuzzleState

@Composable
fun SandBlocksScreen(
    viewModel: SandBlocksViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color(0xFF141824),
        topBar = {
            ModeTopBar(
                title = stringResource(R.string.mode_sand_blocks_title),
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
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Mode selector: Rollic-style Drop Puzzle vs fine-grained Endless Sand.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = uiState.subMode == SandSubMode.DROP_PUZZLE,
                        onClick = { viewModel.selectSubMode(SandSubMode.DROP_PUZZLE) },
                        label = { Text("Drop Puzzle") },
                    )
                    FilterChip(
                        selected = uiState.subMode == SandSubMode.ENDLESS_SAND,
                        onClick = { viewModel.selectSubMode(SandSubMode.ENDLESS_SAND) },
                        label = { Text("Endless") },
                    )
                }

                when (uiState.subMode) {
                    SandSubMode.DROP_PUZZLE -> {
                        val ds = uiState.dropState
                        Text(
                            text = "${ds.clearedPits}/${ds.pits.size} pits  •  ${ds.secondsLeft}s",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (ds.secondsLeft <= 10) Color(0xFFFF8A80) else Color.White,
                        )
                    }
                    SandSubMode.ENDLESS_SAND -> {
                        val es = uiState.endlessState
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.sand_score, es.score),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                            NextPiecePreview(
                                shapeIndex = es.nextShapeIndex,
                                colorId = es.nextColor.value,
                            )
                        }
                    }
                }
            }

            when (uiState.subMode) {
                SandSubMode.DROP_PUZZLE -> {
                    DropPuzzleView(
                        state = uiState.dropState,
                        onSelectPit = viewModel::selectPit,
                        onMovePitTo = viewModel::movePitTo,
                        onNextLevel = viewModel::nextLevel,
                        onRestart = viewModel::restartLevel,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                }
                SandSubMode.ENDLESS_SAND -> {
                    EndlessSandView(
                        state = uiState.endlessState,
                        onMoveLeft = viewModel::moveLeft,
                        onMoveRight = viewModel::moveRight,
                        onRotate = viewModel::rotate,
                        onHardDrop = viewModel::hardDrop,
                        onRestart = viewModel::restartLevel,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun DropPuzzleView(
    state: SandDropPuzzleState,
    onSelectPit: (String?) -> Unit,
    onMovePitTo: (String?, Int) -> Unit,
    onNextLevel: () -> Unit,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bitmap = remember(state.width, state.height) {
        Bitmap.createBitmap(state.width, state.height, Bitmap.Config.ARGB_8888)
    }
    val argb = remember(state.width, state.height) { IntArray(state.width * state.height) }
    var draggingPitId by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .aspectRatio(state.width.toFloat() / (state.height + 24f))
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .pointerInput(state.outcome, state.pits) {
                        if (state.outcome != Outcome.RUNNING) return@pointerInput
                        detectDragGestures(
                            onDragStart = { offset ->
                                val gridX = ((offset.x / size.width) * state.width).toInt()
                                val nearest = state.pits
                                    .filter { !it.isFull }
                                    .minByOrNull { kotlin.math.abs(it.centerX - gridX) }
                                draggingPitId = nearest?.id
                                onSelectPit(nearest?.id)
                                onMovePitTo(nearest?.id, gridX)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val gridX = ((change.position.x / size.width) * state.width).toInt()
                                onMovePitTo(draggingPitId, gridX)
                            },
                            onDragEnd = { draggingPitId = null },
                        )
                    }
                    .pointerInput(state.outcome, state.pits) {
                        if (state.outcome != Outcome.RUNNING) return@pointerInput
                        detectTapGestures { offset ->
                            val gridX = ((offset.x / size.width) * state.width).toInt()
                            onMovePitTo(state.activePitId, gridX)
                        }
                    },
            ) {
                val fieldH = size.height * (state.height.toFloat() / (state.height + 24f))
                val pitRailTop = fieldH
                val pitRailH = size.height - fieldH

                // Render fine-grained sand + walls into pixel buffer.
                renderFineSandToBuffer(
                    grid = state.grid,
                    walls = state.walls,
                    flashingIndices = emptySet(),
                    flashOn = false,
                    outArgb = argb,
                )
                bitmap.setPixels(argb, 0, state.width, 0, 0, state.width, state.height)

                drawImage(
                    image = bitmap.asImageBitmap(),
                    dstSize = IntSize(size.width.toInt().coerceAtLeast(1), fieldH.toInt().coerceAtLeast(1)),
                    filterQuality = FilterQuality.None,
                )

                // Bottom pit rail background.
                drawRect(
                    color = Color(0xFF1A2236),
                    topLeft = Offset(0f, pitRailTop),
                    size = Size(size.width, pitRailH),
                )

                // Draggable colored pits with live sand fill levels.
                val scaleX = size.width / state.width.toFloat()
                for (pit in state.pits) {
                    val left = pit.minX * scaleX
                    val pitW = (pit.maxX - pit.minX + 1) * scaleX
                    val pitColor = ArtPalette.colorFor(pit.color)
                    val isSelected = pit.id == state.activePitId
                    val pitH = pitRailH * 0.78f
                    val pitTop = pitRailTop + pitRailH * 0.10f

                    if (pit.isFull) {
                        drawRoundRect(
                            color = pitColor.copy(alpha = 0.25f),
                            topLeft = Offset(left, pitTop),
                            size = Size(pitW, pitH),
                            cornerRadius = CornerRadius(10f, 10f),
                        )
                        continue
                    }

                    // Pit cavity background.
                    drawRoundRect(
                        color = Color(0xFF0C101C),
                        topLeft = Offset(left, pitTop),
                        size = Size(pitW, pitH),
                        cornerRadius = CornerRadius(10f, 10f),
                    )
                    // Rising sand fill inside pit.
                    val fillH = (pitH - 6f) * pit.fillFraction
                    if (fillH > 1f) {
                        drawRoundRect(
                            color = pitColor,
                            topLeft = Offset(left + 3f, pitTop + pitH - 3f - fillH),
                            size = Size((pitW - 6f).coerceAtLeast(1f), fillH),
                            cornerRadius = CornerRadius(6f, 6f),
                        )
                    }
                    // Colored pit rim / walls.
                    drawRoundRect(
                        color = if (isSelected) Color.White else pitColor,
                        topLeft = Offset(left, pitTop),
                        size = Size(pitW, pitH),
                        cornerRadius = CornerRadius(10f, 10f),
                        style = Stroke(width = if (isSelected) 5f else 3.5f),
                    )
                }

                // Outer chamber border.
                drawRect(
                    color = Color(0xFF3949AB).copy(alpha = 0.5f),
                    style = Stroke(width = 4f),
                )
            }
        }

        // Quick pit-selector strip so players can pick which colored pit to slide.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            state.pits.forEach { pit ->
                val active = pit.id == state.activePitId
                val color = ArtPalette.colorFor(pit.color)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (pit.isFull) color.copy(alpha = 0.25f) else color)
                        .border(
                            width = if (active) 3.dp else 1.dp,
                            color = if (active) Color.White else Color.White.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(10.dp),
                        )
                        .pointerInput(pit.id, pit.isFull) {
                            if (!pit.isFull) {
                                detectTapGestures { onSelectPit(pit.id) }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (pit.isFull) "✓" else "${(pit.fillFraction * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }
        }

        OutcomeBanner(
            outcome = state.outcome,
            onNextLevel = onNextLevel,
            onRestart = onRestart,
        )
    }
}

@Composable
private fun EndlessSandView(
    state: SandBlocksState,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onRotate: () -> Unit,
    onHardDrop: () -> Unit,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bitmap = remember(state.width, state.height) {
        Bitmap.createBitmap(state.width, state.height, Bitmap.Config.ARGB_8888)
    }
    val argb = remember(state.width, state.height) { IntArray(state.width * state.height) }
    var dragAccumX by remember { mutableFloatStateOf(0f) }
    var dragAccumY by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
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
                        detectTapGestures { onRotate() }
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
                                    onMoveRight()
                                    dragAccumX -= stepPx
                                }
                                while (dragAccumX <= -stepPx) {
                                    onMoveLeft()
                                    dragAccumX += stepPx
                                }
                                if (dragAccumY >= stepPx * 2.2f) {
                                    onHardDrop()
                                    dragAccumY = 0f
                                }
                            },
                        )
                    },
            ) {
                val flashOn = state.flashingIndices.isNotEmpty() && (state.flashTicksRemaining % 2 == 1)
                renderFineSandToBuffer(
                    grid = state.grid,
                    walls = null,
                    flashingIndices = state.flashingIndices,
                    flashOn = flashOn,
                    outArgb = argb,
                )

                // Stamp the active falling block cleanly into the fine sand buffer (no checkerboard!).
                val active = state.activePiece
                if (active != null) {
                    val baseArgb = ArtPalette.colorFor(active.color).toArgb()
                    for (cell in active.occupiedGrainCells(state.grainScale)) {
                        if (cell.row in 0 until state.height && cell.column in 0 until state.width) {
                            argb[cell.row * state.width + cell.column] = grainTint(baseArgb, cell.row, cell.column)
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
                    color = Color(0xFF3949AB).copy(alpha = 0.55f),
                    style = Stroke(width = 4f),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalButton(
                onClick = onMoveLeft,
                enabled = state.outcome == Outcome.RUNNING,
                modifier = Modifier.weight(1f),
            ) { Text("◀") }
            FilledTonalButton(
                onClick = onRotate,
                enabled = state.outcome == Outcome.RUNNING,
                modifier = Modifier.weight(1f),
            ) { Text("↻") }
            Button(
                onClick = onHardDrop,
                enabled = state.outcome == Outcome.RUNNING,
                modifier = Modifier.weight(1f),
            ) { Text("▼") }
            FilledTonalButton(
                onClick = onMoveRight,
                enabled = state.outcome == Outcome.RUNNING,
                modifier = Modifier.weight(1f),
            ) { Text("▶") }
        }

        OutcomeBanner(
            outcome = state.outcome,
            onNextLevel = onRestart,
            onRestart = onRestart,
        )
    }
}

private const val BG_ARGB: Int = 0xFF0E1320.toInt()
private const val WALL_ARGB: Int = 0xFF455A64.toInt()
private const val FLASH_ARGB: Int = 0xFFFFFFFF.toInt()

private fun renderFineSandToBuffer(
    grid: PixelGrid,
    walls: BooleanArray?,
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
            if (walls != null && walls[idx]) {
                outArgb[idx] = WALL_ARGB
                continue
            }
            val c = pixels[idx]
            if (c == null) {
                outArgb[idx] = BG_ARGB
            } else if (flashOn && idx in flashingIndices) {
                outArgb[idx] = FLASH_ARGB
            } else {
                outArgb[idx] = grainTint(ArtPalette.colorFor(c).toArgb(), row, col)
            }
        }
    }
}

/** Subtle ±6% organic grain speckle using a spatial hash — real sand texture, no grid/checkerboard. */
private fun grainTint(argb: Int, row: Int, col: Int): Int {
    val hash = ((row * 73856093) xor (col * 19349663)) and 0xFF
    val delta = (hash % 19) - 9 // -9..+9 per RGB channel
    val r = (((argb ushr 16) and 0xFF) + delta).coerceIn(0, 255)
    val g = (((argb ushr 8) and 0xFF) + delta).coerceIn(0, 255)
    val b = ((argb and 0xFF) + delta).coerceIn(0, 255)
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
}

@Composable
private fun NextPiecePreview(shapeIndex: Int, colorId: Int) {
    Canvas(modifier = Modifier.size(28.dp)) {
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
