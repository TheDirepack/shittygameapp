package com.thedirepack.shittygameapp.ui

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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.thedirepack.shittygameapp.R
import com.thedirepack.shittygameapp.core.LineSegment
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.core.SegmentIntersections
import com.thedirepack.shittygameapp.game.TowerWarViewModel
import com.thedirepack.shittygameapp.modes.nodecapture.NODE_CAPTURE_MAX_OUTGOING_LINKS
import com.thedirepack.shittygameapp.modes.nodecapture.NODE_CAPTURE_TRAVEL_TICKS
import com.thedirepack.shittygameapp.modes.nodecapture.NodeCaptureOwner

/** Off-grid **Tower War** screen backed by `NodeCaptureMode`. */
@Composable
fun TowerWarScreen(
    viewModel: TowerWarViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    val state = uiState.state
    val latestUi by rememberUpdatedState(uiState)

    var dragFromNode by remember { mutableStateOf<Int?>(null) }
    var dragFinger by remember { mutableStateOf<Offset?>(null) }
    var slashStart by remember { mutableStateOf<Offset?>(null) }
    var slashEnd by remember { mutableStateOf<Offset?>(null) }

    val countPaint = remember {
        Paint().apply {
            color = android.graphics.Color.WHITE
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
            isFakeBoldText = true
            textSize = 42f
            setShadowLayer(5f, 0f, 2f, android.graphics.Color.BLACK)
        }
    }

    val blueCount = state.nodes.count { it.owner == NodeCaptureOwner.PLAYER }
    val redCount = state.nodes.count { it.owner == NodeCaptureOwner.RIVAL }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color(0xFF558B2F),
        topBar = {
            ModeTopBar(
                title = stringResource(R.string.mode_tower_war_title),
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
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Blue: $blueCount  •  Red: $redCount  •  Total: ${state.nodes.size}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Text(
                    text = "Drag tower → tower  |  Swipe to cut",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFDCEDC8),
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp)),
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(state.outcome, uiState.levelIndex) {
                            if (state.outcome != Outcome.RUNNING) return@pointerInput
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val cur = latestUi
                                val w = size.width.toFloat()
                                val h = size.height.toFloat()
                                val hitRadius = (minOf(w, h) * 0.095f).coerceAtLeast(56f)

                                val touchedPlayerNode = cur.state.nodes.firstOrNull { node ->
                                    if (node.owner != NodeCaptureOwner.PLAYER) return@firstOrNull false
                                    val p = cur.positions[node.id]
                                    kotlin.math.hypot((down.position.x - p.x * w).toDouble(), (down.position.y - p.y * h).toDouble()) <= hitRadius
                                }

                                if (touchedPlayerNode != null) {
                                    dragFromNode = touchedPlayerNode.id
                                    dragFinger = down.position
                                    slashStart = null
                                    slashEnd = null
                                } else {
                                    dragFromNode = null
                                    slashStart = down.position
                                    slashEnd = down.position
                                }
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
                                    if (dragFromNode != null) {
                                        dragFinger = change.position
                                    } else {
                                        val prev = slashEnd ?: change.position
                                        slashEnd = change.position
                                        val origin = slashStart ?: change.position
                                        val slashDist = kotlin.math.hypot(
                                            (change.position.x - origin.x).toDouble(),
                                            (change.position.y - origin.y).toDouble(),
                                        )
                                        if (slashDist < 36.0) continue
                                        // Swipe-to-cut active Player links via shared SegmentIntersections!
                                        val seg = LineSegment(
                                            prev.x.toDouble(),
                                            prev.y.toDouble(),
                                            change.position.x.toDouble(),
                                            change.position.y.toDouble(),
                                        )
                                        val st = latestUi
                                        for (link in st.state.links) {
                                            if (link.owner != NodeCaptureOwner.PLAYER) continue
                                            val a = st.positions[link.from]
                                            val b = st.positions[link.to]
                                            val linkSeg = LineSegment(
                                                (a.x * w).toDouble(),
                                                (a.y * h).toDouble(),
                                                (b.x * w).toDouble(),
                                                (b.y * h).toDouble(),
                                            )
                                            if (SegmentIntersections.intersectionParameter(seg, linkSeg) != null) {
                                                viewModel.cancelLink(link.from, link.to)
                                            }
                                        }
                                    }
                                }

                                val fromId = dragFromNode
                                val endPos = dragFinger
                                if (fromId != null && endPos != null) {
                                    val st = latestUi
                                    val target = st.state.nodes.firstOrNull { node ->
                                        if (node.id == fromId) return@firstOrNull false
                                        val p = st.positions[node.id]
                                        kotlin.math.hypot((endPos.x - p.x * w).toDouble(), (endPos.y - p.y * h).toDouble()) <= hitRadius * 1.15f
                                    }
                                    if (target != null) {
                                        val alreadyLinked = st.state.links.any { it.from == fromId && it.to == target.id }
                                        if (alreadyLinked) {
                                            viewModel.cancelLink(fromId, target.id)
                                        } else {
                                            viewModel.launchLink(fromId, target.id)
                                        }
                                    }
                                }
                                dragFromNode = null
                                dragFinger = null
                                slashStart = null
                                slashEnd = null
                            }
                        },
                ) {
                    val w = size.width
                    val h = size.height
                    val towerR = (minOf(w, h) * 0.068f).coerceIn(38f, 58f)

                    // Bright grassy meadow terrain (off-grid organic look like Tower War screenshot).
                    drawRect(Color(0xFF8BC34A))
                    // Subtle lighter grass patches.
                    drawCircle(Color(0xFF9CCC65), radius = w * 0.36f, center = Offset(w * 0.25f, h * 0.30f))
                    drawCircle(Color(0xFF9CCC65), radius = w * 0.40f, center = Offset(w * 0.78f, h * 0.68f))
                    // Decorative border pines (purely visual).
                    val trees = listOf(0.08f to 0.12f, 0.92f to 0.14f, 0.07f to 0.52f, 0.93f to 0.48f, 0.10f to 0.90f, 0.90f to 0.88f)
                    for ((tx, ty) in trees) {
                        drawCircle(Color(0xFF33691E), radius = 16f, center = Offset(w * tx, h * ty))
                        drawCircle(Color(0xFF558B2F), radius = 11f, center = Offset(w * tx - 2f, h * ty - 3f))
                    }

                    // 1. Subtle map roads (available undirected edges).
                    for (edge in state.edges) {
                        val a = uiState.positions[edge.a]
                        val b = uiState.positions[edge.b]
                        drawLine(
                            color = Color(0xFF689F38).copy(alpha = 0.65f),
                            start = Offset(a.x * w, a.y * h),
                            end = Offset(b.x * w, b.y * h),
                            strokeWidth = 10f,
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f)),
                        )
                    }

                    // 2. Active glowing route lanes.
                    for (link in state.links) {
                        val a = uiState.positions[link.from]
                        val b = uiState.positions[link.to]
                        val laneColor = if (link.owner == NodeCaptureOwner.PLAYER) Color(0xFF29B6F6) else Color(0xFFEF5350)
                        drawLine(
                            color = laneColor.copy(alpha = 0.42f),
                            start = Offset(a.x * w, a.y * h),
                            end = Offset(b.x * w, b.y * h),
                            strokeWidth = 22f,
                            cap = StrokeCap.Round,
                        )
                        drawLine(
                            color = laneColor,
                            start = Offset(a.x * w, a.y * h),
                            end = Offset(b.x * w, b.y * h),
                            strokeWidth = 5f,
                            cap = StrokeCap.Round,
                        )
                    }

                    // 3. Smoothly interpolated marching troop packets gliding continuously along roads!
                    for (pkt in state.packets) {
                        val a = uiState.positions[pkt.from]
                        val b = uiState.positions[pkt.to]
                        val progress = ((state.tick - pkt.launchTick + uiState.subTickFraction) /
                            NODE_CAPTURE_TRAVEL_TICKS.toFloat()).coerceIn(0f, 1f)
                        val px = (a.x + (b.x - a.x) * progress) * w
                        val py = (a.y + (b.y - a.y) * progress) * h
                        val color = if (pkt.owner == NodeCaptureOwner.PLAYER) Color(0xFF1565C0) else Color(0xFFC62828)
                        drawCircle(Color.Black.copy(alpha = 0.25f), radius = 14f, center = Offset(px, py + 4f))
                        drawCircle(color, radius = 13f, center = Offset(px, py))
                        drawCircle(Color.White.copy(alpha = 0.7f), radius = 5f, center = Offset(px - 3f, py - 3f))
                    }

                    // 4. Live drag preview arrow from Player tower to finger.
                    val fromId = dragFromNode
                    val finger = dragFinger
                    if (fromId != null && finger != null) {
                        val a = uiState.positions[fromId]
                        drawLine(
                            color = Color(0xFF4FC3F7),
                            start = Offset(a.x * w, a.y * h),
                            end = finger,
                            strokeWidth = 10f,
                            cap = StrokeCap.Round,
                        )
                        drawCircle(Color(0xFF4FC3F7), radius = 14f, center = finger)
                    }

                    // 5. Swipe-to-cut trail.
                    val s0 = slashStart
                    val s1 = slashEnd
                    if (s0 != null && s1 != null) {
                        drawLine(Color.White.copy(alpha = 0.85f), s0, s1, strokeWidth = 6f, cap = StrokeCap.Round)
                    }

                    // 6. 3D-shaded octagonal/rounded tower fortresses with garrison numbers & route dots.
                    for (node in state.nodes) {
                        val p = uiState.positions[node.id]
                        val cx = p.x * w
                        val cy = p.y * h
                        val (baseColor, roofColor) = when (node.owner) {
                            NodeCaptureOwner.PLAYER -> Color(0xFF1565C0) to Color(0xFF29B6F6)
                            NodeCaptureOwner.RIVAL -> Color(0xFFC62828) to Color(0xFFEF5350)
                            NodeCaptureOwner.NEUTRAL -> Color(0xFF546E7A) to Color(0xFF90A4AE)
                        }

                        // Ground shadow
                        drawCircle(Color.Black.copy(alpha = 0.22f), radius = towerR * 1.05f, center = Offset(cx, cy + 10f))
                        // Tower body
                        drawRoundRect(
                            color = baseColor,
                            topLeft = Offset(cx - towerR, cy - towerR * 0.82f),
                            size = Size(towerR * 2f, towerR * 1.75f),
                            cornerRadius = CornerRadius(18f, 18f),
                        )
                        // Tower roof
                        drawRoundRect(
                            color = roofColor,
                            topLeft = Offset(cx - towerR * 0.92f, cy - towerR),
                            size = Size(towerR * 1.84f, towerR * 1.25f),
                            cornerRadius = CornerRadius(14f, 14f),
                        )
                        if (node.id == fromId) {
                            drawRoundRect(
                                color = Color.White,
                                topLeft = Offset(cx - towerR, cy - towerR),
                                size = Size(towerR * 2f, towerR * 1.92f),
                                cornerRadius = CornerRadius(18f, 18f),
                                style = Stroke(width = 5f),
                            )
                        }

                        // Garrison number on roof
                        drawContext.canvas.nativeCanvas.drawText(
                            node.strength.toString(),
                            cx,
                            cy - towerR * 0.22f,
                            countPaint,
                        )

                        // Outgoing route slot indicator dots along tower base
                        val activeOut = state.links.count { it.from == node.id }
                        for (dot in 0 until NODE_CAPTURE_MAX_OUTGOING_LINKS) {
                            val dx = cx + (dot - 1) * 16f
                            val dy = cy + towerR * 0.52f
                            drawCircle(
                                color = if (dot < activeOut) Color.White else Color.Black.copy(alpha = 0.3f),
                                radius = 4.5f,
                                center = Offset(dx, dy),
                            )
                        }
                    }
                }
            }

            OutcomeBanner(
                outcome = state.outcome,
                onNextLevel = viewModel::nextLevel,
                onRestart = viewModel::restartLevel,
            )
        }
    }
}
