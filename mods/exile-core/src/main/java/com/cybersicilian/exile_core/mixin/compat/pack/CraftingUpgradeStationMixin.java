package com.cybersicilian.exile_core.mixin.compat.pack;

import com.cybersicilian.exile_core.crafting.StationAssignments;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.p3pp3rf1y.sophisticatedcore.upgrades.crafting.CraftingUpgradeContainer;
import org.spongepowered.asm.mixin.Mixin;
import net.p3pp3rf1y.sophisticatedcore.common.gui.UpgradeContainerBase;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The backpack's crafting upgrade is your own grid carried (#170): it offers only the matches
 * {@link StationAssignments} allows {@link StationAssignments#HAND}, like the inventory's grid, so a station's recipe
 * still crafts only at that station. A recipe picked from a viewer (its transfer sets the recipe used) is refused the
 * same way.
 */
@Mixin(value = CraftingUpgradeContainer.class, remap = false)
abstract class CraftingUpgradeStationMixin {
    @ModifyExpressionValue(method = "updateCraftingResult", at = @At(value = "INVOKE",
            target = "Lnet/p3pp3rf1y/sophisticatedcore/util/RecipeHelper;safeGetRecipesFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/world/level/Level;)Ljava/util/List;"))
    private List<RecipeHolder<?>> exile$ownGridOnly(List<RecipeHolder<?>> found, @Local(argsOnly = true) Level level) {
        return found.stream().filter(h -> StationAssignments.INSTANCE.allows(StationAssignments.HAND, h, level.registryAccess())).collect(java.util.stream.Collectors.toCollection(java.util.ArrayList::new));
    }

    @Inject(method = "setRecipeUsed", at = @At("HEAD"), cancellable = true)
    private void exile$refuseStationRecipe(ResourceLocation id, CallbackInfo ci) {
        Level level = ((UpgradeContainerBase<?, ?>) (Object) this).getPlayer().level();
        level.getRecipeManager().byKey(id).ifPresent(h -> {
            if (!StationAssignments.INSTANCE.allows(StationAssignments.HAND, h, level.registryAccess())) ci.cancel();
        });
    }
}
