package codes.honor.cobblemondynamics.handler.tree

import codes.honor.cobblemondynamics.OnceLogger
import codes.honor.cobblemondynamics.handler.ClaimMemo
import codes.honor.cobblemondynamics.handler.ScanKind
import codes.honor.cobblemondynamics.handler.TargetHandler
import codes.honor.cobblemondynamics.handler.WorkContext
import codes.honor.cobblemondynamics.handler.farming.DropFace
import codes.honor.cobblemondynamics.handler.farming.SaplingRules
import codes.honor.cobblemondynamics.id
import codes.honor.cobblemondynamics.role.RoleDefinition
import codes.honor.cobblemondynamics.role.RoleRegistry
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.TicketType
import net.minecraft.tags.BlockTags
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.decoration.GlowItemFrame
import net.minecraft.world.entity.decoration.HangingEntity
import net.minecraft.world.entity.decoration.ItemFrame
import net.minecraft.world.entity.decoration.Painting
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.block.BaseRailBlock
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.RailShape
import net.minecraft.world.level.material.FluidState
import net.minecraft.world.phys.AABB
import java.util.concurrent.atomic.AtomicLong

/**
 * The Lumberjack's target (ADR-0017): a tree that a Work Leash names, keyed by its trunk base cell. The worker fells the whole tree with
 * its own natural leaves and the blocks that hang on it, drops the loot beside the trunk, and always replants its sapling, from the
 * drops first. The binding then waits on the sapling, as a bound Harvester waits on its crop. Each block goes with `Level.setBlock`, so
 * the fell is silent and no listener of a player's break hears it. A tree of Dynamic Trees falls by that mod's own fell instead
 * (CD-LUM-25).
 */
object LumberjackHandler : TargetHandler {
    /** CD-LUM-25: the fell of a mod whose trees fall by its own rules. Its compat package registers one while the mod is loaded. */
    interface ModFell {
        /** Fells the tree whose base log is [base] for [worker], or returns false when [base] holds no tree of the mod. */
        fun fell(level: ServerLevel, base: BlockPos, worker: LivingEntity): Boolean

        /** R89: whether [state] is a branch of the mod, whatever its tags. */
        fun isBranch(state: BlockState): Boolean
    }

    /** CD-LUM-25: Dynamic Trees' own fell, which `compat/dynamictrees/` registers while that mod is loaded. */
    var dynamicTrees: ModFell? = null
        internal set

    /** CD-LUM-27: a run ends within a few ticks, and a run that never ends gives its chunks back after this lifespan. */
    private const val TICKET_TICKS = 600

    /** CD-LUM-27: the ticket of a running fell. Each run has its own number, so two runs that share a chunk keep their own tickets. */
    private val FELL_TICKET: TicketType<Long> = TicketType.create("cobblemon_dynamics_fell", Comparator.naturalOrder(), TICKET_TICKS)

    private val runs = AtomicLong()
    private val warnings = OnceLogger()

    override val id: ResourceLocation = id("lumberjack")

    /** CD-LUM-01: a role of the Work Leash only scans nothing. */
    override val scanKind: ScanKind = ScanKind.NONE

    /** CD-LUM-02. The search waits for the bind, which [bindRefusal] checks. */
    override fun matches(level: ServerLevel, pos: BlockPos, state: BlockState, blockEntity: BlockEntity?): Boolean =
        TreeRules.matches(TreeFactsReader.factsOf(state))

    /** CD-LUM-03: the search runs once from the clicked cell. */
    override fun canonical(level: ServerLevel, pos: BlockPos): BlockPos = TreeRules.canonical(TreeFactsReader(level)::facts, pos, maxLogs())

    override fun isPartOfTarget(level: ServerLevel, canonical: BlockPos, pos: BlockPos): Boolean {
        if (pos == canonical) return true
        val base = TreeFactsReader.stateOf(level, canonical)?.let(TreeFactsReader::factsOf) ?: return false
        if (!base.logTarget) return false
        val cell = TreeFactsReader.stateOf(level, pos)?.let(TreeFactsReader::factsOf) ?: return false
        return TreeRules.isPartOfTarget(base, cell)
    }

