package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.world.TableSides;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.LoomMenu;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A loom menu opened at a loom table's side ({@code world.TableSides}, #2413) stays open there, in reach. */
@Mixin(LoomMenu.class)
abstract class LoomTableMixin {
    @Shadow
    @Final
    private ContainerLevelAccess access;

    @Inject(method = "stillValid", at = @At("HEAD"), cancellable = true)
    private void exile$atLoomTable(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (TableSides.valid(TableSides.LOOM, access, player)) cir.setReturnValue(true);
    }
}
