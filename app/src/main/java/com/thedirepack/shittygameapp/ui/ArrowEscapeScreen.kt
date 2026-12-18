package com.thedirepack.shittygameapp.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.thedirepack.shittygameapp.R
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.game.ArrowEscapeUiState
import com.thedirepack.shittygameapp.game.ArrowEscapeViewModel
import com.thedirepack.shittygameapp.modes.arrowescape.ArrowEscapeDirection

@Composable
fun ArrowEscapeScreen(
    viewModel: ArrowEscapeViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color(0xFF141B29),
        topBar = {
            ModeTopBar(
                title = stringResource(R.string.mode_arrow_escape_title),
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
                    text = "Arrows left: ${uiState.state.arrows.size}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Text(
                    text = "${uiState.state.width}×${uiState.state.height}  •  Cleared: ${uiState.state.removals.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFF80CBC4),
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                ArrowEscapeBoardCanvas(
                    uiState = uiState,
                    onTapArrow = viewModel::tapArrow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(
                            uiState.state.width.toFloat() / uiState.state.height.coerceAtLeast(1).toFloat(),
                        )
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF1E293D)),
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
                        text = "Maze Cleared!",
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
                        text = "Tap any unblocked arrow to launch it off the board",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFB0BEC5),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(onClick = viewModel::resetLevel) {
                        Text(stringResource(R.string.restart), color = Color.White)
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun ArrowEscapeBoardCanvas(
    uiState: ArrowEscapeUiState,
    onTapArrow: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestState by rememberUpdatedState(uiState.state)
    var crackFlashId by remember { mutableStateOf<String?>(null) }
    var crackFlashNonce by remember { mutableLongStateOf(0L) }
    val crackPulse = remember { Animatable(0f) }
    val frostTextPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
            color = android.graphics.Color.WHITE
        }
    }

    // Brief ice-crack pulse: snap to full, then fade out; restarted on every crack.
    LaunchedEffect(crackFlashNonce) {
        if (crackFlashNonce > 0L) {
            crackPulse.snapTo(1f)
            crackPulse.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
            )
        }
    }

    Canvas(
        modifier = modifier.pointerInput(Unit) {
            detectTapGestures { pos ->
                val st = latestState
                val cellW = size.width.toFloat() / st.width.coerceAtLeast(1)
                val cellH = size.height.toFloat() / st.height.coerceAtLeast(1)
                val col = (pos.x / cellW).toInt()
                val row = (pos.y / cellH).toInt()
                val hit = st.arrows.firstOrNull { arrow ->
                    arrow.cells.any { it.row == row && it.column == col }
                }
                if (hit != null) {
                    // The controller always accepts a tap on a frozen arrow and cracks one ice
                    // layer, so pulse the arrow as ice-crack feedback. This stays distinct from
                    // the red refusal flash driven by blockedArrowId (SWEEP_BLOCKED).
                    if (st.outcome == Outcome.RUNNING && hit.iceRemaining > 0) {
                        crackFlashId = hit.id
                        crackFlashNonce++
                    }
                    onTapArrow(hit.id)
                }
            }
        },
    ) {
        val st = uiState.state
        val cellW = size.width / st.width.coerceAtLeast(1)
        val cellH = size.height / st.height.coerceAtLeast(1)
        val cellMin = minOf(cellW, cellH)

        // Grid background
        for (r in 0 until st.height) {
            for (c in 0 until st.width) {
                drawRoundRect(
                    color = Color(0xFF172032),
                    topLeft = Offset(c * cellW + 3f, r * cellH + 3f),
                    size = Size(cellW - 6f, cellH - 6f),
                    cornerRadius = CornerRadius(cellMin * 0.14f, cellMin * 0.14f),
                )
            }
        }

        // Draw arrows
        val crackPulseValue = crackPulse.value
        for (arrow in st.arrows) {
            val minR = arrow.cells.minOf { it.row }
            val maxR = arrow.cells.maxOf { it.row }
            val minC = arrow.cells.minOf { it.column }
            val maxC = arrow.cells.maxOf { it.column }

            val left = minC * cellW + 5f
            val top = minR * cellH + 5f
            val width = (maxC - minC + 1) * cellW - 10f
            val height = (maxR - minR + 1) * cellH - 10f

            // Ice-crack feedback: brief scale pulse around the bar center while the pulse fades.
            val arrowPulse = if (arrow.id == crackFlashId) crackPulseValue else 0f
            val pulseScale = 1f + 0.12f * arrowPulse
            val cx = left + width / 2f
            val cy = top + height / 2f
            val drawWidth = width * pulseScale
            val drawHeight = height * pulseScale
            val drawLeft = cx - drawWidth / 2f
            val drawTop = cy - drawHeight / 2f

            val isBlockedFlash = arrow.id == uiState.blockedArrowId
            val baseColor = when (arrow.direction) {
                ArrowEscapeDirection.UP -> Color(0xFF26A69A)
                ArrowEscapeDirection.DOWN -> Color(0xFFFFA726)
                ArrowEscapeDirection.LEFT -> Color(0xFFAB47BC)
                ArrowEscapeDirection.RIGHT -> Color(0xFF42A5F5)
            }
            val tileColor = if (isBlockedFlash) Color(0xFFEF5350) else baseColor

            drawRoundRect(
                color = Color.Black.copy(alpha = 0.28f),
                topLeft = Offset(drawLeft, drawTop + 4f),
                size = Size(drawWidth, drawHeight),
                cornerRadius = CornerRadius(cellMin * 0.22f, cellMin * 0.22f),
            )
            drawRoundRect(
                color = tileColor,
                topLeft = Offset(drawLeft, drawTop),
                size = Size(drawWidth, drawHeight),
                cornerRadius = CornerRadius(cellMin * 0.22f, cellMin * 0.22f),
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.32f),
                topLeft = Offset(drawLeft + 2f, drawTop + 2f),
                size = Size(drawWidth - 4f, drawHeight - 4f),
                cornerRadius = CornerRadius(cellMin * 0.18f, cellMin * 0.18f),
                style = Stroke(width = 2f),
            )

            // Crisp directional chevron at center of the arrow bar
            val r = cellMin * 0.22f
            val chevron = Path().apply {
                when (arrow.direction) {
                    ArrowEscapeDirection.UP -> {
                        moveTo(cx, cy - r)
                        lineTo(cx + r, cy + r * 0.6f)
                        lineTo(cx - r, cy + r * 0.6f)
                        close()
                    }
                    ArrowEscapeDirection.DOWN -> {
                        moveTo(cx, cy + r)
                        lineTo(cx + r, cy - r * 0.6f)
                        lineTo(cx - r, cy - r * 0.6f)
                        close()
                    }
                    ArrowEscapeDirection.LEFT -> {
                        moveTo(cx - r, cy)
                        lineTo(cx + r * 0.6f, cy - r)
                        lineTo(cx + r * 0.6f, cy + r)
                        close()
                    }
                    ArrowEscapeDirection.RIGHT -> {
                        moveTo(cx + r, cy)
                        lineTo(cx - r * 0.6f, cy - r)
                        lineTo(cx - r * 0.6f, cy + r)
                        close()
                    }
                }
            }
            drawPath(chevron, Color.White.copy(alpha = 0.92f))

            // Icy frost shell + countdown badge for frozen arrows
            if (arrow.isFrozen) {
                drawRoundRect(
                    color = Color(0xFFB3E5FC).copy(alpha = 0.48f),
                    topLeft = Offset(drawLeft, drawTop),
                    size = Size(drawWidth, drawHeight),
                    cornerRadius = CornerRadius(cellMin * 0.22f, cellMin * 0.22f),
                )
                drawRoundRect(
                    color = Color(0xFFE1F5FE),
                    topLeft = Offset(drawLeft + 2f, drawTop + 2f),
                    size = Size(drawWidth - 4f, drawHeight - 4f),
                    cornerRadius = CornerRadius(cellMin * 0.18f, cellMin * 0.18f),
                    style = Stroke(width = 3.5f),
                )
                drawCircle(
                    color = Color(0xFF0277BD).copy(alpha = 0.90f),
                    radius = cellMin * 0.30f,
                    center = Offset(cx, cy),
                )
                frostTextPaint.textSize = cellMin * 0.30f
                drawContext.canvas.nativeCanvas.drawText(
                    "❄ ${arrow.iceRemaining}",
                    cx,
                    cy + frostTextPaint.textSize * 0.35f,
                    frostTextPaint,
                )
            }

            // Ice-crack flash on top of the tile, fading out with the pulse
            if (arrowPulse > 0f) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.55f * arrowPulse),
                    topLeft = Offset(drawLeft, drawTop),
                    size = Size(drawWidth, drawHeight),
                    cornerRadius = CornerRadius(cellMin * 0.22f, cellMin * 0.22f),
                )
            }
        }
    }
}
