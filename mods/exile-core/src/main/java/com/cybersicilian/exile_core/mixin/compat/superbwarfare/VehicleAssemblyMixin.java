package com.cybersicilian.exile_core.mixin.compat.superbwarfare;

import com.cybersicilian.exile_core.crafting.RecipeSkills;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerLevelAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The vehicle menu takes ingredients straight from the player, outside the crafting grid. */
@Pseudo
@Mixin(targets = "com.atsuishio.superbwarfare.inventory.menu.VehicleAssemblingMenu", remap = false)
abstract class VehicleAssemblyMixin {
    @Shadow protected abstract ContainerLevelAccess getAccess();

    @Inject(method = "assembleVehicle", at = @At("HEAD"), cancellable = true, require = 1)
    private void exile$checkEngineering(ResourceLocation recipe, ServerPlayer player, CallbackInfo ci) {
        RecipeSkills.Rule rule = RecipeSkills.INSTANCE.rule(recipe);
        if (player.isCreative() || rule == null || rule.allows(player)) return;
        ci.cancel();
        RecipeSkills.refuse(player, getAccess().evaluate((level, pos) -> pos, player.blockPosition()), rule);
    }
}
