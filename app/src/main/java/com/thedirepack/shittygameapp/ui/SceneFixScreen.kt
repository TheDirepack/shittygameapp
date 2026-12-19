package com.thedirepack.shittygameapp.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.thedirepack.shittygameapp.R
import com.thedirepack.shittygameapp.core.Outcome
import com.thedirepack.shittygameapp.game.SceneFixUiState
import com.thedirepack.shittygameapp.game.SceneFixViewModel
import com.thedirepack.shittygameapp.modes.scenefix.SceneCell
import com.thedirepack.shittygameapp.modes.scenefix.SceneRegion
import com.thedirepack.shittygameapp.modes.scenefix.SceneTool
import com.thedirepack.shittygameapp.modes.scenefix.SceneToolKind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SceneFixScreen(
    viewModel: SceneFixViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    val state = uiState.state

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color(0xFF1C1712),
        topBar = {
            ModeTopBar(
                title = stringResource(R.string.mode_scene_fix_title),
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
                    text = stringResource(R.string.scene_fix_fixes, uiState.completedFixCount, uiState.totalFixCount),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Text(
                    text = stringResource(R.string.scene_fix_mistakes, uiState.mistakes, uiState.maxMistakes),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (uiState.mistakes > 0) Color(0xFFEF9A9A) else Color(0xFFBCAAA4),
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                SceneFixCanvas(
                    uiState = uiState,
                    onTapRegion = viewModel::applyToolToRegion,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(state.width.toFloat() / state.height.coerceAtLeast(1).toFloat())
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF241D17)),
                )
            }

            // One tool chip per offered tool: pencil colors, eraser, place items.
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                state.tools.forEach { tool ->
                    ToolChip(
                        tool = tool,
                        selected = tool.id == uiState.selectedToolId,
                        onClick = { viewModel.selectTool(tool.id) },
                        modifier = Modifier.size(width = 72.dp, height = 62.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.scene_fix_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFB0A79E),
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(onClick = viewModel::resetLevel) {
                    Text(stringResource(R.string.scene_fix_reset), color = Color.White)
                }
            }

            OutcomeBanner(
                outcome = uiState.outcome,
                onNextLevel = viewModel::nextLevel,
                onRestart = viewModel::restartLevel,
                wonText = stringResource(R.string.scene_fix_repaired),
                lostText = stringResource(R.string.scene_fix_broken),
            )
        }
    }
}

/**
 * Scene grid canvas: dark cells, one distinct outline stroke per region, a faint ghost of
 * every unsatisfied fix target, completed fixes painted solid in their tool's color, and
 * smudge scribbles for recorded mistakes. Taps prefer an unfinished match under
 * the finger and reach the rules layer only through [onTapRegion].
 */