    /** CD-LSH-33: a log over a log of its kind is no base cell, which needs no search. */
    override fun resolvesToItself(level: ServerLevel, pos: BlockPos): Boolean =
        TreeRules.resolvesToItself(TreeFactsReader(level)::facts, pos, maxLogs())

    /**
     * CD-LUM-19, CD-LSH-08: the binding keeps its base cell through the fell and the regrowth. CD-LSH-37: a log whose trunk base is another
     * cell of its 2 × 2 is no base, so the binding lets it go.
     */
    override fun bindingHolds(level: ServerLevel, canonical: BlockPos): Boolean {
        val reader = TreeFactsReader(level)
        return TreeRules.bindingHolds(reader.facts(canonical), reader.facts(canonical.below())) &&
            !TreeRules.besideBase(reader::facts, canonical)
    }

    /** CD-ASG-24: the trunk base cells of the tree, or of the saplings that grow it. */
    override fun growthCells(level: ServerLevel, canonical: BlockPos): List<BlockPos> =
        TreeRules.growthCells(TreeFactsReader(level)::facts, canonical, squareKey(level, canonical) in squares)

    /**
     * CD-ASG-24: the base cells of the 2 × 2 trunks that a fell started on, so that the square's columns stay out of work spots between
     * the fell and the replant, and after a replant of the corner alone. At most [MAX_SQUARES], the oldest first out.
     */
    private val squares: MutableSet<String> = java.util.Collections.newSetFromMap(
        java.util.Collections.synchronizedMap(
            object : LinkedHashMap<String, Boolean>() {
                override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Boolean>): Boolean = size > MAX_SQUARES
            },
        ),
    )

    private const val MAX_SQUARES = 4096

    private fun squareKey(level: ServerLevel, base: BlockPos): String = "${level.dimension().location()}@${base.asLong()}"

    /**
     * CD-LSH-35: the bases of the fells that run now, each until its run ends or its tickets lapse, so a switch answer holds through a fell
     * also when its cache expires.
     */
    private val activeRuns: MutableMap<String, Long> = java.util.Collections.synchronizedMap(HashMap())

    /** Forgets every square and run when the server stops. */
    fun reset() {
        squares.clear()
        activeRuns.clear()
    }

    /** CD-ASG-25: the fell and the replant change the base cell. */
    override val growsTrees: Boolean = true

    override val breaksBlocks: Boolean = true

    override fun breakTargets(level: ServerLevel, canonical: BlockPos, role: RoleDefinition): List<BlockPos> {
        val reader = TreeFactsReader(level)
        val failed: (Throwable) -> Unit = { e ->
            warnings.warn("shell:${e.javaClass.name}") { "The Lumberjack plans no fell at $canonical, because a block's check fails: $e" }
        }
        return breakTargets(
            cells = reader::facts,
            canonical = canonical,
            role = role,
            dynamicTrees = dynamicTrees != null,
            shellOf = { tree ->
                ShellRule.shell(tree, { pos -> standing(level, pos) }, failed) { pos, gone -> stands(level, tree, gone, pos) }
            },
            hangingOf = { tree, shell ->
                hangingOn(level, tree.cells + shell).map { it.pos to BuiltInRegistries.ENTITY_TYPE.getKey(it.type) }
            },
        )
    }

    internal fun breakTargets(
        cells: (BlockPos) -> CellFacts,
        canonical: BlockPos,
        role: RoleDefinition,
        dynamicTrees: Boolean = false,
        shellOf: (Tree) -> Set<BlockPos>? = { emptySet() },
        hangingOf: (Tree, Set<BlockPos>) -> List<Pair<BlockPos, ResourceLocation>> = { _, _ -> emptyList() },
    ): List<BlockPos> {
        val baseFacts = cells(canonical)
        if (!baseFacts.logTarget) return emptyList()
        val params = LumberjackParams.from(role)
        val tree = TreeRules.treeOn(cells, canonical, params.maxLogs, params.maxLeaves, dynamicTrees) ?: return listOf(canonical)
        if (TreeRules.feller(baseFacts, dynamicTrees) == null) return listOf(canonical)
        val shell = shellOf(tree) ?: return listOf(canonical)
        val hanging = hangingOf(tree, shell)
        return FellPlan.of(tree, shell, hanging) { cells(it).blockId }.breakCells(hanging.map { it.first })
    }

    internal fun hasActiveRun(memo: ClaimMemo): Boolean = (memo.value as? Memo)?.run != null

    /** The claim follows the binding, so a claim on a sapling stays while the worker waits for the tree. */
    override fun stillValid(level: ServerLevel, canonical: BlockPos): Boolean = bindingHolds(level, canonical)

    override fun allowsSpot(level: ServerLevel, canonical: BlockPos, spot: BlockPos, bodyHeight: Double): Boolean =
        TreeFactsReader.stateOf(level, spot.below())?.let { TreeRules.allowsSpotBelow(TreeFactsReader.factsOf(it)) } ?: false

    /** CD-LUM-20: a player never leashes a worker to a tree that it will not fell. */
    override fun bindRefusal(level: ServerLevel, canonical: BlockPos, role: RoleDefinition): String? {
        val params = LumberjackParams.of(role.params)
        val hook = dynamicTrees != null
        val refused = TreeRules.refusesBind(TreeFactsReader(level)::facts, canonical, params.maxLogs, params.maxLeaves, hook)
        return TreeRules.CANNOT_FELL.takeIf { refused }
    }

    /**
     * CD-LSH-35: a refusal whose search read a cell of a chunk that is not loaded is unknown (null), so a switch role keeps its binding
     * until the tree's chunks load.
     */
    override fun switchAnswer(level: ServerLevel, canonical: BlockPos, role: RoleDefinition): Boolean? {
        activeRuns[squareKey(level, canonical)]?.let { until -> if (level.gameTime < until) return true }
        val params = LumberjackParams.of(role.params)
        val reader = TreeFactsReader(level)
        if (TreeRules.refusesBind(reader::facts, canonical, params.maxLogs, params.maxLeaves, dynamicTrees != null)) {
            return if (reader.metUnloaded) null else false
        }
        return stillValid(level, canonical)
    }

    /** CD-LUM-10, CD-LUM-13, CD-TEAM-08: a tree stands on the base cell, and claim use and break checks allow its fell. */
    override fun hasDemand(ctx: WorkContext): Boolean {
        val memo = memoOf(ctx)
        if (memo.run != null) return true
        if (memo.clock.isRefused(ctx.now)) return false
        if (memo.tree(ctx) == null) return false
        if (memo.clock.isCountingDown) return true
        val planned = fell(ctx.level, ctx.target, LumberjackParams.from(ctx.role))
        if (planned == null || !FellPlan.allowed(planned.plan, ctx.mayChange, ctx.mayBreak) || !planned.breakCells.all(ctx.mayBreak)) {
            memo.clock.refuse(ctx.now, ctx.stalled)
            return false
        }
        return true
    }

    /** CD-LUM-11: the fell comes T ticks of Working for each log after this start. */
    override fun onStart(ctx: WorkContext) {
        val memo = memoOf(ctx)
        val tree = memo.tree(ctx) ?: return
        val ticksPerLog = FellClock.ticksPerLog(ctx.pokemon.level, LumberjackParams.of(ctx.role.params), ctx.multiplier)
        memo.clock.start(ctx.now, ticksPerLog, tree.logs.size)
    }

    override fun applyWork(ctx: WorkContext) {
        val memo = memoOf(ctx)
        memo.run?.let { run ->
            if (run.step { remove(ctx.level, it, memo.loot) }) end(ctx, memo, run)
            return
        }
        if (!memo.clock.isFellTick(ctx.now)) return
        memo.wait.forget()
        val params = LumberjackParams.from(ctx.role)
        // CD-LUM-12, CD-LUM-13, CD-LUM-29: every question in this tick, before any block changes. A refusal, or a tree that gets no
        // plan, changes nothing and waits.
        val fell = fell(ctx.level, ctx.target, params)
        if (fell == null || !FellPlan.allowed(fell.plan, ctx.mayChange, ctx.mayBreak) || !fell.breakCells.all(ctx.mayBreak)) {
            memo.clock.refuse(ctx.now, ctx.stalled)
            return
        }
        if (fell.feller == Feller.DYNAMIC_TREES) {
            if (!fellByDynamicTrees(ctx, fell.plan.base)) memo.clock.refuse(ctx.now, ctx.stalled)
            return
        }
        val run = FellRun(fell.plan, params.blocksPerTick, tickets(ctx.level))
        memo.run = run
        activeRuns[squareKey(ctx.level, fell.plan.base)] = ctx.now + TICKET_TICKS
        if (fell.plan.twoByTwo) squares += squareKey(ctx.level, fell.plan.base)
        // CD-LUM-30: the item frames and paintings come off first, silently, and their items pop with the drops. They never count for
        // the replant: a sapling in a frame is no sapling of the tree.
        for (entity in fell.hanging) {
            if (entity.isRemoved) continue
            memo.hanging += dropsOf(entity)
            entity.discard()
        }
        if (run.step { remove(ctx.level, it, memo.loot) }) end(ctx, memo, run)
    }

    /** CD-LUM-15: a fell that has started completes, also when the work stops or the claim ends during it. */
    override fun onStop(ctx: WorkContext) = complete(ctx)

    override fun onUnclaim(ctx: WorkContext) = complete(ctx)

    override fun canSlack(ctx: WorkContext): Boolean = canSlack(ctx.memo)

    fun canSlack(memo: ClaimMemo): Boolean = (memo.value as? Memo)?.run == null

    internal fun attachRunForTest(memo: ClaimMemo, run: FellRun?) {
        val m = memo.value as? Memo ?: Memo().also { memo.value = it }
        m.run = run
    }

    /** The fell of the tree on [base], with its shell, or null when no tree within the role's limits stands there. GameTests read it. */
    fun plan(level: ServerLevel, base: BlockPos, params: LumberjackParams): FellPlan? = fell(level, base, params)?.plan

    private class Fell(val plan: FellPlan, val breakCells: List<BlockPos>, val hanging: List<HangingEntity>, val feller: Feller)

    private fun fell(level: ServerLevel, base: BlockPos, params: LumberjackParams): Fell? {
        val reader = TreeFactsReader(level)
        val hook = dynamicTrees != null
        val tree = TreeRules.treeOn(reader::facts, base, params.maxLogs, params.maxLeaves, hook) ?: return null
        val feller = TreeRules.feller(reader.facts(base), hook) ?: return null
        val failed: (Throwable) -> Unit = { e ->
            warnings.warn("shell:${e.javaClass.name}") { "The Lumberjack plans no fell at $base, because a block's check fails: $e" }
        }
        val shell = ShellRule.shell(tree, { pos -> standing(level, pos) }, failed) { pos, gone -> stands(level, tree, gone, pos) }
            ?: return null
        val hanging = hangingOn(level, tree.cells + shell)
        val cells = hanging.map { it.pos to BuiltInRegistries.ENTITY_TYPE.getKey(it.type) }
        val fPlan = FellPlan.of(tree, shell, cells) { reader.facts(it).blockId }
        val breakCells = fPlan.breakCells(hanging.map { it.pos })
        return Fell(fPlan, breakCells, hanging, feller)
    }

    /**
     * CD-LUM-25: once every claim question allowed the fell, Dynamic Trees fells the tree for the worker by its own rules, which may play
     * its own sounds (ADR-0017, decision 15). It drops the wood where the tree falls and owns the regrowth, so nothing pops or is
     * replanted here. A fell that fails leaves the role on and waits as a refused fell waits (CD-LUM-29).
     */
    private fun fellByDynamicTrees(ctx: WorkContext, base: BlockPos): Boolean {
        val hook = dynamicTrees ?: return false
        val failed = { e: Throwable ->
            warnings.warn("dynamictrees:${e.javaClass.name}") { "Dynamic Trees fails to fell the tree at $base for the Lumberjack: $e" }
            false
        }
        return try {
            hook.fell(ctx.level, base, ctx.worker)
        } catch (e: Exception) {
            failed(e)
        } catch (e: LinkageError) {
            failed(e)
        }
    }

    /**
     * R89: whether the hook reports [state] as a branch of Dynamic Trees. A test that fails reports no branch and leaves the role on
     * (CD-LUM-29), and the branch tag and the namespace of `TreeRules.isDynamicTrees` still find the trees of Dynamic Trees.
     */
    internal fun hookedBranch(state: BlockState): Boolean {
        val hook = dynamicTrees ?: return false
        val failed = { e: Throwable ->
            warnings.warn("dynamictrees-branch:${e.javaClass.name}") { "Dynamic Trees fails to tell whether $state is a branch: $e" }
            false
        }
        return try {
            hook.isBranch(state)
        } catch (e: Exception) {
            failed(e)
        } catch (e: LinkageError) {
            failed(e)
        }
    }

    /**
     * CD-LUM-09: whether the block at [pos] stands once the tree's cells and [gone] are empty. An ascending rail also needs its raised
     * side, which vanilla checks only on a neighbour's update, when it drops the rail where it lies.
     */
    private fun stands(level: ServerLevel, tree: Tree, gone: Set<BlockPos>, pos: BlockPos): Boolean {
        val state = TreeFactsReader.stateOf(level, pos) ?: return true
        val view = HollowLevel(level) { it in tree.cells || it in gone }
        if (!state.canSurvive(view, pos)) return false
        val rail = state.block as? BaseRailBlock ?: return true
        val side = raisedSide(state.getValue(rail.shapeProperty)) ?: return true
        return BaseRailBlock.canSupportRigidBlock(view, pos.relative(side))
    }

    private fun raisedSide(shape: RailShape): Direction? = when (shape) {
        RailShape.ASCENDING_EAST -> Direction.EAST
        RailShape.ASCENDING_WEST -> Direction.WEST
        RailShape.ASCENDING_NORTH -> Direction.NORTH
        RailShape.ASCENDING_SOUTH -> Direction.SOUTH
        else -> null
    }

    /** CD-LUM-30: the item frames, glow item frames and paintings that hang on a cell of [hollow]. */
    private fun hangingOn(level: ServerLevel, hollow: Set<BlockPos>): List<HangingEntity> {
        if (hollow.isEmpty()) return emptyList()
        val box = AABB(
            hollow.minOf { it.x }.toDouble(),
            hollow.minOf { it.y }.toDouble(),
            hollow.minOf { it.z }.toDouble(),
            hollow.maxOf { it.x } + 1.0,
            hollow.maxOf { it.y } + 1.0,
            hollow.maxOf { it.z } + 1.0,
        ).inflate(1.0)
        return level.getEntitiesOfClass(HangingEntity::class.java, box) { it is ItemFrame || it is Painting }
            .filter { entity -> HangingRule.supports(entity.boundingBox, entity.direction).any { it in hollow } }
    }

    /** What a hanging entity drops when it breaks: the frame and its item, or the painting. */
    private fun dropsOf(entity: HangingEntity): List<ItemStack> = when (entity) {
        is GlowItemFrame -> listOf(ItemStack(Items.GLOW_ITEM_FRAME), entity.item.copy())
        is ItemFrame -> listOf(ItemStack(Items.ITEM_FRAME), entity.item.copy())
        else -> listOf(ItemStack(Items.PAINTING))
    }.filterNot { it.isEmpty }

    private fun complete(ctx: WorkContext) {
        val memo = ctx.memo.value as? Memo ?: return
        val run = memo.run ?: return
        if (run.finish { remove(ctx.level, it, memo.loot) }) end(ctx, memo, run)
    }

    /** CD-LUM-27: the tickets of one run, which keep each chunk of its plan loaded until its end. */
    private fun tickets(level: ServerLevel): FellRun.Tickets {
        val run = runs.incrementAndGet()
        return FellRun.Tickets(
            add = { chunk -> level.chunkSource.addRegionTicket(FELL_TICKET, ChunkPos(chunk), 0, run) },
            remove = { chunk -> level.chunkSource.removeRegionTicket(FELL_TICKET, ChunkPos(chunk), 0, run) },
        )
    }

    /** The cells next to [pos] that hold a block, in loaded chunks. */
    private fun standing(level: ServerLevel, pos: BlockPos): List<BlockPos> =
        TreeSearch.faces(pos).filter { TreeFactsReader.stateOf(level, it)?.isAir == false }

    /**
     * CD-LUM-06, CD-LUM-14, CD-LUM-16: the loot of the cell as it stands, then the cell's fluid. A cell whose block changed since the plan
     * stays, and so does a leaf that a player placed there since.
     */
    private fun remove(level: ServerLevel, step: FellStep, loot: MutableList<ItemStack>) {
        val state = TreeFactsReader.stateOf(level, step.pos) ?: return
        if (!FellPlan.stillHolds(step, TreeFactsReader.factsOf(state))) return
        loot += lootOf(level, step, state)
        val flags = if (step.shell) Block.UPDATE_CLIENTS or Block.UPDATE_KNOWN_SHAPE else Block.UPDATE_ALL
        level.setBlock(step.pos, state.fluidState.createLegacyBlock(), flags)
        try {
            state.spawnAfterBreak(level, step.pos, ItemStack.EMPTY, true)
        } catch (e: Exception) {
            warnings.warn("break:${step.blockId}") { "The Lumberjack skips the break effects of ${step.blockId}, which fail: $e" }
        }
    }

    /** CD-LUM-29: a block whose loot fails goes with no loot, so the fell still completes and the role stays on. */
    private fun lootOf(level: ServerLevel, step: FellStep, state: BlockState): List<ItemStack> = try {
        Block.getDrops(state, level, step.pos, level.getBlockEntity(step.pos), null, ItemStack.EMPTY).filterNot { it.isEmpty }
    } catch (e: Exception) {
        warnings.warn("loot:${step.blockId}") { "The Lumberjack drops nothing for ${step.blockId}, because its loot fails: $e" }
        emptyList()
    }

    /**
     * CD-LUM-16 to CD-LUM-18, CD-LUM-31 to CD-LUM-33: after the last block, the replant plants its kind, takes what it can from the
     * drops and creates the rest, and the other items pop toward the spot. The run ends and gives its chunks back also when a drop fails
     * (CD-LUM-27, CD-LUM-29).
     */
    private fun end(ctx: WorkContext, memo: Memo, run: FellRun) {
        val level = ctx.level
        val plan = run.plan
        try {
            val drops = FellPlan.merged(memo.loot.map { it to it.count }, same = ItemStack::isSameItemSameComponents)
            // CD-LUM-31: the kind comes from the tree's own leaves and log. A dropped sapling counts only when it is of that kind, so a
            // stray sapling never decides the kind.
            val kind = SaplingSource.kind(
                leafIds = plan.leafIds,
                baseLogId = plan.baseId,
                leafSapling = { leaf -> LeafSaplings.of(level, leaf, plan.base)?.let(::ItemStack) },
                byId = { id -> BuiltInRegistries.ITEM.getOptional(id).orElse(null)?.let(::ItemStack) },
                isSapling = { saplingOf(it) != null },
                survives = { stack -> saplingOf(stack)?.let { stands(level, it, plan.base) } == true },
                warnings = warnings,
            )
            // CD-LUM-17: a claim can change during a fell of several ticks, so the replant asks the use question of each cell again.
            val replant = kind?.let { item ->
                ReplantRule.choose(
                    item,
                    held = drops.filter { ItemStack.isSameItemSameComponents(it.first, item) }.sumOf { it.second },
                    base = plan.base,
                    twoByTwo = plan.twoByTwo,
                    survives = { stack, cell -> canPlant(level, stack, cell) },
                    needsFour = { stack -> saplingOf(stack)?.defaultBlockState()?.`is`(SaplingRules.NEEDS_FOUR) == true },
                    allowed = ctx.mayChange,
                )
            }
            if (kind != null && replant == null) {
                val sapling = saplingOf(kind)
                if (sapling != null && sapling.defaultBlockState().`is`(SaplingRules.NEEDS_FOUR)) {
                    ReplantRule.warnStump(BuiltInRegistries.BLOCK.getKey(sapling), plan.base, warnings)
                }
            }
            val sapling = replant?.let { saplingOf(it.item) }?.defaultBlockState()
            // CD-LUM-29: each cell plants in its own try, so a throw from another mod's neighbour update loses no drop.
            val planted = if (replant != null && sapling != null) replant.cells.count { plant(level, it, sapling) } else 0
            val taken = listOfNotNull(replant?.takeIf { sapling != null }?.let { it.item to it.takenFor(planted) })
            val face = DropFace.toward(plan.base, ctx.spot ?: plan.base)
            for ((stack, count) in FellPlan.merged(
                drops,
                taken,
                ItemStack::isSameItemSameComponents,
            )) {
                pop(level, plan.base, face, stack, count)
            }
            for ((stack, count) in FellPlan.merged(memo.hanging.map { it to it.count }, same = ItemStack::isSameItemSameComponents)) {
                pop(level, plan.base, face, stack, count)
            }
        } finally {
            activeRuns.remove(squareKey(level, plan.base))
            memo.run = null
            memo.loot.clear()
            memo.hanging.clear()
            run.release()
        }
    }

    /** [count] items like [stack], in stacks of its largest size. A stack that fails to pop leaves the others alone (CD-LUM-29). */
    private fun pop(level: ServerLevel, base: BlockPos, face: Direction, stack: ItemStack, count: Int) {
        var left = count
        while (left > 0) {
            val size = minOf(left, stack.maxStackSize.coerceAtLeast(1))
            try {
                Block.popResourceFromFace(level, base, face, stack.copyWithCount(size))
            } catch (e: Exception) {
                warnings.warn("drop:${e.javaClass.name}") { "The Lumberjack loses a drop of ${stack.item}, which fails: $e" }
            }
            left -= size
        }
    }

    /**
     * Plants [sapling] in [cell], and tells whether the cell holds it. A throw, as from another mod's block that hears the change, logs
     * once, and the cell counts as planted when it holds the sapling after all.
     */
    private fun plant(level: ServerLevel, cell: BlockPos, sapling: BlockState): Boolean = try {
        level.setBlock(cell, sapling, Block.UPDATE_ALL) || TreeFactsReader.stateOf(level, cell)?.`is`(sapling.block) == true
    } catch (e: Exception) {
        failedPlant(level, cell, sapling, e)
    } catch (e: LinkageError) {
        failedPlant(level, cell, sapling, e)
    }

    private fun failedPlant(level: ServerLevel, cell: BlockPos, sapling: BlockState, e: Throwable): Boolean {
        warnings.warn("plant:${e.javaClass.name}") { "The Lumberjack's replant at $cell fails: $e" }
        return TreeFactsReader.stateOf(level, cell)?.`is`(sapling.block) == true
    }

    /** The sapling that [stack] places, if its block is in `#minecraft:saplings`. */
    private fun saplingOf(stack: ItemStack): Block? =
        (stack.item as? BlockItem)?.block?.takeIf { it.defaultBlockState().`is`(BlockTags.SAPLINGS) }

    /** A sapling goes only into an empty cell where it stands. */
    private fun canPlant(level: ServerLevel, stack: ItemStack, cell: BlockPos): Boolean {
        val block = saplingOf(stack) ?: return false
        return TreeFactsReader.stateOf(level, cell)?.isAir == true && stands(level, block, cell)
    }

    /** Whether [sapling] stands in [cell]. A sapling of another mod whose check fails stands nowhere, and logs once (CD-LUM-29). */
    private fun stands(level: ServerLevel, sapling: Block, cell: BlockPos): Boolean = try {
        sapling.defaultBlockState().canSurvive(level, cell)
    } catch (e: Exception) {
        failedSapling(sapling, e)
    } catch (e: LinkageError) {
        failedSapling(sapling, e)
    }

    private fun failedSapling(sapling: Block, e: Throwable): Boolean {
        warnings.warn("sapling:${BuiltInRegistries.BLOCK.getKey(sapling)}") { "The Lumberjack plants no $sapling, whose check fails: $e" }
        return false
    }

    /** The largest `max_logs` of the active Lumberjack roles, so that a click finds the base of any tree that one of them fells. */
    private fun maxLogs(): Int = RoleRegistry.current.active.filter { it.handler === this }
        .maxOfOrNull { LumberjackParams.of(it.definition.params).maxLogs } ?: LumberjackParams.DEFAULT.maxLogs

    private fun memoOf(ctx: WorkContext): Memo = ctx.memo.value as? Memo ?: Memo().also { ctx.memo.value = it }

    /** What one claim keeps: the clock, a fell in progress and its loot, and the last tree search. */
    private class Memo {
        val clock = FellClock()
        val wait = TreeWait()
        var run: FellRun? = null
        val loot = ArrayList<ItemStack>()

        /** CD-LUM-30: the items of the frames and paintings that the fell took, which pop but never count for the replant. */
        val hanging = ArrayList<ItemStack>()

        /** CD-LUM-28: the tree on the claim's target. A base cell with no log of the tag has none, which costs one read. */
        fun tree(ctx: WorkContext): Tree? {
            val base = TreeFactsReader.stateOf(ctx.level, ctx.target)
            return wait.tree(ctx.now, baseIsLog = base != null && base.`is`(TreeFactsReader.TARGETS)) {
                val params = LumberjackParams.from(ctx.role)
                TreeRules.treeOn(TreeFactsReader(ctx.level)::facts, ctx.target, params.maxLogs, params.maxLeaves, dynamicTrees != null)
            }
        }
    }

    /**
     * The level as it reads once the fell has removed the cells that [hollow] names, each of which then holds only its fluid. A cell of a
     * chunk that is not loaded reads as bedrock, so the view never loads a chunk and a block there keeps its support.
     */
    private class HollowLevel(private val level: ServerLevel, private val hollow: (BlockPos) -> Boolean) : LevelReader by level {
        override fun getBlockState(pos: BlockPos): BlockState {
            val state = TreeFactsReader.stateOf(level, pos) ?: return Blocks.BEDROCK.defaultBlockState()
            return if (hollow(pos)) state.fluidState.createLegacyBlock() else state
        }

        override fun getFluidState(pos: BlockPos): FluidState = getBlockState(pos).fluidState

        override fun getBlockEntity(pos: BlockPos): BlockEntity? =
            if (hollow(pos) || TreeFactsReader.stateOf(level, pos) == null) null else level.getBlockEntity(pos)

        override fun isEmptyBlock(pos: BlockPos): Boolean = getBlockState(pos).isAir
    }
}
