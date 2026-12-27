package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Own the hall for a batch so a burst of logins cannot affect the other Foundry tests. */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WakeArrivalGameTest {
    private WakeArrivalGameTest() {}

    @GameTest(template = "empty", batch = "wake_arrivals", timeoutTicks = 240)
    public static void moreSleepersThanPods(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        CryoData data = CryoData.get(level.getServer());
        List<CryoData.Pod> pods = data.pods();
        h.assertTrue(!pods.isEmpty(), "no hall to test");
        Vec3 spawn = Vec3.atBottomCenterOf(level.getSharedSpawnPos());
        List<TestPlayer> arrivals = new ArrayList<>();
        Set<BlockPos> landings = new HashSet<>();
        // Allow other batches' cycles to finish. Keep this entire burst in a single server tick.
        h.runAtTickTime(80, () -> {
            for (int i = 0; i < pods.size() + 3; i++) {
                TestPlayer p = TestPlayers.spawn(h, spawn, "arrival_" + i);
                arrivals.add(p);
                CryoWake.wake(p);
                h.assertTrue(p.lastTeleport != null && landings.add(p.blockPosition()), "missing or shared wake " + i);
                h.assertTrue(data.iteration(p.getUUID()) == 1, "wrong first Iteration " + i);
                boolean inPod = level.getBlockEntity(p.blockPosition()) instanceof CryopodBlockEntity be && be.waking(p);
                h.assertTrue(inPod == (i < pods.size()), "wrong pod or aisle placement " + i);
            }
            TestPlayer first = arrivals.getFirst();
            TestPlayer late = arrivals.getLast();
            BlockPos door = first.blockPosition();
            WakePlacement.rejoin(first, pods);
            h.assertTrue(first.blockPosition().equals(door), "own cycle interrupted on rejoin");
            late.moveTo(first.position());
            WakePlacement.rejoin(late, pods);
            h.assertTrue(!late.blockPosition().equals(door), "rejoined in another sleeper's pod");
            h.assertTrue(CryoWake.recall(late) && data.iteration(late.getUUID()) == 1,
                    "full hall refused recall or counted a death");
            for (int i = 0; i < pods.size(); i++) {
                TestPlayer p = arrivals.get(i);
                h.assertTrue(level.getBlockEntity(p.blockPosition()) instanceof CryopodBlockEntity be && be.waking(p),
                        "original wake overwritten " + i);
            }
        });
        h.runAtTickTime(160, () -> {
            TestPlayer late = arrivals.getLast();
            CryoData.Pod home = data.podFor(late.getUUID());
            h.assertTrue(WakePlacement.freePod(level, late, home, pods) == null, "standing sleepers were ignored");
            TestPlayer first = arrivals.getFirst();
            BlockPos door = first.blockPosition();
            TestPlayers.remove(first);
            CryopodBlockEntity free = WakePlacement.freePod(level, late, home, pods);
            h.assertTrue(free != null && free.getBlockPos().equals(door),
                    "vacated pod was never reused");
            h.assertTrue(data.podFor(late.getUUID()).equals(home), "borrowing changed the ledger");
            arrivals.stream().skip(1).forEach(TestPlayers::remove);
            h.succeed();
        });
    }
}
