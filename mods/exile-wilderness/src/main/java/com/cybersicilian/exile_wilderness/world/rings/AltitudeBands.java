package com.cybersicilian.exile_wilderness.world.rings;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;

/**
 * Altitude bands (#1668, docs/biome-expansion.md § 3d): above a treeline that falls as the climate cools, a land or
 * mountain column takes a band biome by its height, so a climb passes the Krummholz, the Alpine Tundra and the Summit
 * Scree. From the ring data's {@code altitude_bands}:
 * <pre>{ "treeline": { "cold": 130, "mild": 170 }, "temperature": { "cold": 0.0, "mild": 0.8 },
 *   "bands": [ { "biome": "exile_wilderness:krummholz", "above": 0 },
 *              { "biome": "exile_wilderness:alpine_tundra", "above": 12 },
 *              { "biome": "exile_wilderness:summit_scree", "above": 40 } ] }</pre>
 * The treeline is {@code treeline.cold} at or below {@code temperature.cold} (the biome's base temperature), {@code
 * treeline.mild} at or above {@code temperature.mild}, and straight between; a band starts {@code above} blocks over it,
 * and the highest band reached wins. Peaks keep their names: those are places (worldgen.md § Peaks), not biomes.
 */
record AltitudeBands(int coldLine, int mildLine, float coldTemp, float mildTemp, List<Band> bands) {
    static final AltitudeBands NONE = new AltitudeBands(0, 0, 0, 1, List.of());

    /** A band biome from {@code above} blocks over the treeline up. */
    record Band(Holder<Biome> biome, int above) {
    }

    boolean on() {
        return !bands.isEmpty();
    }

    /** The treeline's height for a biome of this base temperature. */
    int treeline(float temperature) {
        float t = Mth.clamp((temperature - coldTemp) / Math.max(1e-3f, mildTemp - coldTemp), 0f, 1f);
        return Math.round(Mth.lerp(t, coldLine, mildLine));
    }

    /** The band biome at block height {@code y} over a column of {@code biome}, or null below the treeline. */
    @Nullable
    Holder<Biome> at(int y, Holder<Biome> biome) {
        if (bands.isEmpty()) {
            return null;
        }
        int over = y - treeline(biome.value().getBaseTemperature());
        Holder<Biome> out = null;
        for (Band b : bands) {   // ascending by above
            if (over < b.above()) {
                break;
            }
            out = b.biome();
        }
        return out;
    }

    /** Whether a biome is one of the bands (a band column is never banded again). */
    boolean isBand(Holder<Biome> biome) {
        for (Band b : bands) {
            if (b.biome().equals(biome)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Reads {@code altitude_bands}; {@code resolve} gives a biome id's holder when the climate map has it, else null
     * (a band the run lacks is skipped). NONE when the object is absent or no band resolves.
     */
    static AltitudeBands parse(@Nullable JsonObject json, Function<String, Holder<Biome>> resolve) {
        if (json == null) {
            return NONE;
        }
        JsonObject line = GsonHelper.getAsJsonObject(json, "treeline", new JsonObject());
        JsonObject temp = GsonHelper.getAsJsonObject(json, "temperature", new JsonObject());
        List<Band> bands = new ArrayList<>();
        for (JsonElement e : GsonHelper.getAsJsonArray(json, "bands")) {
            JsonObject b = e.getAsJsonObject();
            Holder<Biome> h = resolve.apply(GsonHelper.getAsString(b, "biome"));
            if (h != null) {
                bands.add(new Band(h, GsonHelper.getAsInt(b, "above", 0)));
            }
        }
        if (bands.isEmpty()) {
            return NONE;
        }
        bands.sort(Comparator.comparingInt(Band::above));
        return new AltitudeBands(GsonHelper.getAsInt(line, "cold", 130), GsonHelper.getAsInt(line, "mild", 170),
                GsonHelper.getAsFloat(temp, "cold", 0f), GsonHelper.getAsFloat(temp, "mild", 0.8f), List.copyOf(bands));
    }
}
