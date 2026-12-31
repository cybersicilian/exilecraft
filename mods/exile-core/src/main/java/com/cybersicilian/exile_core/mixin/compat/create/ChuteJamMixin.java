package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.create.Obstruction;
import com.simibubi.create.content.logistics.chute.ChuteBlockEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ChuteBlockEntity.class,remap = false)
abstract class ChuteJamMixin implements Obstruction {
    @Shadow protected abstract boolean canActivate();
    @Unique private ItemStack exile$stalled;

    @Inject(method={"handleDownwardOutput","handleUpwardOutput"}, at=@At("RETURN"), require=2)
    private void exile$record(boolean simulate, CallbackInfoReturnable<Boolean> result) {
        var chute = (ChuteBlockEntity)(Object)this;
        if (!chute.getLevel().isClientSide)
            exile$stalled = simulate && !result.getReturnValue() ? chute.getItem() : null;
    }

    @Override public boolean exile$clear(ServerPlayer player) {
        var chute = (ChuteBlockEntity)(Object)this;
        if (exile$stalled==null || exile$stalled.isEmpty() || exile$stalled!=chute.getItem() || !canActivate()) return false;
        var stack = exile$stalled;
        exile$stalled = null;
        chute.setItem(ItemStack.EMPTY);
        if (!player.addItem(stack)) player.drop(stack,false);
        return true;
    }
}
