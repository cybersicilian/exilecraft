package com.hbm.ntm.api;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Where the port's contamination goes (docs/plans/hbm-port.md § 2.2 and § 3, point 4): meltdowns, spilled waste drums
 * and fallout call {@link #get()}{@code .contaminate(...)}. The port never imports the pack's own code, so the pack
 * installs the real sink at load time (Exile Core's land contamination field, #2524); until it does, contamination
 * goes nowhere and every chunk reads clean.
 */
public interface ContaminationSink {
    /** How long it lasts: fallout's short-lived isotopes, or a meltdown's or a spill's long-lived ones. */
    enum Kind { FALLOUT, SPILL }

    /** Adds {@code amount} of {@code kind} to the chunk holding {@code pos}. */
    void contaminate(ServerLevel level, BlockPos pos, Kind kind, double amount);

    /** The contamination of the chunk holding {@code pos} now (decayed), 0 when clean. */
    double levelAt(ServerLevel level, BlockPos pos);

    /** No pack installed: nothing is recorded, everything reads clean. */
    ContaminationSink NONE = new ContaminationSink() {
        @Override
        public void contaminate(ServerLevel level, BlockPos pos, Kind kind, double amount) {}

        @Override
        public double levelAt(ServerLevel level, BlockPos pos) { return 0; }
    };

    /** The installed sink, or {@link #NONE}. */
    static ContaminationSink get() { return Holder.sink; }

    /** Installs the pack's sink (null puts {@link #NONE} back). */
    static void install(ContaminationSink sink) { Holder.sink = sink == null ? NONE : sink; }

    /** The installed sink's slot (interfaces hold no mutable fields). */
    final class Holder {
        private static volatile ContaminationSink sink = NONE;

        private Holder() {}
    }
}
