package com.thedirepack.shittygameapp.game

import androidx.annotation.StringRes
import com.thedirepack.shittygameapp.R

/** Playable minigames exposed in the mode hub. Limited strictly to complete vertical slices. */
enum class PlayableMode(
    val id: String,
    @param:StringRes val titleRes: Int,
    @param:StringRes val descriptionRes: Int,
) {
    ANT_ART("ant_art", R.string.mode_ant_art_title, R.string.mode_ant_art_desc),
    STACK_SORT("stack_sort", R.string.mode_stack_sort_title, R.string.mode_stack_sort_desc),
    SAND_BLOCKS("sand_blocks", R.string.mode_sand_blocks_title, R.string.mode_sand_blocks_desc),
    SANDTRIX("sandtrix", R.string.mode_sandtrix_title, R.string.mode_sandtrix_desc),
    TOWER_WAR("tower_war", R.string.mode_tower_war_title, R.string.mode_tower_war_desc),
    CONNECT_PAIRS("connect_pairs", R.string.mode_connect_pairs_title, R.string.mode_connect_pairs_desc),
    BLOCK_EXIT("block_exit", R.string.mode_block_exit_title, R.string.mode_block_exit_desc),
    ARROW_ESCAPE("arrow_escape", R.string.mode_arrow_escape_title, R.string.mode_arrow_escape_desc),
    SHAPE_BOARD("shape_board", R.string.mode_shape_board_title, R.string.mode_shape_board_desc),
    TRAY_TRIPLES("tray_triples", R.string.mode_tray_triples_title, R.string.mode_tray_triples_desc),
    PARKING_LOOP("parking_loop", R.string.mode_parking_loop_title, R.string.mode_parking_loop_desc),
    ROPE_RELEASE("rope_release", R.string.mode_rope_release_title, R.string.mode_rope_release_desc),
    COLLECT_RUN("collect_run", R.string.mode_collect_run_title, R.string.mode_collect_run_desc),
    CROWD_LANES("crowd_lanes", R.string.mode_crowd_lanes_title, R.string.mode_crowd_lanes_desc),
    MERGE_DROP("merge_drop", R.string.mode_merge_drop_title, R.string.mode_merge_drop_desc),
    REGION_LOGIC("region_logic", R.string.mode_region_logic_title, R.string.mode_region_logic_desc),
    PIXEL_BLASTER("pixel_blaster", R.string.mode_pixel_blaster_title, R.string.mode_pixel_blaster_desc),
    CARGO_SORT("cargo_sort", R.string.mode_cargo_sort_title, R.string.mode_cargo_sort_desc),
    SCENE_FIX("scene_fix", R.string.mode_scene_fix_title, R.string.mode_scene_fix_desc),
    ;

    companion object {
        fun fromId(id: String?): PlayableMode? = entries.firstOrNull { it.id == id }
    }
}
