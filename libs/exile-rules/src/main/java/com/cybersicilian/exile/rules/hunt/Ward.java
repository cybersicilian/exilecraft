package com.cybersicilian.exile.rules.hunt;

import com.cybersicilian.exile.rules.Pos;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The trophies mounted in one place (a settlement), and the species they ward off (#299). A mounted trophy stops its
 * species spawning naturally there: {@link #wards} is one set lookup, so the spawn check costs nothing per tick.
 * Several trophies of one species may hang in a town; the ward holds while any of them does. Species are entity type
 * ids; nothing here knows Minecraft.
 */
public final class Ward {
    /** Players this close to a mounted trophy see that species' weaknesses. */
    public static final int REVEAL_RADIUS = 16;

    private final Map<String, Set<Pos>> bySpecies = new HashMap<>();
    private final Map<Pos, String> byPos = new LinkedHashMap<>();

    /** Mounts a trophy of {@code species} at {@code pos}, replacing whatever trophy was there. */
    public void mount(String species, Pos pos) {
        unmount(pos);
        byPos.put(pos, species);
        bySpecies.computeIfAbsent(species, k -> new HashSet<>()).add(pos);
    }

    /** Takes down the trophy at {@code pos}; returns its species, or empty when none hung there. */
    public Optional<String> unmount(Pos pos) {
        String species = byPos.remove(pos);
        if (species == null) return Optional.empty();
        Set<Pos> at = bySpecies.get(species);
        at.remove(pos);
        if (at.isEmpty()) bySpecies.remove(species);
        return Optional.of(species);
    }

    /** True when at least one trophy of this species is mounted: the spawn check. */
    public boolean wards(String species) {
        return bySpecies.containsKey(species);
    }

    /** The species mounted at {@code pos}, if any. */
    public Optional<String> at(Pos pos) {
        return Optional.ofNullable(byPos.get(pos));
    }

    /** Where this species' trophies hang (empty when it is not warded). */
    public Set<Pos> mounts(String species) {
        Set<Pos> at = bySpecies.get(species);
        return at == null ? Set.of() : Set.copyOf(at);
    }

    /**
     * True when a trophy of {@code species} hangs within {@code radius} blocks (straight-line) of {@code pos}. It only
     * looks at that species' own mounts, which are few.
     */
    public boolean near(String species, Pos pos, int radius) {
        Set<Pos> at = bySpecies.get(species);
        if (at == null) return false;
        long r2 = (long) radius * radius;
        for (Pos m : at) {
            long dx = m.x() - pos.x(), dy = m.y() - pos.y(), dz = m.z() - pos.z();
            if (dx * dx + dy * dy + dz * dz <= r2) return true;
        }
        return false;
    }

    /** Every warded species. */
    public Set<String> species() {
        return Set.copyOf(bySpecies.keySet());
    }

    /** Every mount, position to species, in mounting order: the save format. */
    public Map<Pos, String> all() {
        return Map.copyOf(byPos);
    }

    public boolean isEmpty() {
        return byPos.isEmpty();
    }
}
