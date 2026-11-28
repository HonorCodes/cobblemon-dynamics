package codes.honor.cobblemondynamics.role

import codes.honor.cobblemondynamics.compat.OptionalMods
import codes.honor.cobblemondynamics.engine.WorkSpots
import codes.honor.cobblemondynamics.handler.create.HeatGate
import codes.honor.cobblemondynamics.handler.create.TailwindMath
import codes.honor.cobblemondynamics.handler.create.TailwindParams
import codes.honor.cobblemondynamics.handler.farming.AreaParams
import codes.honor.cobblemondynamics.handler.farming.CultivatorParams
import codes.honor.cobblemondynamics.handler.farming.HarvestClock
import codes.honor.cobblemondynamics.handler.item.TransferParams
import codes.honor.cobblemondynamics.handler.tree.LumberjackParams
import codes.honor.cobblemondynamics.handler.water.FreezerParams
import codes.honor.cobblemondynamics.handler.xp.SoulCollectorParams
import com.google.gson.JsonElement
import com.google.gson.JsonParser
import net.minecraft.world.phys.Vec3
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

class BuiltInRoleFilesTest {
    private data class Row(
        val handler: String,
        val types: Set<String>,
        val autoAssign: Boolean,
        val priority: Int,
        val firstAnimation: String,
    )

    /** The Role table of the spec sheet, by role id. M4 adds the other Phase 1 roles. */
    private val roleTable = mapOf(
        "stoker" to Row("cobblemon_dynamics:furnace", setOf("fire"), true, 0, "ember"),
        "wheel_driver" to Row("cobblemon_dynamics:water_wheel", setOf("water"), true, 0, "watergun"),
        "cranker" to Row("cobblemon_dynamics:hand_crank", setOf("fighting", "normal"), true, 0, "pound"),
        "superheater" to Row("cobblemon_dynamics:burner_heat", setOf("dragon"), true, 10, "dragonbreath"),
        "generator" to Row("cobblemon_dynamics:fe_push", setOf("electric"), true, 0, "thundershock"),
        "crystal_tender" to Row("cobblemon_dynamics:budding", setOf("rock"), true, 0, "rockthrow"),
        "brew_stoker" to Row("cobblemon_dynamics:brewing_fuel", setOf("fire"), true, 10, "ember"),
        "brewer" to Row("cobblemon_dynamics:brewing_speed", setOf("poison"), true, 0, "poisongas"),
        "pump" to Row("cobblemon_dynamics:fluid_fill", setOf("water"), false, 0, "watergun"),
        "muse" to Row("cobblemon_dynamics:enchanting", setOf("fairy"), false, 0, "fairywind"),
        "telekinesis" to Row("cobblemon_dynamics:telekinesis", setOf("psychic"), false, 0, "kinesis"),
        "magnet" to Row("cobblemon_dynamics:magnet", setOf("steel"), false, 0, "special"),
        "fan_catalyst_fire" to Row("cobblemon_dynamics:fan_catalyst", setOf("fire"), false, 0, "firespin"),
        "fan_catalyst_water" to Row("cobblemon_dynamics:fan_catalyst", setOf("water"), false, 0, "bubble"),
        "fan_catalyst_ghost" to Row("cobblemon_dynamics:fan_catalyst", setOf("ghost"), false, 0, "willowisp"),
        "tailwind" to Row("cobblemon_dynamics:tailwind", setOf("flying"), false, 0, "gust"),
        "cultivator" to Row("cobblemon_dynamics:cultivator", setOf("ground"), true, 0, "mudsport"),
        "harvester" to Row("cobblemon_dynamics:harvester", setOf("grass"), true, 0, "razorleaf"),
        "lumberjack" to Row("cobblemon_dynamics:lumberjack", setOf("bug"), false, 0, "aerialace"),
        "freezer" to Row("cobblemon_dynamics:freezer", setOf("ice"), true, 0, "icebeam"),
        "soul_collector" to Row("cobblemon_dynamics:soul_collector", setOf("ghost"), false, 0, "nightshade"),
        "picker" to Row("cobblemon_dynamics:picker", setOf("bug", "flying"), true, 0, "bugbite"),
        "sentry" to Row("cobblemon_dynamics:sentry", setOf("dark"), true, 0, "snarl"),
        "archaeologist" to Row("cobblemon_dynamics:archaeology", setOf("ground"), true, 0, "bulldoze"),
        "stoker_immersiveengineering" to Row("cobblemon_dynamics:ie_furnace", setOf("fire"), true, 0, "ember"),
        "wheel_driver_immersiveengineering" to Row("cobblemon_dynamics:ie_watermill", setOf("water"), true, 0, "watergun"),
        "tailwind_immersiveengineering" to Row("cobblemon_dynamics:ie_windmill", setOf("flying"), false, 0, "gust"),
        "stoker_mekanism" to Row("cobblemon_dynamics:fuelwood_heater", setOf("fire"), true, 0, "ember"),
        "heater_mekanism" to Row("cobblemon_dynamics:mekanism_heat", setOf("fire"), true, 0, "ember"),
        "tailwind_mekanism" to Row("cobblemon_dynamics:wind_generator", setOf("flying"), false, 0, "gust"),
        "stoker_railcraft" to Row("cobblemon_dynamics:railcraft_fuel", setOf("fire"), true, 0, "ember"),
        "stoker_railcraft_boiler" to Row("cobblemon_dynamics:railcraft_firebox", setOf("fire"), false, 0, "ember"),
        "stoker_pneumaticcraft" to Row("cobblemon_dynamics:pnc_compressor", setOf("fire"), true, 0, "ember"),
        "heater_pneumaticcraft" to Row("cobblemon_dynamics:pnc_heat", setOf("fire"), false, 0, "ember"),
        "tailwind_pneumaticcraft" to Row("cobblemon_dynamics:pnc_air", setOf("flying"), false, 0, "gust"),
        "cultivator_botanypots" to Row("cobblemon_dynamics:pot_cultivator", setOf("ground"), true, 0, "mudsport"),
        "harvester_botanypots" to Row("cobblemon_dynamics:pot_harvester", setOf("grass"), true, 0, "razorleaf"),
        "generator_healing_machine" to Row("cobblemon_dynamics:healing_charge", setOf("electric"), true, 0, "thundershock"),
        "brewer_irons_spellbooks" to Row("cobblemon_dynamics:alchemist_cauldron", setOf("poison"), true, 0, "poisongas"),
        // The Stoker on the furnaces of other mods (Task 15 of the 1.2 plan).
        "stoker_ironfurnaces" to Row("cobblemon_dynamics:iron_furnace", setOf("fire"), true, 0, "ember"),
        "stoker_cookingforblockheads" to Row("cobblemon_dynamics:cfb_oven", setOf("fire"), true, 0, "ember"),
        "stoker_forbidden_arcanus" to Row("cobblemon_dynamics:clibano", setOf("fire"), true, 0, "ember"),
        "stoker_cobblemon_incubator" to Row("cobblemon_dynamics:egg_incubator", setOf("fire"), true, 0, "ember"),
        "stoker_ars_nouveau" to Row("cobblemon_dynamics:volcanic_sourcelink", setOf("fire"), true, 0, "ember"),
        // The Cranker on the AE2 Crank and the Superheater on the Liquid Blaze Burner (Task 16 of the 1.2 plan).
        "cranker_ae2" to Row("cobblemon_dynamics:ae2_crank", setOf("fighting", "normal"), true, 0, "pound"),
        "superheater_createaddition" to Row("cobblemon_dynamics:liquid_burner", setOf("dragon"), true, 10, "dragonbreath"),
    )

