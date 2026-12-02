package com.cybersicilian.exile_legends.wanderers;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Generates the wanderers once per world, brings one into the world only while a player is in its band near its
 * lair (a check every 10 seconds per player against two lairs), and writes their kills and their ending into the
 * Chronicle. A wanderer that dies is ended for good.
 */
public final class WanderersEvents {
    /** A player this close to a lair (horizontally, and in its band) wakes the wanderer. */
    static final int WAKE_RANGE = 64;
    private static final Map<Integer, UUID> LIVE = new HashMap<>();

    private WanderersEvents() {}

    static void serverStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        WandererData data = WandererData.get(server);
        if (data.generated) return;
        data.accept(WandererGen.generate(server.overworld().getSeed(), WandererTables.INSTANCE.tables()));
        for (WandererData.Entry e : data.entries) {
            ExileLegends.LOG.info("A wanderer walks {}: {} (lair {}, {}, {})", e.spec.band().title(), e.spec.title(),
                    e.spec.lairX(), e.spec.lairY(), e.spec.lairZ());
        }
    }

    static void serverStopped() {
        LIVE.clear();
    }

    static void playerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()) return;
        if ((player.tickCount + (player.getUUID().hashCode() & 0xFF)) % 200 != 0) return;
        ServerLevel level = player.serverLevel();
        if (level.dimension() != Level.OVERWORLD || player.getY() > 1) return;
        WandererData data = WandererData.get(level.getServer());
        for (WandererData.Entry e : data.entries) {
            WandererGen.Spec s = e.spec;
            if (e.ended || !s.band().contains(player.getY())) continue;
            double dx = player.getX() - s.lairX(), dz = player.getZ() - s.lairZ();
            if (dx * dx + dz * dz > (double) WAKE_RANGE * WAKE_RANGE) continue;
            UUID live = LIVE.get(s.id());
            Entity there = live == null ? null : level.getEntity(live);
            if (there != null && there.isAlive()) continue;
            BlockPos lair = new BlockPos(s.lairX(), s.lairY(), s.lairZ());
            if (!level.isLoaded(lair)) continue;
            if (!e.carved) {
                carve(level, lair);
                e.carved = true;
                data.setDirty();
            }
            WandererEntity w = WanderersInit.WANDERER.get().create(level);
            if (w == null) continue;
            w.moveTo(s.lairX() + 0.5, s.lairY(), s.lairZ() + 0.5, level.random.nextFloat() * 360F, 0);
            w.bind(s);
            if (!level.addFreshEntity(w)) continue;
            LIVE.put(s.id(), w.getUUID());
            if (!e.met) {
                e.met = true;
                data.setDirty();
                ChronicleData.record(level, "wanderer_met", lair, Map.of("who", Characters.name(player),
                        "wanderer", s.title(), "band", s.band().title()), List.of(player.getUUID()), false);
            }
        }
    }

    /** A lair: an egg-shaped chamber nine blocks across, cut once, the first time its wanderer wakes. */
    private static void carve(ServerLevel level, BlockPos lair) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                for (int dy = 0; dy <= 4; dy++) {
                    double f = dx * dx / 16.0 + dz * dz / 16.0 + (dy - 1.5) * (dy - 1.5) / 6.25;
                    if (f > 1) continue;
                    m.setWithOffset(lair, dx, dy, dz);
                    BlockState st = level.getBlockState(m);
                    if (st.isAir() || st.is(Blocks.BEDROCK) || st.hasBlockEntity() || st.getDestroySpeed(level, m) < 0) continue;
                    level.setBlock(m, Blocks.CAVE_AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    static void entityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof WandererEntity w)) return;
        MinecraftServer server = event.getLevel().getServer();
        if (server == null || w.spec() != null) return;   // freshly spawned and already bound
        WandererData.Entry e = WandererData.get(server).entry(w.specId());
        UUID live = e == null ? null : LIVE.get(e.spec.id());
        if (e == null || e.ended || (live != null && !live.equals(w.getUUID())
                && ((ServerLevel) event.getLevel()).getEntity(live) != null)) {
            event.setCanceled(true);
            return;
        }
        w.bind(e.spec);
        LIVE.put(e.spec.id(), w.getUUID());
    }

    static void livingDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        Entity killer = event.getSource().getEntity();
        if (event.getEntity() instanceof WandererEntity w) {
            WandererData data = WandererData.get(level.getServer());
            WandererData.Entry e = data.entry(w.specId());
            if (e == null || e.ended) return;
            e.ended = true;
            e.endedBy = killer instanceof Player p ? Characters.name(p) : "the deep itself";
            e.endedDay = ChronicleData.day(level.getServer());
            data.setDirty();
            LIVE.remove(e.spec.id());
            ChronicleData.record(level, "wanderer_slain", w.blockPosition(),
                    Map.of("who", e.endedBy, "wanderer", e.spec.title(), "band", e.spec.band().title(), "kills", String.valueOf(e.kills)),
                    killer instanceof Player p ? List.of(p.getUUID()) : List.of(), true);
        } else if (event.getEntity() instanceof ServerPlayer player && killer instanceof WandererEntity w) {
            WandererData data = WandererData.get(level.getServer());
            WandererData.Entry e = data.entry(w.specId());
            if (e == null) return;
            e.kills++;
            data.setDirty();
            ChronicleData.record(level, "wanderer_killed", player.blockPosition(),
                    Map.of("who", Characters.name(player), "wanderer", e.spec.title(), "band", e.spec.band().title()),
                    List.of(player.getUUID()), false);
        }
    }
}
