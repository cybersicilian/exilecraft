package com.cybersicilian.exile.rules.realm.people;

import com.cybersicilian.exile.rules.names.Peoples;
import com.cybersicilian.exile.rules.realm.codec.Tree;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;

/**
 * A people as its data file has it: its rules ({@link Culture}), whose names it draws ({@code naming}, a culture of
 * the Peoples data), how many houses found its history and the rings they seat in (none named: anywhere).
 *
 * <p>No list of people's names is written down: {@link #named} draws them for a world. A house list left empty is drawn
 * from the family names.
 */
public record People(Culture culture, String naming, int houses, List<String> rings) {
    private static final int GIVEN = 120;
    private static final int HOUSES = 80;

    public People {
        rings = List.copyOf(rings);
    }

    /** From a file's JSON, its culture in the codec's form. */
    public static People read(Object json) {
        return (People) Tree.decode(json, People.class);
    }

    /** The people's rules with its names drawn for this world: the same world, the same names. */
    public Culture named(Peoples peoples, long seed) {
        SplittableRandom r = new SplittableRandom(seed ^ culture.id().v().hashCode() * 0x9E3779B97F4A7C15L);
        RankNames n = culture.names();
        List<String> given = n.given().isEmpty() ? draw(peoples, "given", GIVEN, r) : n.given();
        List<String> houses = n.houses().isEmpty() ? draw(peoples, "family", HOUSES, r) : n.houses();
        return culture.with(new RankNames(n.barony(), n.duchy(), n.kingdom(), n.baron(), n.duke(), n.king(), given, houses,
                n.houseHeads(), n.houseTails()));
    }

    private List<String> draw(Peoples peoples, String part, int count, SplittableRandom r) {
        Set<String> out = new LinkedHashSet<>();
        for (int i = 0; i < count * 8 && out.size() < count; i++) {
            String w = peoples.word(naming, part, r);
            if (!w.isBlank()) out.add(w);
        }
        if (out.isEmpty()) throw new IllegalArgumentException(culture.id().v() + ": " + naming + " draws no " + part);
        return new ArrayList<>(out);
    }
}