    /** The role files of other mods that Tasks 15 to 17 of the 1.2 plan add, each with the role whose effect it plays. */
    private val otherModRoles = mapOf(
        "stoker_ironfurnaces" to "stoker",
        "stoker_cookingforblockheads" to "stoker",
        "stoker_forbidden_arcanus" to "stoker",
        "stoker_cobblemon_incubator" to "stoker",
        "stoker_ars_nouveau" to "stoker",
        "cranker_ae2" to "cranker",
        "superheater_createaddition" to "superheater",
    )

    private val fanCatalysts = listOf("fan_catalyst_fire", "fan_catalyst_water", "fan_catalyst_ghost")

    /** The `auto_assign` key as the file writes it, so that a missing key fails as well as `true`. */
    private fun autoAssignKey(name: String): JsonElement? {
        val json = JsonParser.parseString(File(BuiltInRoles.dir, "$name.json").readText())
        return json.asJsonObject.get("auto_assign")
    }

    /**
     * Cobblemon's `watergun` timeline emits the spray and the actor burst from the user, aimed at the target, and only the two
     * `target` particles on the target. Target particles play at the work focus entity, so the spray must be an actor particle.
     */
    @Test
    fun `CD-FX-04 the Wheel Driver sprays from the worker and splashes at the wheel`() {
        val effect = BuiltInRoles.parse("wheel_driver").effect
        assertEquals(listOf("cobblemon:watergun_spray", "cobblemon:watergun_actor"), effect.actorParticles.map { it.toString() })
        assertEquals(listOf("cobblemon:watergun_target", "cobblemon:watergun_targetfoam"), effect.targetParticles.map { it.toString() })
        assertEquals(listOf("watergun", "spray", "beam", "special"), effect.animations)
    }

    /** Cobblemon's `pound` timeline emits both of its particles on the target only. */
    @Test
    fun `CD-FX-04 the Cranker's Pound lands on the crank`() {
        val effect = BuiltInRoles.parse("cranker").effect
        assertEquals(emptyList<String>(), effect.actorParticles.map { it.toString() })
        assertEquals(listOf("cobblemon:pound_target", "cobblemon:pound_targetsparks"), effect.targetParticles.map { it.toString() })
        assertEquals(listOf("pound", "punch", "tail", "physical"), effect.animations)
    }

    /**
     * The approver's play-test ruling (2026-11-10): Flamethrower was too flashy for a loop, so the Stoker casts Ember, as the Brew
     * Stoker does. Cobblemon's `ember` timeline sends the ember from the user, aimed at the target, and only the hit lands on the
     * target.
     */
    @Test
    fun `CD-FX-04 the Stoker's Ember flies from the worker and burns at the furnace`() {
        val effect = BuiltInRoles.parse("stoker").effect
        assertEquals(listOf("cobblemon:ember_actor"), effect.actorParticles.map { it.toString() })
        assertEquals(listOf("cobblemon:ember_target"), effect.targetParticles.map { it.toString() })
        assertEquals(listOf("ember", "fire", "spray", "special"), effect.animations)
    }

    /**
     * The two Ember roles against Cobblemon's own `ember` timeline in its jar: its animation list, the particles that it emits from
     * the user (an `entity_particles` step for the user, the default) and the particles that it emits on the target.
     */
    @Test
    fun `CD-FX-04 every Ember role splits its particles as Cobblemon's ember timeline does`() {
        val ember = MoveTimeline.read("ember")
        for (name in listOf("stoker", "brew_stoker")) {
            val effect = BuiltInRoles.parse(name).effect
            assertEquals(ember.userParticles, effect.actorParticles.map { it.toString() }, name)
            assertEquals(ember.targetParticles, effect.targetParticles.map { it.toString() }, name)
            assertEquals(ember.animations, effect.animations, name)
        }
    }

    /** Cobblemon's `dragonbreath` timeline sends the breath from the user, and only the hit lands on the target. */
    @Test
    fun `CD-FX-04 the Superheater's Dragon Breath streams from the worker and hits the burner`() {
        val effect = BuiltInRoles.parse("superheater").effect
        assertEquals(listOf("cobblemon:dragonbreath_actor"), effect.actorParticles.map { it.toString() })
        assertEquals(listOf("cobblemon:dragonbreath_target"), effect.targetParticles.map { it.toString() })
        assertEquals(listOf("dragonbreath", "spray", "special"), effect.animations)
    }

    /**
     * Cobblemon's `thundershock` timeline emits its sparks, its bolts and the shock from the user, the shock aimed at the target, and
     * three hits on the target only.
     */
    @Test
    fun `CD-FX-04 the Generator's Thunder Shock sparks from the worker and strikes the target`() {
        val effect = BuiltInRoles.parse("generator").effect
        assertEquals(
            listOf("cobblemon:thundershock_actorsparks", "cobblemon:thundershock_actorbolts", "cobblemon:thundershock_actor"),
            effect.actorParticles.map { it.toString() },
        )
        assertEquals(
            listOf("cobblemon:thundershock_target", "cobblemon:thundershock_targetbolts", "cobblemon:thundershock_targetimpact"),
            effect.targetParticles.map { it.toString() },
        )
        assertEquals(listOf("thundershock", "electric", "special"), effect.animations)
    }

    /**
     * Cobblemon's `rockthrow` timeline emits one particle, from the user, aimed at the target. Its hit and its stars are events of
     * that thrown rock, so the client plays them where the rock lands, and the role file names no target particle.
     */
    @Test
    fun `CD-FX-04 the Crystal Tender's Rock Throw is thrown from the worker`() {
        val effect = BuiltInRoles.parse("crystal_tender").effect
        assertEquals(listOf("cobblemon:rockthrow_actor"), effect.actorParticles.map { it.toString() })
        assertEquals(emptyList<String>(), effect.targetParticles.map { it.toString() })
        assertEquals(listOf("rockthrow", "rock", "physical"), effect.animations)
    }

    /** Cobblemon's `ember` timeline sends the ember from the user, aimed at the target, and only the hit lands on the target. */
    @Test
    fun `CD-FX-04 the Brew Stoker's Ember flies from the worker and burns at the stand`() {
        val effect = BuiltInRoles.parse("brew_stoker").effect
        assertEquals(listOf("cobblemon:ember_actor"), effect.actorParticles.map { it.toString() })
        assertEquals(listOf("cobblemon:ember_target"), effect.targetParticles.map { it.toString() })
        assertEquals(listOf("ember", "fire", "spray", "special"), effect.animations)
    }

