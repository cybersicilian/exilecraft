package com.cybersicilian.exile_tinkers.mixin;

import com.cybersicilian.exile_tinkers.forge.AnvilMetal;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.tables.TinkerTables;
import slimeknights.tconstruct.tables.block.entity.table.TinkerStationBlockEntity;

/**
 * An anvil placed without a metal is an Iron Anvil (#2563). Structure rewrites, Millénaire's plans and the foundry
 * palette place {@code tconstruct:tinkers_anvil} by id alone, so its block entity is made with no NBT and Tinkers' own
 * default, no material: the bare name "Anvil" and Tinkers' default look. Here the anvil's block entity starts as
 * {@link AnvilMetal#UNMADE} instead. Loading still overrides it: a saved {@code Material} sets its own metal, and a
 * block texture clears the material (Tinkers' {@code updateTexture}). A player's anvil takes the metal it was made of
 * when placed. The tinker station and the scorched anvil share this block entity and keep Tinkers' default.
 */
@Mixin(TinkerStationBlockEntity.class)
abstract class AnvilIronDefaultMixin {
    @Shadow
    private MaterialVariantId material;

    @Inject(method = "<init>(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)V",
            at = @At("RETURN"))
    private void exile_tinkers$ironByDefault(BlockPos pos, BlockState state, int size, CallbackInfo ci) {
        if (state.is(TinkerTables.tinkersAnvil.get())) {
            material = AnvilMetal.UNMADE;
        }
    }
}
