package com.thedirepack.shittygameapp.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.game.CargoSortViewModel
import com.thedirepack.shittygameapp.modes.cargosort.CargoSortState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun CargoSortScreen(
    viewModel: CargoSortViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    val state = uiState.state
    val running = uiState.outcome == Outcome.RUNNING

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color(0xFF151C28),
        topBar = {
            ModeTopBar(
                title = stringResource(R.string.mode_cargo_sort_title),
                levelIndex = uiState.levelIndex,
                difficultyTier = uiState.difficultyTier,
                onBack = onBack,
                onRestart = viewModel::restartLevel,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.cargo_sort_demand, uiState.demandLeft),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Text(
                    text = stringResource(R.string.cargo_sort_queued, uiState.queuedBoxes),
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
                CargoSortLoopCanvas(
                    state = state,
                    onTapSource = viewModel::release,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF1D2636)),
                )
            }

            // One Release control per source: front color chip plus the queue size.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                state.sources.forEach { source ->
                    Button(
                        onClick = { viewModel.release(source.id) },
                        enabled = running && source.queue.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val front = source.queue.firstOrNull()
                            if (front != null) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(boxColor(front)),
                                )
                            }
                            Text(text = "${stringResource(R.string.cargo_sort_release)} (${source.queue.size})")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = viewModel::stepOnce,
                    enabled = running,
                ) {
                    Text(stringResource(R.string.step_now), color = Color.White)
                }
                OutlinedButton(
                    onClick = viewModel::toggleAutoRun,
                    enabled = running,
                ) {
                    Text(
                        text = if (uiState.autoRun) stringResource(R.string.auto_on) else stringResource(R.string.auto_off),
                        color = Color.White,
                    )
                }
            }

            OutcomeBanner(
                outcome = uiState.outcome,
                onNextLevel = viewModel::nextLevel,
                onRestart = viewModel::restartLevel,
            )

            Text(
                text = stringResource(R.string.cargo_sort_hint),
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFB0BEC5),
            )
        }
    }
}

/**
 * Circular conveyor: one cell per loop slot (dark when empty, box color when occupied),
 * green loading pads at source entrances with queue badges outside the ring, and colored
 * receiver pads at their slots carrying the remaining demand as a badge. Tapping near a
 * source entrance releases its next batch through the same dispatch path as the buttons.
 */
