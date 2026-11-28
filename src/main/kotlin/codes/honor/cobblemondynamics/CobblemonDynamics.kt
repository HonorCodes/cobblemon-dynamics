package codes.honor.cobblemondynamics

import codes.honor.cobblemondynamics.ai.BrainBridge
import codes.honor.cobblemondynamics.ai.DynamicsActivities
import codes.honor.cobblemondynamics.ai.DynamicsMemories
import codes.honor.cobblemondynamics.client.DynamicsClient
import codes.honor.cobblemondynamics.command.DynamicsCommands
import codes.honor.cobblemondynamics.compat.CobblebaseHooks
import codes.honor.cobblemondynamics.compat.CobbleworkersCompat
import codes.honor.cobblemondynamics.compat.CompatLines
import codes.honor.cobblemondynamics.compat.ae2.Ae2Compat
import codes.honor.cobblemondynamics.compat.apothic.ApothicCompat
import codes.honor.cobblemondynamics.compat.ars_nouveau.ArsNouveauCompat
import codes.honor.cobblemondynamics.compat.botanypots.BotanyPotsCompat
import codes.honor.cobblemondynamics.compat.cobblemon_incubator.CobblemonIncubatorCompat
import codes.honor.cobblemondynamics.compat.cookingforblockheads.CookingForBlockheadsCompat
import codes.honor.cobblemondynamics.compat.create_connected.CreateConnectedCompat
import codes.honor.cobblemondynamics.compat.create_enchantment_industry.CeiCompat
import codes.honor.cobblemondynamics.compat.createaddition.CreateAdditionCompat
import codes.honor.cobblemondynamics.compat.dynamictrees.DynamicTreesCompat
import codes.honor.cobblemondynamics.compat.easymagic.EasyMagicCompat
import codes.honor.cobblemondynamics.compat.enchantinginfuser.EnchantingInfuserCompat
import codes.honor.cobblemondynamics.compat.experiencelib.ExperienceLibCompat
import codes.honor.cobblemondynamics.compat.forbidden_arcanus.ForbiddenArcanusCompat
import codes.honor.cobblemondynamics.compat.ftbchunks.FtbChunksCompat
import codes.honor.cobblemondynamics.compat.ftbchunks.FtbTeamsCompat
import codes.honor.cobblemondynamics.compat.immersiveengineering.IeCompat
import codes.honor.cobblemondynamics.compat.ironfurnaces.IronFurnacesCompat
import codes.honor.cobblemondynamics.compat.irons_spellbooks.IronsSpellbooksCompat
import codes.honor.cobblemondynamics.compat.jade.JadeCompat
import codes.honor.cobblemondynamics.compat.mekanism.MekanismCompat
import codes.honor.cobblemondynamics.compat.mekanismgenerators.MekanismGeneratorsCompat
import codes.honor.cobblemondynamics.compat.minecolonies.MineColoniesCompat
import codes.honor.cobblemondynamics.compat.opac.OpacCompat
import codes.honor.cobblemondynamics.compat.pneumaticcraft.PncCompat
import codes.honor.cobblemondynamics.compat.railcraft.RailcraftCompat
import codes.honor.cobblemondynamics.config.ClientConfig
import codes.honor.cobblemondynamics.config.ServerConfig
import codes.honor.cobblemondynamics.config.WorkEngineSettings
import codes.honor.cobblemondynamics.engine.EngineEvents
import codes.honor.cobblemondynamics.engine.QuickWork
import codes.honor.cobblemondynamics.engine.WorkerPush
import codes.honor.cobblemondynamics.handler.HandlerRegistry
import codes.honor.cobblemondynamics.handler.archaeology.ArchaeologyHandler
import codes.honor.cobblemondynamics.handler.capability.FePushHandler
import codes.honor.cobblemondynamics.handler.capability.FluidFillHandler
import codes.honor.cobblemondynamics.handler.cobblemon.HealingChargeHandler
import codes.honor.cobblemondynamics.handler.create.CreateCompat
import codes.honor.cobblemondynamics.handler.farming.CultivatorHandler
import codes.honor.cobblemondynamics.handler.farming.HarvestLootMap
import codes.honor.cobblemondynamics.handler.farming.HarvesterHandler
import codes.honor.cobblemondynamics.handler.farming.PickerHandler
import codes.honor.cobblemondynamics.handler.item.MagnetHandler
import codes.honor.cobblemondynamics.handler.item.TelekinesisHandler
import codes.honor.cobblemondynamics.handler.sentry.SentryHandler
import codes.honor.cobblemondynamics.handler.sentry.SentryWatch
import codes.honor.cobblemondynamics.handler.tree.LumberjackHandler
import codes.honor.cobblemondynamics.handler.vanilla.BrewingFuelHandler
import codes.honor.cobblemondynamics.handler.vanilla.BrewingSpeedHandler
import codes.honor.cobblemondynamics.handler.vanilla.BuddingHandler
import codes.honor.cobblemondynamics.handler.vanilla.EnchantingHandler
import codes.honor.cobblemondynamics.handler.vanilla.EnchantingMenus
import codes.honor.cobblemondynamics.handler.vanilla.FurnaceHandler
import codes.honor.cobblemondynamics.handler.water.FreezerHandler
import codes.honor.cobblemondynamics.handler.xp.PlayerDeaths
import codes.honor.cobblemondynamics.handler.xp.SoulCollectorHandler
import codes.honor.cobblemondynamics.leash.LeashComponents
import codes.honor.cobblemondynamics.leash.LeashInteractions
import codes.honor.cobblemondynamics.leash.LeashResets
import codes.honor.cobblemondynamics.net.DynamicsPayloads
import codes.honor.cobblemondynamics.pasture.AreaWatchers
import codes.honor.cobblemondynamics.registry.DynamicsAttachments
import codes.honor.cobblemondynamics.registry.DynamicsBlocks
import codes.honor.cobblemondynamics.registry.DynamicsEntities
import codes.honor.cobblemondynamics.registry.DynamicsItems
import codes.honor.cobblemondynamics.registry.DynamicsMenus
import codes.honor.cobblemondynamics.registry.DynamicsTabs
import codes.honor.cobblemondynamics.role.RoleRegistry
import codes.honor.cobblemondynamics.xp.XpFluids
import com.mojang.logging.LogUtils
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.ModContainer
import net.neoforged.fml.ModList
import net.neoforged.fml.common.Mod
import net.neoforged.fml.config.ModConfig
import net.neoforged.fml.event.config.ModConfigEvent
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.AddReloadListenerEvent
import net.neoforged.neoforge.event.TagsUpdatedEvent
import org.slf4j.Logger

