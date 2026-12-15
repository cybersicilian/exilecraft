package com.cybersicilian.exile_legends.calendar;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.house.Houses;
import com.cybersicilian.exile_core.music.ExileMusic;
import com.cybersicilian.exile_core.music.MusicLayer;
import com.cybersicilian.exile_core.music.MusicSource;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_frontier.boss.cannon.StellarCannonFiredEvent;
import com.cybersicilian.exile_frontier.boss.hollowstar.HollowStarEntity;
import com.cybersicilian.exile_frontier.boss.selenarch.StarwatchDish;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.raids.RaidData;
import com.cybersicilian.exile_legends.raids.RaidManager;
import com.cybersicilian.exile_legends.raids.invasion.InvasionData;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.warden.Warden;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Score the server's actual town, event and encounter state. The client decides which cues it has. */
@EventBusSubscriber(modid = ExileLegends.MOD_ID)
public final class WorldScore {
    private static final MusicSource PLACE = new MusicSource(MusicLayer.PLACE, "exile_legends:place");
    private static final MusicSource EVENT = new MusicSource(MusicLayer.EVENT, "exile_legends:raid");
    private static final MusicSource BOSS = new MusicSource(MusicLayer.BOSS, "exile_legends:boss");
    private static final Map<UUID, Set<Mob>> TRACKED = new HashMap<>();

    private WorldScore() {}

    @SubscribeEvent
    static void cannon(StellarCannonFiredEvent e) {
        for (ServerPlayer p : e.audience()) ExileMusic.sting(p, ExileMusic.track("f08.scene"));
    }

    @SubscribeEvent
    static void tracking(PlayerEvent.StartTracking e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getTarget() instanceof Mob mob
                && (mob instanceof Warden || mob instanceof WitherBoss || mob instanceof EnderDragon)) {
            TRACKED.computeIfAbsent(p.getUUID(), k -> new LinkedHashSet<>()).add(mob);
        }
    }

    @SubscribeEvent
    static void untrack(PlayerEvent.StopTracking e) {
        Set<Mob> bosses = TRACKED.get(e.getEntity().getUUID());
        if (bosses != null) bosses.remove(e.getTarget());
    }

    private static String encounter(ServerPlayer p) {
        Set<Mob> bosses = TRACKED.get(p.getUUID());
        if (bosses == null) return null;
        for (Mob mob : bosses) {
            if (!mob.isAlive() || mob.level() != p.level()) continue;
            if (mob instanceof EnderDragon && mob.distanceToSqr(p) < 160 * 160) return "B11";
            if (mob.distanceToSqr(p) >= 64 * 64) continue;
            if (mob instanceof WitherBoss) return "B10";
            if (mob instanceof Warden && mob.getTarget() != null) return "B09";
        }
        return null;
    }

    private static String place(ServerPlayer p) {
        var level = p.serverLevel();
        var server = level.getServer();
        var pos = p.blockPosition();
        if (level.dimension().location().toString().equals("exile_frontier:dark_realm")) {
            return FoundryData.get(server).hasFlag(HollowStarEntity.FLAG) ? "F06" : null;
        }
        if (Houses.inHome(p, pos)) return "A11.loop";
        if (level.structureManager().getStructureWithPieceAt(pos, StarwatchDish.OBSERVATORIES).isValid()) return "S04";
        var town = SettlementData.get(server).townAt(level, pos).orElse(null);
        if (town == null) return null;
        if (HarvestHome.festive(server, town.settlement.id)) return "T02";
        return LocalSky.dayAt(level, pos) ? "T01" : null;
    }

    private static boolean near(ServerPlayer p, String dimension, int x, int y, int z) {
        return p.level().dimension().location().toString().equals(dimension)
                && p.blockPosition().closerThan(new BlockPos(x, y, z), RaidManager.WATCH_RANGE);
    }

    private static String event(ServerPlayer p) {
        var server = p.serverLevel().getServer();
        var raid = RaidData.get(server).active;
        if (raid != null && near(p, raid.dimension, raid.centerX, raid.centerY, raid.centerZ)) return "T04";
        var siege = InvasionData.get(server).active;
        if (siege == null || !near(p, siege.dimension, siege.centerX, siege.centerY, siege.centerZ)) {
            // The Sour Moon's night (#1172): its track plays wherever the moon is over, under any raid or siege.
            return com.cybersicilian.exile_frontier.dissonance.SourMoon.over(p.level()) ? "T06" : null;
        }
        return switch (siege.id) {
            case "exile_legends:long_toll" -> "T05";
            case "exile_legends:wreckers" -> "T07";
            default -> "T04";
        };
    }

    @SubscribeEvent
    static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
        PLACE.update(p, p.isSpectator() ? null : place(p));
        EVENT.update(p, p.isSpectator() ? null : event(p));
        BOSS.update(p, p.isSpectator() ? null : encounter(p));
    }

    @SubscribeEvent
    static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        UUID id = e.getEntity().getUUID();
        TRACKED.remove(id);
        PLACE.forget(id);
        EVENT.forget(id);
        BOSS.forget(id);
    }
}
