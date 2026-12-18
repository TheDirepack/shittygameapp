package com.thedirepack.shittygameapp.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.thedirepack.shittygameapp.R
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.game.RopeReleaseViewModel
import com.thedirepack.shittygameapp.modes.roperelease.RopeLossReason
import com.thedirepack.shittygameapp.modes.roperelease.units
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun RopeReleaseScreen(
    viewModel: RopeReleaseViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    val state = uiState.state
    val world = state.world

    var slashStart by remember { mutableStateOf<Offset?>(null) }
    var slashEnd by remember { mutableStateOf<Offset?>(null) }

    val lostText = when (state.terminalReason) {
        RopeLossReason.OUT_OF_BOUNDS -> stringResource(R.string.rope_lost_bounds)
        RopeLossReason.RESTING -> stringResource(R.string.rope_lost_resting)
        RopeLossReason.FLIGHT_LIMIT -> stringResource(R.string.rope_lost_flight)
        RopeLossReason.SPIKED -> "💥 SPIKED"
        null -> stringResource(R.string.outcome_lost)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            ModeTopBar(
                title = stringResource(R.string.mode_rope_release_title),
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
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "★ ${uiState.collectedStars} / ${uiState.totalStars}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFF57F17),
                )
                Text(
                    text = stringResource(R.string.rope_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFD8B98A)),
            ) {
                val bounds = world.bounds
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(uiState.levelIndex) {
                            fun toWorldX(px: Float): Double =
                                bounds.minX + (px / size.width.toDouble()) * (bounds.maxX - bounds.minX)

                            fun toWorldY(py: Float): Double =
                                bounds.minY + (py / size.height.toDouble()) * (bounds.maxY - bounds.minY)

                            detectDragGestures(
                                onDragStart = { start ->
                                    slashStart = start
                                    slashEnd = start
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val prev = slashEnd ?: change.position
                                    val next = change.position
                                    slashEnd = next
                                    viewModel.applySwipe(
                                        toWorldX(prev.x),
                                        toWorldY(prev.y),
                                        toWorldX(next.x),
                                        toWorldY(next.y),
                                    )
                                },
                                onDragEnd = {
                                    slashStart = null
                                    slashEnd = null
                                },
                                onDragCancel = {
                                    slashStart = null
                                    slashEnd = null
                                },
                            )
                        }
                        .pointerInput(uiState.levelIndex) {
                            fun toWorldX(px: Float): Double =
                                bounds.minX + (px / size.width.toDouble()) * (bounds.maxX - bounds.minX)

                            fun toWorldY(py: Float): Double =
                                bounds.minY + (py / size.height.toDouble()) * (bounds.maxY - bounds.minY)

                            detectTapGestures { tap ->
                                viewModel.cutNearestRope(
                                    toWorldX(tap.x),
                                    toWorldY(tap.y),
                                    maxDistance = units(10).toDouble(),
                                )
                            }
                        },
                ) {
                    val spanX = (bounds.maxX - bounds.minX).toFloat()
                    val spanY = (bounds.maxY - bounds.minY).toFloat()
                    fun mapX(wx: Long): Float = ((wx - bounds.minX).toFloat() / spanX) * size.width
                    fun mapY(wy: Long): Float = ((wy - bounds.minY).toFloat() / spanY) * size.height

                    // Subtle cardboard patches for tactile depth.
                    drawRect(Color(0xFFCFA974), Offset(size.width * 0.06f, size.height * 0.05f), Size(size.width * 0.36f, size.height * 0.22f))
                    drawRect(Color(0xFFE1C598), Offset(size.width * 0.44f, size.height * 0.14f), Size(size.width * 0.46f, size.height * 0.28f))
                    drawRect(Color(0xFFCDA872), Offset(size.width * 0.10f, size.height * 0.62f), Size(size.width * 0.45f, size.height * 0.26f))

                    // Spike hazard strips.
                    world.spikes.forEach { spike ->
                        drawSpikeHazard(
                            left = mapX(spike.minX),
                            top = mapY(spike.minY),
                            right = mapX(spike.maxX),
                            bottom = mapY(spike.maxY),
                        )
                    }

                    // Barriers as wood planks.
                    world.barriers.forEach { b ->
                        drawRoundRect(
                            color = Color(0xFF5D4037),
                            topLeft = Offset(mapX(b.minX), mapY(b.minY)),
                            size = Size(mapX(b.maxX) - mapX(b.minX), mapY(b.maxY) - mapY(b.minY)),
                            cornerRadius = CornerRadius(8f, 8f),
                        )
                        drawRoundRect(
                            color = Color(0xFF8D6E63),
                            topLeft = Offset(mapX(b.minX) + 3f, mapY(b.minY) + 3f),
                            size = Size((mapX(b.maxX) - mapX(b.minX) - 6f).coerceAtLeast(1f), (mapY(b.maxY) - mapY(b.minY) - 6f).coerceAtLeast(1f)),
                            cornerRadius = CornerRadius(6f, 6f),
                        )
                    }

                    // Buoyancy bubbles as translucent floating orbs.
                    world.bubbles.forEach { bubble ->
                        val bubbleCenter = Offset(mapX(bubble.x), mapY(bubble.y))
                        val bubbleR = (bubble.radius.toFloat() / spanX) * size.width
                        drawCircle(Color(0xFF4FC3F7).copy(alpha = 0.30f), bubbleR, bubbleCenter)
                        drawCircle(Color(0xFF81D4FA).copy(alpha = 0.60f), bubbleR, bubbleCenter, style = Stroke(3f))
                        drawCircle(
                            Color.White.copy(alpha = 0.80f),
                            bubbleR * 0.18f,
                            Offset(bubbleCenter.x - bubbleR * 0.32f, bubbleCenter.y - bubbleR * 0.32f),
                        )
                    }

                    // Receiver character (green target with eyes & open mouth).
                    val rec = world.receiver
                    val recCenter = Offset((mapX(rec.minX) + mapX(rec.maxX)) / 2f, (mapY(rec.minY) + mapY(rec.maxY)) / 2f)
                    val recR = minOf(mapX(rec.maxX) - mapX(rec.minX), mapY(rec.maxY) - mapY(rec.minY)) * 0.55f
                    drawCircle(Color(0xFF4CAF50), recR, recCenter)
                    drawCircle(Color(0xFF2E7D32), recR, recCenter, style = Stroke(4f))
                    drawCircle(Color.White, recR * 0.24f, Offset(recCenter.x - recR * 0.30f, recCenter.y - recR * 0.20f))
                    drawCircle(Color.White, recR * 0.24f, Offset(recCenter.x + recR * 0.30f, recCenter.y - recR * 0.20f))
                    drawCircle(Color(0xFF1B1B1B), recR * 0.11f, Offset(recCenter.x - recR * 0.28f, recCenter.y - recR * 0.20f))
                    drawCircle(Color(0xFF1B1B1B), recR * 0.11f, Offset(recCenter.x + recR * 0.28f, recCenter.y - recR * 0.20f))
                    drawArc(
                        color = Color(0xFFB71C1C),
                        startAngle = 0f,
                        sweepAngle = 180f,
                        useCenter = true,
                        topLeft = Offset(recCenter.x - recR * 0.42f, recCenter.y + recR * 0.02f),
                        size = Size(recR * 0.84f, recR * 0.52f),
                    )

                    // Collectibles as 5-point golden stars.
                    world.collectibles.forEach { star ->
                        val collected = star.id in state.collectedIds
                        val center = Offset(mapX(star.x), mapY(star.y))
                        val outerR = (star.radius.toFloat() / spanX) * size.width * 1.15f
                        val starPath = starPath(center, outerR, outerR * 0.48f)
                        if (collected) {
                            drawPath(starPath, Color(0xFFFFD54F).copy(alpha = 0.25f), style = Stroke(3f))
                        } else {
                            drawPath(starPath, Color(0xFFFFEB3B))
                            drawPath(starPath, Color(0xFFF57F17), style = Stroke(3.5f))
                        }
                    }

                    // Anchors & ropes.
                    val anchorsById = world.anchors.associateBy { it.id }
                    val payloadPos = Offset(mapX(state.payload.x), mapY(state.payload.y))
                    state.joints.forEach { joint ->
                        val anchor = anchorsById.getValue(joint.anchorId)
                        val anchorPos = Offset(mapX(anchor.x), mapY(anchor.y))
                        if (!joint.cut) {
                            val ropePath = Path().apply {
                                moveTo(anchorPos.x, anchorPos.y)
                                val midX = (anchorPos.x + payloadPos.x) / 2f
                                val midY = (anchorPos.y + payloadPos.y) / 2f
                                val sag = if (state.joints.count { !it.cut } > 1) 18f else 0f
                                quadraticTo(midX, midY + sag, payloadPos.x, payloadPos.y)
                            }
                            drawPath(ropePath, Color(0xFF4E342E), style = Stroke(width = 7f, cap = StrokeCap.Round))
                        }
                        // Blue anchor pin.
                        drawCircle(Color(0xFF1E88E5), 14f, anchorPos)
                        drawCircle(Color(0xFF90CAF9), 7f, anchorPos)
                        drawCircle(Color(0xFF0D47A1), 14f, anchorPos, style = Stroke(2.5f))
                    }

                    // Striped candy payload.
                    val payloadR = (world.payloadRadius.toFloat() / spanX) * size.width * 1.3f
                    drawCircle(Color(0xFFE53935), payloadR, payloadPos)
                    drawCircle(Color(0xFFFFB74D), payloadR * 0.65f, payloadPos)
                    drawCircle(Color(0xFFE53935), payloadR * 0.30f, payloadPos)
                    drawCircle(Color(0xFF8E0000), payloadR, payloadPos, style = Stroke(3.5f))

                    // Live swipe slash trail.
                    val s = slashStart
                    val e = slashEnd
                    if (s != null && e != null) {
                        drawLine(Color.White, s, e, strokeWidth = 8f, cap = StrokeCap.Round)
                        drawLine(Color(0xFF00E5FF), s, e, strokeWidth = 3.5f, cap = StrokeCap.Round)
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
                            lostText = lostText,
                        )
                    }
                }
            }
        }
    }
}

