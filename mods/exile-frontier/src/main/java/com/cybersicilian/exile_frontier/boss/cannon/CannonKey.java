package com.cybersicilian.exile_frontier.boss.cannon;

import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

/**
 * The four Reach keys the Stellar Cannon's chargers take (#1962), one from each Reach boss's first kill (Escapement,
 * Crucible Wyrm, Arc Tyrant, Prism Choir; the drops are #2284's lane). The chargers do not care which cradle takes
 * which key, only that the four are different.
 */
public enum CannonKey {
    MOTION("key_of_motion"),
    HEAT("key_of_heat"),
    CURRENT("key_of_current"),
    LIGHT("key_of_light");

    private final String path;

    CannonKey(String path) {
        this.path = path;
    }

    /** The item's path in exile_frontier. */
    public String path() {
        return path;
    }

    /** Lower-case name, as saved and as hint subjects ("motion", "heat", ...). */
    public String word() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    public static Optional<CannonKey> of(ItemStack stack) {
        if (stack.isEmpty()) {
            return Optional.empty();
        }
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!"exile_frontier".equals(id.getNamespace())) {
            return Optional.empty();
        }
        for (CannonKey k : values()) {
            if (k.path.equals(id.getPath())) {
                return Optional.of(k);
            }
        }
        return Optional.empty();
    }

    public static Optional<CannonKey> byWord(String word) {
        for (CannonKey k : values()) {
            if (k.word().equals(word)) {
                return Optional.of(k);
            }
        }
        return Optional.empty();
    }
}
