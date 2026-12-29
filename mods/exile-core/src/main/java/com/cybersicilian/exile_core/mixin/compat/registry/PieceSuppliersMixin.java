package com.cybersicilian.exile_core.mixin.compat.registry;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Optional client targets. The plugin checks each owning mod and the registration method. */
@Pseudo
@Mixin(remap = false, targets = {
        "com.aetherteam.aether.world.structurepiece.AetherStructurePieceTypes",
        "com.ninni.spawn.registry.SpawnStructurePieceTypes",
        "twilightforest.init.TFStructurePieceTypes"
})
abstract class PieceSuppliersMixin {}
