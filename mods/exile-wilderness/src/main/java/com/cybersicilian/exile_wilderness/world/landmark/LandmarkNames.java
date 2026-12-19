package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile.rules.names.Peoples;
import com.cybersicilian.exile.rules.names.Sex;
import com.cybersicilian.exile_core.naming.PeopleNames;
import com.cybersicilian.exile_wilderness.geo.NameBook;
import com.cybersicilian.exile_wilderness.geo.Voice;
import com.cybersicilian.exile_wilderness.geo.Voices;
import com.cybersicilian.exile_wilderness.world.places.PeopleWords;
import com.cybersicilian.exile_wilderness.world.places.Places;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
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
 * <li>ADHERENT: the faith of the returning Light, Grand Aester's people (#2266). Liturgical, Greek-sounding.</li>
 * </ul>
 * A landmark's own name is its culture's "place" word, as the land's are (PeopleWords: Exile Core's name engine, with
 * the tables of data/exile_wilderness/geography/voices.json behind it, read once from the mod's jar so worldgen threads
 * need no server; a datapack's copy of that file changes the land, not the landmarks). Its people (the founder, the
 * last keeper) are named by Exile Core's name engine, as townsfolk and raid chiefs are (docs/naming.md): the culture of
 * the same id, in its "person" form. {@link PeopleNames} answers from Core's jar before any reload, so worldgen threads can draw from it.
 */
public final class LandmarkNames {
    public enum Culture {
        ARTIFICER, STARWATCH, SETTLER, HOLLOWED, ADHERENT, HOLDFOLK;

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
            return Voices.parse(JsonParser.parseReader(r).getAsJsonObject(), null, PeopleWords.SOURCE);
        } catch (Exception e) {
            throw new IllegalStateException("Can't read the naming tables " + TABLES, e);
        }
    }

    static Voice voice(Culture culture) {
        return VOICES.get(culture.id());
    }

    /**
     * A landmark's title claimed in the server's register of place names (Places.names), so no other place has it:
     * the first title it always had, unless another place holds that, else a title on a fresh name of its culture
     * drawn from the seed and the roll.
     */
    public static String claim(String owner, String first, Culture culture, List<String> titles, long seed) {
        return Places.names().claim(owner, roll -> {
            if (roll == 0) {
                return new NameBook.Named("", first);
            }
            RandomSource r = RandomSource.create(seed ^ 0x9E3779B97F4A7C15L * roll);
            return new NameBook.Named("", String.format(titles.get(r.nextInt(titles.size())), name(culture, r)));
        }).name();
    }

    /** A place name in the culture's voice: Aelaris, Ashford, Vrakgath. */
    public static String name(Culture culture, RandomSource rnd) {
        return voice(culture).word("place", rnd.nextLong());
    }

    public static Culture culture(String name) {
        return Culture.valueOf(name.toUpperCase(Locale.ROOT));
    }

    /**
     * The culture of that id, or {@code fallback} for one this enum lacks: for worldgen reading a culture from data
     * (a capital style), where a throw would fail /locate and crash chunk generation (#3449).
     */
    public static Culture culture(String name, Culture fallback) {
        try {
            return culture(name);
        } catch (IllegalArgumentException | NullPointerException e) {
            com.cybersicilian.exile_wilderness.ExileWilderness.LOGGER.error(
                    "No landmark culture {}; naming in the {} voice instead (add it to LandmarkNames.Culture)", name, fallback.id());
            return fallback;
        }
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