@Mod(MOD_ID)
class CobblemonDynamics(modBus: IEventBus, container: ModContainer) {
    init {
        LOGGER.info("Cobblemon Dynamics {} loading", container.modInfo.version)
        container.registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC)
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC)
        DynamicsAttachments.REGISTER.register(modBus)
        DynamicsActivities.REGISTER.register(modBus)
        DynamicsMemories.REGISTER.register(modBus)
        DynamicsEntities.REGISTER.register(modBus)
        LeashComponents.REGISTER.register(modBus)
        DynamicsItems.register(modBus)
        DynamicsBlocks.register(modBus)
        DynamicsTabs.REGISTER.register(modBus)
        DynamicsMenus.REGISTER.register(modBus)
        DynamicsPayloads.register(modBus)
        if (FMLEnvironment.dist.isClient) DynamicsClient.register(modBus)
        // Cobblemon reads TaskConfig.types when it loads the behaviour files, which happens after common setup.
        modBus.addListener<FMLCommonSetupEvent> { it.enqueueWork(Runnable { BrainBridge.registerTaskTypes() }) }
        // CD-CMP-06, CD-CMP-07: each compat class loads only when its mod is present.
        if (ModList.get().isLoaded("cobbleworkers")) CobbleworkersCompat.register()
        if (ModList.get().isLoaded("cobblebase")) {
            modBus.addListener<FMLCommonSetupEvent> { event ->
                event.enqueueWork(Runnable { CobblebaseHooks.check { message -> LOGGER.warn(message) } })
            }
        }
        HandlerRegistry.register(FurnaceHandler)
        HandlerRegistry.register(FePushHandler)
        HandlerRegistry.register(BuddingHandler)
        HandlerRegistry.register(BrewingFuelHandler)
        HandlerRegistry.register(BrewingSpeedHandler)
        HandlerRegistry.register(FluidFillHandler)
        HandlerRegistry.register(EnchantingHandler)
        HandlerRegistry.register(TelekinesisHandler)
        HandlerRegistry.register(FreezerHandler)
        HandlerRegistry.register(MagnetHandler)
        HandlerRegistry.register(SoulCollectorHandler)
        HandlerRegistry.register(CultivatorHandler)
        HandlerRegistry.register(HarvesterHandler)
        HandlerRegistry.register(PickerHandler)
        HandlerRegistry.register(LumberjackHandler)
        // CD-MCH-08: Cobblemon is required, so the Healing Machine's handler registers on every server.
        HandlerRegistry.register(HealingChargeHandler)
        HandlerRegistry.register(SentryHandler)
        HandlerRegistry.register(ArchaeologyHandler)
        // CD-PLAT-05: no Create class loads without Create, so Create's roles find no handler and switch off (CD-CFG-10).
        if (ModList.get().isLoaded("create")) CreateCompat.register(modBus)
        // CD-QWK-33: each claim compat class loads only when its mod is present.
        if (ModList.get().isLoaded("ftbchunks")) FtbChunksCompat.register()
        if (ModList.get().isLoaded("ftbteams")) FtbTeamsCompat.register()
        if (ModList.get().isLoaded("openpartiesandclaims")) OpacCompat.register()
        if (ModList.get().isLoaded("minecolonies")) MineColoniesCompat.register()
        // CD-MUS-07: the Muse's stats hook in Apothic Enchanting must apply before the role files load.
        if (ModList.get().isLoaded("apothic_enchanting")) ApothicCompat.register(modBus)
        // CD-FIX-05, CD-FIX-06: the Muse's hooks in the menus of Easy Magic and Enchanting Infuser, also before the role files load.
        if (ModList.get().isLoaded("easymagic")) EasyMagicCompat.register(modBus)
        if (ModList.get().isLoaded("enchantinginfuser")) EnchantingInfuserCompat.register(modBus)
        // CD-XPC-11: experiencelib's XP capability on the outputs of the Experience Collector.
        if (ModList.get().isLoaded("experiencelib")) ExperienceLibCompat.register(modBus)
        // CD-LUM-25: Dynamic Trees fells its own trees for the Lumberjack.
        if (ModList.get().isLoaded("dynamictrees")) DynamicTreesCompat.register()
        // ADR-0020: the machines of other mods, each package behind its mod (CD-OPT-06).
        if (ModList.get().isLoaded("immersiveengineering")) IeCompat.register(modBus)
        if (ModList.get().isLoaded("mekanism")) MekanismCompat.register()
        // Mekanism Generators needs Mekanism, whose classes its compat package also names.
        if (ModList.get().isLoaded("mekanismgenerators")) MekanismGeneratorsCompat.register(modBus)
        if (ModList.get().isLoaded("railcraft")) RailcraftCompat.register()
        if (ModList.get().isLoaded("pneumaticcraft")) PncCompat.register(modBus)
        if (ModList.get().isLoaded("botanypots")) BotanyPotsCompat.register()
        if (ModList.get().isLoaded("irons_spellbooks")) IronsSpellbooksCompat.register(modBus)
        if (ModList.get().isLoaded("create_enchantment_industry")) CeiCompat.register()
        // CD-FUEL-07 to CD-FUEL-12: the Stoker on the furnaces of other mods, each handler only with its mod.
        if (ModList.get().isLoaded("ironfurnaces")) IronFurnacesCompat.register()
        if (ModList.get().isLoaded("cookingforblockheads")) CookingForBlockheadsCompat.register()
        if (ModList.get().isLoaded("forbidden_arcanus")) ForbiddenArcanusCompat.register(modBus)
        if (ModList.get().isLoaded("cobblemon_incubator")) CobblemonIncubatorCompat.register(modBus)
        if (ModList.get().isLoaded("ars_nouveau")) ArsNouveauCompat.register()
        // CD-KIN-05, CD-KIN-06, CD-MCH-01: the Cranker on Create: Connected and AE2, and the Superheater on the Liquid Blaze Burner.
        if (ModList.get().isLoaded("create_connected")) CreateConnectedCompat.register()
        if (ModList.get().isLoaded("ae2")) Ae2Compat.register()
        if (ModList.get().isLoaded("createaddition")) CreateAdditionCompat.register(modBus)
        if (ModList.get().isLoaded("jade")) JadeCompat.register()
        // CD-FRM-03: the loot data map of the farming roles.
        HarvestLootMap.register(modBus)
        // CD-CMP-08: by now the Create integration, the Cobblebase hooks and the Apothic Enchanting compat have loaded their mixin targets.
        modBus.addListener<FMLLoadCompleteEvent> { it.enqueueWork(Runnable { LOGGER.info(mixinLine()) }) }
        modBus.addListener<ModConfigEvent.Loading> { onConfigChanged(it.config) }
        modBus.addListener<ModConfigEvent.Reloading> { onConfigChanged(it.config) }
        NeoForge.EVENT_BUS.addListener<AddReloadListenerEvent> { it.addListener(RoleRegistry) }
        // CD-CRP-05: the farming lines count the tagged blocks once the tags of a data load are bound.
        NeoForge.EVENT_BUS.addListener<TagsUpdatedEvent> { FarmingLines.onTagsUpdated(it) }
        // CD-OPT-11: the compat line of each loaded optional mod, once its compat package registered its adapters and the tags are bound.
        NeoForge.EVENT_BUS.addListener<TagsUpdatedEvent> { CompatLines.onTagsUpdated(it) }
        // CD-XPC-08: the fluid of the Experience Collector's outputs, chosen again after each tag load.
        NeoForge.EVENT_BUS.addListener<TagsUpdatedEvent> { XpFluids.onTagsUpdated(it) }
        EngineEvents.register()
        WorkerPush.warnIfMissing()
        LeashInteractions.register()
        LeashResets.register()
        QuickWork.register()
        EnchantingMenus.register()
        // CD-SOU-12: the spots where players died, whose orbs the Soul Collector leaves for 6,000 ticks.
        PlayerDeaths.register()
        SentryWatch.register()
        DynamicsCommands.register()
    }

    private fun mixinLine(): String = LoadLines.mixins(
        LoadLines.mixinEntries(
            MixinState.offered(),
            MixinState.skipped(),
            MixinState.merged(),
            MixinState.withHandlers(),
            MixinState::applied,
        ),
    )

    // The server config loads after the data packs, so a load rebuilds the roles too, not only a reload.
    private fun onConfigChanged(config: ModConfig) {
        if (config.spec !== ServerConfig.SPEC) return
        WorkEngineSettings.reload()
        RoleRegistry.rebuild()
        AreaWatchers.refreshAll()
    }

    companion object {
        @JvmField
        val LOGGER: Logger = LogUtils.getLogger()
    }
}
