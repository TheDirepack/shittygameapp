package com.thedirepack.shittygameapp.game

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.thedirepack.shittygameapp.ui.AntArtScreen
import com.thedirepack.shittygameapp.ui.ArrowEscapeScreen
import com.thedirepack.shittygameapp.ui.BlockExitScreen
import com.thedirepack.shittygameapp.ui.CargoSortScreen
import com.thedirepack.shittygameapp.ui.CollectRunScreen
import com.thedirepack.shittygameapp.ui.ConnectPairsScreen
import com.thedirepack.shittygameapp.ui.CrowdLaneScreen
import com.thedirepack.shittygameapp.ui.MergeDropScreen
import com.thedirepack.shittygameapp.ui.ParkingLoopScreen
import com.thedirepack.shittygameapp.ui.PixelBlasterScreen
import com.thedirepack.shittygameapp.ui.RegionLogicScreen
import com.thedirepack.shittygameapp.ui.RopeReleaseScreen
import com.thedirepack.shittygameapp.ui.SandBlocksScreen
import com.thedirepack.shittygameapp.ui.SandtrixScreen
import com.thedirepack.shittygameapp.ui.SceneFixScreen
import com.thedirepack.shittygameapp.ui.ShapeBoardScreen
import com.thedirepack.shittygameapp.ui.StackSortScreen
import com.thedirepack.shittygameapp.ui.TowerWarScreen
import com.thedirepack.shittygameapp.ui.TrayTriplesScreen

/**
 * Canonical registry of every playable minigame exposed in the Mode Hub.
 * Single source of truth for navigation, lifecycle pause/resume, hub previews, and categories.
 */
