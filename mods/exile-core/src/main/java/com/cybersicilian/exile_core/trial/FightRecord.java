package com.cybersicilian.exile_core.trial;

import com.cybersicilian.exile.rules.body.BodyHealth;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile_core.body.ExileBody;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * One boss fight as {@link FightLog} records it: who fought, every blow wound up and landed, every hit taken and dealt,
 * the phases, a once-a-second sample of everyone's health, and the tallies {@link FightReport} turns into a summary.
 * Server thread only.
 */
final class FightRecord {
    /** A fighter at or under this share of their vital parts is "low". */
    static final double LOW = 0.25;

    final LivingEntity boss;
    final long start;
    final Instant started = Instant.now();
    final JsonObject opening;
    final Map<UUID, Fighter> fighters = new LinkedHashMap<>();
    final JsonArray events = new JsonArray();
    final JsonArray samples = new JsonArray();
    final Map<String, Attack> attacks = new LinkedHashMap<>();
    final Map<String, Cause> causes = new LinkedHashMap<>();
    final Map<String, Integer> notes = new LinkedHashMap<>();
    final List<Span> phases = new ArrayList<>();
    private final Map<Integer, Instance> instances = new HashMap<>();
    private final Map<String, Instance> lastByAttack = new HashMap<>();
    private int nextInstance = 1;
    long firstExchange = -1;
    double dealtBoss;
    double dealtOther;
    double bossHealed;

    /**
     * A body read at one moment: health summed over the parts, and the worse of head and torso as a share; {@code parts}
     * is each part's health, or null without part health.
     */
    record Vitals(double hp, double max, double vital, double[] parts) {
        static Vitals of(ServerPlayer p) {
            BodyHealth b = ExileBody.health(p);
            if (b == null) return new Vitals(p.getHealth(), p.getMaxHealth(), p.getHealth() / Math.max(1, p.getMaxHealth()), null);
            double hp = 0, max = 0;
            double[] parts = new double[BodyPart.values().length];
            for (BodyPart part : BodyPart.values()) {
                parts[part.ordinal()] = b.health(part);
                hp += b.health(part);
                max += b.max(part);
            }
            return new Vitals(hp, max, Math.min(b.fraction(BodyPart.HEAD), b.fraction(BodyPart.TORSO)), parts);
        }
    }

    /** A player in the fight, with the loadout they joined it in. */
    static final class Fighter {
        final UUID id;
        final String name;
        final boolean immortal;
        final JsonObject loadout;
        double dealt, taken, biggest, minVital = 1;
        String biggestCause = "";
        int hits, absorbed, averted, deaths, lowTicks;
        long lastNear;
        final double[] partsLost = new double[BodyPart.values().length];
        final Map<String, Integer> lethalBy = new LinkedHashMap<>();

        Fighter(ServerPlayer p, long now) {
            id = p.getUUID();
            name = p.getGameProfile().getName();
            immortal = Trials.immortal(p);
            loadout = Loadouts.describe(p);
            lastNear = now;
        }
    }

    /** One wind-up: every blow one attack starts on the same tick (a pummel's jabs) is one instance. */
    static final class Instance {
        final int id;
        final String attack;
        final long started;
        boolean landed;
        final Set<UUID> hit = new HashSet<>();

        Instance(int id, String attack, long started) {
            this.id = id;
            this.attack = attack;
            this.started = started;
        }
    }

    static final class Attack {
        int started, blows, landed, hit, playerHits, lethal;
        long tellTicks;
        double damage;
    }

    static final class Cause {
        int hits, lethal;
        double damage;
    }

    static final class Span {
        final int phase;
        final long from;
        double dealt, taken;
        int averted;

        Span(int phase, long from) {
            this.phase = phase;
            this.from = from;
        }
    }

    FightRecord(LivingEntity boss, JsonObject opening, int phase) {
        this.boss = boss;
        this.opening = opening;
        this.start = boss.level().getGameTime();
        phases.add(new Span(phase, start));
    }

    long now() {
        return boss.level().getGameTime();
    }

    double t() {
        return r2((now() - start) / 20.0);
    }

    Span span() {
        return phases.get(phases.size() - 1);
    }

    void exchanged() {
        if (firstExchange < 0) firstExchange = now();
    }

    JsonObject event(String kind) {
        JsonObject e = new JsonObject();
        e.addProperty("t", t());
        e.addProperty("e", kind);
        e.addProperty("phase", span().phase);
        events.add(e);
        return e;
    }

    Fighter fighter(ServerPlayer p) {
        Fighter f = fighters.get(p.getUUID());
        if (f == null) {
            f = new Fighter(p, now());
            fighters.put(f.id, f);
            JsonObject e = event("join");
            e.addProperty("p", f.name);
            e.addProperty("immortal", f.immortal);
        }
        return f;
    }

    /** A blow starts winding up; returns its instance's id (blows of one attack on one tick share it). */
    int windup(String attack, int ticks) {
        long now = now();
        Attack a = attacks.computeIfAbsent(attack, k -> new Attack());
        a.blows++;
        Instance last = lastByAttack.get(attack);
        if (last != null && last.started == now) return last.id;
        Instance in = new Instance(nextInstance++, attack, now);
        instances.put(in.id, in);
        lastByAttack.put(attack, in);
        a.started++;
        a.tellTicks += ticks;
        JsonObject e = event("attack");
        e.addProperty("attack", attack);
        e.addProperty("tell", r2(ticks / 20.0));
        return in.id;
    }

