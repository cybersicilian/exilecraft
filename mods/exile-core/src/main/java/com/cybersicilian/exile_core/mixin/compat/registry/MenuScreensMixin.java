package com.cybersicilian.exile_core.mixin.compat.registry;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Optional client targets. The plugin checks each owning mod and the registration method. */
@Pseudo
@Mixin(remap = false, targets = {
        "electrodynamics.client.ElectrodynamicsClientRegister",
        "com.crist.celestech.CelesTechClient",
        "blusunrize.immersiveengineering.client.ClientProxy",
        "nuclearscience.client.NuclearScienceClientRegister",
        "com.accbdd.complicated_bees.ComplicatedBees$ClientModEvents",
        "com.breakinblocks.neovitae.client.event.ClientModEventHandler",
        "committee.nova.mods.avaritia.init.registry.ModMenus",
        "de.teamlapen.vampirism.client.core.ModScreens",
        "com.brandon3055.draconicevolution.init.DEClient",
        "com.projectreddog.minetorio.client.ClientSetup$ModBus",
        "com.atsuishio.superbwarfare.init.ModScreens",
        "com.iafenvoy.iceandfire.registry.IafMenus",
        "com.blakebr0.mysticalagriculture.client.ModMenuScreens",
        "com.Polarice3.Goety.init.ClientInitEvents",
        "com.jaquadro.minecraft.storagedrawers.client.ClientModBusSubscriber",
        "io.github.mortuusars.exposure.neoforge.event.NeoForgeClientEvents$ModBus",
        "dev.shadowsoffire.apotheosis.client.AdventureModuleClient",
        "cyberspace.init.CyberspaceModScreens",
        "slimeknights.tconstruct.tables.TableClientEvents",
        "com.aetherteam.aether.inventory.menu.AetherMenuTypes",
        "de.nightstudio.light_bulb_addon_create_crafts_and__addions.client.ClientSetup",
        "voltaic.client.VoltaicClientRegister",
        "com.glodblock.github.extendedae.client.ClientRegistryHandler"
})
abstract class MenuScreensMixin {}
