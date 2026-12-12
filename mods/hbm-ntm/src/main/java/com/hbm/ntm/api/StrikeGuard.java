package com.hbm.ntm.api;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/**
 * What a nuke may break (docs/plans/hbm-port.md § 2.2, "Claims and multiplayer"; #2527). The port never imports the
 * pack's code, so the pack installs the real guard at load time (Exile Core: homes, outpost deeds, town ground, arenas
 * and ziggurats, the `nukes.claims` server choice, the crime record). Until it does, only the no-go round the world
 * spawn holds.
 */
public interface StrikeGuard {
    /** Blocks round the world spawn no crater may centre in. */
    int SPAWN_NO_GO = 256;

    /** Whether {@code pos} is ground {@code owner} may not break: the crater's rays stop at it. */
    boolean shields(ServerLevel level, BlockPos pos, @Nullable UUID owner);

    /** The share of fallout that settles on the chunk holding {@code pos}: 1, or a tenth on shielded ground. */
    double falloutShare(ServerLevel level, BlockPos pos, @Nullable UUID owner);

    /** Whether no crater may centre at {@code centre} (near the world spawn or a Wake Hall). */
    boolean forbids(ServerLevel level, BlockPos centre);

    /** A strike went off: the war damage record, and a crime when it hits town ground. */
    void struck(ServerLevel level, BlockPos centre, @Nullable UUID owner, String device);

    /** No pack installed: everything may be broken except round the world spawn. */
    StrikeGuard NONE = new StrikeGuard() {
        @Override
        public boolean shields(ServerLevel level, BlockPos pos, @Nullable UUID owner) { return false; }

        @Override
        public double falloutShare(ServerLevel level, BlockPos pos, @Nullable UUID owner) { return 1; }

        @Override
        public boolean forbids(ServerLevel level, BlockPos centre) {
            BlockPos spawn = level.getSharedSpawnPos();
            return level.dimension() == net.minecraft.world.level.Level.OVERWORLD
                    && centre.distSqr(new BlockPos(spawn.getX(), centre.getY(), spawn.getZ())) < (double) SPAWN_NO_GO * SPAWN_NO_GO;
        }

        @Override
        public void struck(ServerLevel level, BlockPos centre, @Nullable UUID owner, String device) {}
    };

    /** The installed guard, or {@link #NONE}. */
    static StrikeGuard get() { return Holder.guard; }

    /** Installs the pack's guard (null puts {@link #NONE} back). */
    static void install(StrikeGuard guard) { Holder.guard = guard == null ? NONE : guard; }

    /** The installed guard's slot (interfaces hold no mutable fields). */
    final class Holder {
        private static volatile StrikeGuard guard = NONE;

        private Holder() {}
    }
}
