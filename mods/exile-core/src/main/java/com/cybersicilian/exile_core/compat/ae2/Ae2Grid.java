package com.cybersicilian.exile_core.compat.ae2;

import com.cybersicilian.exile.rules.CraftGrid;
import com.cybersicilian.exile_core.crafting.StationAssignments;
import com.cybersicilian.exile_core.inventory.HandGrid;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;

/**
 * The AE2 crafting terminal is your own grid at a distance (#953, storage family item 4; #96): it makes what your own
 * grid makes ({@link StationAssignments#forOwnGrid}, so a station's recipe still crafts only at its station) and only
 * recipes whose shape fits the grid your perks have opened ({@link CraftGrid#handRing}; a shape may sit anywhere in the
 * 3x3, as {@link CraftGrid} slides it). {@code CraftingTermGridMixin} asks here when the menu shows its result and when
 * the result slot crafts. The client keeps AE2's answer; the server's result is the one synced and taken. Names no
 * AE2 class, so its GameTest runs without AE2.
 */
public final class Ae2Grid {
    private Ae2Grid() {}

    /** {@code found} if {@code player}'s own grid may make it from {@code input}, the hand's pick among the matches, else empty. */
    public static Optional<RecipeHolder<CraftingRecipe>> own(Player player, CraftingInput input, Level level,
                                                             Optional<RecipeHolder<CraftingRecipe>> found) {
        if (!(player instanceof ServerPlayer sp) || found.isEmpty()) return found;
        int ring = CraftGrid.handRing(ExileSkills.granted(sp, HandGrid.GRANT));
        if (input.width() > ring || input.height() > ring) return Optional.empty();
        return StationAssignments.INSTANCE.forOwnGrid(found, level, input);
    }
}
