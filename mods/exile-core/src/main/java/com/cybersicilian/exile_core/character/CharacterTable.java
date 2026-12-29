package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.character.TraitRules;
import com.cybersicilian.exile.rules.Background;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile.rules.character.Creation;
import com.cybersicilian.exile.rules.character.DialogueTags;
import com.cybersicilian.exile.rules.character.Effects;
import com.cybersicilian.exile.rules.character.Flaw;
import com.cybersicilian.exile.rules.character.Garment;
import com.cybersicilian.exile.rules.character.Origin;
import com.cybersicilian.exile.rules.character.Species;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.skills.SkillTable;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * The character tables (docs/characters.md), from {@code data/<ns>/exile/characters/}: {@code species.json}
 * ({@code {"species": [...]}}), {@code flaws.json} ({@code {"flaws": [...]}}, a flaw's {@code spares} the species that
 * can't take it) and {@code feats.json}
 * ({@code {"feats": {"<feat id>": <effects>}}}, the levers of feats from the feats table) and {@code clothes.json}
 * ({@code {"clothes": {"<background>": {"<vanity place>": {"item", "colour", "design", "second", "cut"}}}}}, what the
 * sheet starts each background's character in) and {@code dialogue_tags.json} ({@code {"tags": [{"id", "name", "species": [...], "group",
 * "background", "boon", "flaw"}]}}, {@link DialogueTags}) and {@code trait_groups.json} ({@code {"trait_groups": [{"id",
 * "boons": [...], "flaws": [...]}]}}, how the creation sheet sorts boons and flaws). Exile Core's files load
 * first; a data pack's entries join ours or replace them by id. Effects are written as:
 * <pre>{"attributes": [{"attribute": "minecraft:generic.scale", "amount": -0.5, "operation": "add_multiplied_total"}],
 *  "sickness": {"lung_sickness": 2}, "damage": {"#minecraft:is_fire": 1.5, "minecraft:cactus": 0},
 *  "verbs": ["sinks"], "trait_points": 1}</pre>
 */
public final class CharacterTable extends SimpleJsonResourceReloadListener {
    public static final CharacterTable INSTANCE = new CharacterTable();

    private volatile Map<String, Species> species = Map.of();
    private volatile Map<String, Flaw> flaws = Map.of();
    private volatile Map<String, Effects> feats = Map.of();
    private volatile Map<String, Map<String, Garment>> clothes = Map.of();
    private volatile DialogueTags dialogueTags = DialogueTags.NONE;
    /** The origins (the sheet's Background page) as loaded, in the table's order; their skills are resolved when asked. */
    private volatile Map<String, JsonObject> origins = Map.of();
    private volatile Map<String, FlawTrigger> triggers = Map.of();
    static FlawTrigger trigger(String verb) { return INSTANCE.triggers.get(verb); }

    private volatile TraitRules traits = TraitRules.STANDARD;
    private volatile Map<String, String> legacyFlaws = Map.of();
    private volatile Map<String, String> traitGroups = Map.of();

    private CharacterTable() { super(new Gson(), "exile/characters"); }

    public static Map<String, Species> species() { return INSTANCE.species; }

    public static Map<String, Flaw> flaws() { return INSTANCE.flaws; }

    /** The levers of a feat from the feats table; {@link Effects#NONE} when it has none here (its code is its own). */
    public static Effects feat(String id) { return INSTANCE.feats.getOrDefault(id, Effects.NONE); }

    /** What a background's people wear in their vanity places, by place. */
    public static Map<String, Garment> clothes(String background) { return INSTANCE.clothes.getOrDefault(background, Map.of()); }

    /**
     * The origins (docs/characters.md § Backgrounds: the sheet's Background page, the life before the pod), in the
     * table's order; one naming a skill no table has is left out.
     */
    public static Map<String, Origin> origins() {
        Map<String, Origin> out = new LinkedHashMap<>();
        INSTANCE.origins.forEach((id, o) -> {
            List<Skill> head = new ArrayList<>();
            for (String s : strings(o, "head_start")) Skill.byId(s).ifPresent(head::add);
            if (head.size() == Background.HEAD_STARTS) out.put(id, new Origin(id, str(o, "name"), str(o, "text"), head, str(o, "keepsake_text")));
            else ExileCore.LOGGER.warn("Origin {} names a skill no table has", id);
        });
        return java.util.Collections.unmodifiableMap(out);
    }

    /** What an origin hands over, as item stacks still in JSON (kit.StarterKits). */
    public static List<JsonElement> keepsake(String origin) {
        JsonObject o = INSTANCE.origins.get(origin);
        return o == null || !o.has("keepsake") ? List.of() : List.copyOf(o.getAsJsonArray("keepsake").asList());
    }

    /** The dialogue tags a character can carry (docs/characters.md § Dialogue tags). */
    public static DialogueTags dialogueTags() { return INSTANCE.dialogueTags; }