object AppGameRegistry {
    val plugins: List<AppGamePlugin> = listOf(
        SimpleGamePlugin(
            mode = PlayableMode.ANT_ART,
            category = GameCategory.PUZZLE,
            accentColor = Color(0xFFE57373),
            vmClass = GameViewModel::class.java,
            onBackgroundChanged = { vm, inBg -> vm.setInBackground(inBg) },
            render = { vm, onBack -> AntArtScreen(viewModel = vm, onBack = onBack) },
            previewDrawer = {
                val w = size.width
                val h = size.height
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
            },
        ),
        SimpleGamePlugin(
            mode = PlayableMode.STACK_SORT,
            category = GameCategory.PUZZLE,
            accentColor = Color(0xFF42A5F5),
            vmClass = StackSortViewModel::class.java,
            render = { vm, onBack -> StackSortScreen(viewModel = vm, onBack = onBack) },
            previewDrawer = {
                val w = size.width
                val h = size.height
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
            },
        ),
        SimpleGamePlugin(
            mode = PlayableMode.SAND_BLOCKS,
            category = GameCategory.PHYSICS,
            accentColor = Color(0xFFFDD835),
            vmClass = SandBlocksViewModel::class.java,
            onBackgroundChanged = { vm, inBg -> vm.setInBackground(inBg) },
            render = { vm, onBack -> SandBlocksScreen(viewModel = vm, onBack = onBack) },
            previewDrawer = {
                val w = size.width
                val h = size.height
                drawRect(Color(0xFF2B1063))
                drawRoundRect(Color(0xFFB3B8F2), Offset(w * 0.12f, h * 0.08f), Size(w * 0.76f, h * 0.84f), CornerRadius(12f, 12f))
                drawRect(Color(0xFFE53935), Offset(w * 0.18f, h * 0.14f), Size(w * 0.64f, h * 0.11f))
                drawRect(Color(0xFF1E88E5), Offset(w * 0.18f, h * 0.25f), Size(w * 0.64f, h * 0.11f))
                drawRoundRect(Color(0xFF1E88E5), Offset(w * 0.20f, h * 0.42f), Size(w * 0.26f, h * 0.20f), CornerRadius(6f, 6f))
                drawRoundRect(Color(0xFFE53935), Offset(w * 0.52f, h * 0.66f), Size(w * 0.26f, h * 0.20f), CornerRadius(6f, 6f))
                drawRoundRect(Color(0xFFFDD835), Offset(w * 0.20f, h * 0.66f), Size(w * 0.26f, h * 0.20f), CornerRadius(6f, 6f))
            },
        ),
        SimpleGamePlugin(
            mode = PlayableMode.SANDTRIX,
            category = GameCategory.PHYSICS,
            accentColor = Color(0xFFFF7043),
            vmClass = SandtrixViewModel::class.java,
            scoreBasedBadge = true,
            onBackgroundChanged = { vm, inBg -> vm.setInBackground(inBg) },
            render = { vm, onBack -> SandtrixScreen(viewModel = vm, onBack = onBack) },
            previewDrawer = {
                val w = size.width
                val h = size.height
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
            },
        ),
        SimpleGamePlugin(
            mode = PlayableMode.TOWER_WAR,
            category = GameCategory.STRATEGY,
            accentColor = Color(0xFF66BB6A),
            vmClass = TowerWarViewModel::class.java,
            onBackgroundChanged = { vm, inBg -> vm.setInBackground(inBg) },
            render = { vm, onBack -> TowerWarScreen(viewModel = vm, onBack = onBack) },
            previewDrawer = {
                val w = size.width
                val h = size.height
                drawRect(Color(0xFF8BC34A))
                val pBlue = Offset(w * 0.26f, h * 0.74f)
                val pMid = Offset(w * 0.54f, h * 0.48f)
                val pRed = Offset(w * 0.74f, h * 0.22f)
                drawLine(Color(0xFF29B6F6), pBlue, pMid, strokeWidth = 8f)
                drawLine(Color(0xFFEF5350), pRed, pMid, strokeWidth = 6f)
                drawRoundRect(Color(0xFF1565C0), Offset(pBlue.x - 18f, pBlue.y - 18f), Size(36f, 36f), CornerRadius(8f, 8f))
                drawRoundRect(Color(0xFF607D8B), Offset(pMid.x - 16f, pMid.y - 16f), Size(32f, 32f), CornerRadius(8f, 8f))
                drawRoundRect(Color(0xFFC62828), Offset(pRed.x - 18f, pRed.y - 18f), Size(36f, 36f), CornerRadius(8f, 8f))
            },
        ),
        SimpleGamePlugin(
            mode = PlayableMode.CONNECT_PAIRS,
            category = GameCategory.PUZZLE,
            accentColor = Color(0xFF29B6F6),
            vmClass = ConnectPairsViewModel::class.java,
            render = { vm, onBack -> ConnectPairsScreen(viewModel = vm, onBack = onBack) },
            previewDrawer = {
                val w = size.width
                val h = size.height
                drawRect(Color(0xFF121A2D))
                val p1 = Path().apply {
                    moveTo(w * 0.22f, h * 0.24f)
                    lineTo(w * 0.76f, h * 0.24f)
                    lineTo(w * 0.76f, h * 0.52f)
                }
                drawPath(p1, Color(0xFFEF5350), style = Stroke(10f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                val p2 = Path().apply {
                    moveTo(w * 0.24f, h * 0.76f)
                    lineTo(w * 0.24f, h * 0.50f)
                    lineTo(w * 0.54f, h * 0.50f)
                    lineTo(w * 0.54f, h * 0.76f)
                }
                drawPath(p2, Color(0xFF29B6F6), style = Stroke(10f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawCircle(Color(0xFFEF5350), 11f, Offset(w * 0.22f, h * 0.24f))
                drawCircle(Color(0xFFEF5350), 11f, Offset(w * 0.76f, h * 0.52f))
                drawCircle(Color(0xFF29B6F6), 11f, Offset(w * 0.24f, h * 0.76f))
                drawCircle(Color(0xFF29B6F6), 11f, Offset(w * 0.54f, h * 0.76f))
            },
        ),
        SimpleGamePlugin(
            mode = PlayableMode.BLOCK_EXIT,
            category = GameCategory.PUZZLE,
            accentColor = Color(0xFFFFCA28),
            vmClass = BlockExitViewModel::class.java,
            render = { vm, onBack -> BlockExitScreen(viewModel = vm, onBack = onBack) },
            previewDrawer = {
                val w = size.width
                val h = size.height
                drawRect(Color(0xFF1F2636))
                drawRoundRect(Color(0xFF323C54), Offset(w * 0.14f, h * 0.14f), Size(w * 0.72f, h * 0.72f), CornerRadius(10f, 10f))
                // Colored perimeter exits
                drawRoundRect(Color(0xFFEF5350), Offset(w * 0.86f, h * 0.34f), Size(w * 0.08f, h * 0.24f), CornerRadius(5f, 5f))
                drawRoundRect(Color(0xFF42A5F5), Offset(w * 0.36f, h * 0.86f), Size(w * 0.24f, h * 0.08f), CornerRadius(5f, 5f))
                // Sliding blocks
                drawRoundRect(Color(0xFFEF5350), Offset(w * 0.22f, h * 0.36f), Size(w * 0.34f, h * 0.18f), CornerRadius(8f, 8f))
                drawRoundRect(Color(0xFF42A5F5), Offset(w * 0.38f, h * 0.58f), Size(w * 0.20f, h * 0.22f), CornerRadius(8f, 8f))
                drawRoundRect(Color(0xFF607D8B), Offset(w * 0.60f, h * 0.22f), Size(w * 0.18f, h * 0.34f), CornerRadius(8f, 8f))
            },
        ),
        SimpleGamePlugin(
            mode = PlayableMode.ARROW_ESCAPE,
            category = GameCategory.PUZZLE,
            accentColor = Color(0xFF26A69A),
            vmClass = ArrowEscapeViewModel::class.java,
            render = { vm, onBack -> ArrowEscapeScreen(viewModel = vm, onBack = onBack) },
            previewDrawer = {
                val w = size.width
                val h = size.height
                drawRect(Color(0xFF141B29))
                drawRoundRect(Color(0xFF26A69A), Offset(w * 0.18f, h * 0.18f), Size(w * 0.24f, h * 0.44f), CornerRadius(10f, 10f))
                drawRoundRect(Color(0xFF42A5F5), Offset(w * 0.46f, h * 0.24f), Size(w * 0.36f, h * 0.22f), CornerRadius(10f, 10f))
                drawRoundRect(Color(0xFFFFA726), Offset(w * 0.46f, h * 0.52f), Size(w * 0.24f, h * 0.32f), CornerRadius(10f, 10f))
                drawRoundRect(Color(0xFFAB47BC), Offset(w * 0.16f, h * 0.66f), Size(w * 0.26f, h * 0.18f), CornerRadius(10f, 10f))
            },
        ),
        SimpleGamePlugin(
            mode = PlayableMode.SHAPE_BOARD,
            category = GameCategory.STRATEGY,
            accentColor = Color(0xFFD49B54),
            vmClass = ShapeBoardViewModel::class.java,
            scoreBasedBadge = true,
            render = { vm, onBack -> ShapeBoardScreen(viewModel = vm, onBack = onBack) },
            previewDrawer = {
                val w = size.width
                val h = size.height
                drawRect(Color(0xFF2B241E))
                val cell = minOf(w, h) * 0.15f
                val sx = (w - cell * 4) / 2f
                val sy = (h - cell * 4) / 2f
                val filled = setOf(0 to 0, 0 to 1, 0 to 2, 1 to 1, 2 to 2, 2 to 3, 3 to 2, 3 to 3)
                for (r in 0 until 4) {
                    for (c in 0 until 4) {
                        val color = if ((r to c) in filled) Color(0xFFD49B54) else Color(0xFF3E342B)
                        drawRoundRect(color, Offset(sx + c * cell + 2f, sy + r * cell + 2f), Size(cell - 4f, cell - 4f), CornerRadius(5f, 5f))
                    }
                }
            },
        ),
        SimpleGamePlugin(
            mode = PlayableMode.TRAY_TRIPLES,
            category = GameCategory.PUZZLE,
            accentColor = Color(0xFF81C784),
            vmClass = TrayTriplesViewModel::class.java,
            render = { vm, onBack -> TrayTriplesScreen(viewModel = vm, onBack = onBack) },
            previewDrawer = {
                val w = size.width
                val h = size.height
                drawRect(Color(0xFF283D2B))
                val colors = listOf(Color(0xFFEF5350), Color(0xFF42A5F5), Color(0xFFFFCA28))
                for (i in 0 until 3) {
                    drawRoundRect(colors[i].copy(alpha = 0.5f), Offset(w * (0.18f + i * 0.22f), h * 0.22f), Size(w * 0.20f, h * 0.28f), CornerRadius(8f, 8f))
                    drawRoundRect(colors[(i + 1) % 3], Offset(w * (0.20f + i * 0.22f), h * 0.16f), Size(w * 0.20f, h * 0.28f), CornerRadius(8f, 8f))
                }
                drawRoundRect(Color(0xFF4E342E), Offset(w * 0.10f, h * 0.66f), Size(w * 0.80f, h * 0.22f), CornerRadius(10f, 10f))
                for (i in 0 until 3) {
                    drawRoundRect(colors[i], Offset(w * (0.16f + i * 0.18f), h * 0.70f), Size(w * 0.14f, h * 0.14f), CornerRadius(6f, 6f))
                }
            },
        ),
        SimpleGamePlugin(
            mode = PlayableMode.PARKING_LOOP,
            category = GameCategory.STRATEGY,
            accentColor = Color(0xFF42A5F5),
            vmClass = ParkingLoopViewModel::class.java,
            onBackgroundChanged = { vm, inBg -> vm.setInBackground(inBg) },
            render = { vm, onBack -> ParkingLoopScreen(viewModel = vm, onBack = onBack) },
            previewDrawer = {
                val w = size.width
                val h = size.height
                drawRect(Color(0xFF1B2434))
                val r = minOf(w, h) * 0.30f
                val c = Offset(w / 2f, h / 2f)
                drawCircle(Color(0xFF334157), r, c, style = Stroke(width = 16f))
                drawCircle(Color(0xFFEF5350), 9f, Offset(c.x, c.y - r))
                drawCircle(Color(0xFF42A5F5), 9f, Offset(c.x + r, c.y))
                drawCircle(Color(0xFFFFCA28), 9f, Offset(c.x - r, c.y))
                drawCircle(Color(0xFF66BB6A), 9f, Offset(c.x, c.y + r))
            },
        ),
        SimpleGamePlugin(
            mode = PlayableMode.ROPE_RELEASE,
            category = GameCategory.PHYSICS,
            accentColor = Color(0xFFEF5350),
            vmClass = RopeReleaseViewModel::class.java,
            onBackgroundChanged = { vm, inBg -> vm.setInBackground(inBg) },
            render = { vm, onBack -> RopeReleaseScreen(viewModel = vm, onBack = onBack) },
            previewDrawer = {
                val w = size.width
                val h = size.height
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
            },
        ),
        SimpleGamePlugin(
            mode = PlayableMode.COLLECT_RUN,
            category = GameCategory.ACTION,
            accentColor = Color(0xFF26A69A),
            vmClass = CollectRunViewModel::class.java,
            onBackgroundChanged = { vm, inBg -> vm.setInBackground(inBg) },
            render = { vm, onBack -> CollectRunScreen(viewModel = vm, onBack = onBack) },
            previewDrawer = {
                val w = size.width
                val h = size.height
                drawRect(Color(0xFFB0BEC5))
                drawRoundRect(Color(0xFF546E7A), Offset(w * 0.10f, h * 0.12f), Size(w * 0.22f, h * 0.26f), CornerRadius(6f, 6f))
                drawRoundRect(Color(0xFF546E7A), Offset(w * 0.72f, h * 0.14f), Size(w * 0.18f, h * 0.24f), CornerRadius(6f, 6f))
                drawCircle(Color(0xFF1E88E5), w * 0.14f, Offset(w * 0.48f, h * 0.56f))
                drawCircle(Color(0xFF101820), w * 0.105f, Offset(w * 0.48f, h * 0.56f))
                drawCircle(Color(0xFFFFD54F), w * 0.045f, Offset(w * 0.24f, h * 0.72f))
                drawCircle(Color(0xFF4DB6AC), w * 0.035f, Offset(w * 0.72f, h * 0.68f))
            },
        ),
        SimpleGamePlugin(
            mode = PlayableMode.CROWD_LANES,
            category = GameCategory.ACTION,
            accentColor = Color(0xFF1976D2),
            vmClass = CrowdLaneViewModel::class.java,
            onBackgroundChanged = { vm, inBg -> vm.setInBackground(inBg) },
            render = { vm, onBack -> CrowdLaneScreen(viewModel = vm, onBack = onBack) },
            previewDrawer = {
                val w = size.width
                val h = size.height
                drawRect(Color(0xFFF3D59B))
                drawRoundRect(Color(0xFFD32F2F), Offset(w * 0.36f, h * 0.08f), Size(w * 0.28f, h * 0.15f), CornerRadius(8f, 8f))
                drawRoundRect(Color(0xFF1976D2), Offset(w * 0.54f, h * 0.40f), Size(w * 0.36f, h * 0.14f), CornerRadius(6f, 6f))
                drawRoundRect(Color(0xFF8D6E63), Offset(w * 0.48f, h * 0.36f), Size(w * 0.04f, h * 0.32f), CornerRadius(4f, 4f))
                for (i in 0 until 7) {
                    drawCircle(Color(0xFF2196F3), 5.5f, Offset(w * (0.58f + (i % 3) * 0.08f), h * (0.30f + (i / 3) * 0.06f)))
                }
                drawRoundRect(Color(0xFF1565C0), Offset(w * 0.64f, h * 0.74f), Size(w * 0.16f, h * 0.18f), CornerRadius(8f, 8f))
            },
        ),
        SimpleGamePlugin(
            mode = PlayableMode.MERGE_DROP,
            category = GameCategory.STRATEGY,
            accentColor = Color(0xFFEDCF72),
            vmClass = MergeDropViewModel::class.java,
            scoreBasedBadge = true,
            render = { vm, onBack -> MergeDropScreen(viewModel = vm, onBack = onBack) },
            previewDrawer = {
                val w = size.width
                val h = size.height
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
            },
        ),
        SimpleGamePlugin(
            mode = PlayableMode.REGION_LOGIC,
            category = GameCategory.PUZZLE,
            accentColor = Color(0xFF4DD0E1),
            vmClass = RegionLogicViewModel::class.java,
            render = { vm, onBack -> RegionLogicScreen(viewModel = vm, onBack = onBack) },
            previewDrawer = {
                val w = size.width
                val h = size.height
                drawRect(Color(0xFF1A2230))
                val cell = minOf(w, h) * 0.17f
                val startX = (w - cell * 4) / 2
                val startY = (h - cell * 4) / 2
                // A partially filled 4x4 board with one highlighted 2x2 box.
                val box = setOf(0 to 0, 0 to 1, 1 to 0, 1 to 1)
                for (r in 0 until 4) {
                    for (c in 0 until 4) {
                        val inBox = (r to c) in box
                        drawRoundRect(
                            color = if (inBox) Color(0xFF2C3440) else Color(0xFF223040),
                            topLeft = Offset(startX + c * cell + 2f, startY + r * cell + 2f),
                            size = Size(cell - 4f, cell - 4f),
                            cornerRadius = CornerRadius(4f, 4f),
                        )
                        if ((r + c) % 3 == 0) {
                            drawRoundRect(
                                color = Color(0xFF90CAF9),
                                topLeft = Offset(startX + c * cell + cell * 0.28f, startY + r * cell + cell * 0.28f),
                                size = Size(cell * 0.44f, cell * 0.44f),
                                cornerRadius = CornerRadius(3f, 3f),
                            )
                        }
                    }
                }
            },
        ),
        SimpleGamePlugin(
            mode = PlayableMode.PIXEL_BLASTER,
            category = GameCategory.ACTION,
            accentColor = Color(0xFFAB47BC),
            vmClass = PixelBlasterViewModel::class.java,
            onBackgroundChanged = { vm, inBg -> vm.setInBackground(inBg) },
            render = { vm, onBack -> PixelBlasterScreen(viewModel = vm, onBack = onBack) },
            previewDrawer = {
                val w = size.width
                val h = size.height
                drawRect(Color(0xFF181E2C))
                // Pixel-art target cluster.
                val cell = w * 0.13f
                val startX = (w - cell * 4) / 2f
                val startY = h * 0.10f
                val pixels = listOf(0 to 0, 1 to 0, 2 to 0, 1 to 1, 3 to 1, 0 to 2, 2 to 2, 3 to 2)
                val palette = listOf(Color(0xFFE53935), Color(0xFF1E88E5), Color(0xFF2E7D32), Color(0xFFFDD835))
                for ((c, r) in pixels) {
                    drawRoundRect(
                        color = palette[(r * 2 + c) % palette.size],
                        topLeft = Offset(startX + c * cell + 1.5f, startY + r * cell + 1.5f),
                        size = Size(cell - 3f, cell - 3f),
                        cornerRadius = CornerRadius(2f, 2f),
                    )
                }
                // Belt strip with loaded blasters.
                drawRoundRect(Color(0xFF2A3448), Offset(w * 0.08f, h * 0.68f), Size(w * 0.84f, h * 0.18f), CornerRadius(9f, 9f))
                for (i in 0 until 4) {
                    drawRoundRect(
                        color = palette[i],
                        topLeft = Offset(w * (0.13f + i * 0.19f), h * 0.71f),
                        size = Size(w * 0.11f, h * 0.12f),
                        cornerRadius = CornerRadius(4f, 4f),
                    )
                }
            },
        ),
        SimpleGamePlugin(
            mode = PlayableMode.CARGO_SORT,
            category = GameCategory.STRATEGY,
            accentColor = Color(0xFF7E57C2),
            vmClass = CargoSortViewModel::class.java,
            onBackgroundChanged = { vm, inBg -> vm.setInBackground(inBg) },
            render = { vm, onBack -> CargoSortScreen(viewModel = vm, onBack = onBack) },
            previewDrawer = {
                val w = size.width
                val h = size.height
                drawRect(Color(0xFF1B2434))
                val r = minOf(w, h) * 0.30f
                val c = Offset(w / 2f, h / 2f)
                drawCircle(Color(0xFF334157), r, c, style = Stroke(width = 14f))
                // Source entrance and boxes riding the loop.
                drawCircle(Color(0xFF66BB6A), 7f, Offset(c.x, c.y - r))
                drawCircle(Color(0xFFEF5350), 8f, Offset(c.x + r * 0.87f, c.y + r * 0.5f))
                drawCircle(Color(0xFFFDD835), 8f, Offset(c.x - r * 0.87f, c.y + r * 0.5f))
                drawCircle(Color(0xFF26C6DA), 8f, Offset(c.x, c.y + r))
                // Two receiver pads on the ring.
                drawRoundRect(Color(0xFF42A5F5), Offset(c.x + r - 9f, c.y - 9f), Size(18f, 18f), CornerRadius(5f, 5f))
                drawRoundRect(Color(0xFFAB47BC), Offset(c.x - r - 9f, c.y - 9f), Size(18f, 18f), CornerRadius(5f, 5f))
            },
        ),
        SimpleGamePlugin(
            mode = PlayableMode.SCENE_FIX,
            category = GameCategory.PUZZLE,
            accentColor = Color(0xFF9575CD),
            vmClass = SceneFixViewModel::class.java,
            render = { vm, onBack -> SceneFixScreen(viewModel = vm, onBack = onBack) },
            previewDrawer = {
                val w = size.width
                val h = size.height
                drawRect(Color(0xFF201A16))
                // Dark scene grid.
                val cell = w * 0.13f
                val startX = (w - cell * 5) / 2f
                val startY = h * 0.08f
                for (r in 0 until 5) {
                    for (c in 0 until 5) {
                        drawRoundRect(
                            color = Color(0xFF2B241E),
                            topLeft = Offset(startX + c * cell + 2f, startY + r * cell + 2f),
                            size = Size(cell - 4f, cell - 4f),
                            cornerRadius = CornerRadius(4f, 4f),
                        )
                    }
                }
                // Ghost outlines: a sun cross to draw and a window rect to draw.
                val sunX = startX + cell * 2.5f
                val sunY = startY + cell * 1.5f
                val arm = cell * 0.55f
                drawLine(Color(0xFF4FC3F7), Offset(sunX - arm, sunY), Offset(sunX + arm, sunY), strokeWidth = 5f, cap = StrokeCap.Round)
                drawLine(Color(0xFF4FC3F7), Offset(sunX, sunY - arm), Offset(sunX, sunY + arm), strokeWidth = 5f, cap = StrokeCap.Round)
                drawRect(Color(0xFFFFB74D), Offset(startX + cell * 3.0f, startY + cell * 3.0f), Size(cell * 1.5f, cell * 1.1f), style = Stroke(width = 5f))
                // A mistake smudge.
                drawLine(Color(0xFF5D4037), Offset(startX + cell * 0.5f, startY + cell * 3.4f), Offset(startX + cell * 1.5f, startY + cell * 4.3f), strokeWidth = 6f, cap = StrokeCap.Round)
                // Tool chips: pencil, eraser, place item.
                val chipColors = listOf(Color(0xFFFDD835), Color(0xFFECEFF1), Color(0xFF26A69A))
                for (i in 0 until 3) {
                    drawRoundRect(
                        color = chipColors[i],
                        topLeft = Offset(w * (0.18f + i * 0.24f), h * 0.78f),
                        size = Size(w * 0.16f, h * 0.13f),
                        cornerRadius = CornerRadius(8f, 8f),
                    )
                }
            },
        ),
    )

    private val byModeMap: Map<PlayableMode, AppGamePlugin> = plugins.associateBy { it.mode }

    fun byMode(mode: PlayableMode): AppGamePlugin =
        byModeMap[mode] ?: error("No AppGamePlugin registered for $mode")

    fun pluginsFor(category: GameCategory): List<AppGamePlugin> =
        if (category == GameCategory.ALL) plugins else plugins.filter { it.category == category }
}

private class SimpleGamePlugin<VM : ViewModel>(
    override val mode: PlayableMode,
    override val category: GameCategory,
    override val accentColor: Color,
    private val vmClass: Class<VM>,
    private val scoreBasedBadge: Boolean = false,
    private val onBackgroundChanged: ((VM, Boolean) -> Unit)? = null,
    private val previewDrawer: DrawScope.() -> Unit,
    private val render: @Composable (VM, () -> Unit) -> Unit,
) : AppGamePlugin {

    override fun drawPreview(scope: DrawScope) {
        scope.previewDrawer()
    }

    override fun progressBadge(context: Context): String? {
        val progress = HubProgressStore(context).load(mode.id)
        return if (scoreBasedBadge) {
            if (progress.bestScore > 0L) "Best ${progress.bestScore}" else null
        } else {
            val shownLevel = maxOf(progress.currentLevel, progress.bestLevel)
            if (shownLevel > 0) "Lv ${shownLevel + 1}" else null
        }
    }

    @Composable
    override fun Screen(
        owner: ComponentActivity,
        isForeground: Boolean,
        onBack: () -> Unit,
    ) {
        val vm = ViewModelProvider(owner)[vmClass]
        if (onBackgroundChanged != null) {
            DisposableEffect(vm, isForeground) {
                onBackgroundChanged.invoke(vm, !isForeground)
                onDispose {
                    onBackgroundChanged.invoke(vm, true)
                }
            }
        }
        render(vm, onBack)
    }
}