    /** Cobblemon's `poisongas` timeline sends the gas from the user, aimed at the target, and only the cloud forms on the target. */
    @Test
    fun `CD-FX-04 the Brewer's Poison Gas drifts from the worker and clouds the stand`() {
        val effect = BuiltInRoles.parse("brewer").effect
        assertEquals(listOf("cobblemon:poisongas_actor"), effect.actorParticles.map { it.toString() })
        assertEquals(listOf("cobblemon:poisongas_target"), effect.targetParticles.map { it.toString() })
        assertEquals(listOf("poisongas", "spray", "special"), effect.animations)
    }

    /** The Pump casts the Wheel Driver's Water Gun: the spray and the actor burst from the worker, the splash on the target. */
    @Test
    fun `CD-FX-04 the Pump's Water Gun sprays from the worker and splashes at the target`() {
        val effect = BuiltInRoles.parse("pump").effect
        assertEquals(listOf("cobblemon:watergun_spray", "cobblemon:watergun_actor"), effect.actorParticles.map { it.toString() })
        assertEquals(listOf("cobblemon:watergun_target", "cobblemon:watergun_targetfoam"), effect.targetParticles.map { it.toString() })
        assertEquals(listOf("watergun", "spray", "beam", "special"), effect.animations)
    }

    /** The built-in files are the examples for pack makers, so each one writes both keys of its loop. */
    @Test
    fun `CD-FX-01 every built-in role file idles 40 ticks after its animation, and loops every 40 ticks with none`() {
        for (file in BuiltInRoles.dir.listFiles { f -> f.name.endsWith(".json") }.orEmpty()) {
            val effect = JsonParser.parseString(file.readText()).asJsonObject.getAsJsonObject("effect")
            assertEquals(40, effect.get("idle_ticks")?.asInt, "${file.name} idle_ticks")
            assertEquals(40, effect.get("loop_ticks")?.asInt, "${file.name} loop_ticks")
        }
    }

    @Test
    fun `CD-PMP-02 the Pump role file sets auto_assign to false`() {
        val key = autoAssignKey("pump")
        assertTrue(key != null && key.isJsonPrimitive && key.asJsonPrimitive.isBoolean && !key.asBoolean, "pump.json has auto_assign $key")
        assertFalse(BuiltInRoles.parse("pump").autoAssign)
    }

    /** Cobblemon's `fairywind` timeline sends the wind from the user, aimed at the target, and its two hits land on the target only. */
    @Test
    fun `CD-FX-04 the Muse's Fairy Wind blows from the worker and sparkles at the table`() {
        val effect = BuiltInRoles.parse("muse").effect
        assertEquals(listOf("cobblemon:fairywind_actor"), effect.actorParticles.map { it.toString() })
        assertEquals(listOf("cobblemon:fairywind_target", "cobblemon:fairywind_targethit"), effect.targetParticles.map { it.toString() })
        assertEquals(listOf("fairywind", "special"), effect.animations)
    }

    @Test
    fun `CD-QWK-36 only the Muse role file opts in to Quick Work`() {
        val files = BuiltInRoles.dir.listFiles { file -> file.extension == "json" }.orEmpty()
        val optedIn = files.filter { BuiltInRoles.parse(it).quickWork == true }.map { it.nameWithoutExtension }
        assertEquals(listOf("muse"), optedIn)
    }

    @Test
    fun `CD-MUS-02 the Muse role file sets auto_assign to false`() {
        val key = autoAssignKey("muse")
        assertTrue(key != null && key.isJsonPrimitive && key.asJsonPrimitive.isBoolean && !key.asBoolean, "muse.json has auto_assign $key")
        assertFalse(BuiltInRoles.parse("muse").autoAssign)
    }

    /**
     * Cobblemon's `kinesis` timeline emits `kinesis_actor` and `kinesis_actorspiral` from the user, and nothing on the target. The
     * file of `kinesis_actor` plays `cobblemon:move.kinesis.actor` on creation, and work is silent (CD-FX-09), so the role sends
     * only the spiral.
     */
    @Test
    fun `CD-FX-04 Telekinesis's Kinesis spirals from the worker, with no sound`() {
        val effect = BuiltInRoles.parse("telekinesis").effect
        val kinesis = MoveTimeline.read("kinesis")
        assertEquals(kinesis.animations, effect.animations)
        assertEquals(kinesis.userParticles - "cobblemon:kinesis_actor", effect.actorParticles.map { it.toString() })
        assertEquals(emptyList<String>(), effect.targetParticles.map { it.toString() })
    }

    @Test
    fun `CD-TLK-02 the Telekinesis role file sets auto_assign to false`() {
        val key = autoAssignKey("telekinesis")
        assertTrue(
            key != null && key.isJsonPrimitive && key.asJsonPrimitive.isBoolean && !key.asBoolean,
            "telekinesis.json has auto_assign $key",
        )
    }

    @Test
    fun `CD-TLK-03 the default Telekinesis file moves 1, 16, 32 and 64 items per batch at Lv1, 25, 50 and 100`() {
        val params = TransferParams.of(BuiltInRoles.parse("telekinesis").params)
        assertEquals(listOf(1, 16, 32, 64), listOf(1, 25, 50, 100).map(params::itemsPerBatch))
    }

    @Test
    fun `CD-MAG-02 the Magnet role file sets auto_assign to false`() {
        val key = autoAssignKey("magnet")
        assertTrue(
            key != null && key.isJsonPrimitive && key.asJsonPrimitive.isBoolean && !key.asBoolean,
            "magnet.json has auto_assign $key",
        )
    }

    /** The Magnet plays its `special` pose and Cobblemon's metal sparks at its container. It names no move timeline. */
    @Test
    fun `CD-FX-04 the Magnet sparks at its container`() {
        val effect = BuiltInRoles.parse("magnet").effect
        assertEquals(listOf("special"), effect.animations)
        assertEquals(emptyList<String>(), effect.actorParticles.map { it.toString() })
        assertEquals(listOf("cobblemon:metal_sparks"), effect.targetParticles.map { it.toString() })
    }

    @Test
    fun `CD-FAN-01 Charmander, Squirtle and Gastly may be a Fan Catalyst, and Pikachu may not`() {
        val roles = fanCatalysts.map { BuiltInRoles.parse(it) }
        fun eligible(vararg types: String) = roles.any { RoleSelection.isEligible(it, types.toList()) }
        assertTrue(eligible("fire"), "Charmander")
        assertTrue(eligible("water"), "Squirtle")
        assertTrue(eligible("ghost", "poison"), "Gastly")
        assertFalse(eligible("electric"), "Pikachu")
    }

    @Test
    fun `CD-FAN-02 every Fan Catalyst role file sets auto_assign to false`() {
        for (name in fanCatalysts) {
            val key = autoAssignKey(name)
            assertTrue(
                key != null && key.isJsonPrimitive && key.asJsonPrimitive.isBoolean && !key.asBoolean,
                "$name.json has auto_assign $key",
            )
        }
    }

