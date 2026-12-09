package com.cybersicilian.exile_core.mixin.compat.celestech;

import com.cybersicilian.exile_core.compat.celestech.CelestechTables;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * What a hologram multiblock consumes is paid in the pack's materials (#941). CelesTech's build cost (the structure
 * loader: {@code CosteEstructura.coste}, base list, wall plates and tiers) and its in-place tier cost
 * ({@code CosteMejora.coste}) name its own steel, titanium, silicon, invar and superconductor, which Almost Unified
 * merged away, and the cut vanilla piston and cauldron: no one could pay them. Both lists go through
 * {@link CelestechTables#packMaterials}. Every list already holds CelesTech's Act 8 parts (circuits, coils, containment
 * glass), so no multiblock forms before Act 8. Applied only with CelesTech loaded ({@code CompatMixinPlugin}).
 */
@Mixin(targets = {"com.crist.celestech.ensamblador.CosteEstructura", "com.crist.celestech.mejoras.CosteMejora"},
        remap = false)
abstract class BuildCostsMixin {
    @ModifyReturnValue(method = "coste", at = @At("RETURN"), remap = false)
    private static List<ItemStack> exile$packMaterials(List<ItemStack> costs) {
        return CelestechTables.packMaterials(costs);
    }
}
