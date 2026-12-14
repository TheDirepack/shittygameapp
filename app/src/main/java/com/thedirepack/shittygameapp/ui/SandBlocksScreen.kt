package com.thedirepack.shittygameapp.ui

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.thedirepack.shittygameapp.game.SandBlocksViewModel
import com.thedirepack.shittygameapp.modes.sandblocks.SandDropPuzzleState
import com.thedirepack.shittygameapp.modes.sandblocks.TrayAxisLock

@Composable
fun SandBlocksScreen(
    viewModel: SandBlocksViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    val ds = uiState.dropState
    val mins = ds.secondsLeft / 60
    val secs = ds.secondsLeft % 60

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color(0xFF2B1063),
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
                Text(
                    text = "Trays: ${ds.clearedTrays}/${ds.trays.size}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFE8EAF6),
                )
                Text(
                    text = "%02d:%02d".format(mins, secs),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (ds.secondsLeft <= 15) Color(0xFFFF8A80) else Color.White,
                )
            }

            DropPuzzleBoardView(
                state = ds,
                onSelectTray = viewModel::selectTray,
                onDragTrayToward = viewModel::dragTrayToward,
                onNextLevel = viewModel::nextLevel,
                onRestart = viewModel::restartLevel,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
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
    // Reusable per-tank Bitmaps + IntArrays (zero allocations per frame).
    val tankBitmaps = remember { mutableStateMapOf<String, Pair<Bitmap, IntArray>>() }
    val pctPaint = remember {
        Paint().apply {
            color = android.graphics.Color.WHITE
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
            isFakeBoldText = true
            textSize = 28f
        }
    }
    val arrowPaint = remember {
        Paint().apply {
            color = android.graphics.Color.WHITE
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
            isFakeBoldText = true
            textSize = 36f
        }
    }

    val latestState by rememberUpdatedState(state)
    var draggingTrayId by remember { mutableStateOf<String?>(null) }
    // Continuous visual coordinates (in grid cells) while dragging — zero bounce, zero jitter.
    var dragVisualCol by remember { mutableFloatStateOf(0f) }
    var dragVisualRow by remember { mutableFloatStateOf(0f) }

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
                    .pointerInput(state.outcome, state.levelIndex) {
                        if (state.outcome != Outcome.RUNNING) return@pointerInput
                        // awaitEachGesture + awaitFirstDown = instant grab with ZERO touch-slop delay!
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val st = latestState
                            val layout = computeUnifiedBoardLayout(
                                size.width.toFloat(),
                                size.height.toFloat(),
                                st.boardCols,
                                st.boardRows,
                            )
                            val downColF = (down.position.x - layout.gridLeft) / layout.cellSize
                            val downRowF = (down.position.y - layout.gridTop) / layout.cellSize
                            val hit = st.trays.firstOrNull {
                                !it.isFull && it.occupies(downColF.toInt(), downRowF.toInt())
                            } ?: return@awaitEachGesture

                            val trayId = hit.id
                            val grabCol = downColF - hit.col
                            val grabRow = downRowF - hit.row
                            draggingTrayId = trayId
                            dragVisualCol = hit.col.toFloat()
                            dragVisualRow = hit.row.toFloat()
                            onSelectTray(trayId)
                            down.consume()

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.firstOrNull()
                                    ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    break
                                }
                                change.consume()

                                val cur = latestState
                                val curTray = cur.trays.firstOrNull { it.id == trayId && !it.isFull } ?: break
                                val curLayout = computeUnifiedBoardLayout(
                                    size.width.toFloat(),
                                    size.height.toFloat(),
                                    cur.boardCols,
                                    cur.boardRows,
                                )
                                val desiredColF = (change.position.x - curLayout.gridLeft) / curLayout.cellSize - grabCol
                                val desiredRowF = (change.position.y - curLayout.gridTop) / curLayout.cellSize - grabRow

                                // Step logical cell with 0.58 hysteresis so cell boundaries never jitter.
                                val nextTargetCol = when {
                                    desiredColF >= curTray.col + 0.58f -> curTray.col + 1
                                    desiredColF <= curTray.col - 0.58f -> curTray.col - 1
                                    else -> curTray.col
                                }
                                val nextTargetRow = when {
                                    desiredRowF >= curTray.row + 0.58f -> curTray.row + 1
                                    desiredRowF <= curTray.row - 0.58f -> curTray.row - 1
                                    else -> curTray.row
                                }
                                if (nextTargetCol != curTray.col || nextTargetRow != curTray.row) {
                                    onDragTrayToward(trayId, nextTargetCol, nextTargetRow)
                                }

                                // Clamp continuous visual position cleanly to the legal free corridor (dead-stop at walls, zero bounce).
                                val afterState = latestState
                                val afterTray = afterState.trays.firstOrNull { it.id == trayId && !it.isFull } ?: break
                                val canLeft = afterTray.axisLock != TrayAxisLock.VERTICAL &&
                                    isCellFree(afterState, trayId, afterTray.col - 1, afterTray.row, afterTray.widthCells, afterTray.heightCells)
                                val canRight = afterTray.axisLock != TrayAxisLock.VERTICAL &&
                                    isCellFree(afterState, trayId, afterTray.col + 1, afterTray.row, afterTray.widthCells, afterTray.heightCells)
                                val canUp = afterTray.axisLock != TrayAxisLock.HORIZONTAL &&
                                    isCellFree(afterState, trayId, afterTray.col, afterTray.row - 1, afterTray.widthCells, afterTray.heightCells)
                                val canDown = afterTray.axisLock != TrayAxisLock.HORIZONTAL &&
                                    isCellFree(afterState, trayId, afterTray.col, afterTray.row + 1, afterTray.widthCells, afterTray.heightCells)

                                val minCol = if (canLeft) afterTray.col - 0.58f else afterTray.col.toFloat()
                                val maxCol = if (canRight) afterTray.col + 0.58f else afterTray.col.toFloat()
                                val minRow = if (canUp) afterTray.row - 0.58f else afterTray.row.toFloat()
                                val maxRow = if (canDown) afterTray.row + 0.58f else afterTray.row.toFloat()

                                dragVisualCol = desiredColF.coerceIn(minCol, maxCol)
                                dragVisualRow = desiredRowF.coerceIn(minRow, maxRow)
                            }

                            draggingTrayId = null
                            onSelectTray(null)
                        }
                    },
            ) {
                val layout = computeUnifiedBoardLayout(size.width, size.height, state.boardCols, state.boardRows)

                // Outer lavender rounded board frame.
                drawRoundRect(
                    color = Color(0xFFB3B8F2),
                    topLeft = Offset(layout.frameLeft, layout.frameTop),
                    size = Size(layout.frameW, layout.frameH),
                    cornerRadius = CornerRadius(26f, 26f),
                )
                drawRoundRect(
                    color = Color(0xFF7986CB),
                    topLeft = Offset(layout.frameLeft, layout.frameTop),
                    size = Size(layout.frameW, layout.frameH),
                    cornerRadius = CornerRadius(26f, 26f),
                    style = Stroke(width = 6f),
                )

                // 1. Dark-indigo 2D tiled grid across the unified board.
                drawRect(
                    color = Color(0xFF191242),
                    topLeft = Offset(layout.gridLeft, layout.gridTop),
                    size = Size(layout.gridW, layout.gridH),
                )
                val tilePad = 2.5f
                for (r in 0 until state.boardRows) {
                    for (c in 0 until state.boardCols) {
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

                // 2. Render each embedded fine-sand tank directly from its flat IntArray.
                for (tank in state.tanks) {
                    val key = "${tank.id}_${tank.grainWidth}x${tank.grainHeight}"
                    val (bmp, argb) = tankBitmaps.getOrPut(key) {
                        Bitmap.createBitmap(tank.grainWidth, tank.grainHeight, Bitmap.Config.ARGB_8888) to
                            IntArray(tank.grainWidth * tank.grainHeight)
                    }
                    renderIntArraySand(tank.grains, tank.grainWidth, tank.grainHeight, TANK_BG_ARGB, argb)
                    bmp.setPixels(argb, 0, tank.grainWidth, 0, 0, tank.grainWidth, tank.grainHeight)

                    val tl = layout.gridLeft + tank.gridCol * layout.cellSize
                    val tt = layout.gridTop + tank.gridRow * layout.cellSize
                    val tw = tank.gridColsSpan * layout.cellSize
                    val th = tank.gridRowsSpan * layout.cellSize

                    drawImage(
                        image = bmp.asImageBitmap(),
                        dstOffset = IntOffset(tl.toInt(), tt.toInt()),
                        dstSize = IntSize(tw.toInt().coerceAtLeast(1), th.toInt().coerceAtLeast(1)),
                        filterQuality = FilterQuality.None,
                    )
                    drawRect(
                        color = Color(0xFFB3B8F2),
                        topLeft = Offset(tl, tt),
                        size = Size(tw, th),
                        style = Stroke(width = 6f),
                    )
                }

                // 3. Render 3D-beveled hollow colored trays (dragged tray drawn last on top).
                val orderedTrays = state.trays.sortedBy { if (it.id == draggingTrayId) 1 else 0 }
                for (tray in orderedTrays) {
                    if (tray.isFull) continue
                    val isDragging = tray.id == draggingTrayId
                    val drawCol = if (isDragging) dragVisualCol else tray.col.toFloat()
                    val drawRow = if (isDragging) dragVisualRow else tray.row.toFloat()

                    val left = layout.gridLeft + drawCol * layout.cellSize + 3f
                    val top = layout.gridTop + drawRow * layout.cellSize + 3f
                    val tw = tray.widthCells * layout.cellSize - 6f
                    val th = tray.heightCells * layout.cellSize - 6f
                    val rimColor = ArtPalette.colorFor(tray.color)
                    val hiColor = ArtPalette.highlightForIndex(tray.color.value)
                    val rim = (layout.cellSize * 0.14f).coerceIn(8f, 16f)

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
                        color = Color.Black.copy(alpha = 0.50f),
                        topLeft = Offset(inLeft, inTop),
                        size = Size(inW, inH),
                        cornerRadius = CornerRadius(8f, 8f),
                    )

                    // Rising textured sand fill inside tray cavity.
                    val fillH = inH * tray.fillFraction
                    if (fillH > 1f) {
                        drawRoundRect(
                            color = rimColor,
                            topLeft = Offset(inLeft, inTop + inH - fillH),
                            size = Size(inW, fillH),
                            cornerRadius = CornerRadius(6f, 6f),
                        )
                        val dots = ((tray.fillFraction * 16).toInt()).coerceAtLeast(3)
                        for (d in 0 until dots) {
                            val dx = ((d * 37 + state.stepCount * 2) % 100) / 100f
                            val dy = ((d * 53) % 100) / 100f
                            drawRect(
                                color = hiColor.copy(alpha = 0.55f),
                                topLeft = Offset(
                                    inLeft + dx * (inW - 5f).coerceAtLeast(1f),
                                    inTop + inH - fillH + dy * (fillH - 4f).coerceAtLeast(1f),
                                ),
                                size = Size(4.5f, 4.5f),
                            )
                        }
                    }

                    if (isDragging) {
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(left, top),
                            size = Size(tw, th),
                            cornerRadius = CornerRadius(14f, 14f),
                            style = Stroke(width = 5f),
                        )
                    }

                    if (tray.isFrozen) {
                        drawRoundRect(
                            color = Color(0xFFB3E5FC).copy(alpha = 0.52f),
                            topLeft = Offset(left, top),
                            size = Size(tw, th),
                            cornerRadius = CornerRadius(14f, 14f),
                        )
                        drawRoundRect(
                            color = Color(0xFFE1F5FE),
                            topLeft = Offset(left + 2f, top + 2f),
                            size = Size(tw - 4f, th - 4f),
                            cornerRadius = CornerRadius(12f, 12f),
                            style = Stroke(width = 4f),
                        )
                        val cx = left + tw / 2f
                        val cy = top + th / 2f
                        drawCircle(
                            color = Color(0xFF0277BD).copy(alpha = 0.92f),
                            radius = (layout.cellSize * 0.30f).coerceIn(16f, 26f),
                            center = Offset(cx, cy),
                        )
                        val frostPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            textAlign = android.graphics.Paint.Align.CENTER
                            typeface = android.graphics.Typeface.DEFAULT_BOLD
                            color = android.graphics.Color.WHITE
                            textSize = (layout.cellSize * 0.30f).coerceIn(16f, 26f)
                        }
                        drawContext.canvas.nativeCanvas.drawText(
                            "❄${tray.freezeRemaining}",
                            cx,
                            cy + frostPaint.textSize * 0.35f,
                            frostPaint,
                        )
                    }

                    if (tray.axisLock != TrayAxisLock.FREE) {
                        val symbol = if (tray.axisLock == TrayAxisLock.HORIZONTAL) "↔" else "↕"
                        drawContext.canvas.nativeCanvas.drawText(
                            symbol,
                            left + tw / 2f,
                            top + th / 2f + 12f,
                            arrowPaint,
                        )
                    }

                    // Compact bottom-right % pill badge scaled to tray size.
                    val badgeW = minOf(68f, tw - 10f).coerceAtLeast(44f)
                    val badgeH = 30f
                    val bx = left + tw - badgeW - 5f
                    val by = top + th - badgeH - 5f
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.55f),
                        topLeft = Offset(bx, by),
                        size = Size(badgeW, badgeH),
                        cornerRadius = CornerRadius(9f, 9f),
                    )
                    drawContext.canvas.nativeCanvas.drawText(
                        "${(tray.fillFraction * 100).toInt()}%",
                        bx + badgeW / 2f,
                        by + badgeH * 0.76f,
                        pctPaint,
                    )

                    // Live pouring sand spray cascading into tray!
                    if (tray.pouringNow) {
                        for (p in 0 until 14) {
                            val px = inLeft + (((p * 29 + state.stepCount * 7) % 100) / 100f) * inW
                            val py = top - 6f + (((p * 19 + state.stepCount * 11) % 100) / 100f) * (th * 0.85f)
                            drawRect(
                                color = if (p % 2 == 0) rimColor else hiColor,
                                topLeft = Offset(px, py),
                                size = Size(7f, 7f),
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

private fun isCellFree(
    state: SandDropPuzzleState,
    movingId: String,
    col: Int,
    row: Int,
    w: Int,
    h: Int,
): Boolean {
    if (col < 0 || row < 0 || col + w > state.boardCols || row + h > state.boardRows) return false
    for (tank in state.tanks) {
        if (col < tank.gridCol + tank.gridColsSpan && col + w > tank.gridCol &&
            row < tank.gridRow + tank.gridRowsSpan && row + h > tank.gridRow
        ) {
            return false
        }
    }
    for (other in state.trays) {
        if (other.id == movingId || other.isFull) continue
        if (col < other.col + other.widthCells && col + w > other.col &&
            row < other.row + other.heightCells && row + h > other.row
        ) {
            return false
        }
    }
    return true
}

private data class UnifiedBoardLayout(
    val frameLeft: Float,
    val frameTop: Float,
    val frameW: Float,
    val frameH: Float,
    val gridLeft: Float,
    val gridTop: Float,
    val gridW: Float,
    val gridH: Float,
    val cellSize: Float,
)

private fun computeUnifiedBoardLayout(
    canvasW: Float,
    canvasH: Float,
    boardCols: Int,
    boardRows: Int,
): UnifiedBoardLayout {
    val framePad = 16f
    val maxCellW = (canvasW - framePad * 2f) / boardCols.toFloat()
    val maxCellH = (canvasH - framePad * 2f) / boardRows.toFloat()
    val cellSize = minOf(maxCellW, maxCellH).coerceAtLeast(16f)
    val gridW = cellSize * boardCols
    val gridH = cellSize * boardRows
    val frameW = gridW + framePad * 2f
    val frameH = gridH + framePad * 2f
    val frameLeft = (canvasW - frameW) / 2f
    val frameTop = (canvasH - frameH) / 2f
    return UnifiedBoardLayout(
        frameLeft = frameLeft,
        frameTop = frameTop,
        frameW = frameW,
        frameH = frameH,
        gridLeft = frameLeft + framePad,
        gridTop = frameTop + framePad,
        gridW = gridW,
        gridH = gridH,
        cellSize = cellSize,
    )
}

private const val TANK_BG_ARGB: Int = 0xFF4F4B7A.toInt()

private fun renderIntArraySand(
    grains: IntArray,
    w: Int,
    h: Int,
    bgArgb: Int,
    outArgb: IntArray,
) {
    for (row in 0 until h) {
        val rowOff = row * w
        for (col in 0 until w) {
            val idx = rowOff + col
            val c = grains[idx]
            outArgb[idx] = if (c == 0) {
                bgArgb
            } else {
                grainTint(ArtPalette.colorForIndex(c).toArgb(), row, col)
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
