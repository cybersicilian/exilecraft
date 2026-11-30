package com.cybersicilian.exile_core.crafting;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * A block entity other than a stump that shows the recipe-card rack (a workshop's table, #1157): it sends its own
 * cards ({@link RackPayloads.Cards} at its position) and handles a picked card. {@link RecipeRack#pick} hands a pick
 * at its position to it, so the rack's screen and messages serve every station.
 */
public interface RackHost {
    /** Handles a card picked on this host's rack; {@code max} was a shift-click. */
    void pickCard(ServerPlayer player, ResourceLocation recipe, boolean max);
}