@Composable
private fun SceneFixCanvas(
    uiState: SceneFixUiState,
    onTapRegion: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestState by rememberUpdatedState(uiState.state)
    val latestToolId by rememberUpdatedState(uiState.selectedToolId)

    Canvas(
        modifier = modifier.pointerInput(Unit) {
            detectTapGestures { pos ->
                val st = latestState
                val cellW = size.width.toFloat() / st.width.coerceAtLeast(1)
                val cellH = size.height.toFloat() / st.height.coerceAtLeast(1)
                val col = (pos.x / cellW).toInt()
                val row = (pos.y / cellH).toInt()
                if (row in 0 until st.height && col in 0 until st.width) {
                    val tapped = SceneCell(row, col)
                    // Smallest matching region wins so a small patch nested inside a big region
                    // (a sun patch inside the sky) stays tappable.
                    val candidates = st.regions.filter { tapped in it.cells }
                    val matchingRegionIds = st.fixes.filter {
                        it.toolId == latestToolId && it.id !in st.completedFixIds
                    }.map { it.regionId }.toSet()
                    val hit = candidates.filter { it.id in matchingRegionIds }
                        .minByOrNull { it.cells.size }
                        ?: candidates.minByOrNull { it.cells.size }
                    if (hit != null) {
                        onTapRegion(hit.id)
                    }
                }
            }
        },
    ) {
        val st = uiState.state
        val cellW = size.width.toFloat() / st.width.coerceAtLeast(1)
        val cellH = size.height.toFloat() / st.height.coerceAtLeast(1)

        // Base grid with a subtle checker so cell boundaries stay readable.
        for (r in 0 until st.height) {
            for (c in 0 until st.width) {
                val shade = ((r / 2) + (c / 2)) % 2 == 0
                drawRoundRect(
                    color = if (shade) Color(0xFF2E2620) else Color(0xFF28211B),
                    topLeft = Offset(c * cellW + 1.5f, r * cellH + 1.5f),
                    size = Size(cellW - 3f, cellH - 3f),
                    cornerRadius = CornerRadius(4f, 4f),
                )
            }
        }

        // Region outlines: boundary edges only, one distinct stroke color per region.
        st.regions.forEachIndexed { index, region ->
            drawRegionOutline(region, st.width, st.height, cellW, cellH, regionOutlineColor(index))
        }

        // Unsatisfied fixes show a faint ghost of their target cells; completed fixes are
        // painted solid in their tool's color with a bright rim.
        for (fix in st.fixes) {
            val completed = fix.id in st.completedFixIds
            val tint = toolColor(st.toolById(fix.toolId))
            for (cell in fix.cells) {
                val topLeft = Offset(cell.col * cellW, cell.row * cellH)
                if (completed) {
                    drawRoundRect(
                        color = tint.copy(alpha = 0.92f),
                        topLeft = topLeft + Offset(2.5f, 2.5f),
                        size = Size(cellW - 5f, cellH - 5f),
                        cornerRadius = CornerRadius(5f, 5f),
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.55f),
                        topLeft = topLeft + Offset(4f, 4f),
                        size = Size(cellW - 8f, cellH - 8f),
                        cornerRadius = CornerRadius(4f, 4f),
                        style = Stroke(width = 2f),
                    )
                } else {
                    drawRoundRect(
                        color = tint.copy(alpha = 0.14f),
                        topLeft = topLeft + Offset(3.5f, 3.5f),
                        size = Size(cellW - 7f, cellH - 7f),
                        cornerRadius = CornerRadius(4f, 4f),
                    )
                    drawCircle(
                        color = tint.copy(alpha = 0.55f),
                        radius = minOf(cellW, cellH) * 0.10f,
                        center = Offset(topLeft.x + cellW / 2f, topLeft.y + cellH / 2f),
                    )
                }
            }
        }

        // Smudges for every recorded mistake, drawn last so they stay visible.
        for (smudge in st.smudges) {
            val region = st.regionById(smudge.regionId) ?: continue
            drawSmudge(region, cellW, cellH)
        }
    }
}

/** Distinct boundary strokes cycled per region so overlapping regions stay readable. */
private val REGION_OUTLINE_COLORS = listOf(
    Color(0xFF4FC3F7), // sky blue
    Color(0xFFFFB74D), // amber
    Color(0xFF81C784), // green
    Color(0xFFBA68C8), // purple
    Color(0xFFE57373), // red
    Color(0xFF4DD0E1), // cyan
    Color(0xFFFF8A65), // coral
    Color(0xFFAED581), // lime
    Color(0xFFF48FB1), // pink
    Color(0xFF90A4AE), // blue grey
)

private fun regionOutlineColor(index: Int): Color =
    REGION_OUTLINE_COLORS[index % REGION_OUTLINE_COLORS.size]

/**
 * Draws only the boundary edges of [region]: an edge is drawn where the neighbouring cell
 * falls outside the region (or the grid), so interior seams between same-region cells never
 * appear.
 */
