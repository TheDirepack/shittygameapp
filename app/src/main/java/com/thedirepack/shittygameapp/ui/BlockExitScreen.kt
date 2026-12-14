package com.thedirepack.shittygameapp.ui

import android.graphics.Paint
import android.graphics.Typeface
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.thedirepack.shittygameapp.R
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.game.BlockExitUiState
import com.thedirepack.shittygameapp.game.BlockExitViewModel
import com.thedirepack.shittygameapp.modes.blockexit.BlockExitPiece
import com.thedirepack.shittygameapp.modes.blockexit.Direction
import kotlin.math.abs

@Composable
fun BlockExitScreen(
    viewModel: BlockExitViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color(0xFF1A1F2C),
        topBar = {
            ModeTopBar(
                title = stringResource(R.string.mode_block_exit_title),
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
                    text = "Blocks left: ${uiState.state.requiredRemaining}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Text(
                    text = "${uiState.state.width}×${uiState.state.height}  •  ${uiState.state.exits.size} gates",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFFFFD54F),
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                BlockExitBoardCanvas(
                    uiState = uiState,
                    onSlide = viewModel::slide,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(
                            uiState.state.width.toFloat() / uiState.state.height.coerceAtLeast(1).toFloat(),
                        )
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF283044)),
                )
            }

            if (uiState.outcome == Outcome.WON) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF2E7D32))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "All Blocks Escaped!",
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
                        text = "Slide colored blocks out through matching gates",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFB0BEC5),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        onClick = viewModel::undo,
                        enabled = uiState.canUndo,
                    ) {
                        Text(stringResource(R.string.undo), color = Color.White)
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun BlockExitBoardCanvas(
    uiState: BlockExitUiState,
    onSlide: (String, Direction, Int) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val latestState by rememberUpdatedState(uiState.state)
    var activePieceId by remember { mutableStateOf<String?>(null) }
    val frostTextPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
            color = android.graphics.Color.WHITE
        }
    }

    Canvas(
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val st = latestState
                val wallPad = minOf(size.width, size.height) * 0.08f
                val boardW = size.width - wallPad * 2f
                val boardH = size.height - wallPad * 2f
                val cellW = boardW / st.width.coerceAtLeast(1)
                val cellH = boardH / st.height.coerceAtLeast(1)

                val col = ((down.position.x - wallPad) / cellW).toInt()
                val row = ((down.position.y - wallPad) / cellH).toInt()
                val hitPiece = st.pieces.firstOrNull { piece ->
                    piece.cells.any { it.row == row && it.column == col }
                } ?: return@awaitEachGesture

                activePieceId = hitPiece.id
                var anchor = down.position

                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break
                        if (!change.pressed) break
                        change.consume()

                        val dx = change.position.x - anchor.x
                        val dy = change.position.y - anchor.y
                        val thresholdX = cellW * 0.58f
                        val thresholdY = cellH * 0.58f

                        if (abs(dx) >= abs(dy) && abs(dx) >= thresholdX) {
                            val dir = if (dx > 0f) Direction.RIGHT else Direction.LEFT
                            if (onSlide(hitPiece.id, dir, 1)) {
                                anchor = Offset(anchor.x + if (dx > 0f) cellW else -cellW, anchor.y)
                                if (latestState.pieces.none { it.id == hitPiece.id }) break
                            }
                        } else if (abs(dy) > abs(dx) && abs(dy) >= thresholdY) {
                            val dir = if (dy > 0f) Direction.DOWN else Direction.UP
                            if (onSlide(hitPiece.id, dir, 1)) {
                                anchor = Offset(anchor.x, anchor.y + if (dy > 0f) cellH else -cellH)
                                if (latestState.pieces.none { it.id == hitPiece.id }) break
                            }
                        }
                    }
                } finally {
                    activePieceId = null
                }
            }
        },
    ) {
        val st = uiState.state
        val wallPad = minOf(size.width, size.height) * 0.08f
        val boardW = size.width - wallPad * 2f
        val boardH = size.height - wallPad * 2f
        val cellW = boardW / st.width.coerceAtLeast(1)
        val cellH = boardH / st.height.coerceAtLeast(1)
        val cellMin = minOf(cellW, cellH)

        // Outer frame
        drawRect(Color(0xFF1E2433))
        // Inner board floor
        drawRoundRect(
            color = Color(0xFF313B52),
            topLeft = Offset(wallPad, wallPad),
            size = Size(boardW, boardH),
            cornerRadius = CornerRadius(12f, 12f),
        )

        // Subtle grid slots
        for (r in 0 until st.height) {
            for (c in 0 until st.width) {
                drawRoundRect(
                    color = Color(0xFF273045),
                    topLeft = Offset(wallPad + c * cellW + 3f, wallPad + r * cellH + 3f),
                    size = Size(cellW - 6f, cellH - 6f),
                    cornerRadius = CornerRadius(cellMin * 0.12f, cellMin * 0.12f),
                )
            }
        }

        // Colored perimeter gates (Exits)
        val gateThickness = wallPad * 0.72f
        for (exit in st.exits) {
            val gateColor = ArtPalette.colorFor(exit.color)
            val (tl, sz) = when (exit.side) {
                Direction.UP -> Offset(wallPad + exit.index * cellW + 4f, wallPad - gateThickness) to
                    Size(cellW - 8f, gateThickness)
                Direction.DOWN -> Offset(wallPad + exit.index * cellW + 4f, wallPad + boardH) to
                    Size(cellW - 8f, gateThickness)
                Direction.LEFT -> Offset(wallPad - gateThickness, wallPad + exit.index * cellH + 4f) to
                    Size(gateThickness, cellH - 8f)
                Direction.RIGHT -> Offset(wallPad + boardW, wallPad + exit.index * cellH + 4f) to
                    Size(gateThickness, cellH - 8f)
            }
            drawRoundRect(
                color = gateColor,
                topLeft = tl,
                size = sz,
                cornerRadius = CornerRadius(8f, 8f),
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.55f),
                topLeft = tl + Offset(2f, 2f),
                size = Size((sz.width - 4f).coerceAtLeast(2f), (sz.height - 4f).coerceAtLeast(2f)),
                cornerRadius = CornerRadius(6f, 6f),
                style = Stroke(width = 2f),
            )
        }

        // Draw pieces
        for (piece in st.pieces) {
            val isBlocker = !piece.required || piece.color == BlockExitPiece.BLOCKER_COLOR
            val baseColor = if (isBlocker) Color(0xFF546E7A) else ArtPalette.colorFor(piece.color)
            val isSelected = piece.id == activePieceId

            // Draw connected cell tiles for arbitrary polyomino shapes
            for (cell in piece.cells) {
                val left = wallPad + cell.column * cellW + 4f
                val top = wallPad + cell.row * cellH + 4f
                val w = cellW - 8f
                val h = cellH - 8f
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.28f),
                    topLeft = Offset(left, top + 4f),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(cellMin * 0.18f, cellMin * 0.18f),
                )
                drawRoundRect(
                    color = baseColor,
                    topLeft = Offset(left, top),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(cellMin * 0.18f, cellMin * 0.18f),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = if (isSelected) 0.7f else 0.28f),
                    topLeft = Offset(left + 2f, top + 2f),
                    size = Size(w - 4f, h - 4f),
                    cornerRadius = CornerRadius(cellMin * 0.15f, cellMin * 0.15f),
                    style = Stroke(width = if (isSelected) 3.5f else 2f),
                )
                if (isBlocker) {
                    // Rivet dot in center for blocker tiles
                    drawCircle(
                        color = Color(0xFF263238),
                        radius = cellMin * 0.10f,
                        center = Offset(left + w / 2f, top + h / 2f),
                    )
                }
            }

            // Fill inner joints between adjacent cells of the same piece so multi-cell blocks look unified
            val cellSet = piece.cells.toSet()
            for (cell in piece.cells) {
                val cx = wallPad + cell.column * cellW
                val cy = wallPad + cell.row * cellH
                if (cell.copy(column = cell.column + 1) in cellSet) {
                    drawRect(
                        color = baseColor,
                        topLeft = Offset(cx + cellW - 10f, cy + 6f),
                        size = Size(20f, cellH - 12f),
                    )
                }
                if (cell.copy(row = cell.row + 1) in cellSet) {
                    drawRect(
                        color = baseColor,
                        topLeft = Offset(cx + 6f, cy + cellH - 10f),
                        size = Size(cellW - 12f, 20f),
                    )
                }
            }

            // Icy frost shell + countdown badge for frozen blocks
            if (piece.isFrozen) {
                for (cell in piece.cells) {
                    val left = wallPad + cell.column * cellW + 4f
                    val top = wallPad + cell.row * cellH + 4f
                    val w = cellW - 8f
                    val h = cellH - 8f
                    drawRoundRect(
                        color = Color(0xFFB3E5FC).copy(alpha = 0.48f),
                        topLeft = Offset(left, top),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(cellMin * 0.18f, cellMin * 0.18f),
                    )
                    drawRoundRect(
                        color = Color(0xFFE1F5FE),
                        topLeft = Offset(left + 2f, top + 2f),
                        size = Size(w - 4f, h - 4f),
                        cornerRadius = CornerRadius(cellMin * 0.15f, cellMin * 0.15f),
                        style = Stroke(width = 3.5f),
                    )
                }
                val avgX = piece.cells.map { wallPad + (it.column + 0.5f) * cellW }.average().toFloat()
                val avgY = piece.cells.map { wallPad + (it.row + 0.5f) * cellH }.average().toFloat()
                drawCircle(
                    color = Color(0xFF0277BD).copy(alpha = 0.90f),
                    radius = cellMin * 0.30f,
                    center = Offset(avgX, avgY),
                )
                frostTextPaint.textSize = cellMin * 0.30f
                drawContext.canvas.nativeCanvas.drawText(
                    "❄${piece.freezeRemaining}",
                    avgX,
                    avgY + frostTextPaint.textSize * 0.35f,
                    frostTextPaint,
                )
            }
        }
    }
}
