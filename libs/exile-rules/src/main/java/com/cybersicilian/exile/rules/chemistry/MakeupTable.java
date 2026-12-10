package com.cybersicilian.exile.rules.chemistry;

import com.cybersicilian.exile.rules.chemistry.Makeup.Compound;
import com.cybersicilian.exile.rules.chemistry.Makeup.Part;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Every item's makeup (#974): the compound rows over the makeup table's element rows. An item with a compound row
 * gets its parts and the elements they add; one with only an element row gets those elements and no parts. Lookups
 * are cached per id, so a system reading the same item every tick pays once. Pure: ids are plain strings.
 */
public final class MakeupTable {
    public static final MakeupTable EMPTY = new MakeupTable(Map.of(), Map.of(), Map.of());

    private final Map<String, Compound> compounds;
    private final Map<String, List<Part>> rows;
    private final Map<String, List<String>> base;
    private final Map<String, Makeup> cache = Collections.synchronizedMap(new HashMap<>());

    private MakeupTable(Map<String, Compound> compounds, Map<String, List<Part>> rows, Map<String, List<String>> base) {
        this.compounds = compounds;
        this.rows = rows;
        this.base = base;
    }

    /**
     * Builds the table. A row naming a compound that isn't defined drops that compound and reports it in
     * {@code problems} (may be null), so one typo costs one part, not the table.
     *
     * @param compounds compounds by id
     * @param rows      item id to compound id to parts
     * @param base      item id to element symbols, main first (the makeup table's rows)
     */
    public static MakeupTable of(Map<String, Compound> compounds, Map<String, Map<String, Integer>> rows,
                                 Map<String, List<String>> base, List<String> problems) {
        Map<String, List<Part>> out = new HashMap<>();
        rows.forEach((item, row) -> {
            List<Part> parts = new ArrayList<>();
            row.forEach((cid, n) -> {
                Compound c = compounds.get(cid);
                if (c == null || n == null || n <= 0) {
                    if (problems != null) problems.add(item + ": " + (c == null ? "unknown compound " + cid : cid + " has no parts"));
                } else {
                    parts.add(new Part(c, n));
                }
            });
            if (!parts.isEmpty()) out.put(item, List.copyOf(parts));
        });
        return new MakeupTable(Collections.unmodifiableMap(new LinkedHashMap<>(compounds)), Map.copyOf(out), base);
    }

    /** The makeup of item {@code id}; {@link Makeup#NONE} when nothing is known. */
    public Makeup of(String id) {
        Makeup m = cache.get(id);
        if (m != null) return m;
        List<Part> parts = rows.get(id);
        List<String> els = base.getOrDefault(id, List.of());
        m = parts == null && els.isEmpty() ? Makeup.NONE : Makeup.of(parts == null ? List.of() : parts, els);
        cache.put(id, m);
        return m;
    }

    public Compound compound(String id) { return compounds.get(id); }

    public Map<String, Compound> compounds() { return compounds; }

    /** Items with a compound row (the rest have elements only). */
    public java.util.Set<String> withCompounds() { return rows.keySet(); }

    public boolean isEmpty() { return compounds.isEmpty() && base.isEmpty(); }
}
