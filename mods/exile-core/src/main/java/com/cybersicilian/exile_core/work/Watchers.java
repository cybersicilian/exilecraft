package com.cybersicilian.exile_core.work;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.work.Watching;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Players learning by watching an artisan work a station (docs/station-work.md § Watching teaches). Called for each
 * stroke a townsperson or other non-player worker lands ({@link StationWork}); every player near enough, looking at the
 * work, with a line of sight and not idle, is paid what {@link Watching#lesson} says: XP in the station's craft by
 * the artisan's level, and Observation. A station that trains nothing teaches nothing.
 */
public final class Watchers {
    /** Each watcher's paying strokes today, per artisan. Kept in memory: a restart forgives the day's falloff. */
    private static final Map<UUID, Map<UUID, long[]>> SEEN = new ConcurrentHashMap<>();
    private static final long DAY = 24_000;

    private Watchers() {}

    /** One stroke by {@code who} at the station at {@code pos}, training {@code craft}. */
    public static void struck(ServerLevel level, BlockPos pos, Optional<Skill> craft, Worker who) {
        if (craft.isEmpty() || who.asPlayer().isPresent()) return;
        LivingEntity body = who.body();
        int artisan = who.level(craft.get());
        if (artisan <= Watching.GAP) return;
        Optional<Skill> observation = Skill.byId("observation");
        Vec3 work = Vec3.atCenterOf(pos);
        long day = level.getDayTime() / DAY, now = Util.getMillis();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || !p.isAlive() || now - p.getLastActionTime() > Watching.IDLE_MS) continue;
            Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
            Vec3 d = work.subtract(eye);
            if (!Watching.looksAt(look.x, look.y, look.z, d.x, d.y, d.z) || !p.hasLineOfSight(body)) continue;
            long[] seen = SEEN.computeIfAbsent(p.getUUID(), k -> new ConcurrentHashMap<>())
                    .compute(body.getUUID(), (k, v) -> v == null || v[0] != day ? new long[] {day, 0} : v);
            int obs = observation.map(o -> ExileSkills.level(p, o)).orElse(1);
            Watching.Lesson lesson = Watching.lesson(artisan, ExileSkills.level(p, craft.get()), obs, (int) seen[1]);
            if (!lesson.teaches()) continue;
            seen[1]++;
            ExileXp.award(p, craft.get(), lesson.craftXp());
            observation.ifPresent(o -> ExileXp.award(p, o, lesson.observationXp()));
        }
    }
}
