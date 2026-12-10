package com.cybersicilian.exile.rules.names;

import com.cybersicilian.exile.rules.judge.Json;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;

/**
 * Every people's naming and who draws from which (docs/naming.md). A population ({@code townsfolk}, {@code raiders})
 * weighs cultures; a person draws a heritage from it, and with the population's {@code mixed} chance a second
 * culture gives their family name, so a Settler town holds an Ysael Coldwater and an Aurex Tamsin as well as a Mara
 * Fenn. Within each culture every part mixes generators (lists, syllables, phonemes, Markov chains, derived words).
 * No Minecraft types; immutable, so it can be read from any thread.
 */
public final class Peoples {
    /** What a draw from nothing gives (no data loaded). */
    public static final String NAMELESS = "the Nameless";
    public static final Peoples EMPTY = new Peoples(Map.of(), Map.of(), Spelling.PLAIN);

    /** Cultures by weight, and the chance a person's family name comes from a second culture drawn the same way. */
    public record Population(Weighted<String> cultures, double mixed) {
    }

    /** Whose names a person carries: their own culture's, and their kin's for the family name (the same when unmixed). */
    public record Heritage(Culture own, Culture kin) {
        public boolean mixed() {
            return own != kin;
        }
    }

    private final Map<String, Culture> cultures;
    private final Map<String, Population> populations;
    private final Spelling spelling;

    public Peoples(Map<String, Culture> cultures, Map<String, Population> populations, Spelling spelling) {
        this.cultures = Map.copyOf(cultures);
        this.populations = Map.copyOf(populations);
        this.spelling = spelling;
    }

    /**
     * Builds the peoples from peoples files (merged in order: later populations replace earlier ones by id, deny
     * lists add up) and culture files by id.
     */
    public static Peoples parse(List<String> peoplesJsons, Map<String, String> cultureJsons) {
        Map<String, Culture> cultures = new LinkedHashMap<>();
        cultureJsons.forEach((id, text) -> cultures.put(id, NamesJson.culture(id, text)));
        Map<String, Population> pops = new LinkedHashMap<>();
        List<String> deny = new ArrayList<>();
        int min = Spelling.PLAIN.minLength(), max = Spelling.PLAIN.maxLength();
        for (String text : peoplesJsons) {
            Map<String, Object> o = NamesJson.object(Json.parse(text), "peoples");
            NamesJson.object(o.getOrDefault("populations", Map.of()), "populations").forEach((id, p) -> {
                Map<String, Object> po = NamesJson.object(p, "population " + id);
                Weighted<String> w = NamesJson.weighted(po.get("cultures"), "population " + id);
                for (String c : w.items()) {
                    if (!cultures.containsKey(c)) throw new IllegalArgumentException("population " + id + ": no culture '" + c + "'");
                }
                pops.put(id, new Population(w, NamesJson.num(po.get("mixed"), 0)));
            });
            if (o.containsKey("deny")) deny.addAll(NamesJson.strings(o.get("deny"), "deny"));
            min = (int) NamesJson.num(o.get("min_length"), min);
            max = (int) NamesJson.num(o.get("max_length"), max);
        }
        return new Peoples(cultures, pops, new Spelling(deny, min, max));
    }

    /**
     * Reads {@code peoples.json} through the reader, then {@code cultures/<id>.json} for every culture its populations
     * name (a mod's jar copy, read where no folder can be listed).
     */
    public static Peoples read(Function<String, String> file) {
        String main = file.apply("peoples.json");
        Set<String> ids = new TreeSet<>();
        NamesJson.object(NamesJson.object(Json.parse(main), "peoples").getOrDefault("populations", Map.of()), "populations")
                .values().forEach(p -> ids.addAll(NamesJson.weighted(NamesJson.object(p, "population").get("cultures"), "population").items()));
        Map<String, String> cultures = new LinkedHashMap<>();
        for (String id : ids) cultures.put(id, file.apply("cultures/" + id + ".json"));
        return parse(List.of(main), cultures);
    }

