package codes.honor.cobblemondynamics.test

import codes.honor.cobblemondynamics.MOD_ID
import codes.honor.cobblemondynamics.config.EngineSettings
import codes.honor.cobblemondynamics.config.WorkEngineSettings
import codes.honor.cobblemondynamics.engine.WorkerStatus
import codes.honor.cobblemondynamics.fx.JarParticleCatalog
import codes.honor.cobblemondynamics.handler.archaeology.ArchaeologyHandler
import codes.honor.cobblemondynamics.id
import codes.honor.cobblemondynamics.registry.DynamicsBlocks
import codes.honor.cobblemondynamics.registry.DynamicsTabs
import codes.honor.cobblemondynamics.role.RoleRegistry
import codes.honor.cobblemondynamics.site.ArchaeologySiteBlock
import codes.honor.cobblemondynamics.site.ArchaeologySiteBlockEntity
import codes.honor.cobblemondynamics.site.SiteState
import codes.honor.cobblemondynamics.site.SiteTheme
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.AfterBatch
import net.minecraft.gametest.framework.BeforeBatch
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestAssertException
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.tags.BlockTags
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.crafting.CraftingInput
import net.minecraft.world.item.crafting.RecipeType
import net.minecraft.world.level.biome.Biome
import net.minecraft.world.level.biome.Biomes
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.CropBlock
import net.minecraft.world.level.block.DispenserBlock
import net.minecraft.world.level.block.entity.DispenserBlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.loot.LootParams
import net.minecraft.world.level.storage.loot.LootTable
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import kotlin.math.abs

/**
 * The Archaeological Site and the Archaeologist on the real game (ADR 0025): the registries, the recipe, a brush, the theme tables, and
 * digs by a pastured Ground-type. The tests that dig run in their own batch, which sets `regenTicks` to 1,200 and rolls a test table
 * that always gives 1 bone.
 */
@GameTestHolder(MOD_ID)
@PrefixGameTestTemplate(false)
class ArchaeologySiteTests {
    private val siteRel = BlockPos(7, 2, 3)

    private fun site(helper: GameTestHelper, rel: BlockPos = siteRel): ArchaeologySiteBlockEntity {
        helper.setBlock(rel, DynamicsBlocks.ARCHAEOLOGICAL_SITE.get())
        return helper.getBlockEntity(rel)
    }

    private fun state(helper: GameTestHelper, rel: BlockPos = siteRel): BlockState = helper.getBlockState(rel)

    private fun excavated(helper: GameTestHelper, rel: BlockPos = siteRel): Boolean = state(helper, rel).getValue(SiteState.EXCAVATED)

    private fun drops(helper: GameTestHelper, rel: BlockPos = siteRel): List<ItemEntity> =
        helper.level.getEntitiesOfClass(ItemEntity::class.java, AABB(helper.absolutePos(rel)).inflate(3.0))

    /** A Work Mode pasture at the center of a 15 x 15 floor with one tethered [spec] at Friendship 0 (CD-PRG-17). */
    private fun worker(helper: GameTestHelper, spec: String = "diglett level=100"): PokemonEntity {
        val owner = TestKit.owner(helper)
        val pasture = TestKit.placePasture(helper, BlockPos(7, 1, 7), owner)
        TestKit.workMode(pasture, true)
        return TestKit.tether(helper, pasture, owner, spec).also { it.pokemon.setFriendship(0, true) }
    }

