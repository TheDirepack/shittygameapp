package com.thedirepack.shittygameapp.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.thedirepack.shittygameapp.R
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.game.CollectRunViewModel
import com.thedirepack.shittygameapp.modes.collectrun.CollectRunObjective
import kotlin.math.min

@Composable
fun CollectRunScreen(
    viewModel: CollectRunViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    val state = uiState.state
    val objective = state.objective

    var dragOrigin by remember { mutableStateOf<Offset?>(null) }
    var dragCurrent by remember { mutableStateOf<Offset?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            ModeTopBar(
                title = stringResource(R.string.mode_collect_run_title),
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
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (objective) {
                    CollectRunObjective.CollectAll -> {
                        Text(
                            text = stringResource(R.string.collect_picked, uiState.collectedCount, uiState.totalPickups),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    is CollectRunObjective.TimedScore -> {
                        Text(
                            text = stringResource(R.string.collect_score_target, state.score, objective.target),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        val remainingSec = ((objective.timeLimitTicks - state.tick).coerceAtLeast(0L) + 59L) / 60L
                        Text(
                            text = "${remainingSec}s",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.collect_size, uiState.growthLevel),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFEF6C00),
                )
            }

            LinearProgressIndicator(
                progress = {
                    when (objective) {
                        CollectRunObjective.CollectAll ->
                            if (uiState.totalPickups > 0) uiState.collectedCount.toFloat() / uiState.totalPickups else 0f
                        is CollectRunObjective.TimedScore ->
                            (state.score.toFloat() / objective.target.toFloat()).coerceIn(0f, 1f)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFB8C2C8)),
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(uiState.levelIndex, uiState.generatorId) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    dragOrigin = offset
                                    dragCurrent = offset
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val origin = dragOrigin ?: change.position
                                    dragCurrent = change.position
                                    viewModel.setVectorIntent(
                                        (change.position.x - origin.x).toDouble(),
                                        (change.position.y - origin.y).toDouble(),
                                    )
                                },
                                onDragEnd = {
                                    dragOrigin = null
                                    dragCurrent = null
                                    viewModel.setVectorIntent(0.0, 0.0)
                                },
                                onDragCancel = {
                                    dragOrigin = null
                                    dragCurrent = null
                                    viewModel.setVectorIntent(0.0, 0.0)
                                },
                            )
                        },
                ) {
                    val boardSize = min(size.width, size.height)
                    val offsetX = (size.width - boardSize) / 2f
                    val offsetY = (size.height - boardSize) / 2f
                    val cellW = boardSize / state.width.toFloat()
                    val cellH = boardSize / state.height.toFloat()

                    // Paved city-block surface.
                    drawRect(Color(0xFFCFD8DC), Offset(offsetX, offsetY), Size(boardSize, boardSize))
                    for (r in 1 until state.height) {
                        val y = offsetY + r * cellH
                        drawLine(Color(0xFF90A4AE).copy(alpha = 0.35f), Offset(offsetX, y), Offset(offsetX + boardSize, y), 1.5f)
                    }
                    for (c in 1 until state.width) {
                        val x = offsetX + c * cellW
                        drawLine(Color(0xFF90A4AE).copy(alpha = 0.35f), Offset(x, offsetY), Offset(x, offsetY + boardSize), 1.5f)
                    }

                    // Solid city walls / buildings.
                    state.walls.forEach { wall ->
                        drawRoundRect(
                            color = Color(0xFF455A64),
                            topLeft = Offset(offsetX + wall.x * cellW + 2f, offsetY + wall.y * cellH + 2f),
                            size = Size(cellW - 4f, cellH - 4f),
                            cornerRadius = CornerRadius(6f, 6f),
                        )
                        drawRoundRect(
                            color = Color(0xFF607D8B),
                            topLeft = Offset(offsetX + wall.x * cellW + 5f, offsetY + wall.y * cellH + 5f),
                            size = Size((cellW - 10f).coerceAtLeast(1f), (cellH - 10f).coerceAtLeast(1f)),
                            cornerRadius = CornerRadius(4f, 4f),
                        )
                    }

                    // Hole: black interior + glowing blue rim that visibly scales with growthLevel.
                    val holeCenter = Offset(
                        offsetX + state.player.x.toFloat() * cellW,
                        offsetY + state.player.y.toFloat() * cellH,
                    )
                    val visualHoleR = (uiState.absorbRadius.toFloat() * 0.68f) * cellW
                    drawCircle(Color(0xFF1E88E5), visualHoleR + 6f, holeCenter)
                    drawCircle(Color(0xFF0D141C), visualHoleR, holeCenter)

                    // Orange growth bar directly beneath the hole (like Hole.io).
                    val barW = cellW * 1.8f
                    val barH = 10f
                    val barLeft = holeCenter.x - barW / 2f
                    val barTop = holeCenter.y + visualHoleR + 12f
                    drawRoundRect(Color(0xFF263238), Offset(barLeft, barTop), Size(barW, barH), CornerRadius(5f, 5f))
                    drawRoundRect(Color(0xFFFFA726), Offset(barLeft, barTop), Size(barW * uiState.growthProgress, barH), CornerRadius(5f, 5f))

                    // Size-tiered swallowable props.
                    state.pickups.forEach { pickup ->
                        if (pickup.collected) return@forEach
                        val canEat = uiState.growthLevel >= pickup.requiredLevel
                        val center = Offset(offsetX + pickup.x.toFloat() * cellW, offsetY + pickup.y.toFloat() * cellH)
                        val baseColor = when (pickup.requiredLevel) {
                            1 -> Color(0xFF26A69A)
                            2 -> Color(0xFF42A5F5)
                            else -> Color(0xFFFFB300)
                        }
                        val fillColor = if (canEat) baseColor else baseColor.copy(alpha = 0.40f)
                        val r = when (pickup.requiredLevel) {
                            1 -> cellW * 0.24f
                            2 -> cellW * 0.34f
                            else -> cellW * 0.44f
                        }
                        if (pickup.requiredLevel == 1) {
                            drawCircle(fillColor, r, center)
                        } else {
                            drawRoundRect(
                                color = fillColor,
                                topLeft = Offset(center.x - r, center.y - r),
                                size = Size(r * 2f, r * 2f),
                                cornerRadius = CornerRadius(8f, 8f),
                            )
                        }
                        if (!canEat) {
                            drawCircle(Color(0xFF37474F), r * 0.4f, center, style = Stroke(2.5f))
                        }
                    }

                    // Floating virtual joystick (like Hole.io's white circle thumb).
                    val origin = dragOrigin
                    val current = dragCurrent
                    if (origin != null && current != null) {
                        val ringR = 72f
                        drawCircle(Color.White.copy(alpha = 0.25f), ringR, origin)
                        drawCircle(Color.White.copy(alpha = 0.75f), ringR, origin, style = Stroke(3f))
                        val dx = current.x - origin.x
                        val dy = current.y - origin.y
                        val dist = kotlin.math.hypot(dx, dy)
                        val clamped = if (dist > ringR) {
                            Offset(origin.x + (dx / dist) * ringR, origin.y + (dy / dist) * ringR)
                        } else {
                            current
                        }
                        drawCircle(Color(0xFFF5F5F5), 28f, clamped)
                        drawCircle(Color(0xFFB0BEC5), 28f, clamped, style = Stroke(3f))
                    }
                }

                if (state.outcome != Outcome.RUNNING) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(16.dp),
                    ) {
                        OutcomeBanner(
                            outcome = state.outcome,
                            onNextLevel = viewModel::nextLevel,
                            onRestart = viewModel::restartLevel,
                            lostText = if (objective is CollectRunObjective.TimedScore) {
                                stringResource(R.string.collect_lost_time)
                            } else {
                                null
                            },
                        )
                    }
                }
            }
        }
    }
}
