package com.cybersicilian.exile_legends.realm.law;

import com.cybersicilian.exile.rules.crime.RealmLaw;
import com.cybersicilian.exile_commons.law.Courts;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.law.watch.Dungeon;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.hints.HintTip;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Courts send bounty hunters after their outlaws (docs/crime/realm.md, {@link RealmLaw#hunted}): every few seconds each
 * player on open land is weighed against the courts over it; for an outlaw's warrant a band of
 * {@link RealmLaw#hunters} sets out from {@link RealmLaw#HUNT_FROM} to {@link RealmLaw#HUNT_TO} blocks away, the next
 * one {@link RealmLaw#huntGap} later. A blow from a hunter that would kill its quarry takes them to the court's dungeon
 * instead; killing a hunter raises the court's warrant by {@link RealmLaw#HUNTER_KILLED}.
 */
public final class Hunters {
    static final String HINT = "exile_legends:hunter";
    /** Ticks between looks at who is hunted. */
    private static final int EVERY = 100;
    /** The first band waits this long after an outlaw is first seen on open land: a minute's start. */
    private static final long FIRST_GRACE = 1_200;
    /** Health a quarry is taken with when a hunter's blow would have killed them. */
    private static final float TAKEN_HEALTH = 4.0F;

    /** The courts that sent bands since the server started, by id: a band whose court is unknown goes home. */
    private static final Map<UUID, Courts.Court> COURTS = new ConcurrentHashMap<>();
    /** When the next band may set out after each outlaw (a character id), in game time. */
    private static final Map<UUID, Long> NEXT = new HashMap<>();

    private Hunters() {}

    @Nullable
    static Courts.Court court(UUID id) {
        return COURTS.get(id);
    }

    /** Makes {@code court} known, as sending a band does. */
    static void know(Courts.Court court) {
        COURTS.put(court.id(), court);
    }

    static boolean inTown(ServerLevel level, BlockPos pos) {
        return SettlementData.get(level.getServer()).townAt(level, pos).isPresent();
    }

    static void tick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (server.getTickCount() % EVERY != 0) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator() || p.isCreative()) continue;
            UUID who = Characters.id(p);
            ServerLevel level = p.serverLevel();
            if (Dungeon.serving(server, who)) continue;
            Courts.Court court = null;
            int heat = 0;
            for (Courts.Court c : Courts.at(level, p.blockPosition())) {
                int h = Law.warrant(level, c.id(), who);
                if (h > heat) {
                    heat = h;
                    court = c;
                }
            }
            if (court == null || !RealmLaw.hunted(heat, inTown(level, p.blockPosition()))) continue;
            long now = level.getGameTime();
            Long next = NEXT.get(who);
            if (next == null) {
                NEXT.put(who, now + FIRST_GRACE);
                continue;
            }
            if (now < next || banded(level, p, who)) continue;
            if (send(level, p, court, RealmLaw.hunters(heat))) NEXT.put(who, now + RealmLaw.huntGap(heat));
        }
    }

    /** Sends {@code n} hunters for {@code court} after {@code p}; false when there was nowhere to set them down. */
    static boolean send(ServerLevel level, ServerPlayer p, Courts.Court court, int n) {
        know(court);
        BountyHunterEntity first = null;
        for (int i = 0; i < n; i++) {
            BlockPos at = place(level, p.blockPosition(), level.random);
            if (at == null) continue;
            BountyHunterEntity h = HunterInit.HUNTER.get().spawn(level, at, MobSpawnType.EVENT);
            if (h == null) continue;
            h.hunt(court.id(), Characters.id(p));
            if (first == null) first = h;
        }
        if (first == null) return false;
        ExileHints.fire(p, HINT, "found", HintTip.Where.of(first));
        return true;
    }

    /** Takes {@code p} to the court's dungeon for {@code by}'s band: given up, or beaten. */
    static boolean take(ServerPlayer p, BountyHunterEntity by) {
        Courts.Court c = by.court() == null ? null : COURTS.get(by.court());
        if (c == null || c.seat().isEmpty()) return false;
        if (!Dungeon.take(p, by, c.seat().get(), c)) return false;
        NEXT.remove(Characters.id(p));
        return true;   // the band sees its quarry serving and goes home
    }

    /** A hunter's killing blow takes its quarry alive; killing a hunter is the court's business. */
    static void death(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getSource().getEntity() instanceof BountyHunterEntity h
                && h.hunts(p) && take(p, h)) {
            e.setCanceled(true);
            p.setHealth(TAKEN_HEALTH);
            p.clearFire();
            return;
        }
        if (e.getEntity() instanceof BountyHunterEntity h && h.court() != null
                && e.getSource().getEntity() instanceof ServerPlayer killer) {
            Law.addWarrant((ServerLevel) h.level(), h.court(), Characters.id(killer), RealmLaw.HUNTER_KILLED);
        }
    }

    static void reset() {
        COURTS.clear();
        NEXT.clear();
    }

    private static boolean banded(ServerLevel level, ServerPlayer p, UUID who) {
        return !level.getEntitiesOfClass(BountyHunterEntity.class, p.getBoundingBox().inflate(128), h -> h.hunts(who))
                .isEmpty();
    }

    /** Open ground {@link RealmLaw#HUNT_FROM} to {@link RealmLaw#HUNT_TO} blocks from {@code near}, out of any town. */
    @Nullable
    private static BlockPos place(ServerLevel level, BlockPos near, RandomSource random) {
        for (int tries = 0; tries < 8; tries++) {
            double angle = random.nextDouble() * Math.PI * 2;
            int dist = RealmLaw.HUNT_FROM + random.nextInt(RealmLaw.HUNT_TO - RealmLaw.HUNT_FROM + 1);
            int x = near.getX() + (int) Math.round(Math.cos(angle) * dist);
            int z = near.getZ() + (int) Math.round(Math.sin(angle) * dist);
            if (!level.hasChunkAt(new BlockPos(x, near.getY(), z))) continue;
            BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            if (level.getFluidState(at.below()).isEmpty() && !inTown(level, at)) return at;
        }
        return null;
    }
}
