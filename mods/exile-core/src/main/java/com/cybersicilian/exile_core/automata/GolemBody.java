package com.cybersicilian.exile_core.automata;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;

/**
 * What one golem mod's body needs from the automata, beyond the plain {@link Mob}: whether it is up to work, and how
 * it shows what it is doing. A compat class registers one per entity type (compat/friendsandfoes); anything else gets
 * {@link #PLAIN}, which suits a vanilla golem.
 */
public interface GolemBody {
    /** Up and able to work: not asleep, glued down or turned to a statue. Only an awake golem spends charge. */
    default boolean awake(Mob golem) { return true; }

    /** A cell was slotted; {@code post} is where the golem stands, the place it works from. */
    default void slotted(Mob golem, BlockPos post) {}

    /** Each work step while its cell has charge, awake or not. */
    default void powered(Mob golem) {}

    /** It picked up ({@code true}) or put down its cargo; the cargo sits in its main hand. */
    default void carrying(Mob golem, boolean now) {}

    GolemBody PLAIN = new GolemBody() {};

    static void register(EntityType<?> type, GolemBody body) { Registry.BODIES.put(type, body); }

    static GolemBody of(Mob golem) { return Registry.BODIES.getOrDefault(golem.getType(), PLAIN); }

    final class Registry {
        private static final Map<EntityType<?>, GolemBody> BODIES = new ConcurrentHashMap<>();

        private Registry() {}
    }
}
