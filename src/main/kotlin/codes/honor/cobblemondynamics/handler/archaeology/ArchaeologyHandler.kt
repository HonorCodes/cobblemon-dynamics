package codes.honor.cobblemondynamics.handler.archaeology

import codes.honor.cobblemondynamics.config.WorkEngineSettings
import codes.honor.cobblemondynamics.handler.ScanKind
import codes.honor.cobblemondynamics.handler.TargetHandler
import codes.honor.cobblemondynamics.handler.WorkContext
import codes.honor.cobblemondynamics.handler.farming.DropFace
import codes.honor.cobblemondynamics.id
import codes.honor.cobblemondynamics.site.ArchaeologySiteBlock
import codes.honor.cobblemondynamics.site.SiteRules
import codes.honor.cobblemondynamics.site.SiteState
import codes.honor.cobblemondynamics.site.SiteTheme
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.Holder
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.tags.TagKey
import net.minecraft.world.entity.Entity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.biome.Biome
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.loot.LootParams
import net.minecraft.world.level.storage.loot.LootTable
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import net.minecraft.world.phys.Vec3

/**
 * The Archaeologist's target: an Archaeological Site (ADR 0025). A dig of `dig_ticks` Working ticks rolls the theme table of the site's
 * biome, drops the loot toward the worker and excavates the site until it regrows (CD-ARC-06). Each dig spends a share of Work Stamina
 * once, and starts only with that share (CD-ARC-07, CD-ARC-08). The role breaks no block, so it asks the land claim checks of a
 * non-breaking role (CD-ARC-05).
 */
object ArchaeologyHandler : TargetHandler {
    private val FROZEN: TagKey<Biome> = biomeTag("archaeology_site/frozen")
    private val OCEAN: TagKey<Biome> = biomeTag("archaeology_site/ocean")
    private val DESERT: TagKey<Biome> = biomeTag("archaeology_site/desert")

    override val id: ResourceLocation = id("archaeology")

    /** A site has a block entity, so a pasture finds it among the block entities of its work area. */
    override val scanKind: ScanKind = ScanKind.BLOCK_ENTITY

    /**
     * A table that every dig rolls in place of the theme's, so that a test knows the loot. Null outside tests. A GameTest that sets it
     * runs in its own batch.
     */
    @Volatile
    var tableForTest: ResourceKey<LootTable>? = null

    /** The Working ticks of the dig in progress, and the share of Work Stamina that the dig spends at its end. */
    private class Memo(var worked: Int = 0, var share: Double = 0.0)

    override fun matches(level: ServerLevel, pos: BlockPos, state: BlockState, blockEntity: BlockEntity?): Boolean =
        state.block is ArchaeologySiteBlock

    override fun stillValid(level: ServerLevel, canonical: BlockPos): Boolean = level.getBlockState(canonical).block is ArchaeologySiteBlock

    /** CD-ARC-05: a ready site, while the land claim checks let the worker change it. */
    override fun hasDemand(ctx: WorkContext): Boolean {
        val state = ctx.level.getBlockState(ctx.target)
        if (state.block !is ArchaeologySiteBlock) return false
        return SiteRules.hasDemand(excavated = state.getValue(SiteState.EXCAVATED), claimAllows = ctx.mayChange(ctx.target))
    }

    override fun onStart(ctx: WorkContext) {
        memoOf(ctx).worked = 0
    }

    override fun onStop(ctx: WorkContext) {
        memoOf(ctx).worked = 0
    }

    /**
     * CD-ARC-08: on the first Working tick of a dig, a worker with less Work Stamina than the dig's share turns Tired, and the engine
     * sends it to rest in this tick. CD-ARC-06: on the dig's last Working tick, the dig happens.
     */
    override fun applyWork(ctx: WorkContext) {
        val memo = memoOf(ctx)
        if (memo.worked == 0) {
            val share = SiteRules.digShare(ctx.pokemon.level, ctx.drainScale)
            val stamina = ctx.stamina
            if (stamina != null && !SiteRules.mayStartDig(stamina.fraction, share)) {
                stamina.tired = true
                return
            }
            memo.share = share
        }
        memo.worked++
        if (memo.worked < SiteRules.digTicks(ctx.role.params)) return
        memo.worked = 0
        dig(ctx, memo.share)
    }

    /**
     * CD-ARC-06, CD-ARC-07: the loot falls from the site's face toward the worker's spot, as a harvest's does, so a Magnet collects it.
     * An empty roll still excavates the site, and the dig spends its share once.
     */
    private fun dig(ctx: WorkContext, share: Double) {
        val level = ctx.level
        val pos = ctx.target
        if (!ctx.mayChange(pos)) return
        val stacks = roll(level, pos, ctx.worker)
        if (!ArchaeologySiteBlock.excavate(level, pos, WorkEngineSettings.current.archaeologySiteRegenTicks)) return
        val face = ctx.spot?.let { DropFace.toward(pos, it) } ?: Direction.UP
        for (stack in stacks) if (!stack.isEmpty) Block.popResourceFromFace(level, pos, face, stack)
        ctx.stamina?.spend(share)
    }

    /** CD-ARC-06: one roll of the site's theme table, with the site's center as the origin and the worker as `THIS_ENTITY`. */
    private fun roll(level: ServerLevel, pos: BlockPos, digger: Entity): List<ItemStack> {
        val key = tableForTest ?: tableOf(themeOf(level.getBiome(pos)))
        val table = level.server.reloadableRegistries().getLootTable(key)
        val params = LootParams.Builder(level)
            .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
            .withParameter(LootContextParams.THIS_ENTITY, digger)
            .create(LootContextParamSets.ARCHAEOLOGY)
        return table.getRandomItems(params)
    }

    /** CD-ARC-10: the theme of [biome], from the 3 biome tags in the order frozen, ocean, desert. */
    fun themeOf(biome: Holder<Biome>): SiteTheme = SiteRules.themeOf(biome.`is`(FROZEN), biome.`is`(OCEAN), biome.`is`(DESERT))

    /** CD-ARC-10: `cobblemon_dynamics:archaeology/site/<theme>`. */
    fun tableOf(theme: SiteTheme): ResourceKey<LootTable> = ResourceKey.create(Registries.LOOT_TABLE, id("archaeology/site/${theme.path}"))

    private fun memoOf(ctx: WorkContext): Memo = ctx.memo.value as? Memo ?: Memo().also { ctx.memo.value = it }

    private fun biomeTag(path: String): TagKey<Biome> = TagKey.create(Registries.BIOME, id(path))
}
