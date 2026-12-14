package com.thedirepack.shittygameapp.ui

import android.graphics.Bitmap
import android.graphics.Paint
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
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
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
import com.thedirepack.shittygameapp.modes.sandblocks.TrayAxisLock

@Composable
fun SandBlocksScreen(
    viewModel: SandBlocksViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color(0xFF2B1063), // Deep purple matching Play Store reference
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
                        val mins = ds.secondsLeft / 60
                        val secs = ds.secondsLeft % 60
                        Text(
                            text = "%02d:%02d  •  %d/%d".format(mins, secs, ds.clearedTrays, ds.trays.size),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (ds.secondsLeft <= 15) Color(0xFFFF8A80) else Color.White,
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
                    DropPuzzleBoardView(
                        state = uiState.dropState,
                        onSelectTray = viewModel::selectTray,
                        onDragTrayToward = viewModel::dragTrayToward,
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
private fun DropPuzzleBoardView(
    state: SandDropPuzzleState,
    onSelectTray: (String?) -> Unit,
    onDragTrayToward: (String, Int, Int) -> Unit,
    onNextLevel: () -> Unit,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bitmap = remember(state.tankWidth, state.tankHeight) {
        Bitmap.createBitmap(state.tankWidth, state.tankHeight, Bitmap.Config.ARGB_8888)
    }
    val argb = remember(state.tankWidth, state.tankHeight) { IntArray(state.tankWidth * state.tankHeight) }
    val pctPaint = remember {
        Paint().apply {
            color = android.graphics.Color.WHITE
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
            isFakeBoldText = true
            textSize = 30f
        }
    }
    val arrowPaint = remember {
        Paint().apply {
            color = android.graphics.Color.WHITE
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
            isFakeBoldText = true
            textSize = 40f
        }
    }

    val currentTrays by rememberUpdatedState(state.trays)
    var draggingTrayId by remember { mutableStateOf<String?>(null) }
    var grabOffsetCol by remember { mutableFloatStateOf(0f) }
    var grabOffsetRow by remember { mutableFloatStateOf(0f) }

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
                    .fillMaxSize()
                    .pointerInput(state.outcome, state.gridCols, state.gridRows) {
                        if (state.outcome != Outcome.RUNNING) return@pointerInput
                        detectDragGestures(
                            onDragStart = { offset ->
                                val layout = computeBoardLayout(
                                    size.width.toFloat(),
                                    size.height.toFloat(),
                                    state.gridCols,
                                    state.gridRows,
                                )
                                val c = ((offset.x - layout.gridLeft) / layout.cellSize).toInt()
                                val r = ((offset.y - layout.gridTop) / layout.cellSize).toInt()
                                val hit = currentTrays.firstOrNull { !it.isFull && it.occupies(c, r) }
                                if (hit != null) {
                                    draggingTrayId = hit.id
                                    grabOffsetCol = (offset.x - layout.gridLeft) / layout.cellSize - hit.col
                                    grabOffsetRow = (offset.y - layout.gridTop) / layout.cellSize - hit.row
                                    onSelectTray(hit.id)
                                }
                            },
                            onDrag = { change, _ ->
                                val id = draggingTrayId ?: return@detectDragGestures
                                change.consume()
                                val layout = computeBoardLayout(
                                    size.width.toFloat(),
                                    size.height.toFloat(),
                                    state.gridCols,
                                    state.gridRows,
                                )
                                val rawCol = (change.position.x - layout.gridLeft) / layout.cellSize - grabOffsetCol
                                val rawRow = (change.position.y - layout.gridTop) / layout.cellSize - grabOffsetRow
                                onDragTrayToward(id, kotlin.math.round(rawCol).toInt(), kotlin.math.round(rawRow).toInt())
                            },
                            onDragEnd = {
                                draggingTrayId = null
                                onSelectTray(null)
                            },
                            onDragCancel = {
                                draggingTrayId = null
                                onSelectTray(null)
                            },
                        )
                    },
            ) {
                val layout = computeBoardLayout(size.width, size.height, state.gridCols, state.gridRows)

                // Outer lavender plastic board frame (matching Play Store shot_1.png).
                drawRoundRect(
                    color = Color(0xFFB3B8F2),
                    topLeft = Offset(layout.frameLeft, layout.frameTop),
                    size = Size(layout.frameW, layout.frameH),
                    cornerRadius = CornerRadius(28f, 28f),
                )
                drawRoundRect(
                    color = Color(0xFF7986CB),
                    topLeft = Offset(layout.frameLeft, layout.frameTop),
                    size = Size(layout.frameW, layout.frameH),
                    cornerRadius = CornerRadius(28f, 28f),
                    style = Stroke(width = 6f),
                )

                // 1. Compact Top Sand Tank window (Bitmap pixel buffer).
                renderFineSandToBuffer(
                    grid = state.tankGrid,
                    walls = null,
                    flashingIndices = emptySet(),
                    flashOn = false,
                    bgArgb = TANK_BG_ARGB,
                    outArgb = argb,
                )
                bitmap.setPixels(argb, 0, state.tankWidth, 0, 0, state.tankWidth, state.tankHeight)

                drawImage(
                    image = bitmap.asImageBitmap(),
                    dstOffset = IntOffset(layout.gridLeft.toInt(), layout.tankTop.toInt()),
                    dstSize = IntSize(layout.gridW.toInt().coerceAtLeast(1), layout.tankH.toInt().coerceAtLeast(1)),
                    filterQuality = FilterQuality.None,
                )
                drawRect(
                    color = Color(0xFF9FA8DA),
                    topLeft = Offset(layout.gridLeft, layout.tankTop),
                    size = Size(layout.gridW, layout.tankH),
                    style = Stroke(width = 5f),
                )

                // 2. Dark-indigo 2D tiled grid directly beneath the sand tank.
                drawRect(
                    color = Color(0xFF191242),
                    topLeft = Offset(layout.gridLeft, layout.gridTop),
                    size = Size(layout.gridW, layout.gridH),
                )
                val tilePad = 3f
                for (r in 0 until state.gridRows) {
                    for (c in 0 until state.gridCols) {
                        val tx = layout.gridLeft + c * layout.cellSize + tilePad
                        val ty = layout.gridTop + r * layout.cellSize + tilePad
                        val ts = layout.cellSize - tilePad * 2f
                        drawRoundRect(
                            color = Color(0xFF282068),
                            topLeft = Offset(tx, ty),
                            size = Size(ts, ts),
                            cornerRadius = CornerRadius(8f, 8f),
                        )
                    }
                }

                // 3. Glossy 3D-beveled hollow colored trays on the 2D grid.
                for (tray in state.trays) {
                    if (tray.isFull) continue
                    val left = layout.gridLeft + tray.col * layout.cellSize + 3f
                    val top = layout.gridTop + tray.row * layout.cellSize + 3f
                    val tw = tray.widthCells * layout.cellSize - 6f
                    val th = tray.heightCells * layout.cellSize - 6f
                    val rimColor = ArtPalette.colorFor(tray.color)
                    val hiColor = ArtPalette.highlightForIndex(tray.color.value)
                    val isDragging = tray.id == state.activeTrayId
                    val rim = (layout.cellSize * 0.14f).coerceIn(10f, 18f)

                    // Outer colored bevel.
                    drawRoundRect(
                        color = rimColor,
                        topLeft = Offset(left, top),
                        size = Size(tw, th),
                        cornerRadius = CornerRadius(14f, 14f),
                    )
                    // Recessed dark interior cavity.
                    val inLeft = left + rim
                    val inTop = top + rim
                    val inW = (tw - rim * 2f).coerceAtLeast(4f)
                    val inH = (th - rim * 2f).coerceAtLeast(4f)
                    drawRoundRect(
                        color = rimColor.copy(alpha = 0.35f),
                        topLeft = Offset(inLeft, inTop),
                        size = Size(inW, inH),
                        cornerRadius = CornerRadius(8f, 8f),
                    )
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.45f),
                        topLeft = Offset(inLeft, inTop),
                        size = Size(inW, inH),
                        cornerRadius = CornerRadius(8f, 8f),
                    )

                    // Filled sand inside the tray cavity.
                    val fillH = inH * tray.fillFraction
                    if (fillH > 1f) {
                        drawRoundRect(
                            color = rimColor,
                            topLeft = Offset(inLeft, inTop + inH - fillH),
                            size = Size(inW, fillH),
                            cornerRadius = CornerRadius(6f, 6f),
                        )
                        // Subtle sparkling sand surface dots inside filled region.
                        val dots = ((tray.fillFraction * 18).toInt()).coerceAtLeast(3)
                        for (d in 0 until dots) {
                            val dx = ((d * 37 + state.stepCount * 3) % 100) / 100f
                            val dy = ((d * 53) % 100) / 100f
                            drawRect(
                                color = hiColor.copy(alpha = 0.55f),
                                topLeft = Offset(inLeft + dx * (inW - 6f), inTop + inH - fillH + dy * (fillH - 4f).coerceAtLeast(1f)),
                                size = Size(5f, 5f),
                            )
                        }
                    }

                    // Active drag white outline.
                    if (isDragging) {
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(left, top),
                            size = Size(tw, th),
                            cornerRadius = CornerRadius(14f, 14f),
                            style = Stroke(width = 5f),
                        )
                    }

                    // Axis-lock indicator (↔ or ↕).
                    if (tray.axisLock != TrayAxisLock.FREE) {
                        val symbol = if (tray.axisLock == TrayAxisLock.HORIZONTAL) "↔" else "↕"
                        drawContext.canvas.nativeCanvas.drawText(
                            symbol,
                            left + tw / 2f,
                            top + th / 2f + 12f,
                            arrowPaint,
                        )
                    }

                    // Crisp bottom-right percentage pill badge (matching Play Store shot_1.png!).
                    val badgeW = 72f
                    val badgeH = 34f
                    val bx = left + tw - badgeW - 6f
                    val by = top + th - badgeH - 6f
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.50f),
                        topLeft = Offset(bx, by),
                        size = Size(badgeW, badgeH),
                        cornerRadius = CornerRadius(10f, 10f),
                    )
                    drawContext.canvas.nativeCanvas.drawText(
                        "${(tray.fillFraction * 100).toInt()}%",
                        bx + badgeW / 2f,
                        by + badgeH * 0.76f,
                        pctPaint,
                    )

                    // Live pouring sand stream cascading from tank into tray!
                    if (tray.pouringNow) {
                        for (p in 0 until 14) {
                            val px = inLeft + (((p * 29 + state.stepCount * 7) % 100) / 100f) * inW
                            val py = layout.tankTop + layout.tankH - 6f +
                                (((p * 19 + state.stepCount * 11) % 100) / 100f) * (inH * 0.85f)
                            drawRect(
                                color = if (p % 2 == 0) rimColor else hiColor,
                                topLeft = Offset(px, py),
                                size = Size(8f, 8f),
                            )
                        }
                    }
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

