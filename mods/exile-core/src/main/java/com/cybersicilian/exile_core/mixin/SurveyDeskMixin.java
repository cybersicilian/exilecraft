package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.world.TableSides;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A cartography menu opened at a desk's side (the survey desk, {@code world.TableSides}, #2414) stays open there, in reach. */
@Mixin(CartographyTableMenu.class)
abstract class SurveyDeskMixin {
    @Shadow
    @Final
    private ContainerLevelAccess access;

    @Inject(method = "stillValid", at = @At("HEAD"), cancellable = true)
    private void exile$atSurveyDesk(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (TableSides.valid(TableSides.MAP, access, player)) cir.setReturnValue(true);
    }
}
