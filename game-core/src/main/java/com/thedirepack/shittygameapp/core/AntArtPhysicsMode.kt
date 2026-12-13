package com.thedirepack.shittygameapp.core

/**
 * Target-selection physics for the Ant Art runtime.
 *
 * - [CLASSIC_TOP_DOWN]: a pixel is workable when any four-cardinal neighbor is empty
 *   or outside the grid; the first match in row-major (top-down) order is taken. This
 *   is the original behavior and stays the default, so every existing call site and
 *   generated level keeps playing exactly as before.
 * - [PERIMETER_BOTTOM_UP]: the nest sits at the bottom, so ants eat from the outer
 *   edge inward: a pixel is workable when it lies on the grid boundary or touches
 *   empty space that floods in from the boundary, and matches are taken bottom-up.
 *   Interior pockets sealed behind intact pixels are unreachable, and stall detection
 *   uses the same rule so the game can never loop on a job without workable targets.
 */
enum class AntArtPhysicsMode { CLASSIC_TOP_DOWN, PERIMETER_BOTTOM_UP }
