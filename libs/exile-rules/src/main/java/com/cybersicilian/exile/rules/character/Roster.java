package com.cybersicilian.exile.rules.character;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * One account's sleepers (docs/characters.md): the characters it keeps, which one is awake, and the rules for adding
 * and retiring them. A sleeper's first id is the account's own UUID, so everything the world kept for the player before
 * characters existed stays with their first character. Exile Core keeps one roster per account and saves it.
 */
public final class Roster {
    /**
     * What the register shows of a sleeper without loading it: who, how they look (their face on the world and server
     * lists), and where they lie.
     */
    public record Sleeper(UUID id, String name, String species, String background, int level, String dimension,
                          int x, int y, int z, long lastAwake, boolean created, Appearance look) {
        public Sleeper {
            name = name == null ? "" : name;
            species = species == null ? "" : species;
            background = background == null ? "" : background;
            dimension = dimension == null ? "" : dimension;
            look = look == null ? Appearance.OWN : look;
        }

        public Sleeper named(String newName, String newSpecies, String newBackground) {
            return new Sleeper(id, newName, newSpecies, newBackground, level, dimension, x, y, z, lastAwake, true, look);
        }
    }

    /** The fewest sleepers an account may keep: the one awake. */
    public static final int MIN_SLOTS = 1;

    private final List<Sleeper> sleepers = new ArrayList<>();
    private UUID awake;

    public List<Sleeper> sleepers() { return Collections.unmodifiableList(sleepers); }

    public UUID awake() { return awake; }

    public Optional<Sleeper> find(UUID id) {
        return sleepers.stream().filter(s -> s.id().equals(id)).findFirst();
    }

    public Optional<Sleeper> awakeSleeper() { return awake == null ? Optional.empty() : find(awake); }

    /** Whether another sleeper fits under {@code slots}. */
    public boolean canAdd(int slots) { return sleepers.size() < Math.max(MIN_SLOTS, slots); }

    /** Adds a sleeper (or replaces the one with its id); the first one added is awake. */
    public void put(Sleeper s) {
        for (int i = 0; i < sleepers.size(); i++) {
            if (sleepers.get(i).id().equals(s.id())) {
                sleepers.set(i, s);
                return;
            }
        }
        sleepers.add(s);
        if (awake == null) awake = s.id();
    }

    /** Marks a kept sleeper awake; false if the roster has no such sleeper. */
    public boolean wake(UUID id) {
        if (find(id).isEmpty()) return false;
        awake = id;
        return true;
    }

    /** Retires a sleeper for good: never the one awake. */
    public boolean retire(UUID id) {
        if (id.equals(awake)) return false;
        return sleepers.removeIf(s -> s.id().equals(id));
    }

    /**
     * Ends a one-pattern sleeper whose death was final, the one awake included: it leaves the roster, and the next
     * sleeper put in it is awake.
     */
    public boolean bury(UUID id) {
        if (id.equals(awake)) awake = null;
        return sleepers.removeIf(s -> s.id().equals(id));
    }

    /** Whether {@code id} may be woken now: kept, made, and not the one already awake. */
    public boolean canWake(UUID id) {
        return !id.equals(awake) && find(id).map(Sleeper::created).orElse(false);
    }
}