    /**
     * Ruling 1 of the Phase 2 plan: a Pokémon with two catalyst types works as the catalyst of its primary type, then of its secondary
     * type, not by the id order of the role files.
     */
    @Test
    fun `CD-LSH-16 with ruling 1 a two-type Fan Catalyst takes the role of its primary type`() {
        val roles = fanCatalysts.map { BuiltInRoles.parse(it) }
        fun pick(vararg types: String): String? =
            RoleSelection.best(roles.filter { RoleSelection.isEligible(it, types.toList()) }, types.toList())?.id?.path
        assertEquals("fan_catalyst_fire", pick("fire", "ghost"), "Ceruledge")
        assertEquals("fan_catalyst_ghost", pick("ghost", "fire"), "Chandelure")
        assertEquals("fan_catalyst_water", pick("water", "ghost"), "Jellicent")
        assertEquals("fan_catalyst_fire", pick("fire", "water"), "Volcanion")
        assertEquals("fan_catalyst_ghost", pick("ghost", "poison"), "Gastly")
    }

    /** Fire Spin and Will-O-Wisp split their particles as Cobblemon's timelines do. */
    @Test
    fun `CD-FX-04 the Fire and Ghost Fan Catalysts split their particles as their timelines do`() {
        for ((file, move) in listOf("fan_catalyst_fire" to "firespin", "fan_catalyst_ghost" to "willowisp")) {
            val effect = BuiltInRoles.parse(file).effect
            val timeline = MoveTimeline.read(move)
            assertEquals(timeline.animations, effect.animations, file)
            assertEquals(timeline.userParticles, effect.actorParticles.map { it.toString() }, file)
            assertEquals(timeline.targetParticles, effect.targetParticles.map { it.toString() }, file)
        }
    }

    /**
     * Bubble emits `bubble_actor` from the user inside a `sequence` step, which `MoveTimeline` does not read. Its target step names
     * `cobblemon:bubble_target`, which no particle file of Cobblemon 1.8.4 defines, so the role names no target particle.
     */
    @Test
    fun `CD-FX-04 the Water Fan Catalyst blows Bubble from the worker`() {
        val effect = BuiltInRoles.parse("fan_catalyst_water").effect
        assertEquals(MoveTimeline.read("bubble").animations, effect.animations)
        assertEquals(listOf("cobblemon:bubble_actor"), effect.actorParticles.map { it.toString() })
        assertEquals(emptyList<String>(), effect.targetParticles.map { it.toString() })
    }

    @Test
    fun `CD-TLW-01 Pidgey may be a Tailwind worker, and Pikachu may not`() {
        val tailwind = BuiltInRoles.parse("tailwind")
        assertTrue(RoleSelection.isEligible(tailwind, listOf("normal", "flying")), "Pidgey")
        assertFalse(RoleSelection.isEligible(tailwind, listOf("electric")), "Pikachu")
    }

    @Test
    fun `CD-TLW-02 the Tailwind role file sets auto_assign to false`() {
        val key = autoAssignKey("tailwind")
        assertTrue(
            key != null && key.isJsonPrimitive && key.asJsonPrimitive.isBoolean && !key.asBoolean,
            "tailwind.json has auto_assign $key",
        )
    }

    @Test
    fun `CD-TLW-03 CD-TLW-04 the default Tailwind file adds floor of S times L over 100 sails, up to 128 in all`() {
        val params = TailwindParams.of(BuiltInRoles.parse("tailwind").params)
        assertEquals(TailwindParams(0.01, 128), params)
        assertEquals(32, TailwindMath.bonus(64, 50, params.perLevel, params.maxTotalSails))
        assertEquals(28, TailwindMath.bonus(100, 100, params.perLevel, params.maxTotalSails))
    }

    /** Cobblemon's `gust` timeline sends the gust from the user, and its two hits land on the target. */
    @Test
    fun `CD-FX-04 Tailwind's Gust blows from the worker and hits the bearing`() {
        val effect = BuiltInRoles.parse("tailwind").effect
        val gust = MoveTimeline.read("gust")
        assertEquals(gust.animations, effect.animations)
        assertEquals(gust.userParticles, effect.actorParticles.map { it.toString() })
        assertEquals(gust.targetParticles, effect.targetParticles.map { it.toString() })
    }

    /** The Cranker is the only role whose move needs contact, on Create's hand cranks and on AE2's Crank alike. */
    @Test
    fun `CD-ASG-10 every built-in ranged role works from 6 blocks, and every Cranker file from 2`() {
        val files = BuiltInRoles.dir.listFiles { f -> f.name.endsWith(".json") }.orEmpty()
        val (crankers, ranged) = files.partition { it.name.startsWith("cranker") }
        assertEquals(setOf("cranker.json", "cranker_ae2.json"), crankers.map { it.name }.toSet())
        for (file in ranged) assertEquals(6.0, BuiltInRoles.parse(file).range, file.name)
        for (file in crankers) assertEquals(2.0, BuiltInRoles.parse(file).range, file.name)
    }

    @Test
    fun `CD-KIN-06 the AE2 crank's file turns once per 18 ticks, and Machop and Rattata may turn it`() {
        val crank = BuiltInRoles.parse("cranker_ae2")
        assertEquals(18, crank.params.get("interval_ticks")?.asInt)
        assertTrue(RoleSelection.isEligible(crank, listOf("fighting")), "Machop")
        assertTrue(RoleSelection.isEligible(crank, listOf("normal")), "Rattata")
        assertFalse(RoleSelection.isEligible(crank, listOf("electric")), "Pikachu")
    }

    /** CD-MCH-01 holds the Superheater's own heats on the Liquid Blaze Burner: Kindled below level 50 and Seething from it. */
    @Test
    fun `CD-MCH-01 the liquid burner's file holds the Superheater's heats`() {
        assertEquals(BuiltInRoles.parse("superheater").params, BuiltInRoles.parse("superheater_createaddition").params)
        val params = BuiltInRoles.parse("superheater_createaddition").params
        assertEquals("kindled", HeatGate.heatFor(params, 49))
        assertEquals("seething", HeatGate.heatFor(params, 50))
    }

    @Test
    fun `CD-CRK-01 Machop and Rattata may crank, and Pikachu may not`() {
        val cranker = BuiltInRoles.parse("cranker")
        assertTrue(RoleSelection.isEligible(cranker, listOf("fighting")), "Machop")
        assertTrue(RoleSelection.isEligible(cranker, listOf("normal")), "Rattata")
        assertFalse(RoleSelection.isEligible(cranker, listOf("electric")), "Pikachu")
    }

    @Test
    fun `CD-ASG-10 the default role files give the Stoker 6 blocks and the Cranker 2`() {
        val center = Vec3(0.5, 1.5, 0.5)
        val stoker = BuiltInRoles.parse("stoker").range
        assertTrue(WorkSpots.inRange(center.add(6.0, 0.0, 0.0), center, stoker))
        assertFalse(WorkSpots.inRange(center.add(6.1, 0.0, 0.0), center, stoker))
        val cranker = BuiltInRoles.parse("cranker").range
        assertTrue(WorkSpots.inRange(center.add(0.0, 0.0, 2.0), center, cranker))
        assertFalse(WorkSpots.inRange(center.add(0.0, 0.0, 2.1), center, cranker))
    }