    /**
     * CD-ARC-01: the block, its item and its block entity type are registered, a new site is ready, a shovel mines it, its block
     * entity has no ticker, and the creative tab lists it. A site over air stays there for 40 ticks.
     */
    @GameTest(template = "floor_9x5x9")
    fun cdArc01SiteIsRegisteredAndNeverFalls(helper: GameTestHelper) {
        val block = BuiltInRegistries.BLOCK.get(id("archaeological_site"))
        helper.assertTrue(block === DynamicsBlocks.ARCHAEOLOGICAL_SITE.get(), "CD-ARC-01: the block registry holds $block")
        val item = BuiltInRegistries.ITEM.get(id("archaeological_site"))
        helper.assertTrue(item === DynamicsBlocks.ARCHAEOLOGICAL_SITE_ITEM.get(), "CD-ARC-01: the item registry holds $item")
        val type = BuiltInRegistries.BLOCK_ENTITY_TYPE.get(id("archaeological_site"))
        helper.assertTrue(type === DynamicsBlocks.ARCHAEOLOGICAL_SITE_TYPE.get(), "CD-ARC-01: the block entity registry holds $type")
        val fresh = block.defaultBlockState()
        helper.assertFalse(fresh.getValue(SiteState.EXCAVATED), "CD-ARC-01: a new site is excavated")
        helper.assertTrue(fresh.`is`(BlockTags.MINEABLE_WITH_SHOVEL), "CD-ARC-01: a shovel does not mine the site")
        helper.assertTrue(
            DynamicsBlocks.ARCHAEOLOGICAL_SITE_ITEM.get() in DynamicsTabs.items(),
            "CD-ARC-01: the creative tab does not list the site",
        )
        val airRel = BlockPos(4, 3, 4)
        helper.setBlock(airRel, block)
        val ticker = helper.getBlockState(airRel).getTicker(helper.level, DynamicsBlocks.ARCHAEOLOGICAL_SITE_TYPE.get())
        helper.assertTrue(ticker == null, "CD-ARC-01: the site's block entity ticks")
        helper.assertBlockPresent(Blocks.AIR, airRel.below())
        helper.runAfterDelay(40) {
            helper.assertBlockPresent(block, airRel)
            helper.assertBlockPresent(Blocks.AIR, airRel.below())
            helper.succeed()
        }
    }

    /**
     * CD-ARC-02: 2 sherds, a brush, 3 sand and 3 gravel make 1 site, with Cobblemon's Capture sherd (`cobblemon:capture_sherd`, which
     * the row calls `capture_pottery_sherd`) and a vanilla sherd, with red sand, and with
     * 2 equal sherds. 1 sherd with 4 sand makes nothing.
     */
    @GameTest(template = "floor_9x5x9")
    fun cdArc02SiteCraftsFromTwoSherdsABrushSandAndGravel(helper: GameTestHelper) {
        val capture = BuiltInRegistries.ITEM.get(ResourceLocation.parse("cobblemon:capture_sherd"))
        helper.assertTrue(capture != Items.AIR, "Cobblemon registers no cobblemon:capture_sherd")
        val level = helper.level
        fun craft(items: List<Item>): ItemStack {
            val input = CraftingInput.of(3, 3, items.map { ItemStack(it) })
            return level.recipeManager.getRecipeFor(RecipeType.CRAFTING, input, level)
                .map { it.value().assemble(input, level.registryAccess()) }
                .orElse(ItemStack.EMPTY)
        }
        val rest = listOf(Items.BRUSH, Items.SAND, Items.SAND, Items.SAND, Items.GRAVEL, Items.GRAVEL, Items.GRAVEL)
        val grids = mapOf(
            "a Cobblemon and a vanilla sherd" to listOf(capture, Items.ANGLER_POTTERY_SHERD) + rest,
            "red sand" to listOf(Items.ANGLER_POTTERY_SHERD, capture, Items.BRUSH) + List(3) { Items.RED_SAND } + List(3) { Items.GRAVEL },
            "2 equal sherds" to listOf(Items.ANGLER_POTTERY_SHERD, Items.ANGLER_POTTERY_SHERD) + rest,
        )
        for ((name, grid) in grids) {
            val made = craft(grid)
            helper.assertTrue(
                made.`is`(DynamicsBlocks.ARCHAEOLOGICAL_SITE_ITEM.get()) && made.count == 1,
                "CD-ARC-02: the grid with $name makes $made",
            )
        }
        val oneSherd = listOf(capture, Items.BRUSH) + List(4) { Items.SAND } + List(3) { Items.GRAVEL }
        val none = craft(oneSherd)
        helper.assertTrue(none.isEmpty, "CD-ARC-02: the grid with 1 sherd and 4 sand makes $none")
        helper.succeed()
    }

    /** CD-ARC-03: the role is loaded with its handler, and Cobblemon's jar has each particle of its effect. */
    @GameTest(template = "floor_9x5x9")
    fun cdArc03ArchaeologistIsActiveWithCobblemonParticles(helper: GameTestHelper) {
        val role = RoleRegistry.current.get(id("archaeologist")) ?: throw GameTestAssertException("CD-ARC-03: no active Archaeologist")
        helper.assertTrue(role.handler === ArchaeologyHandler, "CD-ARC-03: the Archaeologist's handler is ${role.handler.id}")
        for (particle in role.definition.effect.actorParticles + role.definition.effect.targetParticles) {
            helper.assertTrue(JarParticleCatalog.contains(particle), "CD-ARC-03: $particle is not in the loaded Cobblemon")
        }
        helper.succeed()
    }