    @Nullable Instance instance(int id) {
        return instances.get(id);
    }

    void landed(Instance in) {
        if (in.landed) return;
        in.landed = true;
        attacks.get(in.attack).landed++;
    }

    void phase(int to) {
        if (to == span().phase) return;
        phases.add(new Span(to, now()));
        event("phase").addProperty("to", to);
    }

    void note(String what, @Nullable Player p) {
        notes.merge(what, 1, Integer::sum);
        JsonObject e = event("note");
        e.addProperty("what", what);
        if (p != null) e.addProperty("p", p.getGameProfile().getName());
    }

    /** A hit from a recording player on the boss or on anything else near it (its adds). */
    void dealt(Fighter f, LivingEntity target, DamageSource src, double amount) {
        exchanged();
        boolean onBoss = target == boss;
        JsonObject e = event("dealt");
        e.addProperty("p", f.name);
        e.addProperty("target", onBoss ? "boss" : typeId(target));
        Entity direct = src.getDirectEntity();
        e.addProperty("with", direct != null && direct != src.getEntity() ? typeId(direct)
                : src.getEntity() instanceof LivingEntity l ? BuiltInRegistries.ITEM.getKey(l.getMainHandItem().getItem()).toString() : "none");
        e.addProperty("amount", r2(amount));
        if (onBoss) {
            e.addProperty("boss_hp", r2(boss.getHealth() / Math.max(1, boss.getMaxHealth())));
            dealtBoss += amount;
            f.dealt += amount;
            span().dealt += amount;
        } else {
            dealtOther += amount;
        }
    }

    /** A hit taken, resolved once the tick has applied it: {@code taken} is the health it really took. */
    void took(Fighter f, JsonObject e, String cause, @Nullable Instance in, double taken, boolean lethal, Vitals before,
            Vitals after) {
        e.addProperty("taken", r2(taken));
        e.addProperty("hp", r2(lethal ? 0 : after.hp()));
        e.addProperty("vital", r2(lethal ? 0 : after.vital()));
        if (lethal) e.addProperty("lethal", true);
        boolean landed = taken > 0.01 || lethal;
        Cause c = causes.computeIfAbsent(cause, k -> new Cause());
        if (landed) {
            f.hits++;
            c.hits++;
        } else {
            f.absorbed++;
        }
        f.taken += taken;
        c.damage += taken;
        span().taken += taken;
        if (taken > f.biggest) {
            f.biggest = taken;
            f.biggestCause = cause;
        }
        if (lethal) {
            c.lethal++;
            f.lethalBy.merge(cause, 1, Integer::sum);
            f.minVital = 0;
        } else {
            f.minVital = Math.min(f.minVital, after.vital());
            if (before.parts() != null && after.parts() != null) {
                JsonObject parts = new JsonObject();
                for (BodyPart part : BodyPart.values()) {
                    double lost = before.parts()[part.ordinal()] - after.parts()[part.ordinal()];
                    if (lost <= 0.01) continue;
                    f.partsLost[part.ordinal()] += lost;
                    parts.addProperty(part.id(), r2(lost));
                }
                if (parts.size() > 0) e.add("parts", parts);
            }
        }
        if (in != null) {
            Attack a = attacks.get(in.attack);
            a.damage += taken;
            if (lethal) a.lethal++;
            if (landed && in.hit.add(f.id)) {
                a.playerHits++;
                if (in.hit.size() == 1) a.hit++;
            }
        }
    }

    /** An immortal fighter's averted death ({@code real} false) or a real one, put down to {@code cause}. */
    void fell(Fighter f, String cause, boolean real, boolean counted) {
        if (real) f.deaths++;
        else f.averted++;
        span().averted++;
        if (!counted) {
            causes.computeIfAbsent(cause, k -> new Cause()).lethal++;
            f.lethalBy.merge(cause, 1, Integer::sum);
        }
        JsonObject e = event(real ? "death" : "averted");
        e.addProperty("p", f.name);
        e.addProperty("cause", cause);
    }

    /** The once-a-second sample; returns why the fight ends now, or null while it goes on. */
    @Nullable String sample(MinecraftServer server) {
        if (boss.isRemoved()) return boss.isDeadOrDying() ? "boss_killed" : "boss_gone";
        long now = now();
        double bossHp = r2(boss.getHealth() / Math.max(1, boss.getMaxHealth()));
        long lastNear = start;
        for (Fighter f : fighters.values()) {
            ServerPlayer p = server.getPlayerList().getPlayer(f.id);
            if (p != null && p.level() == boss.level()) {
                double dist = p.distanceTo(boss);
                if (dist <= FightLog.AWAY) f.lastNear = now;
                Vitals v = Vitals.of(p);
                f.minVital = Math.min(f.minVital, v.vital());
                if (v.vital() <= LOW) f.lowTicks += 20;
                JsonArray row = new JsonArray();
                row.add(t());
                row.add(f.name);
                row.add(r2(v.hp()));
                row.add(r2(v.vital()));
                row.add(r2(dist));
                row.add(bossHp);
                row.add(span().phase);
                samples.add(row);
            }
            lastNear = Math.max(lastNear, f.lastNear);
        }
        if (now - lastNear > FightLog.ABANDON) return "abandoned";
        if (now - start > FightLog.CAP) return "timeout";
        return null;
    }

    static String typeId(Entity e) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();
    }

    static double r2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
