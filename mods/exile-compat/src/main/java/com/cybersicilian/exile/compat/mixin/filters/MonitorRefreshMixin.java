package com.cybersicilian.exile.compat.mixin.filters;

import appeng.api.networking.IGrid;
import appeng.parts.reporting.AbstractMonitorPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = AbstractMonitorPart.class, remap = false)
public interface MonitorRefreshMixin {
    @Invoker("updateReportingValue") void exile$refresh(IGrid grid);
}
