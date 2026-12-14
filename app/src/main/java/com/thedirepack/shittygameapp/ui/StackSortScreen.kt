package com.thedirepack.shittygameapp.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.thedirepack.shittygameapp.R
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.game.StackSortViewModel

@Composable
fun StackSortScreen(
    viewModel: StackSortViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    val state = uiState.state
    val selected = uiState.selectedStackIndex
    val lastPour = uiState.lastPour

    val pourProgress = remember { Animatable(1f) }
    val bottleTopCenters = remember { mutableStateMapOf<Int, Offset>() }
    val overlayOrigin = remember { mutableStateMapOf<String, Offset>() }

    LaunchedEffect(lastPour?.nonce) {
        if (lastPour != null) {
            pourProgress.snapTo(0f)
            pourProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
            )
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color(0xFF101830),
        topBar = {
            ModeTopBar(
                title = stringResource(R.string.mode_stack_sort_title),
                levelIndex = uiState.levelIndex,
                onBack = onBack,
                onRestart = viewModel::restartLevel,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .onGloballyPositioned { coords ->
                    overlayOrigin["root"] = coords.positionInRoot()
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val perRow = if (state.stacks.size > 8) 5 else 4
                val indexedStacks = state.stacks.mapIndexed { idx, stack -> idx to stack }
                indexedStacks.chunked(perRow).forEach { rowStacks ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        rowStacks.forEach { (stackIndex, stack) ->
                            val isSelected = stackIndex == selected
                            val isComplete = stack.size == state.capacity && stack.all { it == stack[0] }
                            val isPouringSource = lastPour?.fromIndex == stackIndex && pourProgress.value < 1f
                            val isPouringTarget = lastPour?.toIndex == stackIndex && pourProgress.value < 1f

                            val liftY by animateDpAsState(
                                targetValue = when {
                                    isSelected -> (-16).dp
                                    isPouringSource -> (-10).dp
                                    else -> 0.dp
                                },
                                animationSpec = tween(160),
                                label = "bottleLift",
                            )
                            val tiltDeg by animateFloatAsState(
                                targetValue = when {
                                    isPouringSource && lastPour != null ->
                                        if (lastPour.toIndex >= lastPour.fromIndex) 22f else -22f
                                    else -> 0f
                                },
                                animationSpec = tween(180),
                                label = "bottleTilt",
                            )
                            val borderColor = when {
                                isSelected -> Color(0xFFFFD54F)
                                isComplete -> Color(0xFF69F0AE)
                                isPouringTarget -> Color(0xFF80D8FF)
                                else -> Color.White.copy(alpha = 0.65f)
                            }
                            val cd = stringResource(R.string.stack_cd, stackIndex + 1, stack.size)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .offset(y = liftY)
                                    .graphicsLayer { rotationZ = tiltDeg }
                                    .onGloballyPositioned { coords ->
                                        val rootPos = coords.positionInRoot()
                                        bottleTopCenters[stackIndex] = Offset(
                                            x = rootPos.x + coords.size.width / 2f,
                                            y = rootPos.y + 8f,
                                        )
                                    }
                                    .semantics { contentDescription = cd }
                                    .clickable(enabled = state.outcome == Outcome.RUNNING) {
                                        viewModel.tapStack(stackIndex)
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                // Narrow bottle rim / neck.
                                Box(
                                    modifier = Modifier
                                        .width(30.dp)
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                        .background(Color.White.copy(alpha = 0.22f))
                                        .border(
                                            width = 1.5.dp,
                                            color = borderColor,
                                            shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
                                        ),
                                )
                                // Glass bottle body with glossy layered liquid fills.
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(
                                            RoundedCornerShape(
                                                topStart = 10.dp,
                                                topEnd = 10.dp,
                                                bottomStart = 22.dp,
                                                bottomEnd = 22.dp,
                                            ),
                                        )
                                        .background(
                                            if (isComplete) Color(0xFF69F0AE).copy(alpha = 0.14f)
                                            else Color.White.copy(alpha = 0.08f),
                                        )
                                        .border(
                                            width = if (isSelected || isComplete) 2.5.dp else 1.8.dp,
                                            color = borderColor,
                                            shape = RoundedCornerShape(
                                                topStart = 10.dp,
                                                topEnd = 10.dp,
                                                bottomStart = 22.dp,
                                                bottomEnd = 22.dp,
                                            ),
                                        )
                                        .padding(horizontal = 4.dp, vertical = 5.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    for (slot in (state.capacity - 1) downTo 0) {
                                        val colorId = stack.getOrNull(slot)
                                        val isBottom = slot == 0
                                        val fillScale by animateFloatAsState(
                                            targetValue = if (colorId != null) 1f else 0f,
                                            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                                            label = "liquidFill_${stackIndex}_$slot",
                                        )
                                        val shape = RoundedCornerShape(
                                            topStart = 4.dp,
                                            topEnd = 4.dp,
                                            bottomStart = if (isBottom) 16.dp else 4.dp,
                                            bottomEnd = if (isBottom) 16.dp else 4.dp,
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(36.dp)
                                                .clip(shape),
                                            contentAlignment = Alignment.BottomCenter,
                                        ) {
                                            if (colorId != null && fillScale > 0.02f) {
                                                val isMystery = slot < state.hiddenCountFor(stackIndex)
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height((36f * fillScale).dp)
                                                        .background(
                                                            if (isMystery) {
                                                                Brush.verticalGradient(
                                                                    colors = listOf(
                                                                        Color(0xFF37474F),
                                                                        Color(0xFF263238),
                                                                    ),
                                                                )
                                                            } else {
                                                                Brush.verticalGradient(
                                                                    colors = listOf(
                                                                        ArtPalette.highlightForIndex(colorId),
                                                                        ArtPalette.colorForIndex(colorId),
                                                                        ArtPalette.colorForIndex(colorId),
                                                                    ),
                                                                )
                                                            },
                                                        ),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    if (isMystery) {
                                                        Text(
                                                            text = "?",
                                                            style = MaterialTheme.typography.titleMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color(0xFFB0BEC5),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        repeat(perRow - rowStacks.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = viewModel::undo,
                        enabled = state.undoHistory.isNotEmpty() && state.outcome == Outcome.RUNNING,
                    ) {
                        Text(stringResource(R.string.undo))
                    }
                    OutlinedButton(onClick = viewModel::restartLevel) {
                        Text(stringResource(R.string.restart), color = Color.White)
                    }
                }

                OutcomeBanner(
                    outcome = state.outcome,
                    onNextLevel = viewModel::nextLevel,
                    onRestart = viewModel::restartLevel,
                )
            }

            // Clean animated pouring droplet + soft stream arc.
            val p = pourProgress.value
            if (lastPour != null && p < 1f) {
                val root = overlayOrigin["root"] ?: Offset.Zero
                val from = bottleTopCenters[lastPour.fromIndex]
                val to = bottleTopCenters[lastPour.toIndex]
                if (from != null && to != null) {
                    val start = from - root
                    val end = to - root
                    val streamColor = ArtPalette.colorForIndex(lastPour.colorId)
                    val hiColor = ArtPalette.highlightForIndex(lastPour.colorId)
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val control = Offset(
                            x = (start.x + end.x) / 2f,
                            y = minOf(start.y, end.y) - 56f,
                        )
                        val alpha = kotlin.math.sin(p * kotlin.math.PI).toFloat().coerceIn(0f, 1f)
                        val arc = Path().apply {
                            moveTo(start.x, start.y)
                            quadraticTo(control.x, control.y, end.x, end.y)
                        }
                        drawPath(
                            path = arc,
                            color = streamColor.copy(alpha = alpha * 0.85f),
                            style = Stroke(width = 12f, cap = StrokeCap.Round),
                        )
                        for (k in 0..2) {
                            val t = (p - k * 0.08f).coerceIn(0f, 1f)
                            val inv = 1f - t
                            val dx = inv * inv * start.x + 2 * inv * t * control.x + t * t * end.x
                            val dy = inv * inv * start.y + 2 * inv * t * control.y + t * t * end.y
                            drawCircle(
                                color = if (k == 0) hiColor else streamColor,
                                radius = (9f - k * 2f).coerceAtLeast(3f),
                                center = Offset(dx, dy),
                            )
                        }
                    }
                }
            }
        }
    }
}
