package com.cybersicilian.exile_core.spellcraft;

import com.cybersicilian.exile.rules.spellcraft.Reactions;
import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile.rules.spellcraft.Stain;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * The stain reaction table (docs/progression/spellcraft.md, Stains and liquids) from
 * {@code data/<ns>/exile/spellcraft/reactions/*.json}, each <pre>{ "rules": [ { "on": "wet", "words": "lightning",
 * "damage": 1.0, "removes": [], "blocked": false, "effects": ["chain", "stun"] } ] }</pre> A rule names either
 * {@code words} (a school) or {@code applied} (a stain put on). Every file's rules join in file-id order, so an addon
 * adds rows with its own file; Exile Core ships {@code exile_core:stains}, which is {@link Reactions#DEFAULT}. With no
 * file loaded the table is {@link Reactions#DEFAULT}.
 */
public final class StainReactions extends SimpleJsonResourceReloadListener {
    public static final StainReactions INSTANCE = new StainReactions();

    private List<Reactions.Rule> table = Reactions.DEFAULT;

    private StainReactions() { super(new Gson(), "exile/spellcraft/reactions"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Reactions.Rule> rules = new ArrayList<>();
        new TreeMap<>(files).forEach((file, json) -> {
            try {
                for (JsonElement r : GsonHelper.getAsJsonArray(json.getAsJsonObject(), "rules")) {
                    rules.add(rule(r.getAsJsonObject()));
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad stain reaction file {}: {}", file, ex.getMessage());
            }
        });
        table = rules.isEmpty() ? Reactions.DEFAULT : List.copyOf(rules);
        ExileCore.LOGGER.info("Exile Core: {} stain reactions", table.size());
    }

    /** The loaded table. */
    public List<Reactions.Rule> table() { return table; }

    /** One rule from its JSON; throws on an unknown stain, school or effect. */
    static Reactions.Rule rule(JsonObject o) {
        Reactions.Hit hit = o.has("words")
                ? new Reactions.Hit.Words(School.byId(GsonHelper.getAsString(o, "words"))
                        .orElseThrow(() -> new IllegalArgumentException("no school " + o.get("words"))))
                : new Reactions.Hit.Applied(stain(GsonHelper.getAsString(o, "applied")));
        return new Reactions.Rule(stain(GsonHelper.getAsString(o, "on")), hit,
                GsonHelper.getAsFloat(o, "damage", 1f),
                names(o, "removes", Stain.class, StainReactions::stain),
                GsonHelper.getAsBoolean(o, "blocked", false),
                names(o, "effects", Reactions.Effect.class, n -> Reactions.Effect.valueOf(n.toUpperCase(Locale.ROOT))));
    }

    private static Stain stain(String name) { return Stain.valueOf(name.toUpperCase(Locale.ROOT)); }

    private static <E extends Enum<E>> EnumSet<E> names(JsonObject o, String key, Class<E> type, Function<String, E> parse) {
        EnumSet<E> out = EnumSet.noneOf(type);
        JsonArray a = GsonHelper.getAsJsonArray(o, key, new JsonArray());
        for (JsonElement e : a) out.add(parse.apply(e.getAsString()));
        return out;
    }
}
