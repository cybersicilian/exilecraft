package com.cybersicilian.exile.rules.bestiary;

import java.util.List;
import java.util.Set;

/**
 * Which creatures a generated world can ever hold. A world's biome layout is fixed when it is made: before any
 * terrain exists, its generators already say which biomes and structures it can have, and those biomes' spawn lists
 * say what spawns there. A creature that no present biome spawns and whose every habitat is missing from the world
 * will never be met, so the bestiary leaves its page out.
 *
 * <p>The check is cautious: an id the game does not know at all ({@link Presence#UNKNOWN}) counts as present, a page
 * with no habitat is kept, and a dimension id (a mob that comes from an event, a conversion or a summon rather than a
 * biome) is present whenever that dimension is. Only ids the game knows and the world lacks rule a page out.
 *
 * @param dimensions    dimension ids
 * @param biomes        biome ids
 * @param biomeTags     biome tag ids, without the {@code #}
 * @param structures    structure ids
 * @param structureTags structure tag ids, without the {@code #}
 * @param naturalSpawns entity ids that a present biome's spawn list or a present structure's spawn override names
 */
public record SpawnRange(Places dimensions, Places biomes, Places biomeTags, Places structures, Places structureTags,
                         Set<String> naturalSpawns) {
    /** Whether a world has a place. */
    public enum Presence { PRESENT, ABSENT, UNKNOWN }

    /**
     * One kind of place.
     *
     * @param known   every id of this kind the game knows
     * @param present the ids this world has
     */
    public record Places(Set<String> known, Set<String> present) {
        public static final Places NONE = new Places(Set.of(), Set.of());

        public Places {
            known = Set.copyOf(known);
            present = Set.copyOf(present);
        }

        public Presence of(String id) {
            return present.contains(id) ? Presence.PRESENT : known.contains(id) ? Presence.ABSENT : Presence.UNKNOWN;
        }
    }

    /** Before a world exists nothing is known, so every creature can spawn. */
    public static final SpawnRange ANYWHERE = new SpawnRange(Places.NONE, Places.NONE, Places.NONE, Places.NONE, Places.NONE, Set.of());

    public SpawnRange {
        naturalSpawns = Set.copyOf(naturalSpawns);
    }

    /**
     * Whether this world has a habitat: {@code #namespace:path} is a biome or structure tag, anything else a
     * dimension, biome or structure id. Present if any kind has it, absent if a kind knows it and none has it.
     */
    public Presence presence(String habitat) {
        boolean tag = habitat.startsWith("#");
        String id = tag ? habitat.substring(1) : habitat;
        Presence out = Presence.UNKNOWN;
        for (Places kind : tag ? List.of(biomeTags, structureTags) : List.of(dimensions, biomes, structures)) {
            Presence p = kind.of(id);
            if (p == Presence.PRESENT) return p;
            if (p == Presence.ABSENT) out = p;
        }
        return out;
    }

    /** Whether a creature can ever spawn in this world, given its page's habitat. */
    public boolean canSpawn(String entity, List<String> habitat) {
        if (naturalSpawns.contains(entity) || habitat.isEmpty()) return true;
        for (String h : habitat) if (presence(h) != Presence.ABSENT) return true;
        return false;
    }
}
