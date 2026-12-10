package com.cybersicilian.exile_core.character.client;

import com.cybersicilian.exile.rules.look.Build;
import com.cybersicilian.exile.rules.look.Form;
import com.cybersicilian.exile.rules.look.LookKit;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.look.client.LookBaker;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * Reads and merges every {@code assets/<ns>/exile_appearance/*.json}: the look kit sleepers' built looks are made from
 * (docs/characters.md, The Look page). Written by tools/skins/build.py; F3+T reloads it.
 */
public final class LookKitLoader extends SimplePreparableReloadListener<LookKit> {
    static final LookKitLoader INSTANCE = new LookKitLoader();
    private static volatile LookKit current = LookKit.EMPTY;

    private LookKitLoader() {}

    public static LookKit current() { return current; }

    @Override
    protected LookKit prepare(ResourceManager manager, ProfilerFiller profiler) {
        LookKit merged = LookKit.EMPTY;
        for (var entry : manager.listResources("exile_appearance", rl -> rl.getPath().endsWith(".json")).entrySet()) {
            try (Reader reader = entry.getValue().openAsReader()) {
                merged = merged.merge(parse(JsonParser.parseReader(reader).getAsJsonObject()));
            } catch (Exception e) {
                ExileCore.LOGGER.error("Look kit {} is invalid: {}", entry.getKey(), e.toString());
            }
        }
        return merged;
    }

    @Override
    protected void apply(LookKit kit, ResourceManager manager, ProfilerFiller profiler) {
        current = kit;
        LookBaker.clear();
        SleeperSkins.clear();
        ExileCore.LOGGER.info("Loaded the look kit: {} skin tones, {} slots, {} parts", kit.tones().size(),
                kit.slots().size(), kit.parts().size());
    }

    static LookKit parse(JsonObject json) {
        Map<String, List<LookKit.Swatch>> palettes = new LinkedHashMap<>();
        if (json.has("palettes")) json.getAsJsonObject("palettes").keySet().forEach(id -> palettes.put(id,
                list(json.getAsJsonObject("palettes"), id, o -> new LookKit.Swatch(str(o, "id"), str(o, "name"),
                        colour(o, "colour"), colour(o, "tint"), flag(o, "common")))));
        return new LookKit(
                list(json, "tones", o -> new LookKit.Tone(str(o, "id"), str(o, "name"), colour(o, "swatch"),
                        colour(o, "light"), strings(o, "species"), strings(o, "eyes"), str(o, "body"))),
                palettes,
                list(json, "slots", o -> new LookKit.Slot(str(o, "id"), str(o, "name"), str(o, "palette"), str(o, "follows"),
                        flag(o, "required"), o.get("slender").getAsInt(), o.get("broad").getAsInt(), o.get("z").getAsInt(),
                        str(o, "view"), o.has("firm") ? o.get("firm").getAsInt() : 0)),
                list(json, "parts", o -> new LookKit.Part(str(o, "id"), str(o, "name"), str(o, "slot"), strings(o, "species"),
                        list(o, "layers", LookKitLoader::layer), o.has("shape") ? shape(o.getAsJsonObject("shape")) : null,
                        o.has("build") ? build(o.getAsJsonObject("build")) : null)),
                str(json, "iris"), list(json, "forms", LookKitLoader::form));
    }

    private static Form form(JsonObject o) {
        Map<String, String> features = new LinkedHashMap<>();
        if (o.has("features")) o.getAsJsonObject("features").entrySet().forEach(e -> features.put(e.getKey(), e.getValue().getAsString()));
        return new Form(str(o, "species"), build(o.getAsJsonObject("build")), features, strings(o, "bare"),
                o.has("glow") ? colour(o, "glow") : 0, str(o, "trail"), str(o, "grows"));
    }

    private static Build build(JsonObject b) {
        return new Build(scale(b, "head"), scale(b, "body"), scale(b, "arms"), scale(b, "legs"));
    }

    private static Build.Scale scale(JsonObject build, String part) {
        var xyz = build.getAsJsonArray(part);
        return new Build.Scale(xyz.get(0).getAsFloat(), xyz.get(1).getAsFloat(), xyz.get(2).getAsFloat());
    }

    private static LookKit.Shape shape(JsonObject o) {
        return new LookKit.Shape(str(o, "id"), list(o, "layers", LookKitLoader::layer));
    }

    private static LookKit.PartLayer layer(JsonObject o) {
        String texture = str(o, "texture");
        return new LookKit.PartLayer(texture, o.has("slim") ? str(o, "slim") : texture,
                LookKit.Tint.valueOf(str(o, "tint").toUpperCase(Locale.ROOT)));
    }

    private static <T> List<T> list(JsonObject json, String key, Function<JsonObject, T> read) {
        List<T> out = new ArrayList<>();
        if (json.has(key)) for (JsonElement el : json.getAsJsonArray(key)) out.add(read.apply(el.getAsJsonObject()));
        return out;
    }

    private static List<String> strings(JsonObject o, String key) {
        List<String> out = new ArrayList<>();
        if (o.has(key)) for (JsonElement el : o.get(key).getAsJsonArray()) out.add(el.getAsString());
        return out;
    }

    private static String str(JsonObject o, String key) { return o.has(key) ? o.get(key).getAsString() : ""; }

    private static boolean flag(JsonObject o, String key) { return o.has(key) && o.get(key).getAsBoolean(); }

    /** A colour, {@code #rrggbb}. */
    private static int colour(JsonObject o, String key) { return Integer.parseInt(str(o, key).substring(1), 16); }
}
