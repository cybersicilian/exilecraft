package com.cybersicilian.exile_core.trial;

import com.cybersicilian.exile.rules.Scaling;
import com.cybersicilian.exile_core.combat.PartyScaling;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.event.MobLevels;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.TreeMap;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Ordinary-fight telemetry (#2477), beside the boss trials ({@link FightLog}): while a player records ({@code /exile
 * trial on}), every non-boss fight they trade blows in is tallied by the creature's kind, its level and the player's
 * act (the act band of the combat skill they hold, {@link Scaling#actForLevel}). Per bucket: kills, the player's hits
 * dealt and their damage, hits taken and each one's share of the player's max health, seconds from first blow to the
 * kill, and the player's deaths. One file per server session under {@code exile-trials/mobs/}, rewritten every five
 * minutes and at shutdown, for {@code tools/progression/mob_budgets.py} to compare with the role budgets.
 */
final class MobTally {
    static final String SCHEMA = "exile.mobs/1";
    private static final String ABOUT = "Exilecraft ordinary-fight telemetry (#2477, docs/progression/balance.md). One row "
            + "per creature kind, its level and the player's act (the act band of the combat skill in hand). hits_dealt "
            + "and damage_dealt count the recording players' blows that took health; kills count deaths with a player "
            + "as the last cause; hits_per_kill and seconds_per_kill average over the kills, from each creature's first "
            + "blow taken. hits_taken are blows before armour; share_per_hit is their mean size as a share of the "
            + "player's max health. deaths are the player's, to that kind.";
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneId.systemDefault());
    private static final int WRITE_TICKS = 6000;

    /** One bucket's sums. */
    private static final class Bucket {
        int kills, hitsDealt, hitsOnKilled, hitsTaken, deaths;
        double damageDealt, shareTaken, secondsOnKilled;
    }

    /** A creature being fought: when its first blow came and how many blows it took. */
    private record Fight(long firstTick, int hits) {}

    private static final Map<String, Bucket> BUCKETS = new TreeMap<>();
    private static final Map<Entity, Fight> FIGHTS = new WeakHashMap<>();
    private static Instant started;
    private static boolean dirty;

    private MobTally() {}

    private static boolean counted(LivingEntity mob) {
        return !(mob instanceof Player) && !mob.getType().is(PartyScaling.SCALED);
    }

    private static String key(LivingEntity mob, ServerPlayer p) {
        int yours = ExileXp.of(p).level(CombatEvents.heldSkill(p));
        int level = MobLevels.levelOf(mob).orElse(Scaling.levelOfSkill(yours));
        return BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()) + "|" + level + "|" + Scaling.actForLevel(Scaling.levelOfSkill(yours));
    }

    private static Bucket bucket(LivingEntity mob, ServerPlayer p) {
        if (started == null) started = Instant.now();
        dirty = true;
        return BUCKETS.computeIfAbsent(key(mob, p), k -> new Bucket());
    }

    /** A recording player's blow took health from a creature. */
    static synchronized void dealt(LivingEntity mob, DamageSource src, float amount) {
        if (!(src.getEntity() instanceof ServerPlayer p) || !Trials.recording(p) || !counted(mob)) return;
        Bucket b = bucket(mob, p);
        b.hitsDealt++;
        b.damageDealt += amount;
        Fight f = FIGHTS.get(mob);
        FIGHTS.put(mob, f == null ? new Fight(mob.level().getGameTime(), 1) : new Fight(f.firstTick(), f.hits() + 1));
    }

    /** A creature's blow came in on a recording player (before armour). */
    static synchronized void taken(ServerPlayer p, DamageSource src, float amount) {
        if (!Trials.recording(p) || !(src.getEntity() instanceof LivingEntity mob) || !counted(mob)) return;
        Bucket b = bucket(mob, p);
        b.hitsTaken++;
        b.shareTaken += amount / Math.max(1, p.getMaxHealth());
    }

    /** A death: a creature a recording player killed, or a recording player a creature killed. */
    static synchronized void died(LivingEntity dead, DamageSource src) {
        if (dead instanceof ServerPlayer p) {
            if (Trials.recording(p) && src.getEntity() instanceof LivingEntity mob && counted(mob)) bucket(mob, p).deaths++;
            return;
        }
        Fight f = FIGHTS.remove(dead);
        if (f == null || !(src.getEntity() instanceof ServerPlayer p) || !Trials.recording(p) || !counted(dead)) return;
        Bucket b = bucket(dead, p);
        b.kills++;
        b.hitsOnKilled += f.hits();
        b.secondsOnKilled += (dead.level().getGameTime() - f.firstTick()) / 20.0;
    }

    static void tick(MinecraftServer server) {
        if (dirty && server.getTickCount() % WRITE_TICKS == 0) write(server);
    }

    /** Writes the session's file (all of it, every time), if anything was tallied since the last write. */
    static synchronized void write(MinecraftServer server) {
        if (!dirty || started == null) return;
        JsonObject root = new JsonObject();
        root.addProperty("schema", SCHEMA);
        root.addProperty("about", ABOUT);
        root.addProperty("started", started.toString());
        root.addProperty("written", Instant.now().toString());
        JsonArray rows = new JsonArray();
        BUCKETS.forEach((k, b) -> rows.add(row(k, b)));
        root.add("rows", rows);
        Path file = FightReport.dir(server).resolve("mobs").resolve(STAMP.format(started) + ".json");
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(root),
                    StandardCharsets.UTF_8);
            dirty = false;
        } catch (IOException e) {
            com.cybersicilian.exile_core.ExileCore.LOGGER.warn("Could not write the fight tally {}: {}", file, e.getMessage());
        }
    }

    private static JsonObject row(String key, Bucket b) {
        String[] k = key.split("\\|");
        JsonObject o = new JsonObject();
        o.addProperty("mob", k[0]);
        o.addProperty("level", Integer.parseInt(k[1]));
        o.addProperty("mob_act", Scaling.actForLevel(Integer.parseInt(k[1])));
        o.addProperty("player_act", Integer.parseInt(k[2]));
        o.addProperty("kills", b.kills);
        o.addProperty("hits_dealt", b.hitsDealt);
        o.addProperty("damage_dealt", FightRecord.r2(b.damageDealt));
        o.addProperty("hits_per_kill", b.kills == 0 ? 0 : FightRecord.r2((double) b.hitsOnKilled / b.kills));
        o.addProperty("seconds_per_kill", b.kills == 0 ? 0 : FightRecord.r2(b.secondsOnKilled / b.kills));
        o.addProperty("hits_taken", b.hitsTaken);
        o.addProperty("share_per_hit", b.hitsTaken == 0 ? 0 : Math.round(b.shareTaken / b.hitsTaken * 1000) / 1000.0);
        o.addProperty("deaths", b.deaths);
        return o;
    }
}
