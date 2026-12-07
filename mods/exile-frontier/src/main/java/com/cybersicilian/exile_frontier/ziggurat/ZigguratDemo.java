package com.cybersicilian.exile_frontier.ziggurat;

import com.cybersicilian.exile.rules.ziggurat.ZigguratPlan;
import com.cybersicilian.exile.rules.ziggurat.ZigguratRun;
import com.cybersicilian.exile_core.demo.DemoStates.Result;
import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The {@code ziggurat_run} demo state for the Egress Stone kit (#2573, Exile Core's {@code DemoStates}): the tester is
 * the party of a ziggurat run whose first floor is cleared, standing beside its lit Egress Stone. It takes the nearest
 * dormant ziggurat within {@link #REACH}; with none, it raises one ahead and sets the tester inside once it stands.
 * The run is real: the gate seals, the stair up opens and the reward chest waits, so leaving spends the ziggurat.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class ZigguratDemo {
    /** How far off (blocks, either axis) a standing ziggurat is taken rather than a new one raised. */
    static final int REACH = 256;
    /** Ziggurats raised for a tester, by id, and who waits for each. */
    private static final Map<Integer, UUID> WAITING = new ConcurrentHashMap<>();

    private ZigguratDemo() {}

    public static Result run(ServerPlayer p) {
        if (p.level().dimension() != Level.OVERWORLD) return Result.no("Ziggurats stand only in the overworld.");
        ServerLevel level = p.serverLevel();
        BlockPos at = p.blockPosition();
        Ziggurat near = ZigguratData.get(level.getServer()).nearest(at.getX(), at.getZ())
                .filter(zg -> zg.built && zg.run.state() == ZigguratRun.State.DORMANT && !ZigguratBuilder.busy(zg))
                .filter(zg -> Math.abs(zg.x - at.getX()) <= REACH && Math.abs(zg.z - at.getZ()) <= REACH)
                .orElse(null);
        if (near != null) {
            enter(level, near, p);
            return Result.ok("You stand on a ziggurat's first floor, cleared, beside its lit Egress Stone.");
        }
        BlockPos centre = at.relative(p.getDirection(), ZigguratPlan.plinthHalf() + 12);
        Ziggurat zg = ZigguratSites.raiseAt(level, centre.getX(), centre.getZ());
        WAITING.put(zg.id, p.getUUID());
        return Result.ok("A ziggurat rises ahead; once it stands you are set on its first floor, cleared.");
    }

    /** The run as if the party sealed the gate and beat floor 1: its stone lit, its stair open, its chest set. */
    static void enter(ServerLevel level, Ziggurat zg, ServerPlayer p) {
        BlockPos stand = zg.standOn(1);
        p.teleportTo(level, stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, -90.0F, 0.0F); // east, at the stone
        p.resetFallDistance();
        zg.party.clear();
        zg.party.add(p.getUUID());
        BlockState seal = ZigguratRegistry.ZIGGURAT_SEAL.get().defaultBlockState();
        zg.gate().forEach(g -> level.setBlockAndUpdate(g, seal));
        zg.run = new ZigguratRun(ZigguratRun.State.RUNNING, 1, 0);
        zg.trialsDone = 0;
        ZigguratRuns.clear(level, zg, 1);
        ZigguratData.get(level.getServer()).changed();
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (WAITING.isEmpty() || event.getServer().getTickCount() % 20 != 0) return;
        ServerLevel level = event.getServer().overworld();
        ZigguratData data = ZigguratData.get(event.getServer());
        WAITING.entrySet().removeIf(w -> {
            Ziggurat zg = data.all().stream().filter(z -> z.id == w.getKey()).findFirst().orElse(null);
            if (zg == null) return true;
            if (!zg.built) return false;
            ServerPlayer p = event.getServer().getPlayerList().getPlayer(w.getValue());
            if (p != null && p.level() == level && zg.run.state() == ZigguratRun.State.DORMANT) enter(level, zg, p);
            return true;
        });
    }
}
