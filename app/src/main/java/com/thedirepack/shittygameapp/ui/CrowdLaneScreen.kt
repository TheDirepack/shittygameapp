package com.thedirepack.shittygameapp.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thedirepack.shittygameapp.R
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.game.CrowdLaneViewModel
import com.thedirepack.shittygameapp.modes.gatebattle.CrowdArenaMechanic
import com.thedirepack.shittygameapp.modes.gatebattle.GateOperation

@Composable
fun CrowdLaneScreen(
    viewModel: CrowdLaneViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    val state = uiState.state
    val cfg = state.config
    val textMeasurer = rememberTextMeasurer()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            ModeTopBar(
                title = stringResource(R.string.mode_crowd_lanes_title),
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
                Text(
                    text = stringResource(R.string.crowd_target_hp, state.targetHealth, cfg.targetHealth),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFC62828),
                )
                Text(
                    text = stringResource(R.string.crowd_ammo, state.ammunition),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFF3D59B)),
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(uiState.levelIndex) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                down.consume()
                                viewModel.aimNormalized((down.position.x / size.width).toDouble())
                                viewModel.setFiring(true)
                                do {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull()
                                    if (change != null && change.pressed) {
                                        change.consume()
                                        viewModel.aimNormalized((change.position.x / size.width).toDouble())
                                    }
                                } while (event.changes.any { it.pressed })
                                viewModel.setFiring(false)
                            }
                        },
                ) {
                    val w = size.width
                    val h = size.height

                    // Side grass/sand borders.
                    drawRect(Color(0xFF81C784), Offset.Zero, Size(w * 0.04f, h))
                    drawRect(Color(0xFF81C784), Offset(w * 0.96f, 0f), Size(w * 0.04f, h))

                    // Enemy Tower at top center.
                    val towerW = w * 0.28f
                    val towerH = h * 0.09f
                    val towerLeft = (w - towerW) / 2f
                    val towerTop = h * cfg.towerY.toFloat() - towerH / 2f
                    drawRoundRect(Color(0xFFD32F2F), Offset(towerLeft, towerTop), Size(towerW, towerH), CornerRadius(14f, 14f))
                    drawRoundRect(Color(0xFF8E0000), Offset(towerLeft, towerTop), Size(towerW, towerH), CornerRadius(14f, 14f), style = Stroke(4f))
                    val hpLayout = textMeasurer.measure(
                        text = "${state.targetHealth}",
                        style = TextStyle(color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold),
                    )
                    drawText(
                        hpLayout,
                        topLeft = Offset(
                            towerLeft + (towerW - hpLayout.size.width) / 2f,
                            towerTop + (towerH - hpLayout.size.height) / 2f,
                        ),
                    )

                    // Physical Barrier bar that slides upward once breached.
                    val barW = w * 0.78f
                    val barH = h * 0.042f
                    val barLeft = (w - barW) / 2f
                    val barTop = h * state.barrierY.toFloat() - barH / 2f
                    val barFill = if (cfg.barrierThreshold > 0) {
                        (state.barrierProgress.toFloat() / cfg.barrierThreshold.toFloat()).coerceIn(0f, 1f)
                    } else {
                        1f
                    }
                    drawRoundRect(Color(0xFF37474F), Offset(barLeft, barTop), Size(barW, barH), CornerRadius(10f, 10f))
                    drawRoundRect(
                        color = if (state.barrierOpen) Color(0xFF66BB6A) else Color(0xFF42A5F5),
                        topLeft = Offset(barLeft, barTop),
                        size = Size(barW * barFill, barH),
                        cornerRadius = CornerRadius(10f, 10f),
                    )
                    val barLabel = if (state.barrierOpen) "PUSH!" else "${state.barrierProgress}/${cfg.barrierThreshold}"
                    val barText = textMeasurer.measure(
                        text = barLabel,
                        style = TextStyle(color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    )
                    drawText(
                        barText,
                        topLeft = Offset(
                            barLeft + (barW - barText.size.width) / 2f,
                            barTop + (barH - barText.size.height) / 2f,
                        ),
                    )

                    // Central divider wall.
                    cfg.dividers.forEach { d ->
                        val dx = w * d.x.toFloat()
                        drawRoundRect(
                            color = Color(0xFF8D6E63),
                            topLeft = Offset(dx - 10f, h * d.minY.toFloat()),
                            size = Size(20f, h * (d.maxY - d.minY).toFloat()),
                            cornerRadius = CornerRadius(8f, 8f),
                        )
                    }

                    // Physical arithmetic gates.
                    cfg.gates.forEach { g ->
                        val gx = w * g.minX.toFloat()
                        val gw = w * (g.maxX - g.minX).toFloat()
                        val gh = h * 0.052f
                        val gy = h * g.y.toFloat() - gh / 2f
                        val (label, bg) = when (val op = g.operation) {
                            is GateOperation.Multiply -> "×${op.factor}" to Color(0xFF1976D2)
                            is GateOperation.Add -> if (op.delta >= 0) "+${op.delta}" to Color(0xFF00897B) else "${op.delta}" to Color(0xFFC62828)
                            is GateOperation.Divide -> "÷${op.divisor}" to Color(0xFFC62828)
                        }
                        drawRoundRect(bg.copy(alpha = 0.88f), Offset(gx, gy), Size(gw, gh), CornerRadius(10f, 10f))
                        drawRoundRect(Color.White.copy(alpha = 0.85f), Offset(gx, gy), Size(gw, gh), CornerRadius(10f, 10f), style = Stroke(3f))
                        val gateText = textMeasurer.measure(
                            text = label,
                            style = TextStyle(color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold),
                        )
                        drawText(
                            gateText,
                            topLeft = Offset(
                                gx + (gw - gateText.size.width) / 2f,
                                gy + (gh - gateText.size.height) / 2f,
                            ),
                        )
                    }

                    // Live moving crowd runner units.
                    state.units.forEach { unit ->
                        val ux = w * unit.x.toFloat()
                        val uy = h * unit.y.toFloat()
                        drawCircle(Color(0xFF0D47A1), 10.5f, Offset(ux, uy + 2f))
                        drawCircle(Color(0xFF29B6F6), 9f, Offset(ux, uy))
                    }

                    // Cannon horizontal rail + movable blue cannon at bottom.
                    val railY = h * CrowdArenaMechanic.CANNON_Y.toFloat()
                    drawLine(Color(0xFFCFD8DC), Offset(w * 0.08f, railY), Offset(w * 0.92f, railY), strokeWidth = 10f)
                    val cx = w * state.cannonX.toFloat()
                    // Wheels
                    drawRoundRect(Color(0xFF263238), Offset(cx - 42f, railY - 22f), Size(16f, 44f), CornerRadius(6f, 6f))
                    drawRoundRect(Color(0xFF263238), Offset(cx + 26f, railY - 22f), Size(16f, 44f), CornerRadius(6f, 6f))
                    // Barrel
                    val barrelColor = if (state.firing) Color(0xFF0288D1) else Color(0xFF1565C0)
                    drawRoundRect(barrelColor, Offset(cx - 26f, railY - 46f), Size(52f, 66f), CornerRadius(18f, 18f))
                    drawRoundRect(Color(0xFF0D47A1), Offset(cx - 18f, railY - 56f), Size(36f, 22f), CornerRadius(8f, 8f))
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
                            lostText = stringResource(R.string.crowd_lost_ammo),
                        )
                    }
                }
            }
        }
    }
}
