package com.cybersicilian.exile_tinkers.mixin;

import com.cybersicilian.exile_tinkers.assembly.ToolPlans;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationContainer;
import slimeknights.tconstruct.library.recipe.tinkerstation.building.ToolBuildingRecipe;

/**
 * Tools and weapons are put together by hand on a bench ({@code assembly/}), so the Tinker Station no longer builds
 * them: a tool-building recipe a bench covers ({@link ToolPlans#offStation}: hand-assembled tools and arrows) never matches
 * at the station, and that is every one built from parts, armour and shuriken too (#2559; the station's menu is retired).
 * The recipes stay loaded: assembly reads them as its catalogue, and recipe viewers still list them.
 */
@Mixin(value = ToolBuildingRecipe.class, remap = false)
abstract class ToolBuildingRecipeMixin {
    @Inject(method = "matches(Lslimeknights/tconstruct/library/recipe/tinkerstation/ITinkerStationContainer;Lnet/minecraft/world/level/Level;)Z",
            at = @At("HEAD"), cancellable = true)
    private void exile_tinkers$assembledByHand(ITinkerStationContainer inv, Level level,
                                               CallbackInfoReturnable<Boolean> cir) {
        if (ToolPlans.offStation((ToolBuildingRecipe) (Object) this)) {
            cir.setReturnValue(false);
        }
    }
}
