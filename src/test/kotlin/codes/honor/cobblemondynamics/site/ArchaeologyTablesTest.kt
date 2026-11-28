package codes.honor.cobblemondynamics.site

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/**
 * CD-ARC-10: the 4 theme tables of ADR 0025, parsed as the loot system reads them. Each table reference is a leaf, and the chance of
 * a leaf is the product of the entry weights on its path. Every leaf is a table of the vanilla or the Cobblemon jar on the test
 * classpath that gives one item on each roll, so the chance of a leaf is the chance of a find from it.
 */
class ArchaeologyTablesTest {
    private val root = File(System.getProperty("cd.projectDir"), "src/main/resources/data/cobblemon_dynamics/loot_table/archaeology/site")

    private fun table(theme: String): JsonObject {
        val file = File(root, "$theme.json")
        assertTrue(file.isFile, "missing ${file.path}")
        return JsonParser.parseString(file.readText()).asJsonObject
    }

    /** The chance of each table that [table] rolls into on one roll of its one pool, with "" for an empty entry. */
    private fun leaves(table: JsonObject, chance: Double = 1.0, into: MutableMap<String, Double> = LinkedHashMap()): Map<String, Double> {
        val pools = table.getAsJsonArray("pools")
        assertEquals(1, pools.size(), "a theme table or an inline table has ${pools.size()} pools")
        val pool = pools[0].asJsonObject
        assertEquals(1.0, pool.get("rolls").asDouble, "a pool rolls ${pool.get("rolls")} times")
        assertTrue(!pool.has("bonus_rolls") || pool.get("bonus_rolls").asDouble == 0.0, "a pool has bonus rolls")
        assertTrue(!pool.has("conditions") && !pool.has("functions"), "a pool has conditions or functions")
        val entries = pool.getAsJsonArray("entries").map { it.asJsonObject }
        val total = entries.sumOf { weight(it) }
        for (entry in entries) {
            assertTrue(!entry.has("conditions"), "an entry has conditions: $entry")
            val p = chance * weight(entry) / total
            when (val type = entry.get("type").asString) {
                "minecraft:empty" -> into.merge("", p, Double::plus)

                "minecraft:loot_table" -> {
                    val value: JsonElement = entry.get("value")
                    if (value.isJsonPrimitive) into.merge(value.asString, p, Double::plus) else leaves(value.asJsonObject, p, into)
                }

                else -> error("an entry has the type $type")
            }
        }
        return into
    }

    private fun weight(entry: JsonObject): Int = entry.get("weight")?.asInt ?: 1

    private fun groupOf(ref: String): String = when {
        ref.isEmpty() -> NOTHING
        ref == "minecraft:archaeology/trail_ruins_rare" || ref.startsWith("cobblemon:fossils/rare/") -> RARE
        ref.startsWith("cobblemon:fossils/uncommon/") -> UNCOMMON
        else -> COMMON
    }

    /** The table of the jar on the test classpath, which must give exactly one item on each roll. */
    private fun assertGivesOneItem(ref: String) {
        val (namespace, path) = ref.split(':')
        val resource = "data/$namespace/loot_table/$path.json"
        val url = javaClass.classLoader.getResource(resource)
        assertNotNull(url, "$ref has no table in the vanilla or the Cobblemon jar ($resource)")
        val json = JsonParser.parseString(url!!.readText()).asJsonObject
        assertEquals("minecraft:archaeology", json.get("type").asString, "$ref is not an archaeology table")
        val pools = json.getAsJsonArray("pools")
        assertEquals(1, pools.size(), "$ref has ${pools.size()} pools")
        val pool = pools[0].asJsonObject
        assertEquals(1.0, pool.get("rolls").asDouble, "$ref rolls ${pool.get("rolls")} times")
        for (entry in pool.getAsJsonArray("entries").map { it.asJsonObject }) {
            assertEquals("minecraft:item", entry.get("type").asString, "$ref has the entry $entry")
            assertTrue(!entry.has("conditions"), "$ref has an entry with conditions: $entry")
        }
    }

    @Test
    fun `CD-ARC-10 each theme finds something on 1 dig in 2, and a rare item on 1 dig in 200`() {
        for (theme in THEMES.keys) {
            val leaves = leaves(table(theme))
            val groups = leaves.entries.groupBy({ groupOf(it.key) }, { it.value }).mapValues { it.value.sum() }
            assertEquals(0.50, groups.getValue(NOTHING), 1e-12, "$theme: nothing")
            assertEquals(0.39, groups.getValue(COMMON), 1e-12, "$theme: common")
            assertEquals(0.105, groups.getValue(UNCOMMON), 1e-12, "$theme: uncommon")
            assertEquals(0.005, groups.getValue(RARE), 1e-12, "$theme: rare")
            assertEquals(0.5, 1.0 - groups.getValue(NOTHING), 1e-12, "$theme: the find chance")
            assertEquals(0.01, groups.getValue(RARE) / (1.0 - groups.getValue(NOTHING)), 1e-12, "$theme: the rare share of finds")
        }
    }

