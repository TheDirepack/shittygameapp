package com.thedirepack.shittygameapp.levelgen

/** Cell value for empty space in planner work arrays. */
internal const val EMPTY_CELL = 0

/**
 * Plans the order in which the ant-art game can clear a target one color at a time,
 * and repairs art whose colors mutually enclose each other.
 *
 * A color can be cleared by one sequential job exactly when every four-connected
 * component of that color touches empty space or the grid edge at the start of its
 * phase: removing an exposed pixel cascades exposure through its component, while a
 * fully enclosed component can never gain exposure while its own color is the only
 * one being removed. [plan] greedily clears qualifying colors (lowest id first)
 * until the target is empty and reports the colors cleared before the round that got
 * stuck. [repairOne] recolors the first enclosed component (analyzed with those
 * cleared colors counted as empty space) into the color of one of its neighbors,
 * which strictly reduces the number of enclosed components, so bounded
 * repair-and-replan rounds always converge. Repairs only ever recolor: they never
 * add, remove, or move pixels.
 */
internal object PhasePlanner {
    /** A completed clear order, or the colors cleared before the round that got stuck. */
    internal sealed interface ClearPlan {
        data class Complete(val order: List<Int>) : ClearPlan

        class Stuck(val clearedOrder: List<Int>) : ClearPlan
    }

    fun plan(pixels: IntArray, width: Int, height: Int, colorCount: Int): ClearPlan {
        require(pixels.size == width * height)
        val work = pixels.copyOf()
        val pending = BooleanArray(colorCount + 1)
        for (value in work) {
            require(value in EMPTY_CELL..colorCount) { "cell value $value outside palette $EMPTY_CELL..$colorCount" }
            if (value != EMPTY_CELL) pending[value] = true
        }
        val order = ArrayList<Int>()
        while (pending.any { it }) {
            var chosen = -1
            for (color in 1..colorCount) {
                if (pending[color] && firstEnclosedComponent(work, width, height, color, ::isEmptyCell) == null) {
                    chosen = color
                    break
                }
            }
            if (chosen < 0) return ClearPlan.Stuck(order.toList())
            for (index in work.indices) {
                if (work[index] == chosen) work[index] = EMPTY_CELL
            }
            pending[chosen] = false
            order += chosen
        }
        return ClearPlan.Complete(order)
    }

    /**
     * Recolors the first enclosed component of a not-yet-cleared color (lowest color
     * id, first in row-major order) into the color of one of its neighbors and
     * returns true. Returns false when no enclosed component exists. [clearedOrder]
     * lists colors already claimed by earlier planning rounds; their cells count as
     * empty space here. With [horizontallySymmetric], the horizontally mirrored cell
     * is recolored with the same value, so symmetric art stays symmetric.
     */
    fun repairOne(
        pixels: IntArray,
        width: Int,
        height: Int,
        colorCount: Int,
        clearedOrder: List<Int>,
        horizontallySymmetric: Boolean,
    ): Boolean {
        require(pixels.size == width * height)
        val cleared = BooleanArray(colorCount + 1)
        for (color in clearedOrder) {
            require(color in 1..colorCount) { "cleared color $color outside palette 1..$colorCount" }
            cleared[color] = true
        }
        val isEmpty: (Int) -> Boolean = { value -> value == EMPTY_CELL || cleared[value] }
        for (color in 1..colorCount) {
            if (cleared[color]) continue
            val enclosed = firstEnclosedComponent(pixels, width, height, color, isEmpty) ?: continue
            val target = neighborColor(pixels, width, height, enclosed, color, isEmpty)
            check(target != EMPTY_CELL) { "enclosed component of color $color has no colored neighbor" }
            for (index in enclosed) {
                if (pixels[index] == color) pixels[index] = target
                if (!horizontallySymmetric) continue
                val mirrored = (index / width) * width + (width - 1 - index % width)
                if (mirrored != index && pixels[mirrored] == color) pixels[mirrored] = target
            }
            return true
        }
        return false
    }

    /** First four-connected component of [color] with no pixel next to empty space or the edge. */
    private fun firstEnclosedComponent(
        pixels: IntArray,
        width: Int,
        height: Int,
        color: Int,
        isEmpty: (Int) -> Boolean,
    ): List<Int>? {
        val visited = BooleanArray(pixels.size)
        val stack = IntArray(pixels.size)
        for (start in pixels.indices) {
            if (pixels[start] != color || visited[start]) continue
            val component = ArrayList<Int>()
            var top = 0
            stack[top++] = start
            visited[start] = true
            var touchesEmpty = false
            while (top > 0) {
                val index = stack[--top]
                component += index
                val row = index / width
                val column = index % width
                if (row == 0 || isEmpty(pixels[index - width])) touchesEmpty = true
                if (row == height - 1 || isEmpty(pixels[index + width])) touchesEmpty = true
                if (column == 0 || isEmpty(pixels[index - 1])) touchesEmpty = true
                if (column == width - 1 || isEmpty(pixels[index + 1])) touchesEmpty = true
                if (row > 0 && pixels[index - width] == color && !visited[index - width]) {
                    visited[index - width] = true
                    stack[top++] = index - width
                }
                if (row < height - 1 && pixels[index + width] == color && !visited[index + width]) {
                    visited[index + width] = true
                    stack[top++] = index + width
                }
                if (column > 0 && pixels[index - 1] == color && !visited[index - 1]) {
                    visited[index - 1] = true
                    stack[top++] = index - 1
                }
                if (column < width - 1 && pixels[index + 1] == color && !visited[index + 1]) {
                    visited[index + 1] = true
                    stack[top++] = index + 1
                }
            }
            if (!touchesEmpty) return component
        }
        return null
    }

    /** First colored neighbor of the component in cell row-major then N/E/S/W order. */
    private fun neighborColor(
        pixels: IntArray,
        width: Int,
        height: Int,
        component: List<Int>,
        color: Int,
        isEmpty: (Int) -> Boolean,
    ): Int {
        for (index in component) {
            val row = index / width
            val column = index % width
            if (row > 0 && uses(pixels[(row - 1) * width + column], color, isEmpty)) {
                return pixels[(row - 1) * width + column]
            }
            if (column < width - 1 && uses(pixels[row * width + column + 1], color, isEmpty)) {
                return pixels[row * width + column + 1]
            }
            if (row < height - 1 && uses(pixels[(row + 1) * width + column], color, isEmpty)) {
                return pixels[(row + 1) * width + column]
            }
            if (column > 0 && uses(pixels[row * width + column - 1], color, isEmpty)) {
                return pixels[row * width + column - 1]
            }
        }
        return EMPTY_CELL
    }

    private fun uses(value: Int, color: Int, isEmpty: (Int) -> Boolean): Boolean =
        !isEmpty(value) && value != color

    private fun isEmptyCell(value: Int): Boolean = value == EMPTY_CELL
}
