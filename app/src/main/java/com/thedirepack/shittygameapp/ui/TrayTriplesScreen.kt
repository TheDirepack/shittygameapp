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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.thedirepack.shittygameapp.R
import com.thedirepack.shittygameapp.core.ColorId
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.game.TrayTriplesUiState
import com.thedirepack.shittygameapp.game.TrayTriplesViewModel
import kotlinx.coroutines.delay

private val TILE_GLYPHS = listOf("★", "●", "▲", "◆", "♥", "♣", "☀", "⚡", "✿", "❄", "☾", "♦")

@Composable
fun TrayTriplesScreen(
    viewModel: TrayTriplesViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color(0xFF1D2B1F),
        topBar = {
            ModeTopBar(
                title = stringResource(R.string.mode_tray_triples_title),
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
                    text = "Tiles left: ${uiState.state.boardItems.size}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFE8F5E9),
                )
                Text(
                    text = "Tray: ${uiState.state.tray.size}/7",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (uiState.state.tray.size >= 5) Color(0xFFFFAB91) else Color(0xFFA5D6A7),
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                TrayTriplesBoardCanvas(
                    uiState = uiState,
                    onTapItem = viewModel::tapItem,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF283D2B)),
                )
            }

            // 7-slot wooden tray dock
            TrayDockCanvas(
                uiState = uiState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF4E342E)),
            )

            if (uiState.outcome != Outcome.RUNNING) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (uiState.outcome == Outcome.WON) Color(0xFF2E7D32) else Color(0xFFC62828))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (uiState.outcome == Outcome.WON) "All Triples Cleared!" else "Tray Full!",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Button(
                        onClick = if (uiState.outcome == Outcome.WON) viewModel::nextLevel else viewModel::resetLevel,
                    ) {
                        Text(
                            stringResource(
                                if (uiState.outcome == Outcome.WON) R.string.next_level else R.string.restart,
                            ),
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Tap exposed tiles to match 3 of a kind in the tray",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFC8E6C9),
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
private fun TrayTriplesBoardCanvas(
    uiState: TrayTriplesUiState,
    onTapItem: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestUi by rememberUpdatedState(uiState)
    // Locked-tap refusal cue: item id + flash start time, cleared after a short beat.
    var lockedFlash by remember { mutableStateOf<Pair<String, Long>?>(null) }
    val glyphPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
            color = android.graphics.Color.WHITE
        }
    }
    val frostTextPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
            color = android.graphics.Color.WHITE
        }
    }

    LaunchedEffect(lockedFlash) {
        if (lockedFlash != null) {
            delay(500)
            lockedFlash = null
        }
    }

    Canvas(
        modifier = modifier.pointerInput(Unit) {
            detectTapGestures { pos ->
                val items = latestUi.state.boardItems
                if (items.isEmpty()) return@detectTapGestures
                val minX = items.minOf { it.cellX }
                val maxX = items.maxOf { it.cellX }
                val minY = items.minOf { it.cellY }
                val maxY = items.maxOf { it.cellY }
                val cols = (maxX - minX + 1).coerceAtLeast(1)
                val rows = (maxY - minY + 1).coerceAtLeast(1)
                val pad = 28f
                val cell = minOf((size.width - pad * 2f) / cols, (size.height - pad * 2f) / rows)
                val startX = (size.width - cols * cell) / 2f
                val startY = (size.height - rows * cell) / 2f

                // Hit-test exposed top-layer items in descending layer order
                val sortedTop = items.filter { it.id in latestUi.exposedIds }.sortedByDescending { it.layer }
                for (item in sortedTop) {
                    val left = startX + (item.cellX - minX) * cell + 5f
                    val top = startY + (item.cellY - minY) * cell + 5f - item.layer * 7f
                    val w = cell - 10f
                    val h = cell - 10f
                    if (pos.x in left..(left + w) && pos.y in top..(top + h)) {
                        // The controller rejects locked taps with ITEM_LOCKED (no mutation);
                        // flash the tile red locally as the refusal cue.
                        if (item.isLocked && latestUi.outcome == Outcome.RUNNING) {
                            lockedFlash = item.id to System.currentTimeMillis()
                        }
                        onTapItem(item.id)
                        break
                    }
                }
            }
        },
    ) {
        val items = uiState.state.boardItems
        if (items.isEmpty()) return@Canvas
        val minX = items.minOf { it.cellX }
        val maxX = items.maxOf { it.cellX }
        val minY = items.minOf { it.cellY }
        val maxY = items.maxOf { it.cellY }
        val cols = (maxX - minX + 1).coerceAtLeast(1)
        val rows = (maxY - minY + 1).coerceAtLeast(1)
        val pad = 28f
        val cell = minOf((size.width - pad * 2f) / cols, (size.height - pad * 2f) / rows)
        val startX = (size.width - cols * cell) / 2f
        val startY = (size.height - rows * cell) / 2f

        val sorted = items.sortedWith(compareBy({ it.layer }, { it.cellY }, { it.cellX }))
        glyphPaint.textSize = cell * 0.42f

        for (item in sorted) {
            val exposed = item.id in uiState.exposedIds
            val left = startX + (item.cellX - minX) * cell + 5f
            val top = startY + (item.cellY - minY) * cell + 5f - item.layer * 7f
            val w = cell - 10f
            val h = cell - 10f

            val baseColor = ArtPalette.colorFor(ColorId((item.category % 12) + 1))
            val isLockedFlash = item.id == lockedFlash?.first
            val tileColor = when {
                isLockedFlash -> Color(0xFFEF5350)
                exposed -> baseColor
                else -> baseColor.copy(alpha = 0.42f)
            }

            drawRoundRect(
                color = Color.Black.copy(alpha = if (exposed) 0.36f else 0.2f),
                topLeft = Offset(left, top + 6f),
                size = Size(w, h),
                cornerRadius = CornerRadius(14f, 14f),
            )
            drawRoundRect(
                color = tileColor,
                topLeft = Offset(left, top),
                size = Size(w, h),
                cornerRadius = CornerRadius(14f, 14f),
            )
            drawRoundRect(
                color = Color.White.copy(alpha = if (exposed) 0.55f else 0.15f),
                topLeft = Offset(left + 2f, top + 2f),
                size = Size(w - 4f, h - 4f),
                cornerRadius = CornerRadius(12f, 12f),
                style = Stroke(width = if (exposed) 2.5f else 1.5f),
            )

            val glyph = TILE_GLYPHS[item.category % TILE_GLYPHS.size]
            glyphPaint.alpha = if (exposed) 245 else 110
            drawContext.canvas.nativeCanvas.drawText(
                glyph,
                left + w / 2f,
                top + h / 2f + glyphPaint.textSize * 0.35f,
                glyphPaint,
            )

            // Icy frost shell + countdown badge for locked tiles (locked items stay on the
            // board and keep covering lower layers until every triple thaws them by one).
            if (item.isLocked) {
                drawRoundRect(
                    color = Color(0xFFB3E5FC).copy(alpha = 0.48f),
                    topLeft = Offset(left, top),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(14f, 14f),
                )
                drawRoundRect(
                    color = Color(0xFFE1F5FE),
                    topLeft = Offset(left + 2f, top + 2f),
                    size = Size(w - 4f, h - 4f),
                    cornerRadius = CornerRadius(12f, 12f),
                    style = Stroke(width = 3f),
                )
                val badgeR = (w * 0.28f).coerceIn(12f, 20f)
                val badgeX = left + w - badgeR - 3f
                val badgeY = top + badgeR + 3f
                drawCircle(
                    color = Color(0xFF0277BD).copy(alpha = 0.92f),
                    radius = badgeR,
                    center = Offset(badgeX, badgeY),
                )
                frostTextPaint.textSize = badgeR
                drawContext.canvas.nativeCanvas.drawText(
                    "❄${item.lockRemaining}",
                    badgeX,
                    badgeY + frostTextPaint.textSize * 0.35f,
                    frostTextPaint,
                )
            }

            // Red refusal ring while the locked-tap flash is active.
            if (isLockedFlash) {
                drawRoundRect(
                    color = Color(0xFFFF1744),
                    topLeft = Offset(left, top),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(14f, 14f),
                    style = Stroke(width = 5f),
                )
            }
        }
    }
}

