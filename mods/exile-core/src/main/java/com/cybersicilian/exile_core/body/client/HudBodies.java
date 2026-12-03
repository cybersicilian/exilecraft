package com.cybersicilian.exile_core.body.client;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/** Part-labelled 16 x 27 masks generated from the Ledger's species plans. */
final class HudBodies {
    static final int W = 16, H = 27;
    private static final ResourceLocation TABLE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "hud_bodies.json");
    private static Map<String, String[]> figures = Map.of();
    private static final String[] FALLBACK = {
            "0000011111100000", "0000011111100000", "0000011111100000", "0000011111100000", "0000011111100000", "0000011111100000",
            "0000000000000000", "0333022222204440", "0333022222204440", "0333022222204440", "0333022222204440", "0333022222204440",
            "0333022222204440", "0333022222204440", "0333022222204440", "0333022222204440", "0000000000000000", "0000055566600000",
            "0000055566600000", "0000055566600000", "0000055566600000", "0000055566600000", "0000055566600000", "0000055566600000",
            "0000055566600000", "0000055566600000", "0000055566600000"};

    private HudBodies() {}

    static String[] of(String species) {
        return figures.getOrDefault(species, figures.getOrDefault("human", FALLBACK));
    }

    static void load(ResourceManager rm) {
        Map<String, String[]> read = new HashMap<>();
        rm.getResource(TABLE).ifPresent(res -> {
            try (Reader r = res.openAsReader()) {
                JsonObject root = JsonParser.parseReader(r).getAsJsonObject();
                for (String species : root.keySet()) {
                    JsonArray rows = root.getAsJsonArray(species);
                    if (rows.size() != H) throw new IllegalArgumentException("wrong height: " + species);
                    String[] figure = new String[H];
                    for (int y = 0; y < H; y++) {
                        figure[y] = rows.get(y).getAsString();
                        if (!figure[y].matches("[0-6]{16}")) throw new IllegalArgumentException("bad row: " + species);
                    }
                    read.put(species, figure);
                }
            } catch (Exception ex) {
                ExileCore.LOGGER.warn("Could not read {}: {}", TABLE, ex.getMessage());
                read.clear();
            }
        });
        figures = Map.copyOf(read);
    }
}
