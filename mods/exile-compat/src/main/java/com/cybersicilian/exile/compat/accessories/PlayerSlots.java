package com.cybersicilian.exile.compat.accessories;

import com.cybersicilian.exile.rules.Accessories;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.world.entity.EntityType;

/**
 * The player's accessory slot kinds cut to the pack's list ({@link Accessories#PLAYER_SLOTS}; Ian, 2026-11-30). The
 * Accessories mod builds each entity's slot map from every mod's data and code (its own twelve kinds, the Aether's,
 * every Curios slot its compatibility layer carries over); for the player the map is filtered on the way out, so a slot
 * kind any mod adds later never reaches the player either. Other entities keep theirs.
 */
public final class PlayerSlots {
    /** The Accessories Compatibility Layer's name for Curios' {@code curio} slot (its {@code addPocketSlot} option). */
    static final String POCKET = "pocket";

    /** The last map in and out, per side (0 server, 1 client): the loader hands out the same map until a reload. */
    private static final Object[] lastIn = new Object[2];
    private static final Object[] lastOut = new Object[2];

    private PlayerSlots() {}

    public static boolean kept(String name) {
        return Accessories.playerHas(name) || POCKET.equals(name);
    }

    /** {@code slots} for {@code type}: unchanged for any entity but the player, cut to the pack's kinds for it. */
    public static <V> Map<String, V> filter(boolean client, EntityType<?> type, Map<String, V> slots) {
        if (type != EntityType.PLAYER || slots == null) return slots;
        int side = client ? 1 : 0;
        synchronized (lastIn) {
            if (lastIn[side] == slots) {
                @SuppressWarnings("unchecked") Map<String, V> cached = (Map<String, V>) lastOut[side];
                return cached;
            }
            Map<String, V> out = new LinkedHashMap<>();
            slots.forEach((name, slot) -> { if (kept(name)) out.put(name, slot); });
            Map<String, V> frozen = Collections.unmodifiableMap(out);
            lastIn[side] = slots;
            lastOut[side] = frozen;
            return frozen;
        }
    }
}
