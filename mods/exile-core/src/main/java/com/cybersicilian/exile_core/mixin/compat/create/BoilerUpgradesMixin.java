package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.api.MachineUpgradeHost;
import com.cybersicilian.exile_core.multiblock.upgrade.UpgradeWatch;
import com.simibubi.create.content.fluids.tank.BoilerData;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Create's boiler reads machine upgrades (#2408, docs/plans/multiblock-upgrades.md). A boiler's work is a heat level
 * that drives its engines, capped by its size and its water, so (DESIGN-CALLS, "The boiler's upgrades"):
 * <ul>
 *   <li>speed raises the heat its heaters give: by its share ({@code 1 / workTime − 1}) of their heat, and by at least
 *       one level while any heater burns, so fewer burners reach a level; the size and water caps still hold;</li>
 *   <li>efficiency lowers the water a level draws: each water sample counts as {@code 1 / fuel} of itself (a speed
 *       upgrade's own fuel cost raises the draw the same way).</li>
 * </ul>
 * The footprint is the tank's blocks and the layer of heaters directly beneath it, read through the
 * {@link MachineUpgradeHost} seam at Act 2 (the steam engine's act), every few seconds by an {@link UpgradeWatch}. A
 * changed reading asks the boiler to work out its heat again. Server only: the heat and water are synced as before.
 */
@Mixin(value = BoilerData.class, remap = false)
abstract class BoilerUpgradesMixin {
    @Shadow public int activeHeat;
    @Shadow public boolean needsHeatLevelUpdate;
    @Shadow int gatheredSupply;
    @Shadow int ticksUntilNextSample;

    @Unique private final UpgradeWatch exile$watch = new UpgradeWatch();
    /** The heat factor last applied, so a changed reading asks for a new heat level. */
    @Unique private double exile$applied = 1;

    @Unique
    private static Collection<BlockPos> exile$footprint(FluidTankBlockEntity tank) {
        FluidTankBlockEntity c = tank.getControllerBE();
        if (c == null) return List.of();
        BlockPos min = c.getBlockPos();
        int w = c.getWidth(), h = c.getHeight();
        List<BlockPos> out = new ArrayList<>(w * w * (h + 1));
        for (int x = 0; x < w; x++) for (int y = -1; y < h; y++) for (int z = 0; z < w; z++) out.add(min.offset(x, y, z));
        return out;
    }

    @Unique
    private UpgradeStats exile$stats(ServerLevel level, FluidTankBlockEntity tank) {
        return exile$watch.refresh(level, MachineUpgradeHost.of(() -> exile$footprint(tank), 2));   // Act 2: the steam engine's
    }

    @Unique
    private static double exile$heatFactor(UpgradeStats s) { return s.workTime() < 1 ? 1 / s.workTime() : 1; }

    /** The heat a speed reading adds to {@code heat}: its share, and at least one level. */
    @Unique
    private static int exile$extraHeat(int heat, double factor) { return Math.max(1, (int) Math.round(heat * (factor - 1))); }

    /** Before the tick: a changed reading asks for the heat again; a sample due this tick counts its water by efficiency. */
    @Inject(method = "tick", at = @At("HEAD"))
    private void exile$beforeTick(FluidTankBlockEntity tank, CallbackInfo ci) {
        if (!(tank.getLevel() instanceof ServerLevel level)) return;
        UpgradeStats s = exile$stats(level, tank);
        if (exile$heatFactor(s) != exile$applied) needsHeatLevelUpdate = true;
        if (ticksUntilNextSample == 1 && s.fuel() > 0 && s.fuel() != 1 && gatheredSupply > 0)
            gatheredSupply = (int) Math.round(gatheredSupply / s.fuel());
    }

    /** After the heaters are summed: speed raises the heat they give. */
    @Inject(method = "updateTemperature", at = @At("RETURN"), cancellable = true)
    private void exile$raiseHeat(FluidTankBlockEntity tank, CallbackInfoReturnable<Boolean> cir) {
        if (!(tank.getLevel() instanceof ServerLevel level)) return;
        double factor = exile$heatFactor(exile$stats(level, tank));
        exile$applied = factor;
        if (activeHeat <= 0 || factor <= 1) return;
        activeHeat += exile$extraHeat(activeHeat, factor);
        cir.setReturnValue(true);   // the heat changed: the tank tells its engines and clients
    }
}