@Composable
private fun CargoSortLoopCanvas(
    state: CargoSortState,
    onTapSource: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestState by rememberUpdatedState(state)
    val badgePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
            color = android.graphics.Color.WHITE
        }
    }

    Canvas(
        modifier = modifier.pointerInput(Unit) {
            detectTapGestures { tap ->
                val st = latestState
                val cx = size.width / 2f
                val cy = size.height / 2f
                val ringRadius = minOf(size.width, size.height) * 0.31f
                for (source in st.sources) {
                    val angle = -PI / 2.0 + (2.0 * PI * source.entranceSlot) / st.loopSize
                    val sx = cx + (ringRadius * cos(angle)).toFloat()
                    val sy = cy + (ringRadius * sin(angle)).toFloat()
                    if (hypot((tap.x - sx).toDouble(), (tap.y - sy).toDouble()) <= 54.0) {
                        onTapSource(source.id)
                        return@detectTapGestures
                    }
                }
            }
        },
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val minSide = minOf(size.width, size.height)
        val ringRadius = minSide * 0.31f
        val badgeRadius = minSide * 0.44f
        val slotRadius = minSide * 0.048f

        // Conveyor ring.
        drawCircle(
            color = Color(0xFF2D384B),
            radius = ringRadius,
            center = Offset(cx, cy),
            style = Stroke(width = slotRadius * 2.5f),
        )
        drawCircle(
            color = Color(0xFF45546E),
            radius = ringRadius,
            center = Offset(cx, cy),
            style = Stroke(width = 3f),
        )

        val entranceSlots = state.sources.mapTo(HashSet()) { it.entranceSlot }

        // Slot cells: dark when empty, green loading tint at source entrances.
        for (slot in 0 until state.loopSize) {
            val angle = -PI / 2.0 + (2.0 * PI * slot) / state.loopSize
            val sx = cx + (ringRadius * cos(angle)).toFloat()
            val sy = cy + (ringRadius * sin(angle)).toFloat()
            val isEntrance = slot in entranceSlots
            drawCircle(
                color = if (isEntrance) Color(0xFF4CAF50).copy(alpha = 0.38f) else Color(0xFF1F2736),
                radius = slotRadius * 1.02f,
                center = Offset(sx, sy),
            )
            if (isEntrance) {
                drawCircle(
                    color = Color(0xFF81C784),
                    radius = slotRadius * 1.05f,
                    center = Offset(sx, sy),
                    style = Stroke(width = 2.5f),
                )
            }
        }

        // Receiver pads on their slots, tinted with the receiver color.
        for (receiver in state.receivers) {
            val angle = -PI / 2.0 + (2.0 * PI * receiver.slot) / state.loopSize
            val px = cx + (ringRadius * cos(angle)).toFloat()
            val py = cy + (ringRadius * sin(angle)).toFloat()
            val remaining = receiver.demand - receiver.delivered
            val padColor = boxColor(receiver.color)
            val alpha = if (remaining > 0) 0.5f else 0.18f
            drawRoundRect(
                color = padColor.copy(alpha = alpha),
                topLeft = Offset(px - slotRadius * 1.30f, py - slotRadius * 1.30f),
                size = Size(slotRadius * 2.6f, slotRadius * 2.6f),
                cornerRadius = CornerRadius(10f, 10f),
            )
            drawRoundRect(
                color = Color.White.copy(alpha = if (remaining > 0) 0.65f else 0.2f),
                topLeft = Offset(px - slotRadius * 1.30f, py - slotRadius * 1.30f),
                size = Size(slotRadius * 2.6f, slotRadius * 2.6f),
                cornerRadius = CornerRadius(10f, 10f),
                style = Stroke(width = 2.5f),
            )
        }

        // Circulating boxes on top of the pads.
        for (slot in 0 until state.loopSize) {
            val box = state.loop[slot] ?: continue
            val angle = -PI / 2.0 + (2.0 * PI * slot) / state.loopSize
            val sx = cx + (ringRadius * cos(angle)).toFloat()
            val sy = cy + (ringRadius * sin(angle)).toFloat()
            drawCircle(
                color = boxColor(box.color),
                radius = slotRadius * 0.78f,
                center = Offset(sx, sy),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.65f),
                radius = slotRadius * 0.24f,
                center = Offset(sx - slotRadius * 0.20f, sy - slotRadius * 0.20f),
            )
        }

        // Remaining demand badges, drawn last so a box parked on a pad never hides them.
        badgePaint.textSize = slotRadius * 0.95f
        for (receiver in state.receivers) {
            val angle = -PI / 2.0 + (2.0 * PI * receiver.slot) / state.loopSize
            val px = cx + (ringRadius * cos(angle)).toFloat()
            val py = cy + (ringRadius * sin(angle)).toFloat()
            drawContext.canvas.nativeCanvas.drawText(
                (receiver.demand - receiver.delivered).toString(),
                px,
                py + badgePaint.textSize * 0.35f,
                badgePaint,
            )
        }

        // Source queue badges outside the ring at each entrance, with the front color dot.
        for (source in state.sources) {
            val angle = -PI / 2.0 + (2.0 * PI * source.entranceSlot) / state.loopSize
            val bx = cx + (badgeRadius * cos(angle)).toFloat()
            val by = cy + (badgeRadius * sin(angle)).toFloat()
            val padSize = slotRadius * 2.2f
            drawRoundRect(
                color = Color(0xFF2E7D32),
                topLeft = Offset(bx - padSize / 2f, by - padSize / 2f),
                size = Size(padSize, padSize),
                cornerRadius = CornerRadius(10f, 10f),
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.45f),
                topLeft = Offset(bx - padSize / 2f, by - padSize / 2f),
                size = Size(padSize, padSize),
                cornerRadius = CornerRadius(10f, 10f),
                style = Stroke(width = 2f),
            )
            drawContext.canvas.nativeCanvas.drawText(
                source.queue.size.toString(),
                bx,
                by + badgePaint.textSize * 0.35f,
                badgePaint,
            )
            val front = source.queue.firstOrNull()
            if (front != null) {
                drawCircle(
                    color = boxColor(front),
                    radius = slotRadius * 0.42f,
                    center = Offset(bx + padSize * 0.42f, by - padSize * 0.42f),
                )
                drawCircle(
                    color = Color.Black.copy(alpha = 0.4f),
                    radius = slotRadius * 0.42f,
                    center = Offset(bx + padSize * 0.42f, by - padSize * 0.42f),
                    style = Stroke(width = 1.5f),
                )
            }
        }
    }
}

/** Maps a rules-layer color index (1-based) to the shared art palette. */
private fun boxColor(color: Int): Color = ArtPalette.colorFor(ColorId((color % 12) + 1))