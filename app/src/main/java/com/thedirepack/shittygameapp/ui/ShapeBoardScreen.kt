package com.thedirepack.shittygameapp.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.thedirepack.shittygameapp.R
import com.thedirepack.shittygameapp.core.GridPosition
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.game.ShapeBoardUiState
import com.thedirepack.shittygameapp.game.ShapeBoardViewModel
import com.thedirepack.shittygameapp.modes.shapeboard.ShapeCatalog
import com.thedirepack.shittygameapp.modes.shapeboard.ShapeOffer

@Composable
fun ShapeBoardScreen(
    viewModel: ShapeBoardViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color(0xFF1A1714),
        topBar = {
            ModeTopBar(
                title = stringResource(R.string.mode_shape_board_title),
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
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Score: ${uiState.state.score}  •  Best: ${uiState.bestScore}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFFF8E1),
                    )
                    Text(
                        text = "Lines cleared: ${uiState.state.linesCleared}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD7CCC8),
                    )
                }
                FilledTonalButton(onClick = viewModel::rotateSelected) {
                    Text("Rotate")
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                ShapeBoardGridCanvas(
                    uiState = uiState,
                    onPlace = viewModel::placeAt,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF2B241E)),
                )
            }

            if (uiState.outcome != Outcome.RUNNING) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (uiState.outcome == Outcome.WON) Color(0xFF2E7D32) else Color(0xFF8E2424))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (uiState.outcome == Outcome.WON) "Target Cleared!" else "No Fits Left",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Button(onClick = viewModel::restartRun) {
                        Text(stringResource(R.string.restart))
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    uiState.state.offers.forEach { offer ->
                        val isSelected = offer.id == uiState.selectedOfferId
                        ShapeOfferCard(
                            offer = offer,
                            rotation = if (isSelected) uiState.rotation else 0,
                            selected = isSelected,
                            onClick = { viewModel.selectOffer(offer.id) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun ShapeBoardGridCanvas(
    uiState: ShapeBoardUiState,
    onPlace: (Int, Int) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val latestUi by rememberUpdatedState(uiState)
    var hoverCell by remember { mutableStateOf<GridPosition?>(null) }

    Canvas(
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val gridSize = latestUi.state.grid.size
                val cellSize = size.width.toFloat() / gridSize.coerceAtLeast(1)

                fun posToCell(offset: Offset): GridPosition? {
                    val col = (offset.x / cellSize).toInt()
                    val row = (offset.y / cellSize).toInt()
                    if (row !in 0 until gridSize || col !in 0 until gridSize) return null
                    return GridPosition(row, col)
                }

                hoverCell = posToCell(down.position)
                var lastPos = down.position
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull() ?: break
                    if (!change.pressed) {
                        change.consume()
                        break
                    }
                    change.consume()
                    lastPos = change.position
                    hoverCell = posToCell(lastPos)
                }

                val target = posToCell(lastPos)
                if (target != null) {
                    onPlace(target.row, target.column)
                }
                hoverCell = null
            }
        },
    ) {
        val gridSize = uiState.state.grid.size
        val cellW = size.width / gridSize.coerceAtLeast(1)
        val cellH = size.height / gridSize.coerceAtLeast(1)
        val occupied = uiState.state.grid.occupied

        // Draw 9x9 grid with subtle 3x3 alternating shading
        for (r in 0 until gridSize) {
            for (c in 0 until gridSize) {
                val boxShade = ((r / 3) + (c / 3)) % 2 == 0
                val bg = if (boxShade) Color(0xFF3A3128) else Color(0xFF2E2620)
                val tl = Offset(c * cellW + 2f, r * cellH + 2f)
                val sz = Size(cellW - 4f, cellH - 4f)
                drawRoundRect(
                    color = bg,
                    topLeft = tl,
                    size = sz,
                    cornerRadius = CornerRadius(6f, 6f),
                )
                if (GridPosition(r, c) in occupied) {
                    drawRoundRect(
                        color = Color(0xFFD49B54),
                        topLeft = tl + Offset(1f, 1f),
                        size = Size(sz.width - 2f, sz.height - 2f),
                        cornerRadius = CornerRadius(7f, 7f),
                    )
                    drawRoundRect(
                        color = Color(0xFFFFE0B2).copy(alpha = 0.45f),
                        topLeft = tl + Offset(3f, 3f),
                        size = Size(sz.width - 6f, sz.height - 6f),
                        cornerRadius = CornerRadius(5f, 5f),
                        style = Stroke(width = 2f),
                    )
                }
            }
        }

        // Draw live ghost placement preview
        val anchor = hoverCell
        val offer = uiState.state.offers.firstOrNull { it.id == uiState.selectedOfferId }
        if (anchor != null && offer != null) {
            val valid = uiState.canPlaceAt(anchor.row, anchor.column)
            val ghostColor = if (valid) Color(0xFF66BB6A).copy(alpha = 0.62f) else Color(0xFFEF5350).copy(alpha = 0.50f)
            val cells = ShapeCatalog.transformed(offer.shapeId, uiState.rotation)
            for (offset in cells) {
                val r = anchor.row + offset.row
                val c = anchor.column + offset.column
                if (r in 0 until gridSize && c in 0 until gridSize) {
                    drawRoundRect(
                        color = ghostColor,
                        topLeft = Offset(c * cellW + 3f, r * cellH + 3f),
                        size = Size(cellW - 6f, cellH - 6f),
                        cornerRadius = CornerRadius(7f, 7f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ShapeOfferCard(
    offer: ShapeOffer,
    rotation: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cells = remember(offer.shapeId, rotation) { ShapeCatalog.transformed(offer.shapeId, rotation) }
    val borderColor = if (selected) Color(0xFFFFCA28) else Color(0xFF4E4035)
    Box(
        modifier = modifier
            .height(84.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) Color(0xFF3E3328) else Color(0xFF28211B))
            .border(width = if (selected) 2.5.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(64.dp)) {
            val rows = (cells.maxOfOrNull { it.row } ?: 0) + 1
            val cols = (cells.maxOfOrNull { it.column } ?: 0) + 1
            val span = maxOf(rows, cols).coerceAtLeast(1)
            val cell = minOf(size.width, size.height) / span.toFloat()
            val startX = (size.width - cols * cell) / 2f
            val startY = (size.height - rows * cell) / 2f
            for (pos in cells) {
                drawRoundRect(
                    color = if (selected) Color(0xFFFFCA28) else Color(0xFFD49B54),
                    topLeft = Offset(startX + pos.column * cell + 2f, startY + pos.row * cell + 2f),
                    size = Size(cell - 4f, cell - 4f),
                    cornerRadius = CornerRadius(5f, 5f),
                )
            }
        }
    }
}
