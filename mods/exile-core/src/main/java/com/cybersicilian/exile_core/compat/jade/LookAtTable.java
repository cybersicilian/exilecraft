package com.cybersicilian.exile_core.compat.jade;

import com.cybersicilian.exile.rules.LookAtRules;
import com.cybersicilian.exile.rules.LookAtRules.Line;
import com.cybersicilian.exile.rules.LookAtRules.Need;
import com.cybersicilian.exile.rules.LookAtRules.Show;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;

/**
 * The look-at panel's line table, {@code assets/exile_core/look_at.json} (docs/look-at-panel.md), read once from Exile
 * Core's jar. Both sides read the same file from the classpath, not through resource or data packs, so the server's
 * read bits ({@link LookAtJade}) index the client's table line for line. A broken file leaves every line shown.
 */
public final class LookAtTable {
    static final String PATH = "/assets/" + ExileCore.MODID + "/look_at.json";
    private static volatile LookAtRules rules;

    private LookAtTable() {}

    public static LookAtRules rules() {
        LookAtRules r = rules;
        if (r == null) {
            synchronized (LookAtTable.class) {
                if (rules == null) rules = load();
                r = rules;
            }
        }
        return r;
    }

    private static LookAtRules load() {
        try (InputStream in = LookAtTable.class.getResourceAsStream(PATH)) {
            if (in == null) throw new IllegalStateException("missing");
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            List<Line> lines = new ArrayList<>();
            for (JsonElement e : root.getAsJsonArray("lines")) {
                JsonObject o = e.getAsJsonObject();
                List<Need> needs = new ArrayList<>();
                for (JsonElement n : o.getAsJsonArray("read")) needs.add(Need.parse(n.getAsString()));
                JsonElement icon = o.get("icon");
                lines.add(new Line(o.get("line").getAsString(), Show.SKILL, needs,
                        icon == null || icon.isJsonNull() ? null : icon.getAsString()));
            }
            Need all = root.has("all") ? Need.parse(root.get("all").getAsString()) : null;
            return LookAtRules.of(strings(root.getAsJsonArray("always")), strings(root.getAsJsonArray("creative")), lines, all);
        } catch (Exception ex) {
            ExileCore.LOGGER.error("Look-at table {} unreadable, every panel line shows: {}", PATH, ex.toString());
            return LookAtRules.of(List.of("*"), List.of(), List.of(), null);
        }
    }

    /** Observation's bonus: the fraction off every level a line needs (skills/observation.json). */
    public static final String EASE = "observation.skill_needed_read";

    /**
     * The table lines {@code p} reads, as bits by line index: every one in Creative and Spectator. Jade-free, so the
     * sneak-look slip (cue/Tells, docs/diegetic-tells.md layer 4) reads by the same rules as the panel.
     */
    public static BitSet known(ServerPlayer p) {
        LookAtRules r = rules();
        if (p.isCreative() || p.isSpectator()) return r.everything();
        return r.known(id -> Skill.byId(id).map(s -> ExileSkills.level(p, s)).orElse(0), ExileSkills.bonus(p, EASE));
    }

    /** Logs every skill the table names that no skill file registered (a misspelt need never reads). */
    static void checkSkills() {
        for (String s : rules().skills()) {
            if (Skill.byId(s).isEmpty()) ExileCore.LOGGER.warn("Look-at table names a skill nobody has: {}", s);
        }
    }

    private static List<String> strings(JsonArray a) {
        List<String> out = new ArrayList<>();
        if (a != null) for (JsonElement e : a) out.add(e.getAsString());
        return out;
    }
}
