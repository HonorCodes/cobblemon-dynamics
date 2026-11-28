package codes.honor.cobblemondynamics.engine

import codes.honor.cobblemondynamics.claim.TargetKey
import codes.honor.cobblemondynamics.handler.BindingShape
import codes.honor.cobblemondynamics.id
import codes.honor.cobblemondynamics.leash.BindRules
import codes.honor.cobblemondynamics.leash.LeashSelection
import codes.honor.cobblemondynamics.role.RoleDefinition
import codes.honor.cobblemondynamics.role.role
import net.minecraft.core.BlockPos
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.phys.Vec3
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.util.UUID

class AssignerTest {
    private val dim = ResourceLocation.withDefaultNamespace("overworld")
    private val stoker = role("stoker", setOf("fire"))
    private val pump = role("pump", setOf("water"), autoAssign = false)
    private fun candidate(x: Int, roles: List<RoleDefinition> = listOf(stoker), demand: Boolean = true) =
        CandidateView(TargetKey.block(dim, BlockPos(x, 64, 0)), Vec3(x + 0.5, 64.5, 0.5), roles) { demand }
    private fun fire(tired: Boolean = false, fairy: Boolean = false, types: Set<String> = setOf("fire")) =
        WorkerView(UUID.randomUUID(), Vec3(0.5, 64.0, 0.5), types, fairy, tired) { false }

    @Test
    fun `CD-ASG-03 the nearest free target wins`() {
        val near = candidate(3)
        val far = candidate(6)
        assertEquals(near.key, Assigner.pickForIdle(fire(), listOf(far, near)) { true }!!.first.key)
        assertEquals(far.key, Assigner.pickForIdle(fire(), listOf(far, near)) { it != near.key }!!.first.key)
    }

    /**
     * R84: the scan asks a releasing role's demand nearest first and stops at the first target with demand, so an idle Freezer beside a
     * lake does not run the full freeze test on every cell of it. The choice is the one of the nearest target with demand.
     */
    @Test
    fun `CD-CRP-10 CD-FRZ-12 an idle worker asks for demand nearest first and stops at the first target with it`() {
        var asked = 0
        fun counted(x: Int, demand: Boolean) =
            CandidateView(TargetKey.block(dim, BlockPos(x, 64, 0)), Vec3(x + 0.5, 64.5, 0.5), listOf(stoker), needsDemand = true) {
                asked++
                demand
            }
        val candidates = listOf(counted(9, true), counted(2, false), counted(5, true), counted(3, false), counted(7, true))
        assertEquals(TargetKey.block(dim, BlockPos(5, 64, 0)), Assigner.pickForIdle(fire(), candidates) { true }!!.first.key)
        assertEquals(3, asked, "the demand of the cells at 2, 3 and 5, and no other")
        asked = 0
        val current = TargetKey.block(dim, BlockPos(2, 64, 0))
        assertEquals(
            TargetKey.block(dim, BlockPos(5, 64, 0)),
            Assigner.pickForStandbyMove(fire(), current, candidates) {
                true
            }!!.first.key,
        )
        assertEquals(2, asked, "a Standby move asks the cells at 3 and 5 only")
    }

    @Test
    fun `CD-ASG-04 CD-TEAM-09 pure Fairy never auto-assigns while dual-type Fairy takes non-Fairy work when no ally needs healing`() {
        val fairyRole = role("fairy_helper", setOf("fairy"))
        val wheelDriver = role("wheel_driver", setOf("water"))
        val pureFairy = WorkerView(UUID.randomUUID(), Vec3.ZERO, setOf("fairy"), true, false) { false }
        assertNull(Assigner.pickForIdle(pureFairy, listOf(candidate(3, listOf(fairyRole)))) { true })

        val azumarillIdle = WorkerView(
            UUID.randomUUID(),
            Vec3.ZERO,
            linkedSetOf("water", "fairy"),
            hasFairyType = true,
            tired = false,
            staminaFraction = 1.0,
            allyNeedsHeal = false,
        ) { false }
        assertEquals(
            wheelDriver,
            Assigner.pickForIdle(azumarillIdle, listOf(candidate(3, listOf(wheelDriver, fairyRole)))) {
                true
            }?.second,
        )
        assertNull(Assigner.pickForIdle(azumarillIdle, listOf(candidate(3, listOf(fairyRole)))) { true })

        val azumarillHealer = WorkerView(
            UUID.randomUUID(),
            Vec3.ZERO,
            linkedSetOf("water", "fairy"),
            hasFairyType = true,
            tired = false,
            staminaFraction = 0.80,
            allyNeedsHeal = true,
        ) { false }
        assertNull(Assigner.pickForIdle(azumarillHealer, listOf(candidate(3, listOf(wheelDriver)))) { true })

        val azumarillLow = WorkerView(
            UUID.randomUUID(),
            Vec3.ZERO,
            linkedSetOf("water", "fairy"),
            hasFairyType = true,
            tired = false,
            staminaFraction = 0.20,
            allyNeedsHeal = true,
        ) { false }
        assertEquals(wheelDriver, Assigner.pickForIdle(azumarillLow, listOf(candidate(3, listOf(wheelDriver)))) { true }?.second)
    }

