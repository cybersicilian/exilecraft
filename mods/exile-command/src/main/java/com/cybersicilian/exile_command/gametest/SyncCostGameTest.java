package com.cybersicilian.exile_command.gametest;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.net.Sync;
import com.cybersicilian.exile_command.post.Sessions;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

/**
 * What the views' sync costs the server (#467): {@link #COMMANDERS} logged-in commanders at one post over
 * {@link #UNITS} golems, through {@code Sync.tick} as {@code Sessions} calls it, town line included. It logs the mean
 * per commander per sync and fails only far past any sane budget; the logged figure is the measurement. Its own batch,
 * so no other test's units or sessions are counted.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class SyncCostGameTest {
    private static final Logger LOG = LogUtils.getLogger();
    static final int COMMANDERS = 4, UNITS = 36, ROUNDS = 40;
    /** Per commander per sync; one server tick is 50 ms, and a sync runs every 10 ticks. */
    static final double BUDGET_MS = 5;

    private SyncCostGameTest() {
    }

    @GameTest(template = "field", batch = "exile_command_sync_cost", timeoutTicks = 100)
    public static void syncCostPerCommander(GameTestHelper h) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 12; z++) h.setBlock(x, 0, z, Blocks.STONE);
        for (int i = 0; i < UNITS; i++) RtsGameTest.golem(h, new BlockPos(1 + (i % 6) * 2, 1, 1 + (i / 6) * 2)).setNoAi(true);
        BlockPos post = h.absolutePos(new BlockPos(0, 8, 0));
        List<ServerPlayer> commanders = new ArrayList<>();
        try {
            for (int i = 0; i < COMMANDERS; i++) {
                ServerPlayer p = MockPlayers.join(h, "sync_cost_" + i);
                p.moveTo(post.getX() + 0.5, post.getY() + 1, post.getZ() + 0.5);
                commanders.add(p);
                Sessions.track(p.getUUID(), h.getLevel().dimension(), post, 160);
            }
            var server = h.getLevel().getServer();
            Sync.tick(server, Sessions.open(), 0); // warm
            // Units-only syncs (3 in 4) and syncs that also send the town line (every 40 ticks), timed apart.
            long units = 0, town = 0;
            int unitRounds = 0, townRounds = 0;
            for (int r = 1; r <= ROUNDS; r++) {
                int tick = r * 10;
                long t0 = System.nanoTime();
                Sync.tick(server, Sessions.open(), tick);
                long took = System.nanoTime() - t0;
                if (tick % 40 == 0) {
                    town += took;
                    townRounds++;
                } else {
                    units += took;
                    unitRounds++;
                }
            }
            double unitMs = units / 1e6 / unitRounds / COMMANDERS, townMs = town / 1e6 / townRounds / COMMANDERS;
            double perCommander = (units + town) / 1e6 / ROUNDS / COMMANDERS;
            LOG.info("Sync cost per commander: {} ms a units sync, {} ms a sync with the town line, {} ms mean "
                            + "({} commanders at one post, {} units)", String.format("%.3f", unitMs), String.format("%.3f", townMs),
                    String.format("%.3f", perCommander), COMMANDERS, UNITS);
            if (perCommander > BUDGET_MS) h.fail("Sync took " + perCommander + " ms per commander per sync");
            else h.succeed();
        } finally {
            for (ServerPlayer p : commanders) {
                Sessions.forget(p.getUUID());
                MockPlayers.leave(p);
            }
        }
    }
}
