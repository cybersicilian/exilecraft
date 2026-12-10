package com.cybersicilian.exile_core.api;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Crews besides the town's menders that put back broken blocks (#1911): MineTorio's construction robots, which rebuild
 * the ghost a biter-felled wall leaves. Exile Command's menders and these share one repair list through here, so a
 * broken block is mended once: a mender leaves a spot a crew has taken, and holds off the crews from a spot it has
 * taken. Exile Core has no crew of its own; Exile Compat registers MineTorio's when it loads. With none registered,
 * nothing is claimed and holding is a no-op.
 */
public final class RepairCrews {
    private RepairCrews() {}

    /** What a crew answers, on the server thread. Keep it cheap: menders ask for each gap they look at. */
    public interface Crew {
        /** Whether this crew has taken the spot at {@code pos} and will set its block itself. */
        boolean claimed(ServerLevel level, BlockPos pos);

        /** Someone else (a mender) has taken the spot until game time {@code until}: this crew leaves it till then. */
        void hold(ServerLevel level, BlockPos pos, long until);
    }

    private static final List<Crew> CREWS = new CopyOnWriteArrayList<>();

    public static void register(Crew crew) {
        CREWS.add(crew);
    }

    /** Whether any crew has taken the spot at {@code pos}. */
    public static boolean claimed(ServerLevel level, BlockPos pos) {
        for (Crew c : CREWS) if (c.claimed(level, pos)) return true;
        return false;
    }

    /** Holds every crew off the spot at {@code pos} until game time {@code until}. */
    public static void hold(ServerLevel level, BlockPos pos, long until) {
        for (Crew c : CREWS) c.hold(level, pos, until);
    }
}