    @Test
    fun `CD-TEAM-08 mayClaimRole filters out Harvester, Lumberjack and Freezer candidates when ownerMayBreak is false`() {
        val cultivator = role("cultivator", setOf("ground"), handler = "cobblemon_dynamics:cultivator")
        val harvester = role("harvester", setOf("grass"), handler = "cobblemon_dynamics:harvester")
        val freezer = role("freezer", setOf("ice"), handler = "cobblemon_dynamics:freezer")
        val torterra = WorkerView(UUID.randomUUID(), Vec3.ZERO, linkedSetOf("grass", "ground"), false, false) { false }
        val ice = WorkerView(UUID.randomUUID(), Vec3.ZERO, setOf("ice"), false, false) { false }
        val refusedHarvest = CandidateView(
            TargetKey.block(dim, BlockPos(2, 64, 0), "harvester"),
            Vec3(2.5, 64.5, 0.5),
            listOf(harvester),
            needsDemand = true,
            mayClaimRole = { false },
        ) { true }
        val allowedCultivate = CandidateView(
            TargetKey.block(dim, BlockPos(2, 64, 0), "cultivator"),
            Vec3(2.5, 64.5, 0.5),
            listOf(cultivator),
            needsDemand = true,
            mayClaimRole = { true },
        ) { true }
        val refusedFreeze = CandidateView(
            TargetKey.block(dim, BlockPos(3, 64, 0)),
            Vec3(3.5, 64.5, 0.5),
            listOf(freezer),
            needsDemand = true,
            mayClaimRole = { false },
        ) { true }
        assertEquals(cultivator, Assigner.pickForIdle(torterra, listOf(refusedHarvest, allowedCultivate)) { true }?.second)
        assertNull(Assigner.pickForIdle(torterra, listOf(refusedHarvest)) { true })
        assertNull(Assigner.pickForIdle(ice, listOf(refusedFreeze)) { true })
    }

    @Test
    fun `CD-ASG-05 a leash-only role is never auto-assigned`() {
        val water = WorkerView(UUID.randomUUID(), Vec3.ZERO, setOf("water"), false, false) { false }
        assertNull(Assigner.pickForIdle(water, listOf(candidate(3, listOf(pump)))) { true })
    }

    @Test
    fun `CD-STA-09 a Tired worker gets no machine`() {
        assertNull(Assigner.pickForIdle(fire(tired = true), listOf(candidate(3))) { true })
    }

    @Test
    fun `CD-ASG-19 a Standby move needs demand and never picks the current target`() {
        val current = candidate(3, demand = false)
        val empty = candidate(4, demand = false)
        val busy = candidate(6, demand = true)
        assertEquals(busy.key, Assigner.pickForStandbyMove(fire(), current.key, listOf(current, empty, busy)) { true }!!.first.key)
    }

    @Test
    fun `CD-ASG-16 a worker that fits two roles of a target takes the one with demand`() {
        val brewer = role("brewer", setOf("poison"), handler = "cobblemon_dynamics:brewing_speed")
        val brewStoker = role("brew_stoker", setOf("fire"), priority = 10, handler = "cobblemon_dynamics:brewing_fuel")
        val salazzle = fire(types = linkedSetOf("poison", "fire"))
        fun stand(withDemand: Set<RoleDefinition>) = CandidateView(
            TargetKey.block(dim, BlockPos(2, 64, 0)),
            Vec3(2.5, 64.5, 0.5),
            listOf(brewStoker, brewer),
            demandOf = { it in withDemand },
        ) { withDemand.isNotEmpty() }
        assertEquals(brewer, Assigner.pickForIdle(salazzle, listOf(stand(setOf(brewer)))) { true }?.second)
        assertEquals(brewStoker, Assigner.pickForIdle(salazzle, listOf(stand(setOf(brewStoker)))) { true }?.second)
        assertEquals(brewStoker, Assigner.pickForIdle(salazzle, listOf(stand(emptySet()))) { true }?.second)
    }

