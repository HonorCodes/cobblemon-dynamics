package codes.honor.cobblemondynamics.site

import codes.honor.cobblemondynamics.registry.DynamicsBlocks
import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.core.component.DataComponentMap
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntity.DataComponentInput
import net.minecraft.world.level.block.state.BlockState

/**
 * The game time at which an excavated Archaeological Site is ready again (CD-ARC-06). It never ticks: a scheduled block tick regrows the
 * site (CD-ARC-09). The block state says whether the site is excavated, so [readyAt] counts only while it is.
 */
class ArchaeologySiteBlockEntity(pos: BlockPos, state: BlockState) :
    BlockEntity(DynamicsBlocks.ARCHAEOLOGICAL_SITE_TYPE.get(), pos, state) {
    var readyAt: Long = 0
        private set

    /** Sets the game time at which the site is ready again, and marks the block entity for saving. */
    fun markReadyAt(time: Long) {
        readyAt = time
        setChanged()
    }

    /** The ticks left until the site is ready, 0 for a ready site (CD-ARC-11, CD-ARC-14). */
    fun remaining(now: Long): Long = if (blockState.getValue(SiteState.EXCAVATED)) SiteRules.remaining(readyAt, now) else 0

    override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.saveAdditional(tag, registries)
        tag.putLong(READY_AT, readyAt)
    }

    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        readyAt = tag.getLong(READY_AT)
    }

    /** CD-ARC-11: the loot table copies the ticks left to the drop of a broken excavated site. A ready site drops a plain item. */
    override fun collectImplicitComponents(components: DataComponentMap.Builder) {
        super.collectImplicitComponents(components)
        val left = level?.let { remaining(it.gameTime) } ?: 0
        if (left > 0) components.set(DynamicsBlocks.SITE_REGEN_REMAINING.get(), left.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
    }

    /** CD-ARC-11: a site placed from an item that carries ticks left is ready only after them. */
    override fun applyImplicitComponents(input: DataComponentInput) {
        super.applyImplicitComponents(input)
        val left = input.get(DynamicsBlocks.SITE_REGEN_REMAINING.get()) ?: return
        markReadyAt((level?.gameTime ?: 0) + left)
    }

    private companion object {
        const val READY_AT = "ready_at"
    }
}