    /** The group the creation sheet shows a boon or flaw under; "" when it is in none. */
    public static String traitGroup(String id) { return INSTANCE.traitGroups.getOrDefault(id, ""); }

    /** Where a boon or flaw stands in the sheet's order of groups and traits; past every grouped one when it is in none. */
    public static int traitOrder(String id) {
        int i = 0;
        for (String key : INSTANCE.traitGroups.keySet()) {
            if (key.equals(id)) return i;
            i++;
        }
        return i;
    }

    /** The first species in the table: what a sheet starts on, and what characters from before species are. */
    public static String defaultSpecies() {
        return species().keySet().stream().findFirst().orElse("human");
    }

    public static TraitRules traits() { return INSTANCE.traits; }

    /** Older characters have no stored class flaw. Preserve the original price, including after a buyoff. */
    static String legacyFlaw(Background b) { return INSTANCE.legacyFlaws.getOrDefault(b.id(), b.flaw()); }

    public static String classFlaw(Background b, String species) {
        return traits().classFlaw(b.flaw(), id -> flaws().containsKey(id) && flaws().get(id).spares().contains(species));
    }

    public static String flawText(Background b, String species) {
        Flaw f = flaws().get(classFlaw(b, species));
        return f == null ? b.flawText() : f.name() + ". " + f.text();
    }

    /** Everything creation chooses from, as loaded now. */
    public static Creation.Catalog catalog() {
        return new Creation.Catalog(species(), SkillTable.backgrounds(), SkillTable.feats().keySet(), flaws(), origins(), traits());
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<String, Species> sp = new LinkedHashMap<>();
        Map<String, Flaw> fl = new LinkedHashMap<>();
        Map<String, Effects> ft = new HashMap<>();
        Map<String, Map<String, Garment>> cl = new HashMap<>();
        Map<String, DialogueTags.Tag> tg = new LinkedHashMap<>();
        var exclusions = new HashMap<String, java.util.Set<String>>();
        var triggers = new HashMap<String, FlawTrigger>();
        Map<String, Integer> prices = new HashMap<>();
        Map<String, String> substitutes = new HashMap<>(), legacy = new HashMap<>();
        Map<String, String> gr = new LinkedHashMap<>();
        Map<String, JsonObject> or = new LinkedHashMap<>();
        files.entrySet().stream()
                .sorted(Comparator.comparing((Map.Entry<ResourceLocation, JsonElement> e) -> !e.getKey().getNamespace().equals(ExileCore.MODID))
                        .thenComparing(e -> e.getKey().toString()))
                .forEach(e -> {
                    try {
                        JsonObject root = e.getValue().getAsJsonObject();
                        if (root.has("species")) for (JsonElement j : root.getAsJsonArray("species")) {
                            Species s = species(j.getAsJsonObject());
                            sp.put(s.id(), s);
                        }
                        if (root.has("flaws")) for (JsonElement j : root.getAsJsonArray("flaws")) {
                            JsonObject o = j.getAsJsonObject();
                            Flaw f = new Flaw(str(o, "id"), str(o, "name"), str(o, "text"), effects(o.getAsJsonObject("effects")),
                                    new LinkedHashSet<>(strings(o, "spares")), str(o, "family"));
                            if (o.has("trigger")) {
                                var rule = FlawTrigger.read(o.getAsJsonObject("trigger"));
                                if (!f.effects().verbs().equals(java.util.Set.of(f.id())))
                                    throw new IllegalArgumentException("Trigger requires its own verb: " + f.id());
                                triggers.put(f.id(), rule);
                            } else triggers.remove(f.id());
                            fl.put(f.id(), f);
                        }
                        if (root.has("feats")) root.getAsJsonObject("feats").entrySet()
                                .forEach(f -> ft.put(f.getKey(), effects(f.getValue().getAsJsonObject())));
                        if (root.has("clothes")) root.getAsJsonObject("clothes").entrySet()
                                .forEach(b -> cl.put(b.getKey(), garments(b.getValue().getAsJsonObject())));
                        if (root.has("trait_points")) root.getAsJsonObject("trait_points").entrySet()
                                .forEach(v -> prices.put(v.getKey(), v.getValue().getAsBigDecimal().intValueExact()));
                        if (root.has("exclusions")) {
                            var pairs = root.getAsJsonObject("exclusions");
                            for (String id : pairs.keySet()) exclusions.put(id, new LinkedHashSet<>(strings(pairs, id)));
                        }
                        if (root.has("class_substitutes")) root.getAsJsonObject("class_substitutes").entrySet()
                                .forEach(v -> substitutes.put(v.getKey(), v.getValue().getAsString()));
                        if (root.has("legacy_class_flaws")) root.getAsJsonObject("legacy_class_flaws").entrySet()
                                .forEach(v -> legacy.put(v.getKey(), v.getValue().getAsString()));
                        if (root.has("trait_groups")) for (JsonElement j : root.getAsJsonArray("trait_groups")) {
                            JsonObject o = j.getAsJsonObject();
                            for (String kind : List.of("boons", "flaws")) for (String id : strings(o, kind)) gr.put(id, str(o, "id"));
                        }
                        if (root.has("origins")) for (JsonElement j : root.getAsJsonArray("origins")) {
                            JsonObject o = j.getAsJsonObject();
                            or.put(str(o, "id"), o);
                        }
                        if (root.has("tags")) for (JsonElement j : root.getAsJsonArray("tags")) {
                            DialogueTags.Tag t = tag(j.getAsJsonObject());
                            tg.put(t.id(), t);
                        }
                    } catch (RuntimeException ex) {
                        ExileCore.LOGGER.error("Bad character table {}: {}", e.getKey(), ex.getMessage());
                    }
                });
        this.triggers = Map.copyOf(triggers);
        traits = new TraitRules(prices, substitutes, exclusions);
        legacyFlaws = Map.copyOf(legacy);
        species = java.util.Collections.unmodifiableMap(sp);
        flaws = java.util.Collections.unmodifiableMap(fl);
        feats = Map.copyOf(ft);
        clothes = Map.copyOf(cl);
        dialogueTags = new DialogueTags(List.copyOf(tg.values()));
        traitGroups = java.util.Collections.unmodifiableMap(gr);
        origins = java.util.Collections.unmodifiableMap(or);
        ExileCore.LOGGER.info("Exile Core: {} species, {} flaws, {} feats with levers, {} dialogue tags, {} origins", sp.size(),
                fl.size(), ft.size(), tg.size(), or.size());
    }

