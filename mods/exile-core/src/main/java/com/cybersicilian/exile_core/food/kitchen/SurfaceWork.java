package com.cybersicilian.exile_core.food.kitchen;

import com.cybersicilian.exile_core.contamination.LandContamination;
import com.cybersicilian.exile_core.data.FoodTable;
import com.cybersicilian.exile_core.food.Cooking;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.GrownWhere;
import com.cybersicilian.exile_core.food.Vessels;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Hand work on another mod's kitchen surface (#708): Farmer's Delight's cutting board, Ube's Delight's baking mat,
 * Meadow's cheese form. Those mods make the result inside a call that names the player and hand it out somewhere
 * deeper that doesn't, so a mixin opens the work with {@link #begin} where the player is known, and the deeper
 * mixin calls {@link #made} on each result. A result counts only once (not already stamped), only if it is food (in
 * the food table or edible: an axe stripping a log on the board trains nothing) unless the caller knows it is the
 * surface's dish (a cheese wheel), and only on the tick the work began (a hopper or a machine later names no one).
 * It goes through {@link Cooking#dishCooked}: the stamp and Cooking XP.
 *
 * <p>A hot surface cooks on its own and names no player at all (#3327: Farmer's Delight's skillet and stove, which
 * drop what they cook into the world). There the mixin opens the work with {@link #beginHot} on the block entity as
 * its cooking pass starts and names the raw item with {@link #cooking}; each dish dropped during the pass keeps the
 * raw item's loads, is stamped, and pays the surface's cook ({@link Vessels#cookOf}: the last player to use it, when
 * awake and online; otherwise the dish is stamped at grade 0 and nobody is paid).
 */
public final class SurfaceWork {
    /** Cooking XP per item made, by job (DESIGN-CALLS, core-b wave 3). */
    public static final double CUT_XP = 1.0, ROLL_XP = 2.0, PRESS_XP = 4.0;

    private record Worker(ServerPlayer player, long tick) {}

    private static final ThreadLocal<Worker> WORKER = new ThreadLocal<>();

    private static final class Hot {
        final BlockEntity surface;
        final long tick;
        @Nullable ItemStack raw;

        Hot(BlockEntity surface, long tick) { this.surface = surface; this.tick = tick; }
    }

    private static final ThreadLocal<Hot> HOT = new ThreadLocal<>();

    private SurfaceWork() {}

    /** A hot surface's cooking pass begins (server side only; a client pass opens nothing). */
    public static void beginHot(BlockEntity surface) {
        Level level = surface.getLevel();
        if (level == null || level.isClientSide()) HOT.remove();
        else HOT.set(new Hot(surface, level.getGameTime()));
    }

    /** The raw item the open hot pass is cooking now; the next dish dropped is made from it. */
    public static void cooking(ItemStack raw) {
        Hot h = HOT.get();
        if (h != null) h.raw = raw;
    }

    public static void endHot() { HOT.remove(); }

    public static void begin(Player player) {
        if (player instanceof ServerPlayer p) WORKER.set(new Worker(p, p.level().getGameTime()));
        else WORKER.remove();
    }

    public static void end() { WORKER.remove(); }

    /** {@code result} was just made by the open work: stamp it and pay the worker, if this is theirs and food. */
    public static void made(ItemStack result, Level level, double xp) { made(result, level, xp, false); }

    /** As {@link #made(ItemStack, Level, double)}; {@code dish} when the caller knows the result is the surface's dish. */
    public static void made(ItemStack result, Level level, double xp, boolean dish) {
        Hot h = HOT.get();
        if (h != null) {
            if (!level.isClientSide() && h.tick == level.getGameTime() && h.surface.getLevel() == level) cooked(h, result, level);
            return;
        }
        Worker w = WORKER.get();
        if (w == null || level.isClientSide() || w.tick() != level.getGameTime() || w.player().level() != level) return;
        if (result.isEmpty() || result.has(ExileFood.STAMP.get())) return;
        if (!dish && FoodTable.INSTANCE.entry(result.getItem()) == null && !result.has(DataComponents.FOOD)) return;
        Cooking.dishCooked(w.player(), result, level, xp);
    }

    /** A hot surface dropped {@code result}: a dish cooked from the raw item named, not the raw item handed back. */
    private static void cooked(Hot h, ItemStack result, Level level) {
        ItemStack raw = h.raw;
        if (result.isEmpty() || result.has(ExileFood.STAMP.get())) return;
        if (raw != null && ItemStack.isSameItem(result, raw)) return;   // nothing cooked: the stove drops what has no recipe
        if (FoodTable.INSTANCE.entry(result.getItem()) == null && !result.has(DataComponents.FOOD)) return;
        if (raw != null && !raw.isEmpty()) {
            List<ItemStack> from = List.of(raw.copyWithCount(1));
            GrownWhere.carry(result, from);            // a tainted cut fries tainted (#2811)
            LandContamination.carryFrom(result, from); // a hot one comes off hot (#2797)
        }
        Cooking.dishCooked(Vessels.cookOf(h.surface), result, level, null);
    }
}
