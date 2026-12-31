package com.cybersicilian.exile.compat.mixin.filters;

import appeng.api.stacks.AEKey;
import appeng.parts.reporting.AbstractMonitorPart;
import com.cybersicilian.exile.compat.filters.NetworkRules;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "appeng.parts.reporting.AbstractMonitorPart$1", remap = false)
public abstract class MonitorWatcherMixin {
    @Shadow @Final private AbstractMonitorPart this$0;

    @Inject(method = "onStackChange", at = @At("HEAD"), cancellable = true)
    private void exile$refresh(AEKey changed, long amount, CallbackInfo ci) {
        var sample = this$0.getDisplayed();
        if (!NetworkRules.configured(sample)) return;
        ci.cancel();
        var node = this$0.getGridNode();
        if (node != null && NetworkRules.matches(sample, changed))
            ((MonitorRefreshMixin) this$0).exile$refresh(node.getGrid());
    }
}
