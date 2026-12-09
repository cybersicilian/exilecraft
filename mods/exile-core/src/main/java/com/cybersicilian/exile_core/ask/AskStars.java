package com.cybersicilian.exile_core.ask;

import com.cybersicilian.exile.rules.ask.Ask;
import com.cybersicilian.exile.rules.ask.Stars;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * The stars asks are rated in and the reward ladder they pick ({@link Stars}), as data:
 * {@code data/exile_core/exile/stars.json}. Read again after a reload; a file that doesn't parse leaves
 * {@link Stars.Table#DEFAULT} in force and is logged.
 */
public final class AskStars {
    static final ResourceLocation FILE = ResourceLocation.fromNamespaceAndPath("exile_core", "exile/stars.json");

    private static volatile ResourceManager readFrom;
    private static volatile Stars.Table table = Stars.Table.DEFAULT;

    private AskStars() {
    }

    public static Stars.Table table(MinecraftServer server) {
        ResourceManager rm = server.getResourceManager();
        if (rm != readFrom) {
            Stars.Table out = Stars.Table.DEFAULT;
            for (Resource res : rm.getResourceStack(FILE)) {
                try (Reader r = res.openAsReader()) {
                    out = parse(JsonParser.parseReader(r).getAsJsonObject());
                } catch (Exception ex) {
                    com.mojang.logging.LogUtils.getLogger().warn("Ask stars {} skipped: {}", FILE, ex.getMessage());
                }
            }
            table = out;
            readFrom = rm;
        }
        return table;
    }

    static Stars.Table parse(JsonObject j) {
        Stars.Scale d = Stars.Scale.DEFAULT;
        Map<Ask.Kind, Integer> verbs = new EnumMap<>(Ask.Kind.class);
        verbs.putAll(d.verbs());
        if (j.has("verbs")) {
            for (Map.Entry<String, JsonElement> e : j.getAsJsonObject("verbs").entrySet()) {
                verbs.put(Ask.Kind.valueOf(e.getKey().toUpperCase(Locale.ROOT)), e.getValue().getAsInt());
            }
        }
        List<Double> travel = j.has("travel") ? new ArrayList<>() : d.travel();
        if (j.has("travel")) for (JsonElement e : j.getAsJsonArray("travel")) travel.add(e.getAsDouble());
        List<Long> worth = j.has("worth") ? new ArrayList<>() : d.worth();
        if (j.has("worth")) for (JsonElement e : j.getAsJsonArray("worth")) worth.add(e.getAsLong());
        int rush = j.has("rush_days") ? j.get("rush_days").getAsInt() : d.rushDays();
        Stars.Scale scale = new Stars.Scale(verbs, travel, worth, rush);
        if (!j.has("ladder")) return new Stars.Table(scale, Stars.Table.DEFAULT.ladder());
        JsonArray steps = j.getAsJsonArray("ladder");
        List<Stars.Step> ladder = new ArrayList<>();
        for (int i = 0; i < steps.size(); i++) {
            JsonObject s = steps.get(i).getAsJsonObject();
            ladder.add(new Stars.Step(i + 1, num(s, "pay", 1), num(s, "regard", 1), num(s, "gift", 0),
                    (int) num(s, "town_regard", 0)));
        }
        return new Stars.Table(scale, ladder);
    }

    private static double num(JsonObject j, String key, double fallback) {
        return j.has(key) ? j.get(key).getAsDouble() : fallback;
    }
}
