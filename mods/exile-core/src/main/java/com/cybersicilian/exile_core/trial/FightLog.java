package com.cybersicilian.exile_core.trial;

import com.cybersicilian.exile_core.trial.FightRecord.Fighter;
import com.cybersicilian.exile_core.trial.FightRecord.Instance;
import com.cybersicilian.exile_core.trial.FightRecord.Vitals;
import com.google.gson.JsonObject;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

/**
 * Boss-fight telemetry for balancing (docs/bosses/trials.md). A player in trial recording mode ({@link Trials}) who
 * trades blows with a boss opens a {@link FightRecord} for it; everything they take and deal near it is logged until
 * the boss dies, leaves, or the fighters walk away, and {@link FightReport} writes the fight to
 * {@code exile-trials/fights/}. Mod-neutral: a boss is any entity in {@code #c:bosses} or one a mod
 * {@link #recognise recognises}, and a mod that names its blows ({@link #windup}, {@link #land}), phases and beats
 * ({@link #note}) gets them in the record. Server thread only.
 */
public final class FightLog {
    /** A recording player this near a boss joins its fight when it opens. */
    static final double NEAR = 48;
    /** Fighters all further than this for {@link #ABANDON} ticks end the fight. */
    static final double AWAY = 96;
    static final int ABANDON = 60 * 20;
    static final int CAP = 60 * 60 * 20;
    /** The persistent-data key that ties what a landing blow spawned to its blow. */
    private static final String STAMP = "exile_core.fight_blow";

    private static final List<Predicate<Entity>> BOSSES = new CopyOnWriteArrayList<>();
    private static final List<BiConsumer<LivingEntity, JsonObject>> DESCRIBERS = new CopyOnWriteArrayList<>();
    private static final Map<UUID, FightRecord> OPEN = new LinkedHashMap<>();
    private static final List<Pending> PENDING = new ArrayList<>();
    private static @Nullable Blow landing;

    static {
        BOSSES.add(e -> e.getType().is(Tags.EntityTypes.BOSSES));
    }

    private record Blow(FightRecord record, Instance instance) {
    }

    /** A hit taken this tick, resolved at the tick's end when its health loss can be read. */
    private static final class Pending {
        final FightRecord record;
        final Fighter fighter;
        final ServerPlayer player;
        final JsonObject event;
        final String cause;
        final @Nullable Instance instance;
        final Vitals before;
        boolean lethal;

        Pending(FightRecord record, Fighter fighter, ServerPlayer player, JsonObject event, String cause,
                @Nullable Instance instance, Vitals before) {
            this.record = record;
            this.fighter = fighter;
            this.player = player;
            this.event = event;
            this.cause = cause;
            this.instance = instance;
            this.before = before;
        }
    }

    private FightLog() {}

    // ---- what mods tell it ---------------------------------------------------------------------------------------

    /** Counts entities passing {@code isBoss} as bosses (beside {@code #c:bosses}). */
    public static void recognise(Predicate<Entity> isBoss) {
        BOSSES.add(isBoss);
    }

    /** Adds what a mod knows about a boss (its difficulty mode, phase) to the record's boss block, under "context". */
    public static void describe(BiConsumer<LivingEntity, JsonObject> describer) {
        DESCRIBERS.add(describer);
    }

    public static boolean isBoss(Entity e) {
        for (Predicate<Entity> p : BOSSES) if (p.test(e)) return true;
        return false;
    }

    /** Whether a fight with {@code boss} is being recorded: callers skip naming their blows otherwise. */
    public static boolean watched(Entity boss) {
        return !OPEN.isEmpty() && OPEN.containsKey(boss.getUUID());
    }

    /**
     * A blow named {@code attack} starts winding up, landing in {@code tellTicks}; returns the key to hand
     * {@link #land}, or 0 when nobody records this boss (or {@code attack} is null: a hold, not a blow).
     */
    public static int windup(LivingEntity boss, @Nullable String attack, int tellTicks) {
        FightRecord r = attack == null ? null : OPEN.get(boss.getUUID());
        return r == null ? 0 : r.windup(attack, tellTicks);
    }

    /** Runs a landing blow so every hit it deals, and everything it spawns, is put down to it. */
    public static void land(LivingEntity boss, int key, Runnable land) {
        FightRecord r = key == 0 ? null : OPEN.get(boss.getUUID());
        Instance in = r == null ? null : r.instance(key);
        if (in == null) {
            land.run();
            return;
        }
        r.landed(in);
        Blow outer = landing;
        landing = new Blow(r, in);
        try {
            land.run();
        } finally {
            landing = outer;
        }
    }

    public static void phase(LivingEntity boss, int phase) {
        FightRecord r = OPEN.get(boss.getUUID());
        if (r != null) r.phase(phase);
    }

