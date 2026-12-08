package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.contamination.LandContamination;
import com.cybersicilian.exile_core.food.GrownWhere;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Campfire cooking keeps the contamination load (#2797): the item cooked off a slot carries what the raw item did, so a
 * hot potato roasted on the fire comes off hot, and a tainted one tainted (the toxin load, {@link GrownWhere}, #2811).
 * The raw item is the slot's stack, still in place as the cooked one drops.
 */
@Mixin(CampfireBlockEntity.class)
abstract class CampfireLoadMixin {
    @WrapOperation(method = "cookTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/Containers;dropItemStack(Lnet/minecraft/world/level/Level;DDDLnet/minecraft/world/item/ItemStack;)V"))
    private static void exile$cookedKeepsLoad(Level level, double x, double y, double z, ItemStack cooked, Operation<Void> drop,
                                              @Local(ordinal = 0) ItemStack raw) {
        if (cooked != raw) {
            LandContamination.carryFrom(cooked, List.of(raw));
            GrownWhere.carry(cooked, List.of(raw));
        }
        drop.call(level, x, y, z, cooked);
    }
}
