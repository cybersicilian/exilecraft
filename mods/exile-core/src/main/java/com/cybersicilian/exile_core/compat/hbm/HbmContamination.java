package com.cybersicilian.exile_core.compat.hbm;

import com.cybersicilian.exile.rules.world.Contamination;
import com.cybersicilian.exile_core.contamination.LandContamination;
import com.hbm.ntm.api.ContaminationSink;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * The nuclear port's {@link ContaminationSink}, answered by Exile Core's land contamination (#2524; plan § 3, point
 * 4: Core depends on the port, never the other way). Installed only when mod {@code hbm} is loaded.
 */
public final class HbmContamination implements ContaminationSink {
    private HbmContamination() {}

    public static void install() { ContaminationSink.install(new HbmContamination()); }

    @Override
    public void contaminate(ServerLevel level, BlockPos pos, Kind kind, double amount) {
        LandContamination.add(level, pos, kind == Kind.FALLOUT ? Contamination.Kind.FALLOUT : Contamination.Kind.SPILL, amount);
    }

    @Override
    public double levelAt(ServerLevel level, BlockPos pos) { return LandContamination.at(level, pos); }
}
