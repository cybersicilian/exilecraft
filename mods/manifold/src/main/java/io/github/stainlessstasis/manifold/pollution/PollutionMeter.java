package io.github.stainlessstasis.manifold.pollution;

import io.github.stainlessstasis.manifold.factory_component.RunMeter;
import io.github.stainlessstasis.manifold.kind.ManifoldMachineKinds;
import io.github.stainlessstasis.manifold.rules.PollutionAccumulator;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;

/** One component's {@link RunMeter}: running time at its kind's {@code pollution_per_minute}, emitted once a second's worth builds up. */
public final class PollutionMeter implements RunMeter {
    private final GlobalPos pos;
    private final PollutionAccumulator accumulator = new PollutionAccumulator();

    public PollutionMeter(GlobalPos pos) {
        this.pos = pos;
    }

    @Override
    public void ran(ResourceLocation kind, long ticks) {
        double perMinute = ManifoldMachineKinds.get(kind).pollutionPerMinute();
        if (perMinute == 0) return;
        ManifoldPollution.emit(pos, accumulator.accrue(perMinute, ticks));
    }
}
