package com.thedirepack.shittygameapp.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppGameRegistryTest {
    @Test
    fun everyPlayableModeHasExactlyOneRegisteredPlugin() {
        val registeredModes = AppGameRegistry.plugins.map { it.mode }
        assertEquals(PlayableMode.entries.size, registeredModes.distinct().size)
        for (mode in PlayableMode.entries) {
            val plugin = AppGameRegistry.byMode(mode)
            assertNotNull(plugin)
            assertEquals(mode, plugin.mode)
        }
    }

    @Test
    fun categoryFiltersPartitionAllPlugins() {
        val all = AppGameRegistry.pluginsFor(GameCategory.ALL)
        assertEquals(AppGameRegistry.plugins.size, all.size)

        val specificCategories = GameCategory.entries.filter { it != GameCategory.ALL }
        var partitionedCount = 0
        for (category in specificCategories) {
            val list = AppGameRegistry.pluginsFor(category)
            assertTrue("Category $category should contain at least one game", list.isNotEmpty())
            assertTrue(list.all { it.category == category })
            partitionedCount += list.size
        }
        assertEquals(all.size, partitionedCount)
    }
}
