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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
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
import com.thedirepack.shittygameapp.game.ParkingLoopUiState
import com.thedirepack.shittygameapp.game.ParkingLoopViewModel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun ParkingLoopScreen(
    viewModel: ParkingLoopViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color(0xFF151C28),
        topBar = {
            ModeTopBar(
                title = stringResource(R.string.mode_parking_loop_title),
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
                    text = "Deliveries left: ${uiState.totalDemandRemaining}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Text(
                    text = "Queue: ${uiState.state.sourceQueue.size}",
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
                ParkingLoopRingCanvas(
                    uiState = uiState,
                    onTapEntrance = { slot -> viewModel.dispatchHead(slot) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF1D2636)),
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
                        text = "All Cars Delivered!",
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF232F42))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Next:",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFB0BEC5),
                        )
                        uiState.state.sourceQueue.take(5).forEachIndexed { idx, car ->
                            val carColor = ArtPalette.colorFor(ColorId((car.color % 12) + 1))
                            Box(
                                modifier = Modifier
                                    .size(if (idx == 0) 32.dp else 22.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(carColor),
                            )
                        }
                    }
                    Button(
                        onClick = { viewModel.dispatchHead() },
                        enabled = uiState.canDispatch,
                    ) {
                        Text("Dispatch")
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun ParkingLoopRingCanvas(
    uiState: ParkingLoopUiState,
    onTapEntrance: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestState by rememberUpdatedState(uiState.state)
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
                for (slot in st.entrances) {
                    val angle = -PI / 2.0 + (2.0 * PI * slot) / st.slotCount
                    val sx = cx + (ringRadius * cos(angle)).toFloat()
                    val sy = cy + (ringRadius * sin(angle)).toFloat()
                    if (hypot((tap.x - sx).toDouble(), (tap.y - sy).toDouble()) <= 54.0) {
                        onTapEntrance(slot)
                        return@detectTapGestures
                    }
                }
                onTapEntrance(-1)
            }
        },
    ) {
        val st = uiState.state
        val cx = size.width / 2f
        val cy = size.height / 2f
        val ringRadius = minOf(size.width, size.height) * 0.31f
        val portRadius = minOf(size.width, size.height) * 0.44f
        val slotRadius = minOf(size.width, size.height) * 0.048f

        // Asphalt loop road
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

        // Draw delivery ports on the outer perimeter
        badgePaint.textSize = slotRadius * 0.95f
        for (port in st.ports) {
            val angle = -PI / 2.0 + (2.0 * PI * port.slot) / st.slotCount
            val px = cx + (portRadius * cos(angle)).toFloat()
            val py = cy + (portRadius * sin(angle)).toFloat()
            val portColor = ArtPalette.colorFor(ColorId((port.color % 12) + 1))
            val alpha = if (port.remainingDemand > 0) 1f else 0.30f

            drawRoundRect(
                color = portColor.copy(alpha = alpha),
                topLeft = Offset(px - slotRadius * 1.15f, py - slotRadius * 1.15f),
                size = Size(slotRadius * 2.3f, slotRadius * 2.3f),
                cornerRadius = CornerRadius(12f, 12f),
            )
            drawRoundRect(
                color = Color.White.copy(alpha = if (port.remainingDemand > 0) 0.7f else 0.2f),
                topLeft = Offset(px - slotRadius * 1.15f, py - slotRadius * 1.15f),
                size = Size(slotRadius * 2.3f, slotRadius * 2.3f),
                cornerRadius = CornerRadius(12f, 12f),
                style = Stroke(width = 2.5f),
            )
            drawContext.canvas.nativeCanvas.drawText(
                port.remainingDemand.toString(),
                px,
                py + badgePaint.textSize * 0.35f,
                badgePaint,
            )
        }

        // Draw ring slots & circulating cars
        for (slot in 0 until st.slotCount) {
            val angle = -PI / 2.0 + (2.0 * PI * slot) / st.slotCount
            val sx = cx + (ringRadius * cos(angle)).toFloat()
            val sy = cy + (ringRadius * sin(angle)).toFloat()
            val isEntrance = st.isEntrance(slot)

            drawCircle(
                color = if (isEntrance) Color(0xFF4CAF50).copy(alpha = 0.38f) else Color(0xFF1F2736),
                radius = slotRadius * 0.92f,
                center = Offset(sx, sy),
            )
            if (isEntrance) {
                drawCircle(
                    color = Color(0xFF81C784),
                    radius = slotRadius * 0.95f,
                    center = Offset(sx, sy),
                    style = Stroke(width = 2.5f),
                )
            }

            val car = st.occupantAt(slot) ?: continue
            val carColor = ArtPalette.colorFor(ColorId((car.color % 12) + 1))
            drawCircle(
                color = Color.Black.copy(alpha = 0.35f),
                radius = slotRadius * 0.85f,
                center = Offset(sx, sy + 3f),
            )
            drawCircle(
                color = carColor,
                radius = slotRadius * 0.82f,
                center = Offset(sx, sy),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.65f),
                radius = slotRadius * 0.26f,
                center = Offset(sx - slotRadius * 0.22f, sy - slotRadius * 0.22f),
            )
        }
    }
}
