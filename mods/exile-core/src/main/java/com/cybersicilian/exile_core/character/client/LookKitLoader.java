package com.cybersicilian.exile_core.character.client;

import com.cybersicilian.exile.rules.look.LookKit;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.look.client.LookBaker;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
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
        ExileCore.LOGGER.info("Loaded the look kit: {} skin tones, {} hair styles, {} outfits", kit.tones().size(),
                kit.hair().size(), kit.outfits().size());
    }

    static LookKit parse(JsonObject json) {
        return new LookKit(
                list(json, "tones", o -> new LookKit.Tone(str(o, "id"), str(o, "name"), colour(o), strings(o, "species"),
                        strings(o, "eyes"), str(o, "body"))),
                list(json, "eyes", o -> new LookKit.Swatch(str(o, "id"), str(o, "name"), colour(o))),
                list(json, "hair", LookKitLoader::part),
                list(json, "hair_colours", o -> new LookKit.Swatch(str(o, "id"), str(o, "name"), colour(o))),
                list(json, "outfits", LookKitLoader::part));
    }

    private static LookKit.Part part(JsonObject o) {
        String texture = str(o, "texture");
        return new LookKit.Part(str(o, "id"), str(o, "name"), texture, o.has("slim") ? str(o, "slim") : texture);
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

    /** {@code swatch} on a tone, {@code colour} on a swatch: {@code #rrggbb}. */
    private static int colour(JsonObject o) {
        String hex = o.has("colour") ? str(o, "colour") : str(o, "swatch");
        return hex.isEmpty() ? 0x808080 : Integer.parseInt(hex.replace("#", ""), 16);
    }
}
