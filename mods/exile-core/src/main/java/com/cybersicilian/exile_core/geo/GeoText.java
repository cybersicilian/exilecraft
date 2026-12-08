package com.cybersicilian.exile_core.geo;

import com.cybersicilian.exile.rules.world.Geo;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * How a position is written for the player (docs/globe.md § Coordinates): latitude, longitude and altitude where the
 * dimension is on the globe, x, y and z where it is not. Displays that split the three into columns or rows read
 * {@link #parts}. Commands and their output keep block coordinates, which are what commands take.
 */
public final class GeoText {
    /** Decimals of a degree for a place: 0.01° is about half a block north-south. */
    public static final int PLACE = 2;
    /** For a block on the debug screen: 0.001° is a twentieth of a block. */
    public static final int BLOCK = 3;
    /** For the player's own position on the debug screen. */
    public static final int PRECISE = 4;

    /** The three words of a position: latitude, longitude, altitude (or x, y, z off the globe). */
    public record Parts(String first, String second, String third, boolean geo) {
        public String joined(String separator) {
            return first + separator + second + separator + third;
        }
    }

    private GeoText() {
    }

    /** A position in a frame (null: off the globe), its degrees and altitude to the given decimals. */
    public static Parts parts(@Nullable Geo.Frame frame, double x, double y, double z, int decimals, int altitudeDecimals) {
        if (frame == null) {
            String f = "%." + altitudeDecimals + "f";
            return new Parts(String.format(Locale.ROOT, f, x), String.format(Locale.ROOT, f, y),
                    String.format(Locale.ROOT, f, z), false);
        }
        Geo.Position p = Geo.at(frame, x, y, z);
        return new Parts(Geo.latitude(p.latitude(), decimals), Geo.longitude(p.longitude(), decimals),
                Geo.altitude(p.altitude(), altitudeDecimals), true);
    }

    /** A block, read at its centre: whole metres of altitude, or its own x, y and z off the globe. */
    public static Parts block(@Nullable Geo.Frame frame, int x, int y, int z, int decimals) {
        if (frame == null) {
            return new Parts(Integer.toString(x), Integer.toString(y), Integer.toString(z), false);
        }
        return parts(frame, x + 0.5, y, z + 0.5, decimals, 0);
    }

    /** {@code 12.35° N, 45.68° E, 42 m} for a block in a dimension, as this client knows the globe. */
    public static String clientPlace(ResourceLocation dimension, int x, int y, int z) {
        return block(GeoFrames.client(dimension), x, y, z, PLACE).joined(", ");
    }

    /** As {@link #clientPlace(ResourceLocation, int, int, int)}, for a dimension id read from saved data. */
    public static String clientPlace(String dimension, int x, int y, int z) {
        ResourceLocation id = ResourceLocation.tryParse(dimension);
        return id == null ? block(null, x, y, z, PLACE).joined(", ") : clientPlace(id, x, y, z);
    }

    /** As {@link #clientPlace(ResourceLocation, int, int, int)}, for a block position. */
    public static String clientPlace(ResourceLocation dimension, BlockPos pos) {
        return clientPlace(dimension, pos.getX(), pos.getY(), pos.getZ());
    }

    /**
     * A dimension's name for the player, never its id: its {@code dimension.<namespace>.<path>} lang key, or else its
     * path in words ({@code the_quiet} reads "The Quiet").
     */
    public static Component dimension(ResourceLocation dimension) {
        return Component.translatableWithFallback(dimension.toLanguageKey("dimension"), words(dimension.getPath()));
    }

    /** As {@link #dimension(ResourceLocation)}, for a dimension id read from saved data. */
    public static Component dimension(String dimension) {
        ResourceLocation id = ResourceLocation.tryParse(dimension);
        return id == null ? Component.literal(words(dimension)) : dimension(id);
    }

    /**
     * A dimension's name inside a line ("Village in the Undergarden", #2766): its {@code dimension.<namespace>.<path>.in}
     * lang key where a language gives one, else its name with a leading "The " lowered, since dimension names are
     * titles ("The Undergarden", "The Quiet").
     */
    public static Component dimensionInLine(String dimension) {
        ResourceLocation id = ResourceLocation.tryParse(dimension);
        String key = id == null ? null : id.toLanguageKey("dimension");
        net.minecraft.locale.Language lang = net.minecraft.locale.Language.getInstance();
        if (key != null && lang.has(key + ".in")) return Component.translatable(key + ".in");
        String name = key != null && lang.has(key) ? lang.getOrDefault(key) : words(id == null ? dimension : id.getPath());
        return Component.literal(name.startsWith("The ") ? "the " + name.substring(4) : name);
    }

    private static String words(String path) {
        String last = path.substring(path.lastIndexOf('/') + 1);
        StringBuilder out = new StringBuilder();
        for (String word : last.split("_")) {
            if (word.isEmpty()) continue;
            if (!out.isEmpty()) out.append(' ');
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.toString();
    }
}