    /** A beat worth counting ("finisher.mark", "reveal"), with the player it is on, if any. */
    public static void note(LivingEntity boss, String what, @Nullable Player player) {
        FightRecord r = OPEN.get(boss.getUUID());
        if (r != null) r.note(what, player);
    }

    /** The boss shows itself (a reveal): every recording player near joins its fight. */
    public static void engage(LivingEntity boss) {
        MinecraftServer server = boss.getServer();
        if (server == null) return;
        FightRecord r = null;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.level() != boss.level() || !Trials.recording(p) || p.distanceTo(boss) > NEAR) continue;
            if (r == null) r = open(boss);
            r.fighter(p);
        }
    }

    // ---- what Trials feeds it ------------------------------------------------------------------------------------

    static FightRecord open(LivingEntity boss) {
        FightRecord r = OPEN.get(boss.getUUID());
        if (r != null) return r;
        JsonObject info = describeBoss(boss);
        JsonObject ctx = info.getAsJsonObject("context");
        r = new FightRecord(boss, info, ctx.has("phase") ? ctx.get("phase").getAsInt() : 1);
        OPEN.put(boss.getUUID(), r);
        r.event("open").addProperty("boss", FightRecord.typeId(boss));
        return r;
    }

    /** Starts recording {@code boss} for {@code p} at once (any living thing: a mini-boss, a Warden). */
    static void watch(ServerPlayer p, LivingEntity boss) {
        open(boss).fighter(p);
    }

    static Collection<FightRecord> open() {
        return OPEN.values();
    }

    static void incoming(ServerPlayer p, DamageSource src, float raw) {
        if (!Trials.recording(p)) return;
        FightRecord r = null;
        Instance in = null;
        Entity direct = src.getDirectEntity();
        if (landing != null) {
            r = landing.record();
            in = landing.instance();
        } else if (direct != null && direct.getPersistentData().contains(STAMP)) {
            CompoundTag stamp = direct.getPersistentData().getCompound(STAMP);
            r = OPEN.get(stamp.getUUID("boss"));
            if (r != null) in = r.instance(stamp.getInt("blow"));
        }
        if (r == null && src.getEntity() instanceof LivingEntity from && isBoss(from)) r = open(from);
        if (r == null) r = latestWith(p);
        if (r == null) return;
        r.exchanged();
        Fighter f = r.fighter(p);
        String cause = in != null ? in.attack : cause(src);
        JsonObject e = r.event("hit");
        e.addProperty("p", f.name);
        if (in != null) e.addProperty("attack", in.attack);
        e.addProperty("cause", cause);
        e.addProperty("source", source(src));
        if (direct != null) e.addProperty("by", FightRecord.typeId(direct));
        e.addProperty("raw", FightRecord.r2(raw));
        e.addProperty("dist", FightRecord.r2(p.distanceTo(r.boss)));
        PENDING.add(new Pending(r, f, p, e, cause, in, Vitals.of(p)));
    }

    static void dealt(LivingEntity target, DamageSource src, float amount) {
        if (!(src.getEntity() instanceof ServerPlayer p) || !Trials.recording(p) || target == p) return;
        FightRecord r = isBoss(target) ? open(target) : latestWith(p);
        if (r == null || (target != r.boss && target.distanceTo(r.boss) > AWAY)) return;
        r.dealt(r.fighter(p), target, src, amount);
    }

    /** An immortal player's death was cancelled ({@code real} false), or a recording player really died. */
    static void fell(ServerPlayer p, DamageSource src, boolean real) {
        Pending last = null;
        for (Pending h : PENDING) if (h.player == p) last = h;
        if (last != null) last.lethal = true;
        FightRecord r = last != null ? last.record : latestWith(p);
        if (r == null) return;
        r.fell(r.fighter(p), last != null ? last.cause : cause(src), real, last != null);
    }

    static void died(LivingEntity e, DamageSource src) {
        FightRecord r = OPEN.get(e.getUUID());
        if (r != null) {
            close(r, "boss_killed");
        } else if (e instanceof ServerPlayer p && Trials.recording(p)) {
            fell(p, src, true);
        }
    }

    static void healed(LivingEntity e, float amount) {
        FightRecord r = OPEN.get(e.getUUID());
        if (r != null) r.bossHealed += amount;
    }

    /** Ties whatever a landing blow spawns (a glob, a jet, a storm) to that blow. */
    static void spawned(Entity e) {
        if (landing == null || e instanceof Player) return;
        CompoundTag stamp = new CompoundTag();
        stamp.putUUID("boss", landing.record().boss.getUUID());
        stamp.putInt("blow", landing.instance().id);
        e.getPersistentData().put(STAMP, stamp);
    }

    static void tick(MinecraftServer server) {
        resolve();
        if (OPEN.isEmpty() || server.getTickCount() % 20 != 0) return;
        for (FightRecord r : List.copyOf(OPEN.values())) {
            String end = r.sample(server);
            if (end != null) close(r, end);
        }
    }

    /** Ends every fight {@code p} is in; returns the files written. */
    static List<Path> stop(ServerPlayer p, String outcome) {
        List<Path> files = new ArrayList<>();
        for (FightRecord r : List.copyOf(OPEN.values())) {
            if (!r.fighters.containsKey(p.getUUID())) continue;
            Path file = close(r, outcome);
            if (file != null) files.add(file);
        }
        return files;
    }

    static void closeAll(String outcome) {
        for (FightRecord r : List.copyOf(OPEN.values())) close(r, outcome);
        PENDING.clear();
        landing = null;
    }

    /** Where a revived player who fell out of the world is put back: by the boss of their fight, if any. */
    static @Nullable LivingEntity bossOf(ServerPlayer p) {
        FightRecord r = latestWith(p);
        return r == null ? null : r.boss;
    }

    // ---- inside --------------------------------------------------------------------------------------------------

    private static @Nullable FightRecord latestWith(ServerPlayer p) {
        FightRecord found = null;
        for (FightRecord r : OPEN.values()) if (r.fighters.containsKey(p.getUUID())) found = r;
        return found;
    }

    /** Puts each hit this tick down to the health it took: the drop to the next hit's reading, or to now. */
    private static void resolve() {
        if (PENDING.isEmpty()) return;
        Map<ServerPlayer, List<Pending>> byPlayer = new LinkedHashMap<>();
        for (Pending h : PENDING) byPlayer.computeIfAbsent(h.player, k -> new ArrayList<>()).add(h);
        PENDING.clear();
        byPlayer.forEach((p, hits) -> {
            Vitals now = Vitals.of(p);
            for (int i = 0; i < hits.size(); i++) {
                Pending h = hits.get(i);
                Vitals next = i + 1 < hits.size() ? hits.get(i + 1).before : now;
                double taken = h.lethal ? h.before.hp() : Math.max(0, h.before.hp() - next.hp());
                h.record.took(h.fighter, h.event, h.cause, h.instance, taken, h.lethal, h.before, next);
            }
        });
    }

    private static @Nullable Path close(FightRecord r, String outcome) {
        resolve();
        if (OPEN.remove(r.boss.getUUID()) == null) return null;
        MinecraftServer server = r.boss.getServer();
        if (server == null) return null;
        Path file = FightReport.write(r, outcome, server);
        for (Fighter f : r.fighters.values()) {
            ServerPlayer p = server.getPlayerList().getPlayer(f.id);
            if (p != null) p.sendSystemMessage(FightReport.chat(r, f, outcome, file));
        }
        return file;
    }

    /** What dealt a hit with no named blow: its direct entity's type (or "env") and the damage type. */
    static String cause(DamageSource src) {
        Entity direct = src.getDirectEntity();
        String who = direct == null ? "env" : BuiltInRegistries.ENTITY_TYPE.getKey(direct.getType()).getPath();
        return who + "/" + src.typeHolder().unwrapKey().map(k -> k.location().getPath()).orElse(src.getMsgId());
    }

    private static String source(DamageSource src) {
        return src.typeHolder().unwrapKey().map(k -> k.location().toString()).orElse(src.getMsgId());
    }

    static JsonObject describeBoss(LivingEntity boss) {
        JsonObject o = new JsonObject();
        o.addProperty("type", FightRecord.typeId(boss));
        o.addProperty("name", boss.getName().getString());
        o.addProperty("uuid", boss.getStringUUID());
        o.addProperty("health", FightRecord.r2(boss.getHealth()));
        o.addProperty("max_health", FightRecord.r2(boss.getMaxHealth()));
        attribute(o, boss, "armor", Attributes.ARMOR);
        attribute(o, boss, "armor_toughness", Attributes.ARMOR_TOUGHNESS);
        attribute(o, boss, "attack_damage", Attributes.ATTACK_DAMAGE);
        attribute(o, boss, "movement_speed", Attributes.MOVEMENT_SPEED);
        attribute(o, boss, "knockback_resistance", Attributes.KNOCKBACK_RESISTANCE);
        JsonObject ctx = new JsonObject();
        for (BiConsumer<LivingEntity, JsonObject> d : DESCRIBERS) d.accept(boss, ctx);
        o.add("context", ctx);
        return o;
    }

    static void attribute(JsonObject o, LivingEntity e, String key, Holder<Attribute> attribute) {
        if (e.getAttributes().hasAttribute(attribute)) o.addProperty(key, FightRecord.r2(e.getAttributeValue(attribute)));
    }

    /** The fights {@code p} is in, as status lines. */
    static List<Component> status(ServerPlayer p) {
        List<Component> lines = new ArrayList<>();
        for (FightRecord r : OPEN.values()) {
            if (r.fighters.containsKey(p.getUUID())) {
                lines.add(Component.literal("  recording: " + r.boss.getName().getString() + ", " + (int) r.t() + " s"));
            }
        }
        return lines;
    }
}