    /** Reads {@code peoples.json} and {@code cultures/*.json} from a folder (tests and tools; the mod reads data). */
    public static Peoples load(Path dir) {
        try (Stream<Path> files = Files.list(dir.resolve("cultures"))) {
            Map<String, String> cultures = new LinkedHashMap<>();
            for (Path p : files.filter(f -> f.toString().endsWith(".json")).sorted().toList()) {
                cultures.put(p.getFileName().toString().replace(".json", ""), Files.readString(p));
            }
            return parse(List.of(Files.readString(dir.resolve("peoples.json"))), cultures);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public Optional<Culture> culture(String id) {
        return Optional.ofNullable(cultures.get(id));
    }

    public Map<String, Culture> cultures() {
        return cultures;
    }

    public Map<String, Population> populations() {
        return populations;
    }

    public Spelling spelling() {
        return spelling;
    }

    /**
     * A heritage from the population (or the culture of that id, unmixed); empty when neither exists. With the
     * population's mixed chance the kin culture is drawn again and kept if it differs.
     */
    public Optional<Heritage> heritage(String population, RandomGenerator r) {
        Population p = populations.get(population);
        if (p == null) return culture(population).map(c -> new Heritage(c, c));
        Culture own = cultures.get(p.cultures().pick(r));
        Culture kin = r.nextDouble() < p.mixed() ? cultures.get(p.cultures().pick(r)) : own;
        return Optional.of(new Heritage(own, kin));
    }

    /** A whole name for someone of the population. */
    public String person(String population, Sex sex, RandomGenerator r) {
        return heritage(population, r).map(h -> person(h, sex, r, Map.of())).orElse(NAMELESS);
    }

    /**
     * A whole name in the heritage: the own culture's {@code person} form, or given and family when mixed. Fixed words
     * stand in for parts ({@code family} for a sibling, {@code place} for the home town).
     */
    public String person(Heritage h, Sex sex, RandomGenerator r, Map<String, String> fixed) {
        Draw d = draw(h, sex, r, fixed);
        return h.mixed() ? Culture.fill(Culture.DEFAULT_FORM, d) : h.own().compose("person", d);
    }

    /** A name in one of a culture's other forms ({@code chief} for a raid leader); NAMELESS when there is no culture. */
    public String compose(String culture, String form, Sex sex, RandomGenerator r) {
        return culture(culture).map(c -> c.compose(form, draw(new Heritage(c, c), sex, r, Map.of()))).orElse(NAMELESS);
    }

    /** One word of a part in the heritage (a given name alone, a family name, a place). */
    public String word(Heritage h, String part, Sex sex, RandomGenerator r) {
        return draw(h, sex, r, Map.of()).part(part);
    }

    /** One word of a culture's part; empty when there is no such culture or part. */
    public String word(String culture, String part, RandomGenerator r) {
        return culture(culture).map(c -> word(new Heritage(c, c), part, Sex.ANY, r)).orElse("");
    }

    /**
     * A whole name and the family name in it, as the people's custom put it there: {@code family} is the words the
     * form's {@code {family}} tokens drew ("Reed", or "Ash-Reed" for a double name), empty when the form has none (a
     * place name, two given names). It is what passes down to a child (#2516), read from the custom, never guessed
     * from the name's shape.
     */
    public record Named(String name, String family) {
        public static final Named NAMELESS = new Named(Peoples.NAMELESS, "");

        public boolean hasFamily() {
            return !family.isEmpty();
        }
    }

    private static final String FAMILY = "{family}";

    /**
     * As {@link #person(Heritage, Sex, RandomGenerator, Map)}, saying which words are the family name. A fixed
     * {@code family} stands in for the whole family span of the drawn form (both halves of a double name), so a
     * child of a Reed is a Reed wherever their people's custom gives a family name, and keeps the custom's own form
     * (a place name, two given names) where it doesn't.
     */
    public Named named(Heritage h, Sex sex, RandomGenerator r, Map<String, String> fixed) {
        Draw d = draw(h, sex, r, fixed);
        String pattern = h.mixed() ? Culture.DEFAULT_FORM : h.own().pattern("person", r);
        int from = pattern.indexOf(FAMILY), to = pattern.lastIndexOf(FAMILY) + FAMILY.length();
        if (from < 0) return new Named(Culture.fill(pattern, d), "");
        String family = fixed.containsKey("family") ? fixed.get("family") : Culture.fill(pattern.substring(from, to), d);
        return new Named(Culture.fill(pattern.substring(0, from) + family + pattern.substring(to), d), family);
    }

    /** A whole name for someone of the population, with its family name ({@link #named(Heritage, Sex, RandomGenerator, Map)}). */
    public Named named(String population, Sex sex, RandomGenerator r, Map<String, String> fixed) {
        return heritage(population, r).map(h -> named(h, sex, r, fixed)).orElse(Named.NAMELESS);
    }

    /**
     * The population's local form for a place: {@code <population>_<place>} where the peoples hold one
     * ({@code townsfolk_outlands} for townsfolk in the outlands ring, #1542), else the population itself (no place, or
     * a place without a form of its own).
     */
    public String local(String population, String place) {
        if (place == null || place.isEmpty()) return population;
        String local = population + "_" + place;
        return populations.containsKey(local) ? local : population;
    }

    /** Names for the population, as a function the rules can hold. */
    public PersonNamer namer(String population) {
        return new PersonNamer() {
            @Override
            public String name(Sex sex, RandomGenerator rng) {
                return person(population, sex, rng);
            }

            @Override
            public Named named(Sex sex, RandomGenerator rng, Map<String, String> fixed) {
                return Peoples.this.named(population, sex, rng, fixed);
            }
        };
    }

    /** Draws until a name is not taken, up to the tries; the last draw when every one was. */
    public static String unique(Supplier<String> draw, Predicate<String> taken, int tries) {
        String name = draw.get();
        for (int i = 1; i < tries && taken.test(name); i++) name = draw.get();
        return name;
    }

    private Draw draw(Heritage h, Sex sex, RandomGenerator r, Map<String, String> fixed) {
        Sex s = sex == Sex.ANY ? Sex.of(r.nextBoolean()) : sex;
        return new Draw(r, h.own(), h.kin(), s, fixed, spelling, 0);
    }
}
