package com.cybersicilian.exile_core.mixin.compat.registry;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Optional client targets. The plugin checks each owning mod and the registration method. */
@Pseudo
@Mixin(remap = false, targets = {
        "dev.shadowsoffire.apotheosis.Apoth$Tiles",
        "com.glodblock.github.extendedae.common.EAESingletons",
        "xfacthd.framedblocks.common.FBContent",
        "blusunrize.immersiveengineering.common.register.IEBlockEntities",
        "com.blakebr0.mysticalagriculture.init.ModTileEntities",
        "slimeknights.tconstruct.smeltery.TinkerSmeltery",
        "slimeknights.tconstruct.tables.TinkerTables",
        "committee.nova.mods.avaritia.init.registry.ModTileEntities",
        "com.github.jarva.arsadditions.setup.registry.AddonBlockRegistry",
        "com.hollingsworth.arsnouveau.setup.registry.BlockRegistry",
        "com.teamabnormals.blueprint.core.registry.BlueprintBlockEntityTypes",
        "vazkii.botania.common.block.block_entity.BotaniaBlockEntities",
        "dan200.computercraft.shared.ModRegistry$BlockEntities",
        "net.mcreator.createatam.init.CreateThingsAndMiscModBlockEntities",
        "electrodynamics.common.block.subtype.SubtypeMachine",
        "com.projectreddog.minetorio.registry.ModBlockEntities",
        "com.breakinblocks.neovitae.common.blockentity.NVTiles",
        "nuclearscience.common.block.subtype.SubtypeNuclearMachine",
        "rearth.oritech.init.BlockEntitiesContent"
})
abstract class BlockSuppliersMixin {}
