package codes.honor.cobblemondynamics.registry

import codes.honor.cobblemondynamics.site.SiteState
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import net.minecraft.world.level.block.BaseEntityBlock
import net.minecraft.world.level.block.BrushableBlock
import net.minecraft.world.level.block.FallingBlock
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BrushableBlockEntity
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/**
 * CD-ARC-01: the Archaeological Site's block, item, block entity, state and tag, as the classes and the data files hold them. Unit
 * tests have no registries, so `ArchaeologySiteTests` reads the real registries, the creative tab and a placed site.
 */
class RegistryTest {
    private val resources = File(System.getProperty("cd.projectDir"), "src/main/resources")

    /** The classes, loaded without their static initializers, which read the registries. */
    private fun load(name: String): Class<*> = Class.forName("codes.honor.cobblemondynamics.site.$name", false, javaClass.classLoader)

    private fun json(path: String): JsonObject {
        val file = File(resources, path)
        assertTrue(file.isFile, "missing $path")
        return JsonParser.parseString(file.readText()).asJsonObject
    }

    @Test
    fun `CD-ARC-01 the site is a block entity block that never falls and that a brush does not dig`() {
        val block = load("ArchaeologySiteBlock")
        assertTrue(BaseEntityBlock::class.java.isAssignableFrom(block), "the site is no BaseEntityBlock")
        assertFalse(FallingBlock::class.java.isAssignableFrom(block), "the site is a FallingBlock")
        assertFalse(BrushableBlock::class.java.isAssignableFrom(block), "the site is a BrushableBlock")
        val entity = load("ArchaeologySiteBlockEntity")
        assertTrue(BlockEntity::class.java.isAssignableFrom(entity), "the site's block entity is no BlockEntity")
        assertFalse(BrushableBlockEntity::class.java.isAssignableFrom(entity), "the site's block entity is a BrushableBlockEntity")
    }

    /** `EntityBlock.getTicker` gives no ticker unless a block overrides it, and the site's block entity has no tick method. */
    @Test
    fun `CD-ARC-01 CD-ARC-09 the site's block entity never ticks`() {
        val block = load("ArchaeologySiteBlock")
        assertFalse(block.declaredMethods.any { it.name == "getTicker" }, "the site overrides getTicker")
        val entity = load("ArchaeologySiteBlockEntity")
        assertFalse(entity.declaredMethods.any { it.name.contains("tick", ignoreCase = true) }, "the site's block entity has a tick method")
    }

    @Test
    fun `CD-ARC-01 the site has the boolean state excavated`() {
        assertEquals("excavated", SiteState.EXCAVATED.name)
        assertEquals(listOf(false, true), SiteState.EXCAVATED.possibleValues.sorted())
        val variants = json("assets/cobblemon_dynamics/blockstates/archaeological_site.json").getAsJsonObject("variants")
        assertEquals(setOf("excavated=false", "excavated=true"), variants.keySet())
        assertEquals("cobblemon_dynamics:block/archaeological_site", variants.getAsJsonObject("excavated=false").get("model").asString)
        assertEquals(
            "cobblemon_dynamics:block/archaeological_site_excavated",
            variants.getAsJsonObject("excavated=true").get("model").asString,
        )
    }

    @Test
    fun `CD-ARC-01 a shovel mines the site`() {
        val values = json("data/minecraft/tags/block/mineable/shovel.json").getAsJsonArray("values").map { it.asString }
        assertTrue("cobblemon_dynamics:archaeological_site" in values, "mineable/shovel holds $values")
    }

    /** CD-ARC-11: the block's loot table copies the time left from the block entity to the dropped item. */
    @Test
    fun `CD-ARC-01 CD-ARC-11 the site drops itself with the time left`() {
        val table = json("data/cobblemon_dynamics/loot_table/blocks/archaeological_site.json")
        assertEquals("minecraft:block", table.get("type").asString)
        val entry = table.getAsJsonArray("pools").single().asJsonObject.getAsJsonArray("entries").single().asJsonObject
        assertEquals("cobblemon_dynamics:archaeological_site", entry.get("name").asString)
        val copy = entry.getAsJsonArray("functions").single().asJsonObject
        assertEquals("minecraft:copy_components", copy.get("function").asString)
        assertEquals("block_entity", copy.get("source").asString)
        assertEquals(listOf("cobblemon_dynamics:site_regen_remaining"), copy.getAsJsonArray("include").map { it.asString })
    }

    @Test
    fun `CD-ARC-01 the site and its item have names`() {
        val lang = json("assets/cobblemon_dynamics/lang/en_us.json")
        assertEquals("Archaeological Site", lang.get("block.cobblemon_dynamics.archaeological_site")?.asString)
    }
}
