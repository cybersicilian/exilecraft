package com.cybersicilian.exile_core.mixin.compat.ae2;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.me.cells.BasicCellInventory;
import com.cybersicilian.exile_core.compat.ae2.Ae2Cells;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Only the Resonium cell holds placeable blocks (#950, {@link Ae2Cells}): a basic item cell's insert takes nothing a
 * non-Resonium cell refuses, before partitions, the void card or storage are consulted. AE2 19.2; applied only with
 * AE2 ({@code CompatMixinPlugin}); {@code require = 0} so an AE2 update loses the rule, not the game.
 */
@Mixin(value = BasicCellInventory.class, remap = false)
abstract class BasicCellRefusesBlocksMixin {
    @Shadow @Final private ItemStack i;

    @Inject(method = "insert", at = @At("HEAD"), cancellable = true, require = 0)
    private void exile$refuseBlocks(AEKey what, long amount, Actionable mode, IActionSource source,
                                    CallbackInfoReturnable<Long> ci) {
        if (Ae2Cells.refuses(i, what)) ci.setReturnValue(0L);
    }
}