private fun starPath(center: Offset, outerRadius: Float, innerRadius: Float): Path {
    val path = Path()
    val angleStep = Math.PI / 5.0
    var angle = -Math.PI / 2.0
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) outerRadius else innerRadius
        val x = center.x + (cos(angle) * r).toFloat()
        val y = center.y + (sin(angle) * r).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        angle += angleStep
    }
    path.close()
    return path
}

/** Hazard strip: dark-red band with inward-pointing spike teeth along all four edges. */
private fun DrawScope.drawSpikeHazard(left: Float, top: Float, right: Float, bottom: Float) {
    val w = right - left
    val h = bottom - top
    drawRect(Color(0xFFB71C1C).copy(alpha = 0.92f), Offset(left, top), Size(w, h))
    val toothH = 9f.coerceAtMost(h * 0.45f)
    val toothW = 9f.coerceAtMost(w * 0.45f)
    val teeth = Path()
    val cols = maxOf(1, (w / 16f).toInt())
    val rows = maxOf(1, (h / 16f).toInt())
    for (i in 0 until cols) {
        val x0 = left + i * (w / cols)
        val x1 = left + (i + 1) * (w / cols)
        teeth.moveTo(x0, top)
        teeth.lineTo((x0 + x1) / 2f, top + toothH)
        teeth.lineTo(x1, top)
        teeth.moveTo(x0, bottom)
        teeth.lineTo((x0 + x1) / 2f, bottom - toothH)
        teeth.lineTo(x1, bottom)
    }
    for (i in 0 until rows) {
        val y0 = top + i * (h / rows)
        val y1 = top + (i + 1) * (h / rows)
        teeth.moveTo(left, y0)
        teeth.lineTo(left + toothW, (y0 + y1) / 2f)
        teeth.lineTo(left, y1)
        teeth.moveTo(right, y0)
        teeth.lineTo(right - toothW, (y0 + y1) / 2f)
        teeth.lineTo(right, y1)
    }
    drawPath(teeth, Color(0xFF7F0000))
    drawRect(Color(0xFF4E0000), Offset(left, top), Size(w, h), style = Stroke(3f))
}
