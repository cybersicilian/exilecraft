package com.cybersicilian.exile.rules.character;

import com.cybersicilian.exile.rules.Background;
import com.cybersicilian.exile.rules.Naming;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Character creation's rules (docs/characters.md). A character picks a species, a background and up to
 * {@link #MAX_BOONS} boons, which are feats from the feats table taken at once. Prices are independent of slots. Points
 * come from the species ({@link Effects#traitPoints}, a Human's one) and from flaws, up to
 * {@link #MAX_FLAWS}. A flaw must act in play, on that species too ({@link Flaw#pickable(String)}); neither a boon nor a
 * flaw can be the background's own.
 */
public final class Creation {
    public static final int MAX_BOONS = 2;
    public static final int MAX_FLAWS = 2;

    private Creation() {}

    /**
     * What creation chooses from: the loaded species, backgrounds (classes), feat ids, flaws and origins (the sheet's
     * Background page). With no origins loaded a sheet needs none.
     */
    public record Catalog(Map<String, Species> species, Map<String, Background> backgrounds, Set<String> feats,
                          Map<String, Flaw> flaws, Map<String, Origin> origins, TraitRules traits) {
        public Catalog {
            species = ordered(species);
            backgrounds = ordered(backgrounds);
            feats = Collections.unmodifiableSet(new LinkedHashSet<>(feats));
            flaws = ordered(flaws);
            origins = ordered(origins == null ? Map.of() : origins);
        }

        public Catalog(Map<String, Species> species, Map<String, Background> backgrounds, Set<String> feats,
                       Map<String, Flaw> flaws, Map<String, Origin> origins) {
            this(species, backgrounds, feats, flaws, origins, TraitRules.STANDARD);
        }

        public String classFlaw(Background background, String species) {
            return traits.classFlaw(background.flaw(), id -> flaws.containsKey(id) && flaws.get(id).spares().contains(species));
        }

        public Catalog(Map<String, Species> species, Map<String, Background> backgrounds, Set<String> feats, Map<String, Flaw> flaws) {
            this(species, backgrounds, feats, flaws, Map.of());
        }
    }

    /** A read-only copy that keeps the table's order, so screens list entries as the data files do. */
    private static <V> Map<String, V> ordered(Map<String, V> in) {
        return Collections.unmodifiableMap(new LinkedHashMap<>(in));
    }

    /** The points left after the sheet's boons; below zero when it spends too much. */
    public static int left(Sheet sheet, Catalog catalog) {
        Species species = catalog.species().get(sheet.species());
        int innate = species == null ? 0 : species.effects().traitPoints();
        return innate + catalog.traits().total(sheet.flaws()) - catalog.traits().total(sheet.boons());
    }

    /**
     * The first thing wrong with the sheet, as a short key ({@code name}, {@code species}, {@code background},
     * {@code origin},
     * {@code boon}, {@code boons}, {@code flaw}, {@code flaws}, {@code points}, {@code look}, {@code clothes}), or empty
     * when it can be made. The look is checked for shape only: what tones and parts exist is the client's art. So are
     * the clothes: the game leaves out a garment its data doesn't offer.
     */
    public static Optional<String> problem(Sheet sheet, Catalog catalog) {
        if (Naming.clean(sheet.name()).isEmpty()) return Optional.of("name");
        if (!sheet.look().wellFormed()) return Optional.of("look");
        if (!Garment.PLACES.containsAll(sheet.clothes().keySet())
                || !sheet.clothes().values().stream().allMatch(Garment::wellFormed)) return Optional.of("clothes");
        Species species = catalog.species().get(sheet.species());
        if (species == null) return Optional.of("species");
        Background background = catalog.backgrounds().get(sheet.background());
        if (background == null) return Optional.of("background");
        if (!catalog.origins().isEmpty() && !catalog.origins().containsKey(sheet.origin())) return Optional.of("origin");
        if (sheet.boons().size() > MAX_BOONS) return Optional.of("boons");
        if (!distinctAndKnown(sheet.boons(), catalog.feats()) || sheet.boons().contains(background.boon())) return Optional.of("boon");
        if (sheet.flaws().size() > MAX_FLAWS) return Optional.of("flaws");
        if (!distinctAndKnown(sheet.flaws(), catalog.flaws().keySet())) return Optional.of("flaw");
        String classFlaw = catalog.classFlaw(background, species.id());
        for (String id : sheet.flaws()) {
            if (!catalog.flaws().get(id).pickable(species.id()) || id.equals(classFlaw)) return Optional.of("flaw");
        }
        TraitRules rules = catalog.traits();
        if (rules.conflicts(background.boon(), classFlaw)) return Optional.of("background");
        for (String id : sheet.boons()) if (rules.barred(id, background.boon(), classFlaw)) return Optional.of("boon");
        for (String id : sheet.flaws()) if (rules.barred(id, background.boon(), classFlaw)) return Optional.of("flaw");
        if (!rules.compatible(sheet.boons(), sheet.flaws())) return Optional.of("flaw");
        if (left(sheet, catalog) < 0) return Optional.of("points");
        return Optional.empty();
    }

    /** The flaws a character with this background may take as traits, in the table's order. */
    public static List<Flaw> pickableFlaws(Catalog catalog, String background) {
        return pickableFlaws(catalog, background, "");
    }

    public static List<Flaw> pickableFlaws(Catalog catalog, String background, String species) {
        Background b = catalog.backgrounds().get(background);
        String own = b == null ? "" : catalog.classFlaw(b, species);
        return catalog.flaws().values().stream()
                .filter(f -> f.pickable(species) && !f.id().equals(own)
                        && (b == null || !catalog.traits().barred(f.id(), b.boon(), own)))
                .toList();
    }

    private static boolean distinctAndKnown(List<String> ids, Set<String> known) {
        Set<String> seen = new HashSet<>();
        for (String id : ids) if (!known.contains(id) || !seen.add(id)) return false;
        return true;
    }
}