    /**
     * CD-ARC-10: a desert picks `desert`, plains `default`, a snowy plain and a frozen ocean `frozen`, and a warm ocean `ocean`. Each
     * theme table loads, and one roll of it with the archaeology parameters gives at most one item.
     */
    @GameTest(template = "floor_9x5x9")
    fun cdArc10BiomesPickTheirThemeTables(helper: GameTestHelper) {
        val biomes = helper.level.registryAccess().registryOrThrow(Registries.BIOME)
        fun themeOf(key: ResourceKey<Biome>): SiteTheme = ArchaeologyHandler.themeOf(biomes.getHolderOrThrow(key))
        val expected = mapOf(
            Biomes.DESERT to SiteTheme.DESERT,
            Biomes.BADLANDS to SiteTheme.DESERT,
            Biomes.PLAINS to SiteTheme.DEFAULT,
            Biomes.SNOWY_PLAINS to SiteTheme.FROZEN,
            Biomes.FROZEN_OCEAN to SiteTheme.FROZEN,
            Biomes.COLD_OCEAN to SiteTheme.FROZEN,
            Biomes.WARM_OCEAN to SiteTheme.OCEAN,
            Biomes.BEACH to SiteTheme.OCEAN,
        )
        for ((key, theme) in expected) {
            helper.assertTrue(themeOf(key) == theme, "CD-ARC-10: ${key.location()} picks ${themeOf(key)}, not $theme")
        }
        val origin = Vec3.atCenterOf(helper.absolutePos(siteRel))
        for (theme in SiteTheme.entries) {
            val table = helper.level.server.reloadableRegistries().getLootTable(ArchaeologyHandler.tableOf(theme))
            helper.assertTrue(table !== LootTable.EMPTY, "CD-ARC-10: the table of $theme does not load")
            repeat(50) {
                val params = LootParams.Builder(helper.level)
                    .withParameter(LootContextParams.ORIGIN, origin)
                    .create(LootContextParamSets.ARCHAEOLOGY)
                val items = table.getRandomItems(params)
                helper.assertTrue(items.size <= 1, "CD-ARC-10: one roll of $theme gave $items")
            }
        }
        helper.succeed()
    }

