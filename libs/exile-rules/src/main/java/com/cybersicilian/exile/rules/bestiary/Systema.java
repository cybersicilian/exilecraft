package com.cybersicilian.exile.rules.bestiary;

import com.cybersicilian.exile.rules.judge.Json;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * The Systema of the Artificer's Bestiary: every creature's scientific name and the tree above its genus. It is kept
 * apart from the bestiary pages so one table names every mob in the pack, page or no page, and so kin across mods
 * share a genus. Exile Core reads it from {@code data/exile_core/exile/taxonomy/}: {@code genera.json} maps each genus
 * to its kingdom, class, order and family, and {@code species/<namespace>.json} maps each entity path of that
 * namespace to its {@link Taxon}. Format reference: {@code docs/bestiary.md}.
 *
 * @param genera  genus to its lineage, highest rank first ({@link #RANKS})
 * @param species entity id ({@code namespace:path}) to its name as written
 */
public record Systema(Map<String, List<String>> genera, Map<String, String> species) {
    /** The ranks a genus's lineage lists, highest first. */
    public static final List<String> RANKS = List.of("kingdom", "class", "order", "family");

    public Systema {
        Map<String, List<String>> g = new TreeMap<>();
        genera.forEach((k, v) -> g.put(k, List.copyOf(v)));
        genera = Map.copyOf(g);
        species = Map.copyOf(species);
    }

    /**
     * Reads the genus table and one species file per namespace.
     *
     * @param generaJson         {@code genera.json}: {@code {"Genus": ["Kingdom", "Class", "Order", "Family"], ...}}
     * @param speciesByNamespace namespace to its species file: {@code {"path": "Genus species", ...}}
     * @throws IllegalArgumentException when a file is not JSON of that shape
     */
    public static Systema parse(String generaJson, Map<String, String> speciesByNamespace) {
        Map<String, List<String>> genera = new LinkedHashMap<>();
        for (Map.Entry<?, ?> e : object(generaJson, "genera").entrySet()) {
            if (!(e.getValue() instanceof List<?> list)) throw new IllegalArgumentException("genera: " + e.getKey() + " must be a list");
            List<String> lineage = new ArrayList<>();
            for (Object o : list) lineage.add(String.valueOf(o));
            genera.put(String.valueOf(e.getKey()), lineage);
        }
        Map<String, String> species = new LinkedHashMap<>();
        speciesByNamespace.forEach((ns, json) -> {
            for (Map.Entry<?, ?> e : object(json, "species/" + ns).entrySet()) {
                if (!(e.getValue() instanceof String s)) throw new IllegalArgumentException("species/" + ns + ": " + e.getKey() + " must be a string");
                species.put(ns + ":" + e.getKey(), s);
            }
        });
        return new Systema(genera, species);
    }

    /** The entity's name, if the table has one that parses. */
    public Optional<Taxon> taxon(String entity) {
        String written = species.get(entity);
        return written == null ? Optional.empty() : Taxon.parse(written);
    }

    /** Kingdom, class, order, family, genus, then the full name: what the book prints down the page's margin. */
    public List<String> lineage(String entity) {
        Optional<Taxon> t = taxon(entity);
        if (t.isEmpty() || !genera.containsKey(t.get().genus())) return List.of();
        List<String> out = new ArrayList<>(genera.get(t.get().genus()));
        out.add(t.get().genus());
        out.add(t.get().toString());
        return out;
    }

    /** Every other entity in the table of the same species (another subspecies, a life stage): the book's "kin". */
    public List<String> kin(String entity) {
        Optional<Taxon> t = taxon(entity);
        if (t.isEmpty()) return List.of();
        List<String> out = new ArrayList<>();
        new TreeMap<>(species).forEach((other, written) -> {
            if (!other.equals(entity) && Taxon.parse(written).map(Taxon::binomial).filter(t.get().binomial()::equals).isPresent()) out.add(other);
        });
        return out;
    }

    /**
     * The page a creature's studies count for: its own, else the page of its species (a caterpillar counts for its
     * butterfly, a summoned wolf for the wolf). Of several pages of one species it is the one whose id the creature's
     * builds on, else vanilla's; with neither the creature has none.
     *
     * @param pages the entity ids that have a page
     */
    public Optional<String> page(String entity, Collection<String> pages) {
        if (pages.contains(entity)) return Optional.of(entity);
        String name = species.get(entity);
        if (name == null) return Optional.empty();
        List<String> same = pages.stream().filter(p -> name.equals(species.get(p))).sorted().toList();
        if (same.size() < 2) return same.stream().findFirst();
        Optional<String> root = same.stream().filter(p -> path(entity).contains(path(p))).max(Comparator.comparingInt((String p) -> path(p).length()).thenComparing(Comparator.reverseOrder()));
        return root.isPresent() ? root : same.stream().filter(p -> p.startsWith("minecraft:")).findFirst();
    }

    private static String path(String id) { return id.substring(id.indexOf(':') + 1); }

    /** The given entities the table does not name, sorted. */
    public List<String> unnamed(Collection<String> entities) {
        return entities.stream().filter(e -> !species.containsKey(e)).sorted().toList();
    }

    /** Everything wrong with the table, in words; empty when it is sound. */
    public List<String> problems() {
        List<String> out = new ArrayList<>();
        Map<String, String> rankOf = new HashMap<>();
        Map<String, String> parentOf = new HashMap<>();
        genera.forEach((genus, lineage) -> {
            if (!genus.matches("[A-Z][a-z]+")) out.add("genus '" + genus + "' must be one capitalised word");
            if (lineage.size() != RANKS.size()) {
                out.add("genus " + genus + " lists " + lineage.size() + " ranks, not " + String.join(", ", RANKS));
                return;
            }
            List<String> path = new ArrayList<>(lineage);
            path.add(genus);
            for (int i = 0; i < path.size(); i++) {
                String name = path.get(i);
                String rank = i < RANKS.size() ? RANKS.get(i) : "genus";
                if (!name.matches("[A-Z][a-z]+")) out.add(rank + " '" + name + "' (genus " + genus + ") must be one capitalised word");
                String was = rankOf.putIfAbsent(name, rank);
                if (was != null && !was.equals(rank)) out.add(name + " is both a " + was + " and a " + rank);
                String parent = i == 0 ? "" : path.get(i - 1);
                String had = parentOf.putIfAbsent(name, parent);
                if (had != null && !had.equals(parent)) out.add(rank + " " + name + " sits under both " + had + " and " + parent);
            }
        });
        new TreeMap<>(species).forEach((entity, written) -> {
            if (entity.indexOf(':') <= 0 || entity.endsWith(":")) out.add("entity must be namespace:path, not '" + entity + "'");
            Optional<Taxon> t = Taxon.parse(written);
            if (t.isEmpty()) out.add(entity + ": '" + written + "' is not 'Genus species' or 'Genus species subspecies'");
            else if (!genera.containsKey(t.get().genus())) out.add(entity + ": genus " + t.get().genus() + " is not in genera.json");
        });
        return out;
    }

    private static Map<?, ?> object(String json, String what) {
        if (!(Json.parse(json) instanceof Map<?, ?> m)) throw new IllegalArgumentException(what + ": not an object");
        return m;
    }
}
