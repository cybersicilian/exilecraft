package com.cybersicilian.exile_core.compat.ie;

import blusunrize.immersiveengineering.api.excavator.ExcavatorHandler;
import blusunrize.immersiveengineering.common.IESaveData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Use the same live wheel and vein selection as the excavator panel. IE's setter alone does not dirty its save. */
public final class IeVeinRenewal {
    private IeVeinRenewal() {}

    public static boolean renew(ServerLevel level, BlockPos adjacent) {
        int yield = ExcavatorHandler.mineralVeinYield;
        if (yield <= 0 || !level.hasChunkAt(adjacent)) return false;
        var panel = IeFurnacePanel.master(level, adjacent).flatMap(IeExcavatorPanel::of).orElse(null);
        if (panel == null || !panel.wheelPresent()) return false;
        var vein = panel.vein().orElse(null);
        if (vein == null || !vein.isDepleted() || vein.getMineral(level) == null) return false;
        vein.setDepletion(Math.max(0, yield - Math.max(1, yield / 20)));
        IESaveData.markInstanceDirty();
        return true;
    }
}
