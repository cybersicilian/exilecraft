package com.cybersicilian.exile_core.multiblock.installation;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Placement offsets from a north-facing controller. Includes air and model clearance, not just paid walls.
 * Read only for a loader item or its fitting. The actual assembler still decides whether a site is clear. */
public record AssemblySite(int west, int east, int north, int south, int height, int positions) {
    public record Blueprint(int tier, int act, AssemblySite site) {}

    private static final Map<String, Blueprint> SITES = readSites();

    public int width() { return west + 1 + east; }
    public int depth() { return north + 1 + south; }
    public int column() { return west + 1; }
    public int row() { return north + 1; }

    public static Blueprint find(String host) { return SITES.get(host); }

    private static Map<String, Blueprint> readSites() {
        var sites = new HashMap<String, Blueprint>();
        var gson = new Gson();
        try (var in = Objects.requireNonNull(AssemblySite.class.getResourceAsStream("/assets/exile_core/loader_stock.json"));
             var reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            JsonParser.parseReader(reader).getAsJsonObject().entrySet().forEach(entry -> sites.put(
                    entry.getKey(), gson.fromJson(entry.getValue(), Blueprint.class)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Map.copyOf(sites);
    }
}
