package com.cybersicilian.exile_core.client.keys;

import com.cybersicilian.exile.rules.keys.IdPattern;
import com.cybersicilian.exile.rules.keys.KeyCondition;
import com.cybersicilian.exile.rules.keys.KeyRules;
import com.cybersicilian.exile.rules.keys.KeyWorld.Hand;
import com.cybersicilian.exile.rules.keys.KeyWorld.Slot;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * Reads the key rules from client resources, {@code assets/<namespace>/exile_keys/*.json}, so a resource pack can add
 * or override them and F3+T reloads them. Files are read in id order; their rules are concatenated.
 *
 * <pre>{@code
 * {"rules": [
 *   {"bindings": ["mod.chiselsandbits.keys.key.modded-tool.open"], "priority": 4,
 *    "when": {"holding": ["chiselsandbits:*"]}, "why": "R is the spell wheel unless a chisel is in hand"}
 * ]}
 * }</pre>
 *
 * A {@code when} object's fields are all required together: {@code holding} (ids, globs or #tags, with optional
 * {@code hand}: main, off, either), {@code wearing} (with optional {@code slot}: head, chest, legs, feet, any),
 * {@code riding} (ids, or true for any vehicle), {@code airborne}, {@code falling}, {@code screen} (true or false),
 * {@code held} (another binding's name), and {@code all}, {@code any}, {@code not} to combine. No {@code when} means
 * always.
 */
final class KeyRuleLoader extends SimpleJsonResourceReloadListener {
    KeyRuleLoader() {
        super(new com.google.gson.Gson(), "exile_keys");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<KeyRules.Rule> rules = new ArrayList<>();
        for (Map.Entry<ResourceLocation, JsonElement> e : new TreeMap<>(files).entrySet()) {
            try {
                for (JsonElement r : e.getValue().getAsJsonObject().getAsJsonArray("rules")) rules.add(rule(r.getAsJsonObject()));
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Key rules {} skipped: {}", e.getKey(), ex.getMessage());
            }
        }
        KeyContexts.apply(new KeyRules(rules));
    }

    static KeyRules.Rule rule(JsonObject o) {
        List<String> bindings = strings(o.get("bindings"));
        KeyCondition when = o.has("when") ? condition(o.getAsJsonObject("when")) : KeyCondition.ALWAYS;
        int priority = o.has("priority") ? o.get("priority").getAsInt() : 1;
        return new KeyRules.Rule(bindings, when, priority, o.has("why") ? o.get("why").getAsString() : "");
    }

    static KeyCondition condition(JsonObject o) {
        List<KeyCondition> all = new ArrayList<>();
        for (Map.Entry<String, JsonElement> f : o.entrySet()) {
            JsonElement v = f.getValue();
            switch (f.getKey()) {
                case "holding" -> all.add(new KeyCondition.Holding(
                        o.has("hand") ? Hand.valueOf(upper(o.get("hand"))) : Hand.EITHER, IdPattern.of(strings(v))));
                case "wearing" -> all.add(new KeyCondition.Wearing(
                        o.has("slot") ? Slot.valueOf(upper(o.get("slot"))) : Slot.ANY, IdPattern.of(strings(v))));
                case "riding" -> all.add(flag(v, new KeyCondition.Riding(
                        v.isJsonPrimitive() && v.getAsJsonPrimitive().isBoolean() ? IdPattern.ANY : IdPattern.of(strings(v)))));
                case "airborne" -> all.add(flag(v, new KeyCondition.Airborne()));
                case "falling" -> all.add(flag(v, new KeyCondition.Falling()));
                case "screen" -> all.add(flag(v, new KeyCondition.InScreen()));
                case "held" -> all.add(new KeyCondition.Held(v.getAsString()));
                case "not" -> all.add(new KeyCondition.Not(condition(v.getAsJsonObject())));
                case "all" -> all.add(new KeyCondition.All(conditions(v.getAsJsonArray())));
                case "any" -> all.add(new KeyCondition.Any(conditions(v.getAsJsonArray())));
                case "hand", "slot" -> {}
                default -> throw new JsonParseException("unknown condition '" + f.getKey() + "'");
            }
        }
        return all.size() == 1 ? all.getFirst() : new KeyCondition.All(all);
    }

    private static List<KeyCondition> conditions(JsonArray a) {
        List<KeyCondition> out = new ArrayList<>();
        for (JsonElement e : a) out.add(condition(e.getAsJsonObject()));
        return out;
    }

    /** {@code "airborne": false} is the negation; a list or {@code true} is the condition itself. */
    private static KeyCondition flag(JsonElement v, KeyCondition c) {
        return v.isJsonPrimitive() && v.getAsJsonPrimitive().isBoolean() && !v.getAsBoolean() ? new KeyCondition.Not(c) : c;
    }

    private static List<String> strings(JsonElement v) {
        List<String> out = new ArrayList<>();
        if (v.isJsonArray()) for (JsonElement e : v.getAsJsonArray()) out.add(e.getAsString());
        else out.add(v.getAsString());
        return out;
    }

    private static String upper(JsonElement v) {
        return v.getAsString().toUpperCase(Locale.ROOT);
    }
}
