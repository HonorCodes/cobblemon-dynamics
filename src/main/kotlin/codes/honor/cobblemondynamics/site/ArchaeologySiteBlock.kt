package codes.honor.cobblemondynamics.site

import codes.honor.cobblemondynamics.registry.DynamicsBlocks
import com.mojang.serialization.MapCodec
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.RandomSource
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.BaseEntityBlock
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.RenderShape
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockBehaviour
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition

/**
 * The Archaeological Site (ADR 0025): a block that an Archaeologist digs for archaeology loot, and that regrows on a scheduled block tick
 * (CD-ARC-09). It is neither a falling block nor a brushable block, so it stays where a player builds it, and a brush does nothing to it
 * (CD-ARC-01, CD-ARC-12). Its block entity holds the time at which it is ready again and never ticks.
 */
class ArchaeologySiteBlock(properties: BlockBehaviour.Properties) : BaseEntityBlock(properties) {
    init {
        registerDefaultState(stateDefinition.any().setValue(SiteState.EXCAVATED, false))
    }

    override fun codec(): MapCodec<ArchaeologySiteBlock> = CODEC

    /** `BaseEntityBlock` renders nothing unless a block says otherwise. */
    override fun getRenderShape(state: BlockState): RenderShape = RenderShape.MODEL

    override fun newBlockEntity(pos: BlockPos, state: BlockState): BlockEntity = ArchaeologySiteBlockEntity(pos, state)

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(SiteState.EXCAVATED)
    }

    /** CD-ARC-11: an item that carries ticks left places an excavated site. */
    override fun getStateForPlacement(context: BlockPlaceContext): BlockState =
        defaultBlockState().setValue(SiteState.EXCAVATED, (context.itemInHand.get(DynamicsBlocks.SITE_REGEN_REMAINING.get()) ?: 0) > 0)

    /** CD-ARC-11: the block entity took the item's ticks left before this call, so the site's regrowth tick waits for them. */
    override fun setPlacedBy(level: Level, pos: BlockPos, state: BlockState, placer: LivingEntity?, stack: ItemStack) {
        super.setPlacedBy(level, pos, state, placer, stack)
        if (level !is ServerLevel || !state.getValue(SiteState.EXCAVATED)) return
        val site = level.getBlockEntity(pos) as? ArchaeologySiteBlockEntity ?: return
        level.scheduleTick(pos, this, delay(site.remaining(level.gameTime)))
    }

    /**
     * CD-ARC-09: at or after the site's ready time, it regrows. Before it, as after a restore of an older world, the tick waits for
     * the rest of the time.
     */
    override fun tick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) {
        if (!state.getValue(SiteState.EXCAVATED)) return
        val site = level.getBlockEntity(pos) as? ArchaeologySiteBlockEntity
        val wait = site?.let { SiteRules.rescheduleTicks(it.readyAt, level.gameTime) }
        if (wait != null) {
            level.scheduleTick(pos, this, delay(wait))
        } else {
            level.setBlock(pos, state.setValue(SiteState.EXCAVATED, false), UPDATE_ALL)
        }
    }

    /**
     * A break in creative mode drops no loot, so an excavated site drops its item here with the ticks left, as the Charge Cell does
     * with its FE (CD-GEN-13). A ready site drops nothing in creative mode.
     */
    override fun playerWillDestroy(level: Level, pos: BlockPos, state: BlockState, player: Player): BlockState {
        val left = (level.getBlockEntity(pos) as? ArchaeologySiteBlockEntity)?.remaining(level.gameTime) ?: 0
        if (!level.isClientSide && player.isCreative && left > 0) {
            val stack = ItemStack(this)
            stack.set(DynamicsBlocks.SITE_REGEN_REMAINING.get(), delay(left))
            val drop = ItemEntity(level, pos.x + 0.5, pos.y + 0.5, pos.z + 0.5, stack)
            drop.setDefaultPickUpDelay()
            level.addFreshEntity(drop)
        }
        return super.playerWillDestroy(level, pos, state, player)
    }

    companion object {
        val CODEC: MapCodec<ArchaeologySiteBlock> = simpleCodec(::ArchaeologySiteBlock)

        /**
         * CD-ARC-06: the dig of the ready site at [pos] excavates it until [regenTicks] from now, and schedules the tick that regrows it.
         * False for a cell that holds no ready site.
         */
        fun excavate(level: ServerLevel, pos: BlockPos, regenTicks: Int): Boolean {
            val state = level.getBlockState(pos)
            if (state.block !is ArchaeologySiteBlock || state.getValue(SiteState.EXCAVATED)) return false
            if (level.getBlockEntity(pos) !is ArchaeologySiteBlockEntity) return false
            level.setBlock(pos, state.setValue(SiteState.EXCAVATED, true), UPDATE_ALL)
            val site = level.getBlockEntity(pos) as? ArchaeologySiteBlockEntity ?: return false
            site.markReadyAt(level.gameTime + regenTicks)
            level.scheduleTick(pos, state.block, regenTicks.coerceAtLeast(1))
            return true
        }

        /** A scheduled tick waits at least 1 tick, and an `int` of ticks. */
        private fun delay(ticks: Long): Int = ticks.coerceIn(1, Int.MAX_VALUE.toLong()).toInt()
    }
}
