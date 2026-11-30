package com.cybersicilian.exile_core.food.kitchen;

import com.cybersicilian.exile_core.data.FoodTable;
import com.cybersicilian.exile_core.food.Cooking;
import com.cybersicilian.exile_core.food.ExileFood;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Hand work on another mod's kitchen surface (#708): Farmer's Delight's cutting board, Ube's Delight's baking mat,
 * Meadow's cheese form. Those mods make the result inside a call that names the player and hand it out somewhere
 * deeper that doesn't, so a mixin opens the work with {@link #begin} where the player is known, and the deeper
 * mixin calls {@link #made} on each result. A result counts only once (not already stamped), only if it is food (in
 * the food table or edible: an axe stripping a log on the board trains nothing) unless the caller knows it is the
 * surface's dish (a cheese wheel), and only on the tick the work began (a hopper or a machine later names no one).
 * It goes through {@link Cooking#dishCooked}: the stamp and Cooking XP.
 */
public final class SurfaceWork {
    /** Cooking XP per item made, by job (DESIGN-CALLS, core-b wave 3). */
    public static final double CUT_XP = 1.0, ROLL_XP = 2.0, PRESS_XP = 4.0;

    private record Worker(ServerPlayer player, long tick) {}

    private static final ThreadLocal<Worker> WORKER = new ThreadLocal<>();

    private SurfaceWork() {}

    public static void begin(Player player) {
        if (player instanceof ServerPlayer p) WORKER.set(new Worker(p, p.level().getGameTime()));
        else WORKER.remove();
    }

    public static void end() { WORKER.remove(); }

    /** {@code result} was just made by the open work: stamp it and pay the worker, if this is theirs and food. */
    public static void made(ItemStack result, Level level, double xp) { made(result, level, xp, false); }

    /** As {@link #made(ItemStack, Level, double)}; {@code dish} when the caller knows the result is the surface's dish. */
    public static void made(ItemStack result, Level level, double xp, boolean dish) {
        Worker w = WORKER.get();
        if (w == null || level.isClientSide() || w.tick() != level.getGameTime() || w.player().level() != level) return;
        if (result.isEmpty() || result.has(ExileFood.STAMP.get())) return;
        if (!dish && FoodTable.INSTANCE.entry(result.getItem()) == null && !result.has(DataComponents.FOOD)) return;
        Cooking.dishCooked(w.player(), result, level, xp);
    }
}
