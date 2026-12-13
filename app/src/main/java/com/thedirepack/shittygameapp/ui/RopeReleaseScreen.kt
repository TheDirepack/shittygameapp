package com.thedirepack.shittygameapp.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.thedirepack.shittygameapp.R
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.game.RopeReleaseViewModel
import com.thedirepack.shittygameapp.modes.roperelease.RopeLossReason
import com.thedirepack.shittygameapp.modes.roperelease.RopePayloadPhase

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RopeReleaseScreen(
    viewModel: RopeReleaseViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    val state = uiState.state
    val world = state.world

    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragEnd by remember { mutableStateOf<Offset?>(null) }

    val statusText = when {
        state.outcome == Outcome.WON -> stringResource(R.string.rope_phase_captured)
        state.outcome == Outcome.LOST -> when (state.terminalReason) {
            RopeLossReason.OUT_OF_BOUNDS -> stringResource(R.string.rope_lost_bounds)
            RopeLossReason.RESTING -> stringResource(R.string.rope_lost_resting)
            RopeLossReason.FLIGHT_LIMIT -> stringResource(R.string.rope_lost_flight)
            null -> stringResource(R.string.outcome_lost)
        }
        uiState.isSwinging -> stringResource(R.string.rope_phase_swinging)
        state.payload.phase == RopePayloadPhase.FALLING -> stringResource(R.string.rope_phase_falling)
        else -> stringResource(R.string.rope_phase_suspended)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            ModeTopBar(
                title = stringResource(R.string.mode_rope_release_title),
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
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.rope_stars, uiState.collectedStars, uiState.totalStars),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.rope_uncut, uiState.uncutCount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val bounds = world.bounds
                val aspect = (bounds.maxX - bounds.minX).toFloat() / (bounds.maxY - bounds.minY).toFloat()
                Canvas(
                    modifier = Modifier
                        .widthIn(max = 280.dp)
                        .fillMaxWidth()
                        .aspectRatio(aspect)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .pointerInput(uiState.levelIndex) {
                            fun toWorldX(px: Float): Double =
                                bounds.minX + (px / size.width.toDouble()) * (bounds.maxX - bounds.minX)

                            fun toWorldY(py: Float): Double =
                                bounds.minY + (py / size.height.toDouble()) * (bounds.maxY - bounds.minY)

                            detectDragGestures(
                                onDragStart = { start ->
                                    dragStart = start
                                    dragEnd = start
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val prev = dragEnd ?: change.position
                                    val next = change.position
                                    dragEnd = next
                                    viewModel.applySwipe(
                                        toWorldX(prev.x),
                                        toWorldY(prev.y),
                                        toWorldX(next.x),
                                        toWorldY(next.y),
                                    )
                                },
                                onDragEnd = {
                                    dragStart = null
                                    dragEnd = null
                                },
                                onDragCancel = {
                                    dragStart = null
                                    dragEnd = null
                                },
                            )
                        },
                ) {
                    val spanX = (bounds.maxX - bounds.minX).toFloat()
                    val spanY = (bounds.maxY - bounds.minY).toFloat()
                    fun mapX(wx: Long): Float = ((wx - bounds.minX).toFloat() / spanX) * size.width
                    fun mapY(wy: Long): Float = ((wy - bounds.minY).toFloat() / spanY) * size.height

                    val rec = world.receiver
                    drawRect(
                        color = Color(0xFF81C784).copy(alpha = 0.45f),
                        topLeft = Offset(mapX(rec.minX), mapY(rec.minY)),
                        size = Size(mapX(rec.maxX) - mapX(rec.minX), mapY(rec.maxY) - mapY(rec.minY)),
                    )
                    drawRect(
                        color = Color(0xFF2E7D32),
                        topLeft = Offset(mapX(rec.minX), mapY(rec.minY)),
                        size = Size(mapX(rec.maxX) - mapX(rec.minX), mapY(rec.maxY) - mapY(rec.minY)),
                        style = Stroke(width = 3f),
                    )

                    world.barriers.forEach { b ->
                        drawRect(
                            color = Color(0xFF455A64),
                            topLeft = Offset(mapX(b.minX), mapY(b.minY)),
                            size = Size(mapX(b.maxX) - mapX(b.minX), mapY(b.maxY) - mapY(b.minY)),
                        )
                    }

                    world.collectibles.forEach { star ->
                        val collected = star.id in state.collectedIds
                        val center = Offset(mapX(star.x), mapY(star.y))
                        val r = (star.radius.toFloat() / spanX) * size.width
                        if (collected) {
                            drawCircle(
                                color = Color(0xFFFFB300).copy(alpha = 0.35f),
                                radius = r,
                                center = center,
                                style = Stroke(width = 2f),
                            )
                        } else {
                            drawCircle(color = Color(0xFFFFD54F), radius = r, center = center)
                            drawCircle(
                                color = Color(0xFFF57F17),
                                radius = r,
                                center = center,
                                style = Stroke(width = 2.5f),
                            )
                        }
                    }

                    val anchorsById = world.anchors.associateBy { it.id }
                    val payloadPos = Offset(mapX(state.payload.x), mapY(state.payload.y))

                    state.joints.forEach { joint ->
                        val anchor = anchorsById.getValue(joint.anchorId)
                        val anchorPos = Offset(mapX(anchor.x), mapY(anchor.y))
                        if (!joint.cut) {
                            drawLine(
                                color = Color(0xFF8D6E63),
                                start = anchorPos,
                                end = payloadPos,
                                strokeWidth = 6f,
                            )
                        } else {
                            val stubEnd = Offset(anchorPos.x, anchorPos.y + 18f)
                            drawLine(
                                color = Color(0xFF8D6E63).copy(alpha = 0.35f),
                                start = anchorPos,
                                end = stubEnd,
                                strokeWidth = 3f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
                            )
                        }
                        drawCircle(color = Color(0xFF37474F), radius = 8f, center = anchorPos)
                    }

                    val payloadR = (world.payloadRadius.toFloat() / spanX) * size.width
                    drawCircle(color = Color(0xFFE57373), radius = payloadR, center = payloadPos)
                    drawCircle(
                        color = Color(0xFFB71C1C),
                        radius = payloadR,
                        center = payloadPos,
                        style = Stroke(width = 3f),
                    )

                    val s = dragStart
                    val e = dragEnd
                    if (s != null && e != null) {
                        drawLine(
                            color = Color(0xFF00BCD4),
                            start = s,
                            end = e,
                            strokeWidth = 5f,
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.rope_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.joints.forEach { joint ->
                    val cd = stringResource(R.string.rope_cut_cd, joint.id)
                    OutlinedButton(
                        onClick = { viewModel.cutJoint(joint.id) },
                        enabled = !joint.cut && state.outcome == Outcome.RUNNING,
                        modifier = Modifier.semantics { contentDescription = cd },
                    ) {
                        Text(stringResource(R.string.rope_cut_button, joint.id))
                    }
                }
            }

            OutcomeBanner(
                outcome = state.outcome,
                onNextLevel = viewModel::nextLevel,
                onRestart = viewModel::restartLevel,
                lostText = statusText,
            )
        }
    }
}
