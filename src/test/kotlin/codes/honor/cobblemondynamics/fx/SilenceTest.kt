package codes.honor.cobblemondynamics.fx

import com.google.gson.JsonParser
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/**
 * The approver's play-test ruling (2026-11-10): all work is silent. A model's `cry` animation plays the Pokémon's cry, so no role file
 * and no fixed effect may name it, and the role loader rejects it.
 */
class SilenceTest {
    private val root = File(System.getProperty("cd.projectDir"))

    @Test
    fun `CD-FX-09 no role file in the repository names cry`() {
        val files = File(root, "src").walkTopDown().filter { it.extension == "json" && it.parentFile.name == "roles" }.toList()
        assertTrue(files.size > 10, "found only ${files.size} role files")
        for (file in files) {
            val animations = JsonParser.parseString(file.readText()).asJsonObject.getAsJsonObject("effect").getAsJsonArray("animations")
            assertFalse(animations.any { it.asString.equals("cry", ignoreCase = true) }, "${file.path} names cry")
        }
    }

    @Test
    fun `CD-FX-09 no fixed effect of the fx package names cry`() {
        assertFalse(HealEffect.FALLBACK_ANIMATIONS.any { it.equals("cry", ignoreCase = true) })
        val sources = File(root, "src/main/kotlin/codes/honor/cobblemondynamics/fx").listFiles { f -> f.extension == "kt" }.orEmpty()
        assertTrue(sources.isNotEmpty())
        for (file in sources) assertFalse(CRY.containsMatchIn(file.readText()), "${file.name} names the cry animation")
    }

    /** ADR-0019, decision 11: a freeze sets the ice with `Level.setBlock`, which plays nothing, so no water source makes a sound. */
    @Test
    fun `CD-FRZ-14 CD-FX-09 the water sources make no sound, post no break event and use no fake player`() {
        val dir = File(root, "src/main/kotlin/codes/honor/cobblemondynamics/handler/water")
        val sources = dir.listFiles { f -> f.extension == "kt" }.orEmpty()
        assertTrue(sources.size >= 4, "found only ${sources.size} water sources")
        for (file in sources) {
            val text = file.readText()
            for (name in SOUND_CALLS + "BreakEvent" + "FakePlayer") assertFalse(name in text, "${file.name} names $name")
        }
    }

    /** ADR-0015: a pick sets the plant's state itself, and a harvest drops its loot with no break, so no farming source makes a sound. */
    @Test
    fun `CD-CRP-14 CD-FX-09 the farming sources make no sound`() {
        val dir = File(root, "src/main/kotlin/codes/honor/cobblemondynamics/handler/farming")
        val sources = dir.listFiles { f -> f.extension == "kt" }.orEmpty()
        assertTrue(sources.size >= 10, "found only ${sources.size} farming sources")
        for (file in sources) {
            val text = file.readText()
            for (name in SOUND_CALLS) assertFalse(name in text, "${file.name} names $name")
        }
    }

    /**
     * ADR-0017, decision 12: a fell removes each block with `Level.setBlock` and drops its loot itself, so no tree source makes a sound or
     * posts the break event that TreeChop and the claim mods hear.
     */
    @Test
    fun `CD-LUM-21 CD-FX-09 the tree sources make no sound and post no break event`() {
        val dir = File(root, "src/main/kotlin/codes/honor/cobblemondynamics/handler/tree")
        val sources = dir.listFiles { f -> f.extension == "kt" }.orEmpty()
        assertTrue(sources.size >= 10, "found only ${sources.size} tree sources")
        for (file in sources) {
            val text = file.readText()
            for (name in SOUND_CALLS + "BreakEvent") assertFalse(name in text, "${file.name} names $name")
        }
    }

    /** ADR-0015, the 1.2.1 amendment: a pick sets the fruit's state and drops its loot itself, as a harvest does. */
    @Test
    fun `CD-PCK-11 CD-FX-09 a pick makes no sound, posts no break event and uses no fake player`() {
        val dir = File(root, "src/main/kotlin/codes/honor/cobblemondynamics/handler/farming")
        for (name in listOf("PickerHandler.kt", "PickerRules.kt")) {
            val file = File(dir, name)
            assertTrue(file.isFile, "CD-PCK-11: no ${file.path}")
            val text = file.readText()
            for (call in SOUND_CALLS + "BreakEvent" + "FakePlayer") assertFalse(call in text, "CD-PCK-11: $name names $call")
        }
    }

    /** ADR 0025, decision 5: a dig sets the site's state and drops its loot itself, so no archaeology or site source makes a sound. */
    @Test
    fun `CD-ARC-06 CD-FX-09 a dig makes no sound, posts no break event and uses no fake player`() {
        for (path in listOf("handler/archaeology", "site")) {
            val dir = File(root, "src/main/kotlin/codes/honor/cobblemondynamics/$path")
            val sources = dir.listFiles { f -> f.extension == "kt" }.orEmpty()
            assertTrue(sources.isNotEmpty(), "no sources in $path")
            for (file in sources) {
                val text = file.readText()
                for (name in SOUND_CALLS + "BreakEvent" + "FakePlayer") assertFalse(name in text, "${file.name} names $name")
            }
        }
    }

    private companion object {
        val CRY = Regex("\"cry\"", RegexOption.IGNORE_CASE)

        /** A level event plays its sound on the client, and a block's use method or a break plays the block's own sound. */
        val SOUND_CALLS = listOf("levelEvent", "playSound", "destroyBlock", "useWithoutItem", "useItemOn", "attemptShear")
    }
}
