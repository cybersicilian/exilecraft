package com.cybersicilian.exile_core.heat;

import com.cybersicilian.exile.rules.forging.ForgeHeat;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.world.item.ItemStack;

/**
 * The shared item heat query, beside {@link Heat}'s block heat: how hot a carried stack is right now, for systems that
 * treat hot things differently without knowing whose heat it is (a belt body that will not carry hot metal, #2617).
 * The mod that heats items registers a {@link Reader} (Exile Tinkers: its forge's {@code exile_tinkers:heat}); a
 * stack no reader knows is at the air's heat.
 */
public final class ItemHeat {
    /** One mod's reading of its own heat on a stack, in Celsius; {@link ForgeHeat#AMBIENT} when it carries none. */
    @FunctionalInterface
    public interface Reader {
        double celsius(ItemStack stack, long gameTime);
    }

    private static final List<Reader> READERS = new CopyOnWriteArrayList<>();

    private ItemHeat() {}

    /** Adds a reader; the hottest reading wins. Call during mod construction. */
    public static void register(Reader reader) {
        READERS.add(reader);
    }

    /** A stack's temperature at {@code gameTime}, Celsius; the air's when no reader knows it. */
    public static double celsius(ItemStack stack, long gameTime) {
        double t = ForgeHeat.AMBIENT;
        if (stack.isEmpty()) return t;
        for (Reader r : READERS) t = Math.max(t, r.celsius(stack, gameTime));
        return t;
    }

    /** Whether the stack is too hot to touch ({@link ForgeHeat#COLD} or above): metal hot from the forge. */
    public static boolean hot(ItemStack stack, long gameTime) {
        return !READERS.isEmpty() && celsius(stack, gameTime) >= ForgeHeat.COLD;
    }
}
