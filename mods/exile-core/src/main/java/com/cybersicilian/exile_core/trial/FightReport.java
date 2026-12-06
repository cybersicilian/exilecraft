package com.cybersicilian.exile_core.trial;

import static com.cybersicilian.exile_core.trial.FightRecord.r2;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.trial.FightRecord.Attack;
import com.cybersicilian.exile_core.trial.FightRecord.Cause;
import com.cybersicilian.exile_core.trial.FightRecord.Fighter;
import com.cybersicilian.exile_core.trial.FightRecord.Span;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;

/**
 * Writes a finished {@link FightRecord}: one JSON file per fight under {@code exile-trials/fights/} (the summary first,
 * then the players with their loadouts, every event and the once-a-second samples), one line per fight in
 * {@code index.jsonl}, and the chat line each fighter gets. The file explains its own fields ("about"), so it can be
 * handed to an assistant as it is.
 */
final class FightReport {
    static final String SCHEMA = "exile.fight/1";
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneId.systemDefault());
    private static final String ABOUT = "Exilecraft boss-fight telemetry for balancing (docs/bosses/trials.md). Times are "
            + "seconds from the record's start; combat_s runs from the first blow traded. Health is the pack's body "
            + "health (First Aid parts summed, half-hearts). 'raw' is a hit as it came in (before armour, shields and "
            + "invulnerability frames); 'taken' is the health it really took; a hit that took nothing is 'absorbed'. "
            + "'vital' is the worse of head and torso as a share of their max (0 is death). 'attack' names the code "
            + "that wound a blow up (Class.method); a hit with no named blow is put down to what dealt it "
            + "(entity/damage_type, 'env' for none). An attack instance is one wind-up (several blows started on one "
            + "tick count once); hit_rate is instances that hurt anyone over instances that landed. An averted death is "
            + "a hit that would have killed an immortal tester: they were set back on their feet whole, effects cleared. "
            + "samples rows are [t, player, hp, vital, distance_to_boss, boss_hp_share, phase].";

    private FightReport() {}

    static Path dir(MinecraftServer server) {
        return server.getServerDirectory().resolve("exile-trials").toAbsolutePath().normalize();
    }

    static Path write(FightRecord r, String outcome, MinecraftServer server) {
        long end = r.now();
        JsonObject summary = summary(r, outcome, end);
        Path dir = dir(server).resolve("fights");
        String boss = r.opening.get("type").getAsString().replace(':', '_');
        Path file = dir.resolve(STAMP.format(r.started) + "-" + boss + ".json");
        JsonObject root = new JsonObject();
        root.addProperty("schema", SCHEMA);
        root.addProperty("about", ABOUT);
        root.addProperty("started", r.started.toString());
        root.add("summary", summary);
        JsonObject bossBlock = new JsonObject();
        bossBlock.add("at_start", r.opening);
        bossBlock.add("at_end", FightLog.describeBoss(r.boss));
        root.add("boss", bossBlock);
        root.add("players", players(r));
        root.add("events", r.events);
        JsonObject samples = new JsonObject();
        JsonArray fields = new JsonArray();
        for (String f : new String[] {"t", "player", "hp", "vital", "dist", "boss_hp", "phase"}) fields.add(f);
        samples.add("fields", fields);
        samples.add("rows", r.samples);
        root.add("samples", samples);
        try {
            Files.createDirectories(dir);
            Files.writeString(file, GSON.toJson(root), StandardCharsets.UTF_8);
            JsonObject line = summary.deepCopy();
            line.addProperty("file", file.getFileName().toString());
            line.addProperty("started", r.started.toString());
            Files.writeString(dir.resolve("index.jsonl"), GSON.toJson(line) + "\n", StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            ExileCore.LOGGER.error("Trial: could not write the fight log {}", file, e);
        }
        return file;
    }

    static JsonObject summary(FightRecord r, String outcome, long end) {
        JsonObject s = new JsonObject();
        double duration = (end - r.start) / 20.0;
        double combat = r.firstExchange < 0 ? 0 : (end - r.firstExchange) / 20.0;
        s.addProperty("boss", r.opening.get("type").getAsString());
        s.addProperty("boss_name", r.opening.get("name").getAsString());
        s.add("context", r.opening.get("context"));
        s.addProperty("outcome", outcome);
        s.addProperty("duration_s", r2(duration));
        s.addProperty("combat_s", r2(combat));
        s.addProperty("players", r.fighters.size());
        s.addProperty("boss_max_health", r2(r.boss.getMaxHealth()));
        s.addProperty("boss_health_left", r2(Math.max(0, r.boss.getHealth()) / Math.max(1, r.boss.getMaxHealth())));
        s.addProperty("damage_to_boss", r2(r.dealtBoss));
        s.addProperty("boss_dps", r2(combat > 0 ? r.dealtBoss / combat : 0));
        s.addProperty("boss_healed", r2(r.bossHealed));
        s.addProperty("damage_to_adds", r2(r.dealtOther));
        double taken = 0, closest = 1, biggest = 0;
        int hits = 0, absorbed = 0, averted = 0, deaths = 0, low = 0;
        String biggestCause = "";
        for (Fighter f : r.fighters.values()) {
            taken += f.taken;
            hits += f.hits;
            absorbed += f.absorbed;
            averted += f.averted;
            deaths += f.deaths;
            low += f.lowTicks;
            closest = Math.min(closest, f.minVital);
            if (f.biggest > biggest) {
                biggest = f.biggest;
                biggestCause = f.biggestCause;
            }
        }
        s.addProperty("damage_taken", r2(taken));
        s.addProperty("hits_taken", hits);
        s.addProperty("hits_absorbed", absorbed);
        s.addProperty("deaths_averted", averted);
        s.addProperty("deaths", deaths);
        s.addProperty("falls_per_10_min", r2(combat > 0 ? (averted + deaths) * 600.0 / combat : 0));
        s.addProperty("closest_call_vital", r2(closest));
        s.addProperty("time_low_s", r2(low / 20.0));
        JsonObject big = new JsonObject();
        big.addProperty("taken", r2(biggest));
        big.addProperty("cause", biggestCause);
        s.add("biggest_hit", big);
        s.add("attacks", attacks(r));
        s.add("causes", causes(r, taken));
        s.add("phases", phases(r, end));
        JsonObject notes = new JsonObject();
        r.notes.forEach(notes::addProperty);
        s.add("notes", notes);
        return s;
    }

    private static JsonArray attacks(FightRecord r) {
        JsonArray out = new JsonArray();
        r.attacks.entrySet().stream().sorted(Comparator.comparingDouble((Map.Entry<String, Attack> e) -> -e.getValue().damage))
                .forEach(e -> {
                    Attack a = e.getValue();
                    JsonObject o = new JsonObject();
                    o.addProperty("attack", e.getKey());
                    o.addProperty("started", a.started);
                    o.addProperty("landed", a.landed);
                    o.addProperty("hit", a.hit);
                    o.addProperty("hit_rate", r2(a.landed > 0 ? (double) a.hit / a.landed : 0));
                    o.addProperty("player_hits", a.playerHits);
                    o.addProperty("damage", r2(a.damage));
                    o.addProperty("damage_per_hit", r2(a.playerHits > 0 ? a.damage / a.playerHits : 0));
                    o.addProperty("lethal", a.lethal);
                    o.addProperty("tell_s", r2(a.started > 0 ? a.tellTicks / 20.0 / a.started : 0));
                    o.addProperty("blows", a.blows);
                    out.add(o);
                });
        return out;
    }

    private static JsonArray causes(FightRecord r, double total) {
        JsonArray out = new JsonArray();
        r.causes.entrySet().stream().sorted(Comparator.comparingDouble((Map.Entry<String, Cause> e) -> -e.getValue().damage))
                .forEach(e -> {
                    Cause c = e.getValue();
                    JsonObject o = new JsonObject();
                    o.addProperty("cause", e.getKey());
                    o.addProperty("hits", c.hits);
                    o.addProperty("damage", r2(c.damage));
                    o.addProperty("share", r2(total > 0 ? c.damage / total : 0));
                    o.addProperty("lethal", c.lethal);
                    out.add(o);
                });
        return out;
    }

    private static JsonArray phases(FightRecord r, long end) {
        JsonArray out = new JsonArray();
        for (int i = 0; i < r.phases.size(); i++) {
            Span p = r.phases.get(i);
            long to = i + 1 < r.phases.size() ? r.phases.get(i + 1).from : end;
            double seconds = (to - p.from) / 20.0;
            JsonObject o = new JsonObject();
            o.addProperty("phase", p.phase);
            o.addProperty("from_s", r2((p.from - r.start) / 20.0));
            o.addProperty("duration_s", r2(seconds));
            o.addProperty("dealt", r2(p.dealt));
            o.addProperty("taken", r2(p.taken));
            o.addProperty("falls", p.averted);
            o.addProperty("boss_dps", r2(seconds > 0 ? p.dealt / seconds : 0));
            out.add(o);
        }
        return out;
    }

    private static JsonArray players(FightRecord r) {
        JsonArray out = new JsonArray();
        for (Fighter f : r.fighters.values()) {
            JsonObject o = new JsonObject();
            o.addProperty("name", f.name);
            o.addProperty("uuid", f.id.toString());
            o.addProperty("immortal", f.immortal);
            JsonObject stats = new JsonObject();
            stats.addProperty("dealt", r2(f.dealt));
            stats.addProperty("taken", r2(f.taken));
            stats.addProperty("hits", f.hits);
            stats.addProperty("absorbed", f.absorbed);
            stats.addProperty("deaths_averted", f.averted);
            stats.addProperty("deaths", f.deaths);
            stats.addProperty("closest_call_vital", r2(f.minVital));
            stats.addProperty("time_low_s", r2(f.lowTicks / 20.0));
            stats.addProperty("biggest_hit", r2(f.biggest));
            stats.addProperty("biggest_cause", f.biggestCause);
            JsonObject lethal = new JsonObject();
            f.lethalBy.forEach(lethal::addProperty);
            stats.add("falls_by_cause", lethal);
            JsonObject parts = new JsonObject();
            for (BodyPart part : BodyPart.values()) {
                if (f.partsLost[part.ordinal()] > 0) parts.addProperty(part.id(), r2(f.partsLost[part.ordinal()]));
            }
            stats.add("health_lost_by_part", parts);
            o.add("stats", stats);
            o.add("loadout", f.loadout);
            out.add(o);
        }
        return out;
    }

    /** The line a fighter reads when the fight is written: their own numbers, and buttons to copy the summary and path. */
    static Component chat(FightRecord r, Fighter f, String outcome, Path file) {
        long end = r.now();
        double combat = r.firstExchange < 0 ? 0 : (end - r.firstExchange) / 20.0;
        int secs = (int) Math.round((end - r.start) / 20.0);
        List<String> parts = new ArrayList<>();
        parts.add(r.opening.get("name").getAsString() + ": " + outcome.replace('_', ' ') + " after "
                + secs / 60 + ":" + String.format("%02d", secs % 60) + ".");
        parts.add(String.format("You dealt %.0f (%.1f/s) and took %.0f in %d hits.", f.dealt,
                combat > 0 ? f.dealt / combat : 0, f.taken, f.hits));
        if (f.averted + f.deaths > 0) {
            parts.add((f.deaths > 0 ? "Deaths: " + f.deaths + ", averted: " : "Deaths averted: ") + f.averted + " ("
                    + f.lethalBy.entrySet().stream().map(e -> e.getKey() + " x" + e.getValue()).collect(Collectors.joining(", ")) + ").");
        }
        parts.add(String.format("Closest call: %.0f%%.", f.minVital * 100));
        MutableComponent line = Component.literal("[Trial] ").withStyle(ChatFormatting.GOLD)
                .append(Component.literal(String.join(" ", parts)).withStyle(ChatFormatting.WHITE));
        String summary = GSON.toJson(summary(r, outcome, end));
        line.append(" ").append(button("[Copy summary]", summary, "The fight's summary as JSON"));
        line.append(" ").append(button("[Copy path]", file.toString(), file.toString()));
        return line;
    }

    private static Component button(String label, String copy, String hover) {
        return Component.literal(label).withStyle(s -> s.withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, copy))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(hover))));
    }
}