    @Test
    fun `CD-CUL-08 the Cultivator's file holds 30 uses and 100 ticks`() {
        val params = BuiltInRoles.parse("cultivator").params
        assertEquals(30, params.get("uses_per_minute_at_level_100")?.asInt)
        assertEquals(100, params.get("stamina_ticks_per_use")?.asInt)
        assertEquals(CultivatorParams(30, 100), CultivatorParams.of(params))
    }

    /** `mudsport_actor` plays a sound, so the Cultivator sends Mud Sport's target particle only (CD-FX-09). */
    @Test
    fun `CD-CUL-01 the Cultivator plays Mud Sport with its target particle only`() {
        val effect = BuiltInRoles.parse("cultivator").effect
        assertEquals(listOf("mudsport", "status", "special", "physical"), effect.animations)
        assertEquals(emptyList<String>(), effect.actorParticles.map { it.toString() })
        assertEquals(listOf("cobblemon:mudsport_target"), effect.targetParticles.map { it.toString() })
    }

    @Test
    fun `CD-HRV-15 the Harvester's file holds 20 ticks`() {
        val params = BuiltInRoles.parse("harvester").params
        assertEquals(20, params.get("harvest_ticks")?.asInt)
        assertEquals(20, HarvestClock.ticksOf(params))
    }

    @Test
    fun `CD-CRP-25 the Cultivator's and the Harvester's files hold 10 levels per extra crop and 10 extra crops`() {
        for (name in listOf("cultivator", "harvester")) {
            val params = BuiltInRoles.parse(name).params
            assertEquals(10, params.get("levels_per_extra_crop")?.asInt, name)
            assertEquals(10, params.get("max_extra_crops")?.asInt, name)
            assertEquals(AreaParams(10, 10), AreaParams.of(params), name)
        }
    }

    @Test
    fun `CD-HRV-01 the Harvester plays Razor Leaf`() {
        val effect = BuiltInRoles.parse("harvester").effect
        assertEquals(listOf("razorleaf", "physical", "special"), effect.animations)
        assertEquals(listOf("cobblemon:razorleaf_actor"), effect.actorParticles.map { it.toString() })
        assertEquals(listOf("cobblemon:razorleaf_target"), effect.targetParticles.map { it.toString() })
    }

    @Test
    fun `CD-LUM-01 the Lumberjack file names its handler, the Bug type, auto_assign false, no quick_work and priority 0`() {
        val json = JsonParser.parseString(File(BuiltInRoles.dir, "lumberjack.json").readText()).asJsonObject
        val key = autoAssignKey("lumberjack")
        assertTrue(
            key != null && key.isJsonPrimitive && key.asJsonPrimitive.isBoolean && !key.asBoolean,
            "lumberjack.json has auto_assign $key",
        )
        assertFalse(json.has("quick_work"), "lumberjack.json names quick_work")
        val role = BuiltInRoles.parse("lumberjack")
        assertEquals("cobblemon_dynamics:lumberjack", role.handler.toString())
        assertEquals(setOf("bug"), role.types)
        assertEquals(0, role.priority)
        assertNull(role.quickWork, "lumberjack.json sets no quick_work")
    }

    @Test
    fun `CD-LUM-26 the Lumberjack file holds 20 and 5 ticks per log, 256 logs, 1,024 leaves and 128 blocks per tick`() {
        val params = BuiltInRoles.parse("lumberjack").params
        assertEquals(20, params.get("ticks_per_log_at_level_1")?.asInt)
        assertEquals(5, params.get("ticks_per_log_at_level_100")?.asInt)
        assertEquals(256, params.get("max_logs")?.asInt)
        assertEquals(1_024, params.get("max_leaves")?.asInt)
        assertEquals(128, params.get("blocks_per_tick")?.asInt)
        assertEquals(LumberjackParams(20, 5, 256, 1_024, 128), LumberjackParams.of(params))
    }

    /**
     * Cobblemon 1.8.4's `aerialace` timeline sends only `aerialace_target` as a particle, and plays its sounds from its own MoLang
     * calls, which the mod never runs. No particle file of the move plays a sound (CD-FX-09).
     */
    @Test
    fun `CD-LUM-01 the Lumberjack plays Aerial Ace with its target particle only`() {
        val effect = BuiltInRoles.parse("lumberjack").effect
        assertEquals(listOf("aerialace", "cut", "physical"), effect.animations)
        assertEquals(emptyList<String>(), effect.actorParticles.map { it.toString() })
        assertEquals(listOf("cobblemon:aerialace_target"), effect.targetParticles.map { it.toString() })
    }

    @Test
    fun `CD-FRZ-01 the Freezer's file names its handler and the Ice type, and takes auto claims but no Quick Work`() {
        val freezer = BuiltInRoles.parse("freezer")
        assertEquals("cobblemon_dynamics:freezer", freezer.handler.toString())
        assertEquals(setOf("ice"), freezer.types)
        assertTrue(freezer.autoAssign)
        assertEquals(false, freezer.quickWork)
        assertEquals(0, freezer.priority)
        val key = JsonParser.parseString(File(BuiltInRoles.dir, "freezer.json").readText()).asJsonObject.get("quick_work")
        assertTrue(
            key != null && key.isJsonPrimitive && key.asJsonPrimitive.isBoolean && !key.asBoolean,
            "freezer.json has quick_work $key",
        )
    }

    @Test
    fun `CD-FRZ-13 the Freezer's file holds 60 cells per minute and a reach of 5 blocks`() {
        val params = BuiltInRoles.parse("freezer").params
        assertEquals(60, params.get("cells_per_minute_at_level_100")?.asInt)
        assertEquals(5.0, params.get("reach")?.asDouble)
        assertEquals(FreezerParams(60, 5.0), FreezerParams.of(params))
    }

    /**
     * ADR-0019, decision 9: Ice Beam. Its timeline sends `icebeam_actorpilot` from the user inside a `sequence` step, which
     * `MoveTimeline` does not read, and its four target particles at the target. No particle file of the move plays a sound, so the
     * role sends the beam and the frost alike (CD-FX-09).
     */
    @Test
    fun `CD-FX-04 the Freezer's Ice Beam beams from the worker and frosts the water`() {
        val effect = BuiltInRoles.parse("freezer").effect
        val icebeam = MoveTimeline.read("icebeam")
        assertEquals(icebeam.animations, effect.animations)
        assertEquals(listOf("cobblemon:icebeam_actorpilot"), effect.actorParticles.map { it.toString() })
        assertEquals(icebeam.targetParticles, effect.targetParticles.map { it.toString() })
        assertEquals(4, effect.targetParticles.size)
    }