private fun DrawScope.drawRegionOutline(
    region: SceneRegion,
    gridWidth: Int,
    gridHeight: Int,
    cellW: Float,
    cellH: Float,
    color: Color,
) {
    val cells = region.cells
    val inset = 2f
    val strokeWidth = 3f

    fun inside(row: Int, col: Int): Boolean =
        row in 0 until gridHeight && col in 0 until gridWidth && SceneCell(row, col) in cells

    for (cell in cells) {
        val left = cell.col * cellW + inset
        val top = cell.row * cellH + inset
        val right = left + cellW - 2f * inset
        val bottom = top + cellH - 2f * inset
        if (!inside(cell.row - 1, cell.col)) {
            drawLine(color, Offset(left, top), Offset(right, top), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        }
        if (!inside(cell.row + 1, cell.col)) {
            drawLine(color, Offset(left, bottom), Offset(right, bottom), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        }
        if (!inside(cell.row, cell.col - 1)) {
            drawLine(color, Offset(left, top), Offset(left, bottom), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        }
        if (!inside(cell.row, cell.col + 1)) {
            drawLine(color, Offset(right, top), Offset(right, bottom), strokeWidth = strokeWidth, cap = StrokeCap.Round)
        }
    }
}

/** A deliberately ugly scribble plus blotches across the smudged region's bounding box. */
private fun DrawScope.drawSmudge(
    region: SceneRegion,
    cellW: Float,
    cellH: Float,
) {
    val cells = region.cells
    val minRow = cells.minOf { it.row }
    val maxRow = cells.maxOf { it.row }
    val minCol = cells.minOf { it.col }
    val maxCol = cells.maxOf { it.col }
    val left = minCol * cellW
    val top = minRow * cellH
    val width = (maxCol - minCol + 1) * cellW
    val height = (maxRow - minRow + 1) * cellH
    val ink = Color(0xFF3E2723)

    val scribble = Path().apply {
        moveTo(left + width * 0.12f, top + height * 0.30f)
        lineTo(left + width * 0.38f, top + height * 0.72f)
        lineTo(left + width * 0.55f, top + height * 0.26f)
        lineTo(left + width * 0.78f, top + height * 0.68f)
        lineTo(left + width * 0.90f, top + height * 0.34f)
    }
    drawPath(
        scribble,
        ink.copy(alpha = 0.85f),
        style = Stroke(width = minOf(cellW, cellH) * 0.24f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawCircle(
        color = ink.copy(alpha = 0.45f),
        radius = minOf(cellW, cellH) * 0.22f,
        center = Offset(left + width * 0.30f, top + height * 0.55f),
    )
    drawCircle(
        color = ink.copy(alpha = 0.40f),
        radius = minOf(cellW, cellH) * 0.16f,
        center = Offset(left + width * 0.70f, top + height * 0.45f),
    )
}

/** Display color for a tool: pencil colors map through the shared art palette. */
private fun toolColor(tool: SceneTool?): Color = when (tool?.kind) {
    SceneToolKind.PENCIL -> paletteColor(tool.colorId)
    SceneToolKind.ERASER -> Color(0xFFECEFF1)
    SceneToolKind.PLACE_ITEM -> Color(0xFFFFCA28)
    else -> Color(0xFFBCAAA4)
}

/** Scene templates assign their own color IDs to the named pencils. */
private fun paletteColor(colorId: Int?): Color = when (colorId) {
    1 -> ArtPalette.colorForIndex(4) // Yellow
    4 -> Color.White
    5 -> ArtPalette.colorForIndex(1) // Red
    6 -> ArtPalette.colorForIndex(7) // Pink
    8 -> Color(0xFF78909C) // Slate
    null -> Color(0xFFECEFF1)
    else -> ArtPalette.colorForIndex(colorId)
}

/** Short display name derived from the stable rules-layer id (e.g. `pencil-yellow` -> `Yellow`). */
private fun toolDisplayName(tool: SceneTool): String = when (tool.kind) {
    SceneToolKind.PENCIL ->
        tool.id.substringAfter("pencil-", "Pencil").replaceFirstChar { ch -> ch.uppercaseChar() }

    SceneToolKind.ERASER -> "Eraser"
    SceneToolKind.PLACE_ITEM ->
        (tool.itemId?.takeIf { it.isNotBlank() } ?: "Item").replaceFirstChar { ch -> ch.uppercaseChar() }
}

@Composable
private fun ToolChip(
    tool: SceneTool,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val borderColor = if (selected) Color(0xFFFFCA28) else Color(0xFF4E4035)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Color(0xFF3E3328) else Color(0xFF28211B))
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Canvas(modifier = Modifier.size(22.dp)) {
            when (tool.kind) {
                SceneToolKind.PENCIL -> drawCircle(paletteColor(tool.colorId))
                SceneToolKind.ERASER -> drawRoundRect(
                    color = Color(0xFFECEFF1),
                    topLeft = Offset(size.width * 0.12f, size.height * 0.22f),
                    size = Size(size.width * 0.76f, size.height * 0.56f),
                    cornerRadius = CornerRadius(4f, 4f),
                )

                SceneToolKind.PLACE_ITEM -> drawPath(
                    starPath(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.48f),
                    Color(0xFFFFCA28),
                )
            }
        }
        Text(
            text = toolDisplayName(tool),
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) Color(0xFFFFE082) else Color(0xFFD7CCC8),
            maxLines = 1,
        )
    }
}

/** Five-point star glyph used for place-item tools. */
private fun starPath(center: Offset, radius: Float): Path {
    val path = Path()
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) radius else radius * 0.45f
        val angle = -PI / 2.0 + PI * i / 5.0
        val x = center.x + (r * cos(angle)).toFloat()
        val y = center.y + (r * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}