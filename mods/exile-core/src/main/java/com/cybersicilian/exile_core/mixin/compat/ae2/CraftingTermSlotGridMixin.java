package com.cybersicilian.exile_core.mixin.compat.ae2;

import appeng.menu.slot.CraftingTermSlot;
import com.cybersicilian.exile_core.compat.ae2.Ae2Grid;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Optional;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The crafting terminal's result slot crafts only what your own grid makes (#953, {@link Ae2Grid}): when the menu's
 * recipe no longer matches, AE2's slot looks the grid up again, and that answer passes the same rule, so a click can't
 * craft what the terminal refused to show. AE2 19.2; applied only with AE2; {@code require = 0}.
 */
@Mixin(value = CraftingTermSlot.class, remap = false)
abstract class CraftingTermSlotGridMixin {
    @WrapOperation(method = "craftItem", require = 0, at = @At(value = "INVOKE",
            target = "Lappeng/menu/slot/CraftingTermSlot;findRecipe(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/world/level/Level;)Lnet/minecraft/world/item/crafting/RecipeHolder;"))
    private RecipeHolder<CraftingRecipe> exile$ownGrid(CraftingTermSlot slot, CraftingInput input, Level level,
                                                       Operation<RecipeHolder<CraftingRecipe>> original,
                                                       @Local(argsOnly = true) Player player) {
        return Ae2Grid.own(player, input, level, Optional.ofNullable(original.call(slot, input, level))).orElse(null);
    }
}
