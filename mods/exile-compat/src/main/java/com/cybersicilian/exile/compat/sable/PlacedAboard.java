package com.cybersicilian.exile.compat.sable;

import com.cybersicilian.exile_core.hints.ExileHints;
import dev.ryanhcode.sable.companion.SableCompanion;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * A block placed aboard a ship ({@value #TRIGGER}, subject: the block): a player places it where a Sable sub-level holds
 * the spot (an assembled Aeronautics or Simulated contraption), so a hint can ask for a part fitted to a ship rather than
 * set down anywhere. The Ender Dragon's Airship asks for levitite this way (#907). Placing a block onto a ship puts it in
 * the sub-level's plot, which {@link SableCompanion#getContaining} answers for.
 */
public final class PlacedAboard {
    public static final String TRIGGER = "exile_core:placed_aboard";

    private PlacedAboard() {}

    public static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer
                || !(e.getLevel() instanceof ServerLevel level)) return;
        if (SableCompanion.INSTANCE.getContaining(level, e.getPos()) == null) return;
        ExileHints.fire(player, TRIGGER, e.getPlacedBlock(), e.getPos());
    }
}