    @Test
    fun `CD-ARC-10 each group spreads its chance evenly over its tables`() {
        for (theme in THEMES.keys) {
            val byGroup = leaves(table(theme)).entries.filter { it.key.isNotEmpty() }.groupBy { groupOf(it.key) }
            for ((group, entries) in byGroup) {
                val first = entries.first().value
                for ((ref, p) in entries) assertEquals(first, p, 1e-12, "$theme: $ref has another share of the $group group")
            }
        }
    }

    @Test
    fun `CD-ARC-10 each theme holds the vanilla and Cobblemon tables of ADR 0025`() {
        val rare = listOf("minecraft:archaeology/trail_ruins_rare") + RARE_FOSSILS.map { "cobblemon:fossils/rare/$it" }
        for ((theme, contents) in THEMES) {
            val (vanilla, structures) = contents
            val refs = leaves(table(theme)).keys.filter { it.isNotEmpty() }.groupBy(::groupOf)
            val common = vanilla.map { "minecraft:archaeology/$it" } + structures.map { "cobblemon:fossils/common/prehistoric_$it" }
            assertEquals(common.toSet(), refs.getValue(COMMON).toSet(), "$theme: common")
            assertEquals(structures.map { "cobblemon:fossils/uncommon/prehistoric_$it" }.toSet(), refs.getValue(UNCOMMON).toSet(), theme)
            assertEquals(rare.toSet(), refs.getValue(RARE).toSet(), "$theme: rare")
        }
        val all = THEMES.values.flatMap { it.second }
        assertEquals(23, all.size, "the themes hold ${all.size} structure tables")
        assertEquals(23, all.toSet().size, "a structure table is in two themes")
    }

    @Test
    fun `CD-ARC-10 every referenced table exists in the vanilla or the Cobblemon jar and gives one item on each roll`() {
        val refs = THEMES.keys.flatMap { leaves(table(it)).keys }.filter { it.isNotEmpty() }.toSet()
        assertEquals(6 + 23 * 2 + RARE_FOSSILS.size, refs.size, "the tables reference ${refs.size} tables")
        for (ref in refs) assertGivesOneItem(ref)
    }

    @Test
    fun `CD-ARC-10 each theme table is an archaeology table with its own random sequence`() {
        for (theme in THEMES.keys) {
            val json = table(theme)
            assertEquals("minecraft:archaeology", json.get("type").asString, theme)
            assertEquals("cobblemon_dynamics:archaeology/site/$theme", json.get("random_sequence").asString, theme)
        }
        assertEquals(THEMES.keys, SiteTheme.entries.map { it.path }.toSet())
    }

    @Test
    fun `CD-ARC-10 the biome tags hold the frozen, ocean and desert biomes`() {
        val tags =
            File(System.getProperty("cd.projectDir"), "src/main/resources/data/cobblemon_dynamics/tags/worldgen/biome/archaeology_site")
        fun values(name: String): List<String> =
            JsonParser.parseString(File(tags, "$name.json").readText()).asJsonObject.getAsJsonArray("values").map { it.asString }
        assertTrue("#c:is_snowy" in values("frozen") && "minecraft:frozen_ocean" in values("frozen"), "frozen: ${values("frozen")}")
        assertTrue("#c:is_ocean" in values("ocean"), "ocean: ${values("ocean")}")
        assertTrue("#c:is_desert" in values("desert") && "#c:is_badlands" in values("desert"), "desert: ${values("desert")}")
        assertEquals(setOf("frozen.json", "ocean.json", "desert.json"), tags.listFiles().orEmpty().map { it.name }.toSet())
    }

    private companion object {
        const val NOTHING = "nothing"
        const val COMMON = "common"
        const val UNCOMMON = "uncommon"
        const val RARE = "rare"

        /** Each theme's vanilla tables and Cobblemon structure tables, as the table of ADR 0025, decision 10 lists them. */
        val THEMES: Map<String, Pair<List<String>, List<String>>> = mapOf(
            "frozen" to (listOf("ocean_ruin_cold") to listOf("frozen_pond", "frozen_spike")),
            "ocean" to (
                listOf("ocean_ruin_warm") to
                    listOf("submerged_impact", "submerged_spike", "underwater_fissure", "hydrothermal_vents", "vibrant_hydrothermal_vents")
                ),
            "desert" to (listOf("desert_pyramid", "desert_well") to listOf("sandy_den", "sunscorched_den", "sunscorched_remains")),
            "default" to (
                listOf("trail_ruins_common") to listOf(
                    "birch_tree", "dripstone_oasis", "enhydro_agate", "eroded_pillar", "lush_den", "mossy_pond", "mud_pit", "oak_tree",
                    "powdered_deposit", "preserved_skeleton", "rooted_pit", "spruce_tree", "suspicious_mound",
                )
                ),
        )

        val RARE_FOSSILS = listOf(
            "armor_fossil", "bird_fossil", "claw_fossil", "cover_fossil", "dino_fossil", "dome_fossil", "drake_fossil", "fish_fossil",
            "helix_fossil", "jaw_fossil", "old_amber_fossil", "plume_fossil", "root_fossil", "sail_fossil", "skull_fossil",
            "galar_top_fossils", "galar_bottom_fossils",
        )
    }
}