    private static Species species(JsonObject o) {
        Map<String, Integer> regard = new java.util.LinkedHashMap<>();
        if (o.has("regard")) o.getAsJsonObject("regard").entrySet().forEach(e -> regard.put(e.getKey(), e.getValue().getAsInt()));
        return new Species(str(o, "id"), str(o, "name"), str(o, "text"), str(o, "verb"), str(o, "verb_text"),
                str(o, "price"), str(o, "price_text"), str(o, "culture"), effects(o.getAsJsonObject("effects")),
                str(o, "kin"), regard, strings(o, "recommended"));
    }

    /** A dialogue tag: its id and name, and under each source's id the picks that give it. */
    private static DialogueTags.Tag tag(JsonObject o) {
        Map<DialogueTags.Source, Set<String>> from = new EnumMap<>(DialogueTags.Source.class);
        for (DialogueTags.Source s : DialogueTags.Source.values()) from.put(s, new LinkedHashSet<>(strings(o, s.id())));
        return new DialogueTags.Tag(str(o, "id"), str(o, "name"), from);
    }

    private static Map<String, Garment> garments(JsonObject o) {
        Map<String, Garment> out = new LinkedHashMap<>();
        o.entrySet().forEach(e -> {
            if (!Garment.PLACES.contains(e.getKey())) throw new IllegalArgumentException("no vanity place " + e.getKey());
            JsonObject g = e.getValue().getAsJsonObject();
            out.put(e.getKey(), new Garment(str(g, "item"), str(g, "colour"), str(g, "design"), str(g, "second"), str(g, "cut")));
        });
        return Map.copyOf(out);
    }

    /** Reads a lever set; null or empty is {@link Effects#NONE}. */
    static Effects effects(JsonObject o) {
        if (o == null) return Effects.NONE;
        List<Effects.AttributeMod> attrs = new ArrayList<>();
        if (o.has("attributes")) for (JsonElement j : o.getAsJsonArray("attributes")) {
            JsonObject a = j.getAsJsonObject();
            attrs.add(new Effects.AttributeMod(str(a, "attribute"), a.get("amount").getAsDouble(),
                    Effects.Operation.valueOf(str(a, "operation").toUpperCase(Locale.ROOT))));
        }
        Map<Sickness, Double> sick = new EnumMap<>(Sickness.class);
        if (o.has("sickness")) o.getAsJsonObject("sickness").entrySet()
                .forEach(s -> sick.put(Sickness.valueOf(s.getKey().toUpperCase(Locale.ROOT)), s.getValue().getAsDouble()));
        List<Effects.DamageScale> dmg = new ArrayList<>();
        if (o.has("damage")) o.getAsJsonObject("damage").entrySet()
                .forEach(d -> dmg.add(new Effects.DamageScale(d.getKey(), d.getValue().getAsDouble())));
        Set<String> verbs = new LinkedHashSet<>();
        if (o.has("verbs")) o.getAsJsonArray("verbs").forEach(v -> verbs.add(v.getAsString()));
        int points = o.has("trait_points") ? o.get("trait_points").getAsInt() : 0;
        return new Effects(attrs, sick, dmg, verbs, points);
    }

    private static List<String> strings(JsonObject o, String key) {
        List<String> out = new ArrayList<>();
        if (o.has(key)) o.getAsJsonArray(key).forEach(j -> out.add(j.getAsString()));
        return out;
    }

    private static String str(JsonObject o, String key) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : "";
    }
}
