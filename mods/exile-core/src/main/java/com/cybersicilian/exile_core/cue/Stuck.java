package com.cybersicilian.exile_core.cue;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * The stuck rule (docs/diegetic-tells.md, layer 3): a player refused the same way at the same block three times
 * within a minute is stuck there, and the block's how-to card stands again with its step strip, the current step lit.
 * Counted per player on the server as each refusal is sent; the hints set {@link #onStuck} so this class needs none of
 * them.
 */
public final class Stuck {
    private Stuck() {}

    /** Refusals that make a player stuck, and the window they must fall in, in milliseconds. */
    static final int TIMES = 3;
    static final long WINDOW_MS = 60_000;

    /** What a stuck player gets: the hints stand the block's cards again. */
    public static volatile BiConsumer<ServerPlayer, BlockPos> onStuck = (p, pos) -> {};

    /** Each player's run of equal refusals: where, why, how many, and when the run began. */
    private record Run(BlockPos pos, Why why, int times, long since) {}

    private static final Map<UUID, Run> RUNS = new HashMap<>();

    /** Counts a refusal; the third equal one within the window stands the card and starts the count again. */
    static void refused(ServerPlayer player, Vec3 at, Why why) {
        BlockPos pos = BlockPos.containing(at);
        long now = System.currentTimeMillis();
        Run run = RUNS.get(player.getUUID());
        boolean same = run != null && run.why == why && run.pos.equals(pos) && now - run.since <= WINDOW_MS;
        int times = same ? run.times + 1 : 1;
        if (times >= TIMES) {
            RUNS.remove(player.getUUID());
            onStuck.accept(player, pos);
            return;
        }
        RUNS.put(player.getUUID(), new Run(pos, why, times, same ? run.since : now));
    }

    static void forget(UUID player) { RUNS.remove(player); }
}