    @Test
    fun `CD-SOU-01 the Soul Collector role file is a Ghost role of the Work Leash only, with no Quick Work`() {
        val role = BuiltInRoles.parse("soul_collector")
        assertEquals("cobblemon_dynamics:soul_collector", role.handler.toString())
        assertEquals(setOf("ghost"), role.types)
        assertEquals(0, role.priority)
        val key = autoAssignKey("soul_collector")
        assertTrue(key != null && key.isJsonPrimitive && key.asJsonPrimitive.isBoolean && !key.asBoolean, "auto_assign is $key")
        val json = JsonParser.parseString(File(BuiltInRoles.dir, "soul_collector.json").readText()).asJsonObject
        assertFalse(json.has("quick_work"), "soul_collector.json names quick_work")
    }

    @Test
    fun `CD-SOU-10 the Soul Collector's file holds 10 orb units per second at level 100 and a player distance of 8`() {
        val role = BuiltInRoles.parse("soul_collector")
        assertEquals(10, role.params.get("orb_units_per_second_at_level_100").asInt)
        assertEquals(8.0, role.params.get("player_distance").asDouble)
        assertEquals(SoulCollectorParams(10, 8.0), SoulCollectorParams.of(role.params))
    }

    /** Cobblemon's `nightshade` timeline sends its pulses from the user and its hit to the target. None of them plays a sound. */
    @Test
    fun `CD-FX-04 the Soul Collector's Night Shade splits its particles as Cobblemon's nightshade timeline does`() {
        val nightShade = MoveTimeline.read("nightshade")
        val effect = BuiltInRoles.parse("soul_collector").effect
        assertEquals(nightShade.userParticles, effect.actorParticles.map { it.toString() })
        assertEquals(nightShade.targetParticles, effect.targetParticles.map { it.toString() })
        assertEquals(nightShade.animations, effect.animations)
    }

    @Test
    fun `CD-KIN-01 the Wheel Driver of Immersive Engineering is an auto-assign Water role that needs the mod`() {
        val file = File(BuiltInRoles.dir, "wheel_driver_immersiveengineering.json")
        val role = BuiltInRoles.parse(file)
        assertEquals("cobblemon_dynamics:ie_watermill", role.handler.toString())
        assertEquals(setOf("water"), role.types)
        assertTrue(role.autoAssign)
        assertEquals(listOf("immersiveengineering"), RoleConditions.mods(JsonParser.parseString(file.readText())))
    }

    @Test
    fun `CD-HTR-01 the Heater of Mekanism is an auto-assign Fire role that needs Mekanism`() {
        val file = File(BuiltInRoles.dir, "heater_mekanism.json")
        val role = BuiltInRoles.parse(file)
        assertEquals("cobblemon_dynamics:mekanism_heat", role.handler.toString())
        assertEquals(setOf("fire"), role.types)
        assertTrue(role.autoAssign)
        assertEquals(1_500, role.params.get("heat_per_tick_at_level_100")?.asInt)
        assertEquals(listOf("mekanism"), RoleConditions.mods(JsonParser.parseString(file.readText())))
        assertEquals(listOf("ember", "fire", "spray", "special"), role.effect.animations)
    }

    @Test
    fun `CD-AIR-01 Tailwind on the Wind Generator is a leash-only Flying role that needs Mekanism Generators`() {
        val file = File(BuiltInRoles.dir, "tailwind_mekanism.json")
        val role = BuiltInRoles.parse(file)
        assertEquals("cobblemon_dynamics:wind_generator", role.handler.toString())
        assertEquals(setOf("flying"), role.types)
        val key = autoAssignKey("tailwind_mekanism")
        assertTrue(key != null && key.isJsonPrimitive && key.asJsonPrimitive.isBoolean && !key.asBoolean, "auto_assign $key")
        assertEquals(listOf("mekanismgenerators"), RoleConditions.mods(JsonParser.parseString(file.readText())))
    }

    /** R85: an automatic worker would light a boiler that the player never filled or fuelled, so the boiler is leash only. */
    @Test
    fun `CD-FUEL-05 the Stoker on Railcraft's boiler is a leash-only Fire role of Railcraft Reborn, and the furnace stays auto`() {
        val file = File(BuiltInRoles.dir, "stoker_railcraft_boiler.json")
        val role = BuiltInRoles.parse(file)
        assertEquals("cobblemon_dynamics:railcraft_firebox", role.handler.toString())
        assertEquals(setOf("fire"), role.types)
        val key = autoAssignKey("stoker_railcraft_boiler")
        assertTrue(key != null && key.isJsonPrimitive && key.asJsonPrimitive.isBoolean && !key.asBoolean, "auto_assign $key")
        assertEquals(listOf("railcraft"), RoleConditions.mods(JsonParser.parseString(file.readText())))
        val furnace = BuiltInRoles.parse("stoker_railcraft")
        assertEquals("cobblemon_dynamics:railcraft_fuel", furnace.handler.toString())
        assertTrue(furnace.autoAssign)
        assertFalse(furnace.params.has("firebox_burn_ticks_per_tick"), "the firebox has its own role file")
    }

    @Test
    fun `CD-AIR-05 CD-TLW-02 Tailwind on the IE windmill is leash only`() {
        val key = autoAssignKey("tailwind_immersiveengineering")
        assertTrue(key != null && key.isJsonPrimitive && key.asJsonPrimitive.isBoolean && !key.asBoolean, "auto_assign $key")
    }

    @Test
    fun `CD-FX-02 every built-in role file matches the Role table`() {
        val files = BuiltInRoles.dir.listFiles { f -> f.name.endsWith(".json") }.orEmpty().sortedBy { it.name }
        val actual = files.associate { f ->
            val role = BuiltInRoles.parse(f)
            val row = Row(role.handler.toString(), role.types, role.autoAssign, role.priority, role.effect.animations.first())
            f.nameWithoutExtension to row
        }
        assertEquals(roleTable, actual)
    }

    /** A Fire-type at a furnace of another mod is the same Stoker to the player: the same move, range and loop as `stoker.json`. */
    @Test
    fun `CD-FX-04 every role file of another mod plays its own role's effect, from that role's range`() {
        for ((name, base) in otherModRoles) {
            val role = BuiltInRoles.parse(name)
            val own = BuiltInRoles.parse(base)
            assertEquals(own.effect, role.effect, name)
            assertEquals(own.range, role.range, name)
            assertEquals(own.types, role.types, name)
        }
    }

    @Test
    fun `CD-FUEL-12 the Volcanic Sourcelink's file gives one coal per 1,600 ticks of Working`() {
        assertEquals(1_600, BuiltInRoles.parse("stoker_ars_nouveau").params.get("interval_ticks")?.asInt)
    }

    /**
     * Each handler's id, from its `override val id: ResourceLocation = id("...")`, with the source file that declares it. A handler
     * declared in another form fails the test below, so the scan never misses a handler of a compat package.
     */
    private fun handlerSources(): Map<String, File> {
        val declaration = Regex("""override val id: ResourceLocation = id\("([a-z0-9_/.-]+)"\)""")
        val sources = File(System.getProperty("cd.projectDir"), "src/main/kotlin").walk().filter { it.extension == "kt" }
        return sources.flatMap { file -> declaration.findAll(file.readText()).map { "cobblemon_dynamics:${it.groupValues[1]}" to file } }
            .toMap()
    }

