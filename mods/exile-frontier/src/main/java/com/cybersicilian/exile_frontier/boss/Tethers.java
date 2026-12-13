package com.cybersicilian.exile_frontier.boss;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Tools that cut what holds another creature (#2050): a tether that isn't a living entity (the Splinter Matriarch's
 * strand pegs) can't be seen by a Tinkers damage module, so it asks here what a melee hit on it is worth. Exile
 * Tinkers registers the test for its Unbinding trait (Shardglass bindings); Frontier names no Tinkers type.
 */
public final class Tethers {
    /** What a hit from an unbinding tool is worth against a tether: double, as Unbinding is against living tethers. */
    public static final float UNBOUND = 2.0F;

    private static final List<Predicate<ItemStack>> UNBINDERS = new CopyOnWriteArrayList<>();

    private Tethers() {
    }

    /** Lets another mod say which of its tools unbind (for example, by a tool trait). */
    public static void registerUnbinder(Predicate<ItemStack> test) {
        UNBINDERS.add(test);
    }

    public static boolean unbinds(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        for (Predicate<ItemStack> test : UNBINDERS) {
            if (test.test(stack)) {
                return true;
            }
        }
        return false;
    }

    /** The multiplier for {@code source} against a tether: {@link #UNBOUND} for a hand-to-hand hit with an unbinding tool. */
    public static float against(DamageSource source) {
        return source.getEntity() instanceof LivingEntity by && source.getDirectEntity() == by
                && unbinds(by.getMainHandItem()) ? UNBOUND : 1.0F;
    }
}
