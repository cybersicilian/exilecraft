package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.geo.Voice;
import com.cybersicilian.exile_wilderness.geo.Voices;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import net.minecraft.util.RandomSource;

/**
 * Landmark and people names, one voice per culture of the world's story, so a place's name says who built it:
 * <ul>
 * <li>ARTIFICER: the old order who built the Foundry and tuned the world's Resonance. Clipped, brassy, Latinate.</li>
 * <li>STARWATCH: the astronomers and pilgrims who followed the Starfall. Long vowels, light consonants.</li>
 * <li>SETTLER: the survivors who came after. Plain, earthy compounds.</li>
 * <li>HOLLOWED: the raiders (vanilla's illagers) who serve the Hollow Star, the pack's last enemy. Hard stops, doubled
 * consonants, names that sound carved.</li>
 * </ul>
 * The syllables are the same tables the land is named from (data/exile_wilderness/geography/voices.json: a landmark's
 * name is its voice's "place" word, a person its "person" form), read once from the mod's jar so worldgen threads need
 * no server. A datapack's copy of the file renames the land, not the landmarks.
 */
public final class LandmarkNames {
    public enum Culture { ARTIFICER, STARWATCH, SETTLER, HOLLOWED }

    static final String TABLES = "/data/exile_wilderness/geography/voices.json";
    private static final Voices VOICES = load();

    private LandmarkNames() {
    }

    private static Voices load() {
        try (Reader r = new InputStreamReader(LandmarkNames.class.getResourceAsStream(TABLES), StandardCharsets.UTF_8)) {
            return Voices.parse(JsonParser.parseReader(r).getAsJsonObject(), null);
        } catch (Exception e) {
            throw new IllegalStateException("Can't read the naming tables " + TABLES, e);
        }
    }

    static Voice voice(Culture culture) {
        return VOICES.get(culture.name().toLowerCase(Locale.ROOT));
    }

    /** A place name in the culture's voice: Aelaris, Ashford, Vrakgath. */
    public static String name(Culture culture, RandomSource rnd) {
        return voice(culture).word("place", rnd.nextLong());
    }

    public static Culture culture(String name) {
        return Culture.valueOf(name.toUpperCase(Locale.ROOT));
    }

    /** A person's name in the same culture: a founder, an astronomer, the last keeper. */
    public static String person(Culture culture, RandomSource rnd) {
        return voice(culture).compose("person", rnd.nextLong());
    }
}