    @Test
    fun `CD-OPT-03 each role file of a compat package's handler needs that package's mod, and no other file has conditions`() {
        val handlers = handlerSources()
        val files = BuiltInRoles.dir.listFiles { f -> f.name.endsWith(".json") }.orEmpty().sortedBy { it.name }
        assertTrue(files.isNotEmpty())
        for (file in files) {
            val json = JsonParser.parseString(file.readText())
            val handler = BuiltInRoles.parse(file).handler.toString()
            val source = handlers[handler] ?: error("${file.name}: no source declares the handler $handler")
            val path = source.invariantSeparatorsPath
            val mod = OptionalMods.ALL.firstOrNull { it.compat != null && "/cobblemondynamics/compat/${it.compat}/" in path }
            if (mod == null) {
                val conditions = json.asJsonObject.has(RoleConditions.KEY)
                assertFalse(conditions, "${file.name} has conditions, but no compat package declares its handler")
            } else {
                assertEquals(listOf(mod.modId), RoleConditions.mods(json), "${file.name}: the mod_loaded conditions of a ${mod.modId} role")
            }
        }
    }

    /** A role file of another mod plays its base role's move, as the base file writes it. */
    private fun assertEffectOf(name: String, base: String) =
        assertEquals(BuiltInRoles.parse(base).effect, BuiltInRoles.parse(name).effect, "$name plays the effect of $base")

    @Test
    fun `CD-FUEL-08 the Stoker of PneumaticCraft is an auto-assign Fire role that needs PneumaticCraft`() {
        val file = File(BuiltInRoles.dir, "stoker_pneumaticcraft.json")
        val role = BuiltInRoles.parse(file)
        assertEquals("cobblemon_dynamics:pnc_compressor", role.handler.toString())
        assertEquals(setOf("fire"), role.types)
        assertTrue(role.autoAssign)
        assertEquals(listOf("pneumaticcraft"), RoleConditions.mods(JsonParser.parseString(file.readText())))
        assertEffectOf("stoker_pneumaticcraft", "stoker")
    }

    /** Some PneumaticCraft machines need a cold side, so only the player picks the machine (R80). */
    @Test
    fun `CD-HTR-06 the Heater of PneumaticCraft is a leash-only Fire role that needs PneumaticCraft`() {
        val file = File(BuiltInRoles.dir, "heater_pneumaticcraft.json")
        val role = BuiltInRoles.parse(file)
        assertEquals("cobblemon_dynamics:pnc_heat", role.handler.toString())
        assertEquals(setOf("fire"), role.types)
        val key = autoAssignKey("heater_pneumaticcraft")
        assertTrue(key != null && key.isJsonPrimitive && key.asJsonPrimitive.isBoolean && !key.asBoolean, "auto_assign $key")
        assertEquals(1_300, role.params.get("source_temperature")?.asInt)
        assertEquals(100, role.params.get("thermal_resistance")?.asInt)
        assertEquals(listOf("pneumaticcraft"), RoleConditions.mods(JsonParser.parseString(file.readText())))
        assertEffectOf("heater_pneumaticcraft", "stoker")
    }

    @Test
    fun `CD-AIR-07 Tailwind on PneumaticCraft air is a leash-only Flying role that needs PneumaticCraft`() {
        val file = File(BuiltInRoles.dir, "tailwind_pneumaticcraft.json")
        val role = BuiltInRoles.parse(file)
        assertEquals("cobblemon_dynamics:pnc_air", role.handler.toString())
        assertEquals(setOf("flying"), role.types)
        val key = autoAssignKey("tailwind_pneumaticcraft")
        assertTrue(key != null && key.isJsonPrimitive && key.asJsonPrimitive.isBoolean && !key.asBoolean, "auto_assign $key")
        assertEquals(50, role.params.get("air_per_tick_at_level_100")?.asInt)
        assertEquals(listOf("pneumaticcraft"), RoleConditions.mods(JsonParser.parseString(file.readText())))
        assertEffectOf("tailwind_pneumaticcraft", "tailwind")
    }

    /** A pot takes the farming roles' own numbers and moves (ADR-0020). */
    @Test
    fun `CD-FRM-04 CD-FRM-05 the pot roles are the auto-assign farming roles, and they need Botany Pots`() {
        for ((name, base) in listOf("cultivator_botanypots" to "cultivator", "harvester_botanypots" to "harvester")) {
            val file = File(BuiltInRoles.dir, "$name.json")
            val role = BuiltInRoles.parse(file)
            val own = BuiltInRoles.parse(base)
            assertEquals(own.types, role.types, name)
            assertTrue(role.autoAssign, name)
            // CD-CRP-25: a pot is one block, so the pot roles have no area keys and keep one pot per use.
            val ownParams = own.params.deepCopy().apply {
                remove("levels_per_extra_crop")
                remove("max_extra_crops")
            }
            assertEquals(ownParams, role.params, name)
            assertEquals(listOf("botanypots"), RoleConditions.mods(JsonParser.parseString(file.readText())), name)
            assertEffectOf(name, base)
        }
        assertEquals(CultivatorParams(30, 100), CultivatorParams.of(BuiltInRoles.parse("cultivator_botanypots").params))
        assertEquals(20, HarvestClock.ticksOf(BuiltInRoles.parse("harvester_botanypots").params))
    }

    /** Cobblemon is required, so the Healing Machine's role file has no condition and loads on every server. */
    @Test
    fun `CD-MCH-08 the Generator of the Healing Machine is an auto-assign Electric role with no condition`() {
        val file = File(BuiltInRoles.dir, "generator_healing_machine.json")
        val role = BuiltInRoles.parse(file)
        assertEquals("cobblemon_dynamics:healing_charge", role.handler.toString())
        assertEquals(setOf("electric"), role.types)
        assertTrue(role.autoAssign)
        assertEquals(4, role.params.get("recharge_multiplier_at_level_100")?.asInt)
        assertFalse(JsonParser.parseString(file.readText()).asJsonObject.has(RoleConditions.KEY))
        assertEffectOf("generator_healing_machine", "generator")
    }

    @Test
    fun `CD-MCH-07 the Brewer of the Alchemist Cauldron is an auto-assign Poison role that needs Iron's Spells 'n Spellbooks`() {
        val file = File(BuiltInRoles.dir, "brewer_irons_spellbooks.json")
        val role = BuiltInRoles.parse(file)
        assertEquals("cobblemon_dynamics:alchemist_cauldron", role.handler.toString())
        assertEquals(setOf("poison"), role.types)
        assertTrue(role.autoAssign)
        assertEquals(1, role.params.get("extra_steps_per_tick")?.asInt)
        assertEquals(listOf("irons_spellbooks"), RoleConditions.mods(JsonParser.parseString(file.readText())))
        assertEffectOf("brewer_irons_spellbooks", "brewer")
    }

