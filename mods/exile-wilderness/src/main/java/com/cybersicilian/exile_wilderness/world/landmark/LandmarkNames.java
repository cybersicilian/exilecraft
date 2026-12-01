package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile.rules.names.Peoples;
import com.cybersicilian.exile.rules.names.Sex;
import com.cybersicilian.exile_core.naming.PeopleNames;
import com.cybersicilian.exile_wilderness.geo.Voice;
import com.cybersicilian.exile_wilderness.geo.Voices;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.SplittableRandom;
import net.minecraft.util.RandomSource;

/**
 * Landmark and people names, one culture of the world's story each, so a place's name says who built it:
 * <ul>
 * <li>ARTIFICER: the old order who built the Foundry and tuned the world's Resonance. Clipped, brassy, Latinate.</li>
 * <li>STARWATCH: the astronomers and pilgrims who followed the Starfall. Long vowels, light consonants.</li>
 * <li>SETTLER: the survivors who came after. Plain, earthy compounds.</li>
 * <li>HOLLOWED: the raiders (vanilla's illagers) who serve the Hollow Star, the pack's last enemy. Hard stops, doubled
 * consonants, names that sound carved.</li>
 * </ul>
 * A landmark's own name is its culture's "place" word from the tables the land is named from
 * (data/exile_wilderness/geography/voices.json), read once from the mod's jar so worldgen threads need no server; a
 * datapack's copy of that file renames the land, not the landmarks. Its people (the founder, the last keeper) are named
 * by Exile Core's name engine, as townsfolk and raid chiefs are (docs/naming.md): the culture of the same id, in its
 * "person" form. {@link PeopleNames} answers from Core's jar before any reload, so worldgen threads can draw from it.
 */
public final class LandmarkNames {
    public enum Culture {
        ARTIFICER, STARWATCH, SETTLER, HOLLOWED;

        /** The culture's id in both naming tables (voices.json and Core's cultures/{id}.json). */
        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    static final String TABLES = "/data/exile_wilderness/geography/voices.json";
    /** The culture's form a whole person's name is drawn in (Core's {@code forms.person}). */
    static final String PERSON = "person";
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
        return VOICES.get(culture.id());
    }

    /** A place name in the culture's voice: Aelaris, Ashford, Vrakgath. */
    public static String name(Culture culture, RandomSource rnd) {
        return voice(culture).word("place", rnd.nextLong());
    }

    public static Culture culture(String name) {
        return Culture.valueOf(name.toUpperCase(Locale.ROOT));
    }

    /** A person of the culture, from one draw of rnd: a founder, an astronomer, the last keeper. */
    public static String person(Culture culture, RandomSource rnd) {
        return person(PeopleNames.peoples(), culture, rnd.nextLong());
    }

    /** The person the hash names: the same hash and the same naming data always give the same name. */
    static String person(Peoples peoples, Culture culture, long hash) {
        return peoples.compose(culture.id(), PERSON, Sex.ANY, new SplittableRandom(hash));
    }
}
