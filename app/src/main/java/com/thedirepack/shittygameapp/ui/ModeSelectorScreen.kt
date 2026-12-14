package com.thedirepack.shittygameapp.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.thedirepack.shittygameapp.R
import com.thedirepack.shittygameapp.game.PlayableMode

/** 2-column visual grid hub listing only finished, playable vertical slices. */
@Composable
fun ModeSelectorScreen(
    onSelectMode: (PlayableMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(modifier = modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.mode_hub_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )

            PlayableMode.entries.chunked(2).forEach { rowModes ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    rowModes.forEach { mode ->
                        val title = stringResource(mode.titleRes)
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .semantics { contentDescription = "Play $title" }
                                .clickable { onSelectMode(mode) },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            ),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                ModePreviewCanvas(
                                    mode = mode,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1.25f),
                                )
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = stringResource(mode.descriptionRes),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                    if (rowModes.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ModePreviewCanvas(mode: PlayableMode, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        when (mode) {
            PlayableMode.ANT_ART -> {
                drawRect(Color(0xFF1F2A30))
                val colors = listOf(Color(0xFFE57373), Color(0xFF64B5F6), Color(0xFF81C784), Color(0xFFFFD54F))
                val cell = w * 0.11f
                val startX = (w - cell * 5) / 2f
                val startY = h * 0.12f
                for (r in 0 until 3) {
                    for (c in 0 until 5) {
                        drawRoundRect(
                            color = colors[(r + c) % colors.size],
                            topLeft = Offset(startX + c * cell + 2f, startY + r * cell + 2f),
                            size = Size(cell - 4f, cell - 4f),
                            cornerRadius = CornerRadius(4f, 4f),
                        )
                    }
                }
                val colW = w * 0.18f
                val gridX = (w - colW * 4) / 2f
                for (c in 0 until 4) {
                    drawRoundRect(
                        color = colors[c],
                        topLeft = Offset(gridX + c * colW + 4f, h * 0.65f),
                        size = Size(colW - 8f, h * 0.22f),
                        cornerRadius = CornerRadius(8f, 8f),
                    )
                }
            }
            PlayableMode.SAND_BLOCKS -> {
                drawRect(Color(0xFF2B1063))
                drawRoundRect(Color(0xFFB3B8F2), Offset(w * 0.12f, h * 0.08f), Size(w * 0.76f, h * 0.84f), CornerRadius(12f, 12f))
                // Top sand tank
                drawRect(Color(0xFFE53935), Offset(w * 0.18f, h * 0.14f), Size(w * 0.64f, h * 0.11f))
                drawRect(Color(0xFF1E88E5), Offset(w * 0.18f, h * 0.25f), Size(w * 0.64f, h * 0.11f))
                // Sliding colored trays below
                drawRoundRect(Color(0xFF1E88E5), Offset(w * 0.20f, h * 0.42f), Size(w * 0.26f, h * 0.20f), CornerRadius(6f, 6f))
                drawRoundRect(Color(0xFFE53935), Offset(w * 0.52f, h * 0.66f), Size(w * 0.26f, h * 0.20f), CornerRadius(6f, 6f))
                drawRoundRect(Color(0xFFFDD835), Offset(w * 0.20f, h * 0.66f), Size(w * 0.26f, h * 0.20f), CornerRadius(6f, 6f))
            }
            PlayableMode.SANDTRIX -> {
                drawRect(Color(0xFF101624))
                val dune1 = Path().apply {
                    moveTo(0f, h)
                    lineTo(0f, h * 0.68f)
                    quadraticTo(w * 0.28f, h * 0.56f, w * 0.52f, h * 0.72f)
                    quadraticTo(w * 0.78f, h * 0.60f, w, h * 0.70f)
                    lineTo(w, h)
                    close()
                }
                drawPath(dune1, Color(0xFFE53935))
                val dune2 = Path().apply {
                    moveTo(0f, h)
                    lineTo(0f, h * 0.80f)
                    quadraticTo(w * 0.45f, h * 0.72f, w, h * 0.82f)
                    lineTo(w, h)
                    close()
                }
                drawPath(dune2, Color(0xFFFDD835))
                val block = w * 0.10f
                val bx = w * 0.35f
                val by = h * 0.20f
                drawRect(Color(0xFF1E88E5), Offset(bx, by), Size(block * 3f, block))
                drawRect(Color(0xFF1E88E5), Offset(bx + block, by + block), Size(block, block))
            }
            PlayableMode.TOWER_WAR -> {
                drawRect(Color(0xFF8BC34A))
                val pBlue = Offset(w * 0.26f, h * 0.74f)
                val pMid = Offset(w * 0.54f, h * 0.48f)
                val pRed = Offset(w * 0.74f, h * 0.22f)
                drawLine(Color(0xFF29B6F6), pBlue, pMid, strokeWidth = 8f)
                drawLine(Color(0xFFEF5350), pRed, pMid, strokeWidth = 6f)
                drawRoundRect(Color(0xFF1565C0), Offset(pBlue.x - 18f, pBlue.y - 18f), Size(36f, 36f), CornerRadius(8f, 8f))
                drawRoundRect(Color(0xFF607D8B), Offset(pMid.x - 16f, pMid.y - 16f), Size(32f, 32f), CornerRadius(8f, 8f))
                drawRoundRect(Color(0xFFC62828), Offset(pRed.x - 18f, pRed.y - 18f), Size(36f, 36f), CornerRadius(8f, 8f))
            }
            PlayableMode.ROPE_RELEASE -> {
                drawRect(Color(0xFFD7B584))
                val a1 = Offset(w * 0.28f, h * 0.18f)
                val a2 = Offset(w * 0.72f, h * 0.18f)
                val candy = Offset(w * 0.34f, h * 0.50f)
                drawLine(Color(0xFF5D4037), a1, candy, strokeWidth = 5f)
                drawLine(Color(0xFF5D4037), a2, candy, strokeWidth = 5f)
                drawCircle(Color(0xFF42A5F5), 9f, a1)
                drawCircle(Color(0xFF42A5F5), 9f, a2)
                drawCircle(Color(0xFFEF5350), w * 0.08f, candy)
                drawCircle(Color(0xFFFFD54F), w * 0.045f, Offset(w * 0.56f, h * 0.60f))
                drawCircle(Color(0xFF66BB6A), w * 0.09f, Offset(w * 0.76f, h * 0.78f))
            }
            PlayableMode.COLLECT_RUN -> {
                drawRect(Color(0xFFB0BEC5))
                drawRoundRect(Color(0xFF546E7A), Offset(w * 0.10f, h * 0.12f), Size(w * 0.22f, h * 0.26f), CornerRadius(6f, 6f))
                drawRoundRect(Color(0xFF546E7A), Offset(w * 0.72f, h * 0.14f), Size(w * 0.18f, h * 0.24f), CornerRadius(6f, 6f))
                drawCircle(Color(0xFF1E88E5), w * 0.14f, Offset(w * 0.48f, h * 0.56f))
                drawCircle(Color(0xFF101820), w * 0.105f, Offset(w * 0.48f, h * 0.56f))
                drawCircle(Color(0xFFFFD54F), w * 0.045f, Offset(w * 0.24f, h * 0.72f))
                drawCircle(Color(0xFF4DB6AC), w * 0.035f, Offset(w * 0.72f, h * 0.68f))
            }
            PlayableMode.CROWD_LANES -> {
                drawRect(Color(0xFFF3D59B))
                drawRoundRect(Color(0xFFD32F2F), Offset(w * 0.36f, h * 0.08f), Size(w * 0.28f, h * 0.15f), CornerRadius(8f, 8f))
                drawRoundRect(Color(0xFF1976D2), Offset(w * 0.54f, h * 0.40f), Size(w * 0.36f, h * 0.14f), CornerRadius(6f, 6f))
                drawRoundRect(Color(0xFF8D6E63), Offset(w * 0.48f, h * 0.36f), Size(w * 0.04f, h * 0.32f), CornerRadius(4f, 4f))
                for (i in 0 until 7) {
                    drawCircle(Color(0xFF2196F3), 5.5f, Offset(w * (0.58f + (i % 3) * 0.08f), h * (0.30f + (i / 3) * 0.06f)))
                }
                drawRoundRect(Color(0xFF1565C0), Offset(w * 0.64f, h * 0.74f), Size(w * 0.16f, h * 0.18f), CornerRadius(8f, 8f))
            }
            PlayableMode.STACK_SORT -> {
                drawRect(Color(0xFF131B36))
                val tubeW = w * 0.14f
                val tubeH = h * 0.62f
                val topY = h * 0.22f
                val palette = listOf(Color(0xFFEF5350), Color(0xFF42A5F5), Color(0xFFFFCA28), Color(0xFFAB47BC))
                for (t in 0 until 4) {
                    val tx = w * (0.12f + t * 0.21f)
                    val lift = if (t == 1) -10f else 0f
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.14f),
                        topLeft = Offset(tx, topY + lift),
                        size = Size(tubeW, tubeH),
                        cornerRadius = CornerRadius(14f, 14f),
                    )
                    if (t < 3) {
                        for (s in 0 until 3) {
                            val sy = topY + lift + tubeH - (s + 1) * (tubeH * 0.26f)
                            drawRoundRect(
                                color = palette[(t + s) % palette.size],
                                topLeft = Offset(tx + 3f, sy),
                                size = Size(tubeW - 6f, tubeH * 0.24f),
                                cornerRadius = CornerRadius(6f, 6f),
                            )
                        }
                    }
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.7f),
                        topLeft = Offset(tx, topY + lift),
                        size = Size(tubeW, tubeH),
                        cornerRadius = CornerRadius(14f, 14f),
                        style = Stroke(width = 2.5f),
                    )
                }
            }
            PlayableMode.MERGE_DROP -> {
                drawRect(Color(0xFFBBADA0))
                val tileColors = listOf(
                    Color(0xFFEEE4DA), Color(0xFFEDE0C8), Color(0xFFF2B179), Color(0xFFF59563),
                    Color(0xFFF67C5F), Color(0xFFEDCF72), Color(0xFFCDC1B4), Color(0xFFEEE4DA),
                )
                val cell = minOf(w, h) * 0.24f
                val startX = (w - cell * 3) / 2f
                val startY = (h - cell * 3) / 2f
                for (r in 0 until 3) {
                    for (c in 0 until 3) {
                        val idx = (r * 3 + c) % tileColors.size
                        drawRoundRect(
                            color = tileColors[idx],
                            topLeft = Offset(startX + c * cell + 3f, startY + r * cell + 3f),
                            size = Size(cell - 6f, cell - 6f),
                            cornerRadius = CornerRadius(6f, 6f),
                        )
                    }
                }
            }
        }
    }
}