private data class BoardLayout(
    val frameLeft: Float,
    val frameTop: Float,
    val frameW: Float,
    val frameH: Float,
    val gridLeft: Float,
    val tankTop: Float,
    val tankH: Float,
    val gridTop: Float,
    val gridW: Float,
    val gridH: Float,
    val cellSize: Float,
)

private fun computeBoardLayout(
    canvasW: Float,
    canvasH: Float,
    gridCols: Int,
    gridRows: Int,
): BoardLayout {
    val framePad = 18f
    val tankGap = 14f
    val tankRowsRatio = 2.35f // Compact tank height ~2.35 grid cells (matches shot_1.png!)
    val totalVertCells = gridRows + tankRowsRatio
    val maxCellW = (canvasW - framePad * 2f) / gridCols.toFloat()
    val maxCellH = (canvasH - framePad * 2f - tankGap) / totalVertCells
    val cellSize = minOf(maxCellW, maxCellH).coerceAtLeast(16f)

    val gridW = cellSize * gridCols
    val tankH = cellSize * tankRowsRatio
    val gridH = cellSize * gridRows
    val frameW = gridW + framePad * 2f
    val frameH = tankH + tankGap + gridH + framePad * 2f
    val frameLeft = (canvasW - frameW) / 2f
    val frameTop = (canvasH - frameH) / 2f

    return BoardLayout(
        frameLeft = frameLeft,
        frameTop = frameTop,
        frameW = frameW,
        frameH = frameH,
        gridLeft = frameLeft + framePad,
        tankTop = frameTop + framePad,
        tankH = tankH,
        gridTop = frameTop + framePad + tankH + tankGap,
        gridW = gridW,
        gridH = gridH,
        cellSize = cellSize,
    )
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
                    bgArgb = BG_ARGB,
                    outArgb = argb,
                )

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
private const val TANK_BG_ARGB: Int = 0xFF4F4B7A.toInt()
private const val WALL_ARGB: Int = 0xFF455A64.toInt()
private const val FLASH_ARGB: Int = 0xFFFFFFFF.toInt()

private fun renderFineSandToBuffer(
    grid: PixelGrid,
    walls: BooleanArray?,
    flashingIndices: Set<Int>,
    flashOn: Boolean,
    bgArgb: Int,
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
                outArgb[idx] = bgArgb
            } else if (flashOn && idx in flashingIndices) {
                outArgb[idx] = FLASH_ARGB
            } else {
                outArgb[idx] = grainTint(ArtPalette.colorFor(c).toArgb(), row, col)
            }
        }
    }
}

private fun grainTint(argb: Int, row: Int, col: Int): Int {
    val hash = ((row * 73856093) xor (col * 19349663)) and 0xFF
    val delta = (hash % 19) - 9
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