@Composable
private fun TrayDockCanvas(
    uiState: TrayTriplesUiState,
    modifier: Modifier = Modifier,
) {
    val glyphPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
            color = android.graphics.Color.WHITE
        }
    }

    Canvas(modifier = modifier) {
        val slots = 7
        val pad = 10f
        val slotW = (size.width - pad * 2f) / slots
        val slotH = size.height - pad * 2f
        val tileSize = minOf(slotW - 6f, slotH)
        glyphPaint.textSize = tileSize * 0.48f

        for (i in 0 until slots) {
            val sx = pad + i * slotW + (slotW - tileSize) / 2f
            val sy = (size.height - tileSize) / 2f
            drawRoundRect(
                color = Color(0xFF3E2723),
                topLeft = Offset(sx, sy),
                size = Size(tileSize, tileSize),
                cornerRadius = CornerRadius(10f, 10f),
            )
            val item = uiState.state.tray.getOrNull(i) ?: continue
            val color = ArtPalette.colorFor(ColorId((item.category % 12) + 1))
            drawRoundRect(
                color = color,
                topLeft = Offset(sx + 2f, sy + 2f),
                size = Size(tileSize - 4f, tileSize - 4f),
                cornerRadius = CornerRadius(9f, 9f),
            )
            val glyph = TILE_GLYPHS[item.category % TILE_GLYPHS.size]
            drawContext.canvas.nativeCanvas.drawText(
                glyph,
                sx + tileSize / 2f,
                sy + tileSize / 2f + glyphPaint.textSize * 0.35f,
                glyphPaint,
            )
        }
    }
}
