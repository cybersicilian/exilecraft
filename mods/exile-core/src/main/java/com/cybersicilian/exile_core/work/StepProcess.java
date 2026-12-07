package com.cybersicilian.exile_core.work;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * One station process from a step file (docs/crafting-stations.md § The step file, #2155), parsed. It is the Java twin
 * of the rules crate's {@code econ::steps::Process}: {@link #atTier} and {@link #acts} apply tiers and lay out repeats
 * exactly as {@code at_tier} and {@code acts} do there, so a loaded station and the simulation run the same steps.
 * Parsing touches no registry; {@link Stack#ingredient} and {@link Stack#stack} resolve on use.
 */
public record StepProcess(String family, String skill, String station, int tier, Stack product, List<Def> steps,
                          Map<Integer, Delta> tiers) {
    /** The closed list of actions both sides know. */
    public enum Action {
        LOAD, TAKE, STRIKE, POUR, TURN, STIR, FIRE, WAIT, CUT, KNEAD, GRIND, QUENCH, WEAVE, INSCRIBE;

        /** Hand work: paced by the worker's level and mood ({@code StationPace}); the rest run as written. */
        public boolean byHand() {
            return kind() == Kind.STROKE;
        }

        /** The {@link Step} this action becomes: load, take, wait (the station works by itself) or a stroke. */
        public Kind kind() {
            return switch (this) {
                case LOAD -> Kind.LOAD;
                case TAKE -> Kind.TAKE;
                case FIRE, WAIT -> Kind.WAIT;
                default -> Kind.STROKE;
            };
        }

        static Action of(String s) {
            return valueOf(s.toUpperCase(Locale.ROOT));
        }
    }

    /** Which {@link Step} record an action is. */
    public enum Kind { LOAD, TAKE, WAIT, STROKE }

    /** An item or a tag, with a count. */
    public record Stack(Optional<String> item, Optional<String> tag, int count) {
        static Stack of(JsonObject o) {
            return new Stack(Optional.ofNullable(str(o, "item", null)),
                    Optional.ofNullable(str(o, "tag", null)).map(t -> t.replaceFirst("^#", "")),
                    num(o, "count", 1));
        }

        /** What matches it. */
        public Ingredient ingredient() {
            if (tag.isPresent()) return Ingredient.of(TagKey.create(Registries.ITEM, ResourceLocation.parse(tag.get())));
            return item.map(i -> Ingredient.of(BuiltInRegistries.ITEM.get(ResourceLocation.parse(i)))).orElse(Ingredient.EMPTY);
        }

        /** The stack it names (an item, else the tag's first item), with its count. */
        public ItemStack stack() {
            ItemStack[] any = ingredient().getItems();
            return any.length == 0 ? ItemStack.EMPTY : any[0].copyWithCount(count);
        }
    }

    /** One step as the file gives it. */
    public record Def(String id, Action action, String part, int ticks, int repeat, Optional<String> tool,
                      List<Stack> inputs, List<Stack> outputs, Optional<String> after, Optional<JsonObject> cue) {
        Def withTicks(int t) {
            return new Def(id, action, part, t, repeat, tool, inputs, outputs, after, cue);
        }
    }

    /** What a tier changes: steps' ticks, steps dropped, steps added (each after a step id, else first). */
    public record Delta(Map<String, Integer> ticks, List<String> drop, List<Def> add) {}

    /** One act a worker performs: a step with its repeats laid out, inputs on its first act and outputs on its last. */
    public record Act(String id, Action action, String part, int ticks, Optional<String> tool, List<Stack> inputs,
                      List<Stack> outputs, Optional<JsonObject> cue) {}

    public static StepProcess parse(JsonObject o) {
        Map<Integer, Delta> tiers = new HashMap<>();
        if (o.has("tiers")) {
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("tiers").entrySet()) {
                JsonObject d = e.getValue().getAsJsonObject();
                Map<String, Integer> ticks = new HashMap<>();
                if (d.has("ticks")) d.getAsJsonObject("ticks").entrySet().forEach(t -> ticks.put(t.getKey(), t.getValue().getAsInt()));
                List<String> drop = new ArrayList<>();
                array(d, "drop").forEach(x -> drop.add(x.getAsString()));
                tiers.put(Integer.parseInt(e.getKey()), new Delta(ticks, drop, defs(array(d, "add"))));
            }
        }
        return new StepProcess(str(o, "family", ""), str(o, "skill", ""),
                str(o, "station", ""), num(o, "tier", 1),
                Stack.of(required(o, "product").getAsJsonObject()), defs(array(o, "steps")), tiers);
    }

    /** The steps at a station of {@code at}: every tier up to it applied in order (tier 1 is the file's own steps). */
    public List<Def> atTier(int at) {
        List<Def> out = new ArrayList<>(steps);
        tiers.entrySet().stream().filter(e -> e.getKey() <= at).sorted(Map.Entry.comparingByKey()).forEach(e -> {
            Delta d = e.getValue();
            out.removeIf(s -> d.drop().contains(s.id()));
            out.replaceAll(s -> d.ticks().containsKey(s.id()) ? s.withTicks(d.ticks().get(s.id())) : s);
            for (Def a : d.add()) {
                int i = a.after().map(id -> indexOf(out, id)).orElse(-1);
                out.add(i + 1, a);
            }
        });
        return out;
    }

    /** The acts at {@code at}, repeats laid out; when no step makes anything, the last act makes the product. */
    public List<Act> acts(int at) {
        List<Act> out = new ArrayList<>();
        for (Def s : atTier(at)) {
            int n = Math.max(1, s.repeat());
            for (int k = 0; k < n; k++) {
                out.add(new Act(s.id(), s.action(), s.part(), Math.max(1, s.ticks()), s.tool(),
                        k == 0 ? s.inputs() : List.of(), k == n - 1 ? s.outputs() : List.of(), s.cue()));
            }
        }
        if (!out.isEmpty() && out.stream().allMatch(a -> a.outputs().isEmpty())) {
            Act last = out.removeLast();
            out.add(new Act(last.id(), last.action(), last.part(), last.ticks(), last.tool(), last.inputs(),
                    List.of(product), last.cue()));
        }
        return out;
    }

    private static int indexOf(List<Def> steps, String id) {
        for (int i = 0; i < steps.size(); i++) if (steps.get(i).id().equals(id)) return i;
        return -1;
    }

    private static List<Def> defs(JsonArray a) {
        List<Def> out = new ArrayList<>();
        for (JsonElement e : a) {
            JsonObject s = e.getAsJsonObject();
            out.add(new Def(str(s, "id", ""), Action.of(required(s, "action").getAsString()),
                    str(s, "part", ""), num(s, "ticks", 1), num(s, "repeat", 1),
                    s.has("tool") && !s.get("tool").isJsonNull() ? Optional.of(s.get("tool").getAsString()) : Optional.empty(),
                    stacks(array(s, "inputs")), stacks(array(s, "outputs")),
                    Optional.ofNullable(str(s, "after", null)),
                    s.has("cue") && s.get("cue").isJsonObject() ? Optional.of(s.getAsJsonObject("cue")) : Optional.empty()));
        }
        return out;
    }

    private static List<Stack> stacks(JsonArray a) {
        List<Stack> out = new ArrayList<>();
        a.forEach(e -> out.add(Stack.of(e.getAsJsonObject())));
        return out;
    }

    private static JsonArray array(JsonObject o, String key) {
        return o.has(key) && o.get(key).isJsonArray() ? o.getAsJsonArray(key) : new JsonArray();
    }

    // Plain Gson, not Minecraft's GsonHelper, so the rules here run in unit tests without the game on the classpath.
    private static String str(JsonObject o, String key, String fallback) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : fallback;
    }

    private static int num(JsonObject o, String key, int fallback) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsInt() : fallback;
    }

    private static JsonElement required(JsonObject o, String key) {
        if (!o.has(key) || o.get(key).isJsonNull()) throw new IllegalArgumentException("step file: missing \"" + key + "\"");
        return o.get(key);
    }
}