    @Test
    fun `CD-ASG-22 an unbound Bug-Ground worker gets no role at a tree`() {
        val lumberjack = role("lumberjack", setOf("bug"), autoAssign = false, handler = "cobblemon_dynamics:lumberjack")
        val nincada = WorkerView(UUID.randomUUID(), Vec3.ZERO, linkedSetOf("bug", "ground"), false, false) { false }
        assertNull(Assigner.pickForIdle(nincada, listOf(candidate(3, listOf(lumberjack)))) { true })
    }

    /** CD-CRP-06: a crop is one candidate in each lane, with the role of that lane. */
    @Test
    fun `CD-ASG-23 an unbound Grass-Ground worker takes the nearer crop of either lane with the role of that lane`() {
        val cultivator = role("cultivator", setOf("ground"), handler = "cobblemon_dynamics:cultivator")
        val harvester = role("harvester", setOf("grass"), handler = "cobblemon_dynamics:harvester")
        val torterra = WorkerView(UUID.randomUUID(), Vec3(0.5, 64.0, 0.5), linkedSetOf("grass", "ground"), false, false) { false }
        fun crop(x: Int, grown: Boolean) = listOf(
            CandidateView(TargetKey.block(dim, BlockPos(x, 64, 0), "cultivator"), Vec3(x + 0.5, 64.5, 0.5), listOf(cultivator), true) {
                !grown
            },
            CandidateView(TargetKey.block(dim, BlockPos(x, 64, 0), "harvester"), Vec3(x + 0.5, 64.5, 0.5), listOf(harvester), true) {
                grown
            },
        )
        val growingNear = Assigner.pickForIdle(torterra, crop(5, grown = true) + crop(2, grown = false)) { true }
        assertEquals(TargetKey.block(dim, BlockPos(2, 64, 0), "cultivator") to cultivator, growingNear?.let { it.first.key to it.second })
        val grownNear = Assigner.pickForIdle(torterra, crop(5, grown = false) + crop(2, grown = true)) { true }
        assertEquals(TargetKey.block(dim, BlockPos(2, 64, 0), "harvester") to harvester, grownNear?.let { it.first.key to it.second })
    }

    @Test
    fun `CD-CRP-10 an idle worker of a releasing role takes only a crop with demand, the nearest first`() {
        val grower = role("cultivator", setOf("ground"), handler = "cobblemon_dynamics:cultivator")
        val ground = WorkerView(UUID.randomUUID(), Vec3(0.5, 64.0, 0.5), setOf("ground"), false, false) { false }
        fun crop(x: Int, demand: Boolean) =
            CandidateView(TargetKey.block(dim, BlockPos(x, 64, 0), "cultivator"), Vec3(x + 0.5, 64.5, 0.5), listOf(grower), true) { demand }
        val grown = crop(1, demand = false)
        val growing = crop(4, demand = true)
        assertEquals(growing.key, Assigner.pickForIdle(ground, listOf(grown, growing)) { true }?.first?.key)
        assertNull(Assigner.pickForIdle(ground, listOf(grown)) { true })
        // A role that waits in Standby still takes the nearest target, demand or not (CD-ASG-03).
        val idleFurnace = candidate(1, demand = false)
        assertEquals(idleFurnace.key, Assigner.pickForIdle(fire(), listOf(idleFurnace, candidate(4))) { true }?.first?.key)
    }

    private val cultivator = role("cultivator", setOf("ground"), handler = "cobblemon_dynamics:cultivator")
    private val potCultivator = role("cultivator_botanypots", setOf("ground"), handler = "cobblemon_dynamics:pot_cultivator")
    private val archaeologist = role("archaeologist", setOf("ground"), handler = "cobblemon_dynamics:archaeology").copy(
        defersTo = setOf(id("cultivator"), id("cultivator_botanypots")),
    )
    private fun ground() = WorkerView(UUID.randomUUID(), Vec3(0.5, 64.0, 0.5), setOf("ground"), false, false) { false }
    private fun site(x: Int, ready: Boolean = true) =
        CandidateView(TargetKey.block(dim, BlockPos(x, 64, 0)), Vec3(x + 0.5, 64.5, 0.5), listOf(archaeologist)) { ready }
    private fun crop(x: Int, growing: Boolean, roles: List<RoleDefinition> = listOf(cultivator), lane: String = "cultivator") =
        CandidateView(
            TargetKey.block(dim, BlockPos(x, 64, 0), lane),
            Vec3(x + 0.5, 64.5, 0.5),
            roles,
            needsDemand = true,
            demandOf = { growing },
        ) { growing }

