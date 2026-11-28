package codes.honor.cobblemondynamics.site

import net.minecraft.world.level.block.state.properties.BooleanProperty

/** The block state of an Archaeological Site (CD-ARC-01). */
object SiteState {
    /** True from a dig until the site regrows (CD-ARC-06, CD-ARC-09). A new site is ready. */
    val EXCAVATED: BooleanProperty = BooleanProperty.create("excavated")
}
