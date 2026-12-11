package com.cybersicilian.exile_core.mixin.compat.dtterralith;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * DT Terralith's poplar cell kit (the second anonymous kit in {@code DTTerralithCellKits}, 1.3.0) holds leaf cells
 * for hydration 0 to 4 only, while a Dynamic Trees leaf keeps its hydration in vanilla's leaf distance, 1 to 7. A
 * poplar leaf at 5 to 7 (a leaf block's default state, or one a world generator set to vanilla's decay distance, as
 * the drainage's Crowns did until 2026-12-11) threw ArrayIndexOutOfBounds from every neighbour's leaf tick and
 * crashed the world tick, again on each reload of that chunk. The kit now reads such a leaf as its fullest (its
 * default hydration, 4); the leaf's own next tick solves its real hydration from the branches round it. Every other
 * kit in the pack (Dynamic Trees', DT Quark's) holds all seven. Checked against dtterralith-1.3.0. Only vanilla types
 * are named; applied with DT Terralith. {@code require = 0}: a DT Terralith change leaves the kit as it ships.
 */
@Pseudo
@Mixin(targets = "maxhyper.dtterralith.cellkits.DTTerralithCellKits$2", remap = false)
public abstract class PoplarHydrationClampMixin {
    @Shadow
    public abstract int getDefaultHydration();

    @ModifyVariable(method = "getCellForLeaves(I)Lcom/dtteam/dynamictrees/api/cell/Cell;", at = @At("HEAD"),
            argsOnly = true, require = 0)
    private int exile$clampHydro(int hydro) {
        return Math.max(0, Math.min(hydro, getDefaultHydration()));
    }
}
