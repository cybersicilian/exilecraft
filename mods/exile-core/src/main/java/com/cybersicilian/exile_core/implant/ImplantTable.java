package com.cybersicilian.exile_core.implant;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.implant.ImplantKind;
import com.cybersicilian.exile.rules.implant.ImplantSpec;
import com.cybersicilian.exile.rules.implant.ImplantSpec.Modifier;
import com.cybersicilian.exile.rules.implant.ImplantSpec.Op;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;

/**
 * The implant definitions (design bible: Body, movement and implants), from {@code data/<ns>/exile/implants/*.json}:
 * <pre>{ "examplemod:servo": { "kind": "servo", "act": 7, "modifiers": [
 *   { "attribute": "minecraft:generic.attack_damage", "amount": 0.5, "operation": "add_value", "only": ["arm"] } ] } }</pre>
 * The key is the item that installs it. {@code kind} (optic, core, servo) sets which parts take it; {@code parts}
 * (head, torso, arm, leg) names part kinds directly instead. {@code operation} is a name or Minecraft's 0, 1, 2.
 * Core ships none of its own since #2969 (CelesTech owns implants; its own are scaled through {@link CelestechImplants});
 * another mod or adapter ships its implants as files of this shape.
 */
public final class ImplantTable extends SimpleJsonResourceReloadListener {
    public static final ImplantTable INSTANCE = new ImplantTable();

    private final Map<String, ImplantSpec> byItem = new HashMap<>();

    private ImplantTable() { super(new Gson(), "exile/implants"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        byItem.clear();
        files.forEach((file, json) -> {
            for (Map.Entry<String, JsonElement> e : json.getAsJsonObject().entrySet()) {
                if (e.getKey().startsWith("_")) continue; // _comment
                try {
                    byItem.put(e.getKey(), parse(e.getKey(), e.getValue().getAsJsonObject()));
                } catch (RuntimeException ex) {
                    ExileCore.LOGGER.error("Bad implant {} in {}: {}", e.getKey(), file, ex.getMessage());
                }
            }
        });
        ExileCore.LOGGER.info("Exile Core: {} implants", byItem.size());
    }

    static ImplantSpec parse(String item, JsonObject o) {
        Set<BodyPart.Kind> parts = o.has("kind")
                ? ImplantKind.byId(GsonHelper.getAsString(o, "kind")).orElseThrow(() -> new IllegalArgumentException("unknown kind")).parts()
                : partKinds(GsonHelper.getAsJsonArray(o, "parts"));
        List<Modifier> mods = new ArrayList<>();
        if (o.has("modifiers")) {
            for (JsonElement m : GsonHelper.getAsJsonArray(o, "modifiers")) {
                JsonObject mo = m.getAsJsonObject();
                String attribute = GsonHelper.getAsString(mo, "attribute");
                if (!BuiltInRegistries.ATTRIBUTE.containsKey(ResourceLocation.parse(attribute))) {
                    throw new IllegalArgumentException("unknown attribute " + attribute);
                }
                mods.add(new Modifier(attribute, GsonHelper.getAsDouble(mo, "amount"), op(mo.get("operation")),
                        mo.has("only") ? partKinds(GsonHelper.getAsJsonArray(mo, "only")) : Set.of()));
            }
        }
        return new ImplantSpec(item, parts, GsonHelper.getAsInt(o, "act", 0), mods);
    }

    private static Op op(JsonElement e) {
        if (e == null) return Op.ADD_VALUE;
        if (e.getAsJsonPrimitive().isNumber()) return Op.values()[e.getAsInt()];
        return Op.valueOf(e.getAsString().toUpperCase(Locale.ROOT));
    }

    private static Set<BodyPart.Kind> partKinds(JsonArray a) {
        Set<BodyPart.Kind> kinds = EnumSet.noneOf(BodyPart.Kind.class);
        a.forEach(k -> kinds.add(BodyPart.Kind.valueOf(k.getAsString().toUpperCase(Locale.ROOT))));
        return kinds;
    }

    public ImplantSpec spec(String item) { return byItem.get(item); }

    /**
     * Defines (or, with a null spec, forgets) one implant from code: a GameTest's fixture. Data files replace the whole
     * table on the next reload.
     */
    void define(String item, ImplantSpec spec) {
        if (spec == null) byItem.remove(item); else byItem.put(item, spec);
    }

    /** The definition of the implant {@code stack} is, or null when it is not an implant. */
    public ImplantSpec spec(ItemStack stack) {
        return stack.isEmpty() ? null : byItem.get(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }
}
