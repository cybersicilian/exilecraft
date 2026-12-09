package com.cybersicilian.exile_core.mixin.compat.dieselgenerators;

import com.cybersicilian.exile.rules.units.FluidFuel;
import com.cybersicilian.exile_core.fire.FuelTable;
import java.util.OptionalDouble;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Diesel Generators' engines burn by the one fuel table (#2502, README rule 7): a fuel's burn rate is no longer its
 * {@code fuel_type} file's own {@code burn_rate} but the engine's power over the fuel's megajoules per bucket
 * ({@link FuelTable#megajoulesPerBucket}, {@link FluidFuel#mbPerTickForStress}). The engine sets its speed, its
 * capacity (strength over speed) and then its burn rate each time it reads a new fuel ({@code IEngine.getFuelType});
 * at that last call the strength is speed times capacity, in su, so power is su x 10 W, and the burn rate is mB a tick
 * at full throttle (the engine scales it by throttle and upgrade as before). A fluid the table doesn't name keeps the
 * file's rate. The fuel files still set speed and strength. Checked against createdieselgenerators-1.21.1-1.3.16:
 * each engine keeps private {@code lastCachedFluid}, {@code cachedFuelSpeed} and {@code cachedFuelCapacity} and has
 * {@code setCachedBurnRate(float)}. Only vanilla and NeoForge types are named; applied with Diesel Generators. The
 * shadows say {@code remap = false} themselves: with three targets Mixin refuses a remappable @Shadow and drops the
 * mixin at load ("Found a remappable @Shadow annotation", 2026-12-09), whatever the @Mixin says.
 */
@Pseudo
@Mixin(targets = {
        "com.jesz.createdieselgenerators.content.diesel_engine.normal.DieselEngineBlockEntity",
        "com.jesz.createdieselgenerators.content.diesel_engine.modular.ModularDieselEngineBlockEntity",
        "com.jesz.createdieselgenerators.content.diesel_engine.huge.HugeDieselEngineBlockEntity"}, remap = false)
public abstract class EngineBurnRateMixin {
    @Shadow(remap = false) private FluidStack lastCachedFluid;
    @Shadow(remap = false) private float cachedFuelSpeed;
    @Shadow(remap = false) private float cachedFuelCapacity;

    @ModifyVariable(method = "setCachedBurnRate(F)V", at = @At("HEAD"), argsOnly = true, require = 0)
    private float exile$burnByEnergy(float burn) {
        if (lastCachedFluid == null || lastCachedFluid.isEmpty()) return burn;
        OptionalDouble mj = FuelTable.megajoulesPerBucket(lastCachedFluid);
        double su = (double) cachedFuelSpeed * cachedFuelCapacity;
        if (mj.isEmpty() || mj.getAsDouble() <= 0 || !(su > 0)) return burn;
        double rate = FluidFuel.mbPerTickForStress(su, mj.getAsDouble());
        return Double.isFinite(rate) ? (float) rate : burn;
    }
}
