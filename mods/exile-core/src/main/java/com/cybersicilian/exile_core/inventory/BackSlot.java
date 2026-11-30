package com.cybersicilian.exile_core.inventory;

import java.util.function.BiPredicate;
import java.util.function.Function;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * What an entity wears on its back: the one slot a pack (a backpack, or the elytra) goes in. The accessory mod fills
 * it in (Curios' {@code back} slot, {@code compat/CuriosAccessories}); without one, nothing is worn there. Both sides.
 */
public final class BackSlot {
    private static volatile Function<LivingEntity, ItemStack> source = e -> ItemStack.EMPTY;
    private static volatile BiPredicate<Player, ItemStack> wearer = (p, s) -> false;

    private BackSlot() {}

    /** Sets where the back slot lives; called once during setup by the accessory mod's compat. */
    public static void provide(Function<LivingEntity, ItemStack> back) { source = back; }

    /**
     * Sets how a stack is put on: {@code wear} moves one of it into the empty back slot (on the server; on the client
     * it only answers whether it would) and says whether it did.
     */
    public static void provideWear(BiPredicate<Player, ItemStack> wear) { wearer = wear; }

    /** The stack worn on the back, or empty. The live stack: changing it changes what is worn. */
    public static ItemStack get(LivingEntity entity) {
        ItemStack stack = entity == null ? ItemStack.EMPTY : source.apply(entity);
        return stack == null ? ItemStack.EMPTY : stack;
    }

    /** Puts one of the stack on an empty back; true when it went (or, on the client, would go) there. */
    public static boolean wear(Player player, ItemStack stack) {
        if (player == null || stack.isEmpty() || !get(player).isEmpty()) return false;
        return wearer.test(player, stack);
    }
}