    /**
     * CD-ARC-12: a player's brush on a ready site for 200 ticks, and a dispenser that fires a brush at it, change nothing and drop
     * nothing. CD-ARC-11: the ready site then breaks into a plain item, with no ticks left on it.
     */
    @GameTest(template = "floor_9x5x9", timeoutTicks = 400)
    fun cdArc12BrushDoesNothingToASite(helper: GameTestHelper) {
        val rel = BlockPos(4, 2, 4)
        site(helper, rel)
        val player = TestKit.owner(helper)
        val stand = helper.absoluteVec(Vec3(4.5, 2.0, 2.5))
        TestKit.place(player, stand.x, stand.y, stand.z)
        TestKit.lookAt(helper, player, rel)
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack(Items.BRUSH))
        TestKit.clickBlock(helper, player, rel, Direction.NORTH)
        val dispenserRel = BlockPos(4, 2, 6)
        val toSite = helper.absolutePos(rel).subtract(helper.absolutePos(dispenserRel))
        val facing = Direction.getNearest(toSite.x.toDouble(), toSite.y.toDouble(), toSite.z.toDouble())
        helper.setBlock(dispenserRel, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, facing))
        helper.getBlockEntity<DispenserBlockEntity>(dispenserRel).setItem(0, ItemStack(Items.BRUSH))
        helper.setBlock(dispenserRel.above(), Blocks.REDSTONE_BLOCK)
        var ticks = 0
        helper.onEachTick {
            val stack = player.mainHandItem
            stack.onUseTick(helper.level, player, stack.getUseDuration(player) - ticks)
            ticks++
            helper.assertFalse(excavated(helper, rel), "CD-ARC-12: the brush excavated the site after $ticks ticks")
            helper.assertTrue(drops(helper, rel).isEmpty(), "CD-ARC-12: the brush dropped ${drops(helper, rel).map { it.item }}")
            if (ticks < 200) return@onEachTick
            helper.assertTrue(
                helper.getBlockEntity<DispenserBlockEntity>(dispenserRel).getItem(0).`is`(Items.BRUSH),
                "CD-ARC-12: the dispenser's brush left it",
            )
            helper.level.destroyBlock(helper.absolutePos(rel), true)
            val broken = drops(helper, rel).map { it.item }
            helper.assertTrue(
                broken.size == 1 && broken.single().`is`(DynamicsBlocks.ARCHAEOLOGICAL_SITE_ITEM.get()),
                "the ready site dropped $broken",
            )
            val left = broken.single().get(DynamicsBlocks.SITE_REGEN_REMAINING.get())
            helper.assertTrue(left == null, "CD-ARC-11: the ready site's item carries $left ticks")
            helper.succeed()
        }
    }

    /** CD-ARC-05: a worker that claims an excavated site waits there in Standby, digs nothing, and the site stays excavated. */
    @GameTest(template = "floor_15x6x15", timeoutTicks = 800)
    fun cdArc05WorkerWaitsInStandbyAtAnExcavatedSite(helper: GameTestHelper) {
        site(helper)
        helper.assertTrue(
            ArchaeologySiteBlock.excavate(helper.level, helper.absolutePos(siteRel), 288_000),
            "the site did not excavate",
        )
        val diglett = worker(helper)
        val key = TestKit.keyOf(helper, helper.absolutePos(siteRel))
        var since = -1L
        helper.onEachTick {
            val worker = TestKit.workerOf(helper, diglett) ?: return@onEachTick
            helper.assertTrue(worker.status != WorkerStatus.WORKING, "CD-ARC-05: the Diglett Works at an excavated site")
            helper.assertTrue(excavated(helper), "CD-ARC-05: the excavated site regrew")
            helper.assertTrue(drops(helper).isEmpty(), "CD-ARC-05: the site dropped ${drops(helper).map { it.item }}")
            if (worker.status != WorkerStatus.STANDBY || TestKit.claimOf(helper, diglett)?.key != key) return@onEachTick
            if (since < 0) since = helper.tick
            if (helper.tick - since >= 40) helper.succeed()
        }
    }

    /**
     * CD-ARC-06, CD-ARC-07: a level-100 Diglett digs a ready site after 60 Working ticks. The test table gives 1 bone, which lies beside
     * the site, the site is excavated until 1,200 ticks from the dig with a scheduled tick, and the dig cost 25% of Work Stamina.
     */
    @GameTest(template = "floor_15x6x15", timeoutTicks = 800, batch = BATCH)
    fun cdArc06DigDropsTheLootAndExcavatesTheSite(helper: GameTestHelper) {
        val entity = site(helper)
        val diglett = worker(helper)
        var workingSince = -1L
        var before = 1.0
        helper.onEachTick {
            val worker = TestKit.workerOf(helper, diglett) ?: return@onEachTick
            if (!excavated(helper)) {
                if (worker.status == WorkerStatus.WORKING && workingSince < 0) workingSince = helper.level.gameTime
                before = worker.stamina.fraction
                helper.assertTrue(drops(helper).isEmpty(), "CD-ARC-06: loot dropped before the dig")
                return@onEachTick
            }
            val now = helper.level.gameTime
            helper.assertTrue(workingSince >= 0 && now - workingSince >= 59, "CD-ARC-06: the dig took ${now - workingSince} ticks")
            val loot = drops(helper).map { it.item }
            helper.assertTrue(
                loot.size == 1 && loot.single().`is`(Items.BONE) && loot.single().count == 1,
                "CD-ARC-06: the dig dropped $loot",
            )
            helper.assertTrue(entity.readyAt == now + 1_200, "CD-ARC-06: the site is ready at ${entity.readyAt}, dug at $now")
            helper.assertTrue(
                helper.level.blockTicks.hasScheduledTick(helper.absolutePos(siteRel), DynamicsBlocks.ARCHAEOLOGICAL_SITE.get()),
                "CD-ARC-06: the excavated site has no scheduled tick",
            )
            val spent = before - worker.stamina.fraction
            helper.assertTrue(spent in 0.25..0.2502, "CD-ARC-07: the dig spent $spent of Work Stamina")
            helper.succeed()
        }
    }

    /**
     * CD-ARC-09: with `regenTicks` at 1,200, the dug site is still excavated 1,199 ticks after the dig and ready at 1,200, from its
     * scheduled tick alone.
     */
    @GameTest(template = "floor_15x6x15", timeoutTicks = 2_000, batch = BATCH)
    fun cdArc09SiteRegrowsAfterRegenTicks(helper: GameTestHelper) {
        site(helper)
        val diglett = worker(helper)
        var dugAt = -1L
        helper.onEachTick {
            if (TestKit.workerOf(helper, diglett) == null) return@onEachTick
            val now = helper.level.gameTime
            if (dugAt < 0) {
                if (excavated(helper)) dugAt = now
                return@onEachTick
            }
            when {
                now < dugAt + 1_200 -> helper.assertTrue(excavated(helper), "CD-ARC-09: the site regrew ${now - dugAt} ticks after the dig")

                now == dugAt + 1_200 -> {
                    helper.assertFalse(excavated(helper), "CD-ARC-09: the site is still excavated 1,200 ticks after the dig")
                    helper.succeed()
                }

                else -> throw GameTestAssertException("CD-ARC-09: the tick of ${dugAt + 1_200} was missed")
            }
        }
    }

    /**
     * CD-ARC-08: a level-100 Diglett held at 20% Work Stamina until it Works turns Tired at the site with no dig. One held at 25% digs,
     * and the dig leaves it at 0% and Tired.
     */
    @GameTest(template = "floor_15x6x15", timeoutTicks = 800, batch = BATCH)
    fun cdArc08AWorkerUnderTheShareRestsFirst(helper: GameTestHelper) {
        site(helper)
        val diglett = worker(helper)
        var tiredAt = -1L
        helper.onEachTick {
            val worker = TestKit.workerOf(helper, diglett) ?: return@onEachTick
            helper.assertFalse(excavated(helper), "CD-ARC-08: the Diglett dug at ${worker.stamina}")
            helper.assertTrue(drops(helper).isEmpty(), "CD-ARC-08: the site dropped ${drops(helper).map { it.item }}")
            if (tiredAt < 0 && !worker.tired) {
                worker.stamina.fraction = 0.20
                return@onEachTick
            }
            if (tiredAt < 0) tiredAt = helper.tick
            helper.assertTrue(worker.tired, "CD-ARC-08: the Diglett is no longer Tired at ${worker.stamina}")
            if (helper.tick - tiredAt >= 100) helper.succeed()
        }
    }

    @GameTest(template = "floor_15x6x15", timeoutTicks = 800, batch = BATCH)
    fun cdArc08AWorkerAtTheShareDigsToZero(helper: GameTestHelper) {
        site(helper)
        val diglett = worker(helper)
        var worked = false
        helper.onEachTick {
            val worker = TestKit.workerOf(helper, diglett) ?: return@onEachTick
            if (!excavated(helper)) {
                helper.assertFalse(worker.tired, "CD-ARC-08: the Diglett turned Tired at 25% with no dig")
                if (worker.status == WorkerStatus.WORKING) worked = true
                if (!worked) worker.stamina.fraction = 0.25
                return@onEachTick
            }
            helper.assertTrue(worker.stamina.fraction == 0.0 && worker.tired, "CD-ARC-08: the dig at 25% left ${worker.stamina}")
            helper.succeed()
        }
    }

    /**
     * CD-ARC-11: a site dug 100 ticks ago breaks into an item with the ticks left, and the site that the item places is excavated with
     * the same ready time, within 1 tick, and a scheduled tick.
     */
    @GameTest(template = "floor_15x6x15", timeoutTicks = 800, batch = BATCH)
    fun cdArc11ABrokenSiteKeepsItsRegrowthTime(helper: GameTestHelper) {
        val entity = site(helper)
        worker(helper)
        var dugAt = -1L
        helper.onEachTick {
            if (dugAt < 0) {
                if (excavated(helper)) dugAt = helper.level.gameTime
                return@onEachTick
            }
            if (helper.level.gameTime - dugAt < 100) return@onEachTick
            val readyAt = entity.readyAt
            for (drop in drops(helper)) drop.discard()
            helper.level.destroyBlock(helper.absolutePos(siteRel), true)
            val broken = drops(helper).map { it.item }.filter { it.`is`(DynamicsBlocks.ARCHAEOLOGICAL_SITE_ITEM.get()) }
            helper.assertTrue(broken.size == 1, "CD-ARC-11: the broken site dropped $broken")
            val stack = broken.single()
            val left = stack.get(DynamicsBlocks.SITE_REGEN_REMAINING.get())
            helper.assertTrue(left == (readyAt - helper.level.gameTime).toInt(), "CD-ARC-11: the item carries $left ticks")
            for (drop in drops(helper)) drop.discard()
            val owner = TestKit.owner(helper)
            owner.setItemInHand(InteractionHand.MAIN_HAND, stack.copy())
            val placedRel = BlockPos(3, 2, 11)
            TestKit.clickBlock(helper, owner, placedRel.below(), Direction.UP)
            helper.assertBlockPresent(DynamicsBlocks.ARCHAEOLOGICAL_SITE.get(), placedRel)
            helper.assertTrue(excavated(helper, placedRel), "CD-ARC-11: the placed site is ready")
            val placed = helper.getBlockEntity<ArchaeologySiteBlockEntity>(placedRel)
            helper.assertTrue(abs(placed.readyAt - readyAt) <= 1, "CD-ARC-11: ready at ${placed.readyAt}, not $readyAt")
            helper.assertTrue(
                helper.level.blockTicks.hasScheduledTick(helper.absolutePos(placedRel), DynamicsBlocks.ARCHAEOLOGICAL_SITE.get()),
                "CD-ARC-11: the placed site has no scheduled tick",
            )
            helper.succeed()
        }
    }

    /**
     * CD-ARC-04: a level-100 Diglett keeps a growing wheat crop 6 blocks away over a site 4 blocks away, as the Cultivator, and digs the
     * site once the wheat is fully grown.
     */
    @GameTest(template = "floor_15x6x15", timeoutTicks = 2_400, batch = BATCH)
    fun cdArc04TheCropComesBeforeTheSite(helper: GameTestHelper) {
        site(helper)
        val wheatRel = BlockPos(7, 2, 13)
        helper.setBlock(wheatRel.below(), Blocks.FARMLAND)
        helper.setBlock(wheatRel, Blocks.WHEAT)
        val diglett = worker(helper)
        helper.onEachTick {
            val role = TestKit.engine(helper).roleOf(diglett.pokemon.uuid)?.definition?.id
            val wheat = helper.getBlockState(wheatRel)
            helper.assertTrue(wheat.`is`(Blocks.WHEAT), "the wheat is gone: $wheat")
            if (!(Blocks.WHEAT as CropBlock).isMaxAge(wheat)) {
                helper.assertFalse(excavated(helper), "CD-ARC-04: the Diglett dug the site while the wheat grows")
                helper.assertTrue(role != id("archaeologist"), "CD-ARC-04: the Diglett took the site while the wheat grows")
                return@onEachTick
            }
            if (excavated(helper)) helper.succeed()
        }
    }

    /** CD-ARC-04: a Diglett bound to the site digs it, though a growing wheat crop is free beside the pasture. */
    @GameTest(template = "floor_15x6x15", timeoutTicks = 800, batch = BATCH)
    fun cdArc04ABindingKeepsTheWorkerAtItsSite(helper: GameTestHelper) {
        site(helper)
        helper.setBlock(BlockPos(9, 1, 7), Blocks.FARMLAND)
        helper.setBlock(BlockPos(9, 2, 7), Blocks.WHEAT)
        val owner = TestKit.owner(helper)
        val pasture = TestKit.placePasture(helper, BlockPos(7, 1, 7), owner)
        TestKit.workMode(pasture, true)
        val diglett = TestKit.tether(helper, pasture, owner, "diglett level=100")
        val binding = TestKit.bind(helper, owner, diglett, siteRel)
        helper.assertTrue(binding?.roleId == id("archaeologist"), "CD-ARC-04: the leash bound $binding")
        helper.onEachTick {
            val role = TestKit.engine(helper).roleOf(diglett.pokemon.uuid)?.definition?.id
            helper.assertTrue(role == null || role == id("archaeologist"), "CD-ARC-04: the bound Diglett took the role $role")
            if (excavated(helper)) helper.succeed()
        }
    }

    @BeforeBatch(batch = BATCH)
    fun digSettings(@Suppress("UNUSED_PARAMETER") level: ServerLevel) {
        saved = WorkEngineSettings.current
        WorkEngineSettings.current = WorkEngineSettings.current.copy(archaeologySiteRegenTicks = 1_200)
        ArchaeologyHandler.tableForTest =
            ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(TEST_MOD_ID, "one_bone"))
    }

    @AfterBatch(batch = BATCH)
    fun normalSettings(@Suppress("UNUSED_PARAMETER") level: ServerLevel) {
        WorkEngineSettings.current = saved ?: EngineSettings.DEFAULT
        saved = null
        ArchaeologyHandler.tableForTest = null
    }

    private companion object {
        const val BATCH = "archaeology_site"

        private var saved: EngineSettings? = null
    }
}