    /** CD-ARC-04: a Ground-type keeps a free crop that still grows over a nearer site, and digs once every crop is fully grown. */
    @Test
    fun `CD-ARC-04 a free growing crop wins over a nearer site, and a fully grown one does not`() {
        val near = site(2)
        assertEquals(cultivator, Assigner.pickForIdle(ground(), listOf(near, crop(6, growing = true))) { true }?.second)
        assertEquals(archaeologist, Assigner.pickForIdle(ground(), listOf(near, crop(6, growing = false))) { true }?.second)
        assertEquals(near.key, Assigner.pickForIdle(ground(), listOf(near, crop(6, growing = false))) { true }?.first?.key)
        assertEquals(archaeologist, Assigner.pickForIdle(ground(), listOf(near)) { true }?.second)
    }

    /** A crop that another worker holds, or that this worker skips, is no free candidate, so it keeps no worker from a site. */
    @Test
    fun `CD-ARC-04 a crop that is taken or skipped does not hold the worker back from a site`() {
        val near = site(2)
        val growing = crop(6, growing = true)
        assertEquals(archaeologist, Assigner.pickForIdle(ground(), listOf(near, growing)) { it != growing.key }?.second)
        val skipping = WorkerView(UUID.randomUUID(), Vec3(0.5, 64.0, 0.5), setOf("ground"), false, false) { it == growing.key }
        assertEquals(archaeologist, Assigner.pickForIdle(skipping, listOf(near, growing)) { true }?.second)
    }

    /** `defers_to` names the Botany Pots Cultivator by its role id, `cultivator_botanypots`, as ADR 0025 and CD-ARC-03 write it. */
    @Test
    fun `CD-ARC-04 a growing crop in a Botany Pot also holds the worker back from a site`() {
        val pot = crop(6, growing = true, roles = listOf(potCultivator), lane = "pot_cultivator")
        assertEquals(potCultivator, Assigner.pickForIdle(ground(), listOf(site(2), pot)) { true }?.second)
    }

    /** CD-ARC-04: a Standby move goes to a growing crop before another site, and a worker whose types fit no listed role digs. */
    @Test
    fun `CD-ARC-04 a Standby move also defers, and only to roles that the worker can do`() {
        val current = TargetKey.block(dim, BlockPos(9, 64, 0))
        val near = site(2)
        assertEquals(cultivator, Assigner.pickForStandbyMove(ground(), current, listOf(near, crop(6, growing = true))) { true }?.second)
        val rockGround = archaeologist.copy(types = setOf("ground", "rock"))
        val rockSite = CandidateView(TargetKey.block(dim, BlockPos(2, 64, 0)), Vec3(2.5, 64.5, 0.5), listOf(rockGround)) { true }
        val rock = WorkerView(UUID.randomUUID(), Vec3(0.5, 64.0, 0.5), setOf("rock"), false, false) { false }
        assertEquals(rockGround, Assigner.pickForIdle(rock, listOf(rockSite, crop(6, growing = true))) { true }?.second)
    }

    /**
     * CD-ARC-04: a Work Leash binding ignores `defers_to`. The bind picks the Archaeologist at the site, and a bound worker takes its
     * bound target, never an assigner pick, so no free crop moves it.
     */
    @Test
    fun `CD-ARC-04 a Work Leash binding to a site keeps the Archaeologist there`() {
        val input = BindRules.Input(
            selection = LeashSelection(UUID.randomUUID(), "Sandile"),
            pokemonOwnedByPlayer = true,
            pastureInWorkMode = true,
            fittingRoles = listOf(archaeologist),
            canonical = BlockPos(2, 64, 0),
            insideWorkArea = true,
            boundToOtherOf = { null },
            pending = null,
            sameAsPending = false,
            types = listOf("ground"),
        )
        assertEquals(BindRules.Outcome.Bind(archaeologist, BlockPos(2, 64, 0)), BindRules.evaluate(input, { BindingShape.SINGLE }))
    }
}