    @Test
    fun `CD-PCK-01 the Picker file names its handler, Bug and Flying both, auto_assign true, no leash and no quick_work`() {
        val json = JsonParser.parseString(File(BuiltInRoles.dir, "picker.json").readText()).asJsonObject
        assertFalse(json.has("quick_work"), "picker.json names quick_work")
        val role = BuiltInRoles.parse("picker")
        assertEquals("cobblemon_dynamics:picker", role.handler.toString())
        assertEquals(setOf("bug", "flying"), role.types)
        assertTrue(role.allTypes, "the Picker needs both types")
        assertTrue(role.autoAssign)
        assertFalse(role.leash, "a leash binds the Picker")
        assertEquals(0, role.priority)
        assertEquals(6.0, role.range)
        assertTrue(RoleSelection.isEligible(role, listOf("bug", "flying")), "Butterfree")
        assertFalse(RoleSelection.isEligible(role, listOf("bug")), "Caterpie")
        assertFalse(RoleSelection.isEligible(role, listOf("flying")), "Rookidee")
    }

    @Test
    fun `CD-PCK-07 CD-PCK-08 the Picker's file holds the Harvester's 20 ticks and its area numbers`() {
        val params = BuiltInRoles.parse("picker").params
        assertEquals(20, HarvestClock.ticksOf(params))
        assertEquals(AreaParams(10, 10), AreaParams.of(params))
        assertEquals(BuiltInRoles.parse("harvester").params, params, "the Picker's numbers differ from the Harvester's")
    }

    /** No Bug Bite timeline or particle ships with Cobblemon 1.8.4, so the Picker plays the move by name with Cobblemon's bug impact. */
    @Test
    fun `CD-PCK-01 the Picker plays Bug Bite with the bug impact at the fruit`() {
        val effect = BuiltInRoles.parse("picker").effect
        assertEquals(listOf("bugbite", "physical"), effect.animations)
        assertEquals(emptyList<String>(), effect.actorParticles.map { it.toString() })
        assertEquals(listOf("cobblemon:impact_bug"), effect.targetParticles.map { it.toString() })
    }

    @Test
    fun `CD-SNT-01 the Sentry file names its handler, the Dark type, auto_assign true, quick_work false, leash false and priority 0`() {
        val json = JsonParser.parseString(File(BuiltInRoles.dir, "sentry.json").readText()).asJsonObject
        val quickWork = json.get("quick_work")
        assertTrue(quickWork != null && quickWork.isJsonPrimitive && quickWork.asJsonPrimitive.isBoolean && !quickWork.asBoolean)
        val leash = json.get("leash")
        assertTrue(leash != null && leash.isJsonPrimitive && leash.asJsonPrimitive.isBoolean && !leash.asBoolean)
        val role = BuiltInRoles.parse("sentry")
        assertEquals("cobblemon_dynamics:sentry", role.handler.toString())
        assertEquals(setOf("dark"), role.types)
        assertFalse(role.allTypes)
        assertTrue(role.autoAssign)
        assertEquals(false, role.quickWork)
        assertFalse(role.leash)
        assertEquals(0, role.priority)
        assertEquals(6.0, role.range)
        assertTrue(RoleSelection.isEligible(role, listOf("dark")), "Umbreon")
        assertTrue(RoleSelection.isEligible(role, listOf("fire", "dark")), "Houndoom")
        assertFalse(RoleSelection.isEligible(role, listOf("fire")), "Charmander")
    }

    @Test
    fun `CD-SNT-01 the Sentry plays Snarl with the dark impact at the pasture`() {
        val effect = BuiltInRoles.parse("sentry").effect
        assertEquals(listOf("snarl", "special"), effect.animations)
        assertEquals(emptyList<String>(), effect.actorParticles.map { it.toString() })
        assertEquals(listOf("cobblemon:impact_dark"), effect.targetParticles.map { it.toString() })
    }

    @Test
    fun `CD-SNT-06 the Campfire Pot uses stoker with no separate campfire role file`() {
        val files = BuiltInRoles.dir.listFiles { f -> f.name.endsWith(".json") }.orEmpty()
        assertTrue(files.none { "campfire" in it.name })
        val furnaceRoles = files.filter { BuiltInRoles.parse(it).handler.toString() == "cobblemon_dynamics:furnace" }
        assertEquals(listOf("stoker.json"), furnaceRoles.map { it.name })
    }

    /**
     * CD-ARC-03: the Archaeologist digs sites on its own and on a binding, after any free Cultivator target. It takes Quick Work orders,
     * as an auto-assign role with no `quick_work` key does, and a dig takes 60 ticks of Working (CD-ARC-06).
     */
    @Test
    fun `CD-ARC-03 the Archaeologist is an auto-assigned Ground role that defers to both Cultivators`() {
        val role = BuiltInRoles.parse("archaeologist")
        assertEquals("cobblemon_dynamics:archaeology", role.handler.toString())
        assertEquals(setOf("ground"), role.types)
        assertTrue(role.autoAssign)
        assertEquals(0, role.priority)
        assertEquals(6.0, role.range)
        assertTrue(role.leash)
        assertNull(role.quickWork)
        assertEquals(
            setOf("cobblemon_dynamics:cultivator", "cobblemon_dynamics:cultivator_botanypots"),
            role.defersTo.map {
                it.toString()
            }.toSet(),
        )
        assertEquals(60, role.params.get("dig_ticks")?.asInt)
        assertTrue(RoleSelection.isEligible(role, listOf("ground")), "Sandile")
        assertTrue(RoleSelection.isEligible(role, listOf("rock", "ground")), "Onix")
        assertFalse(RoleSelection.isEligible(role, listOf("rock")), "Geodude")
    }

    /**
     * CD-ARC-03, CD-FX-09: Cobblemon's `sandattack` timeline emits `sandattack_actor` and `sandattack_residual` from the user, and
     * `sandattack_impact` and `sandattack_impactresidual` on the target. The files of `sandattack_actor` and `sandattack_impact` play a
     * sound on creation, and work is silent, so the role sends only the two residual particles, as Telekinesis sends only its spiral.
     */
    @Test
    fun `CD-ARC-03 CD-FX-04 the Archaeologist bulldozes with the silent Sand Attack particles`() {
        val effect = BuiltInRoles.parse("archaeologist").effect
        assertEquals(listOf("bulldoze", "physical", "special"), effect.animations)
        val sand = MoveTimeline.read("sandattack")
        assertEquals(sand.userParticles - "cobblemon:sandattack_actor", effect.actorParticles.map { it.toString() })
        assertEquals(sand.targetParticles - "cobblemon:sandattack_impact", effect.targetParticles.map { it.toString() })
        assertEquals(listOf("cobblemon:sandattack_residual"), effect.actorParticles.map { it.toString() })
        assertEquals(listOf("cobblemon:sandattack_impactresidual"), effect.targetParticles.map { it.toString() })
    }

    /** CD-ARC-04: `defers_to` is optional, and no other built-in role file sets it. */
    @Test
    fun `CD-ARC-04 only the Archaeologist role file sets defers_to`() {
        val files = BuiltInRoles.dir.listFiles { f -> f.name.endsWith(".json") }.orEmpty()
        val deferring = files.filter { BuiltInRoles.parse(it).defersTo.isNotEmpty() }.map { it.name }
        assertEquals(listOf("archaeologist.json"), deferring)
    }
}
