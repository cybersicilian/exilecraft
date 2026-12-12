package com.cybersicilian.exile_core.hints;

import net.minecraft.world.item.ItemStack;

/**
 * A block entity that a Ponder scene can show at work (#2544). Blocks such as a carving, a knapping surface or a
 * clay blank draw only what their block entity holds, so a scene that places one shows nothing until it holds
 * something. Each beat of a scene calls {@link #pose} on the block it points at with the item in the scene's hand, and
 * the block takes the look that use gives it in play: laid stock, a first cut, a struck blank.
 *
 * <p>Runs in Ponder's own client-side world: there is no player and no server, so an implementation changes only its
 * own fields, reuses the same rules the real use does, and does nothing (returns false) for an item that does not
 * apply or rule data the client has not got.
 */
public interface ScenePose {
    /** Takes the look {@code used} gives this block in play; false when it changed nothing. */
    boolean pose(ItemStack used);
}
