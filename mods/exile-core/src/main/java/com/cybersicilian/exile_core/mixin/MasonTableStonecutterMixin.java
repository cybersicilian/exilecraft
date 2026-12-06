package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.world.TableSides;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.StonecutterMenu;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A stonecutting menu opened at a mason table's side ({@code world.TableSides}, #2411) stays open there, in reach. */
@Mixin(StonecutterMenu.class)
abstract class MasonTableStonecutterMixin {
    @Shadow
    @Final
    private ContainerLevelAccess access;

    @Inject(method = "stillValid", at = @At("HEAD"), cancellable = true)
    private void exile$atMasonTable(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (TableSides.valid(TableSides.STONE, access, player)) cir.setReturnValue(true);
    }
}
