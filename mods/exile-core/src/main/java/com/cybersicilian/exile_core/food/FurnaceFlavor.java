package com.cybersicilian.exile_core.food;

import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;

/**
 * A furnace or smoker passes its inputs' flavor on (#3032). Its dish is graded when the cook takes it
 * ({@code FoodEvents.onSmelted}), long after the input is gone, so the furnace keeps a tally of what went into the
 * output slot: items made from a flavoured input ({@link Cooking#flavoured}) and items made in all. An output slot that
 * was empty when a smelt began starts a new tally. The tally lives in the block entity's persistent data, so it outlasts
 * a reload; the output itself carries no mark, so a savoury and a bland potato still bake into one stack.
 */
public final class FurnaceFlavor {
    private static final String KEY = "exile_core:flavor";

    private FurnaceFlavor() {}

    /** One smelt made {@code made} more of the output; {@code fresh} when the output slot was empty before it. */
    public static void smelted(AbstractFurnaceBlockEntity furnace, boolean flavoured, int made, boolean fresh) {
        if (made <= 0) return;
        CompoundTag data = furnace.getPersistentData();
        int[] t = fresh ? new int[2] : tally(data);
        data.putIntArray(KEY, new int[] {t[0] + (flavoured ? made : 0), t[1] + made});
    }

    /** {@code grade} with the flavor of what this furnace's output slot was made from. */
    public static int grade(AbstractFurnaceBlockEntity furnace, int grade) {
        int[] t = tally(furnace.getPersistentData());
        return Cooking.withFlavor(grade, t[0], t[1]);
    }

    /** The furnace whose menu {@code player} has open, or null. */
    @Nullable
    public static AbstractFurnaceBlockEntity open(Player player) {
        for (Slot s : player.containerMenu.slots) {
            if (s.container instanceof AbstractFurnaceBlockEntity furnace) return furnace;
        }
        return null;
    }

    private static int[] tally(CompoundTag data) {
        int[] t = data.getIntArray(KEY);
        return t.length == 2 ? t : new int[2];
    }
}
