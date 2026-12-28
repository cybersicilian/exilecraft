package com.cybersicilian.exile_core.mixin.compat.merequester;

import com.almostreliable.merequester.requester.RequesterBlockEntity;
import com.almostreliable.merequester.requester.status.PlanState;
import com.almostreliable.merequester.requester.status.RequestState;
import com.almostreliable.merequester.requester.status.StatusState;
import com.cybersicilian.exile.rules.StockOrders;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** ME Requester 1.5.1 accounts for its own pending slot. Two slots can plan the same deficit.
 * Recheck on the grid thread before planning and on each poll up to submission. Never touch
 * LinkState, buffers, existing jobs, manual crafts or requests for intermediate ingredients. */
@Mixin(value = {RequestState.class, PlanState.class}, remap = false)
abstract class StockOrderMixin {
    @Inject(method = "handle", at = @At("HEAD"), cancellable = true)
    private void exile$recheck(RequesterBlockEntity host, int slot, CallbackInfoReturnable<StatusState> ci) {
        var request = host.getRequestManager().get(slot);
        var storage = host.getStorageManager();
        if (!request.isRequesting() || storage.get(slot).getBufferAmount() > 0 || storage.computeAmountToCraft(slot) <= 0) {
            ci.setReturnValue(StatusState.IDLE);
            return;
        }
        var key = request.getKey();
        var grid = host.getMainNodeGrid();
        long stored = grid.getStorageService().getCachedInventory().get(key);
        if (!StockOrders.needed(key, request.getAmount(), stored, request.getBatch(), grid.getCraftingService().getCpus(), cpu -> {
            var job = cpu.getJobStatus();
            return job == null || job.crafting() == null ? null : job.crafting().what();
        })) ci.setReturnValue(StatusState.IDLE);
    }
}
