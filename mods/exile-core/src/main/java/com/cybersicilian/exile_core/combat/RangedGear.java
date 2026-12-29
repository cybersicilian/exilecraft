package com.cybersicilian.exile_core.combat;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;

/** Shared by both sides. Only a launcher with a known arrow release may participate in Barrage. */
public final class RangedGear {
    private RangedGear() {}

    public record Draw(float charge, float power) {
        public static final Draw NONE = new Draw(0, 0);
        public boolean ready() { return power >= 0.1F; }
        public boolean full() { return ready() && charge >= 1.0F; }
    }

    public interface Adapter {
        default boolean bow(ItemStack s) { return false; }
        default boolean crossbow(ItemStack s) { return false; }
        default boolean loaded(ItemStack s) { return false; }
        default int throwTicks(ItemStack s) { return 0; }
        default Draw draw(ItemStack s, Player user, int ticks) { return Draw.NONE; }
        default boolean canRepeat(ItemStack s, Player user) { return false; }
    }

    private static volatile Adapter tools = new Adapter() {};
    public static void register(Adapter adapter) { tools = adapter; }

    public static boolean bow(ItemStack s) { return s.getItem() instanceof BowItem || tools.bow(s); }
    public static boolean crossbow(ItemStack s) { return s.getItem() instanceof CrossbowItem || tools.crossbow(s); }
    public static boolean launcher(ItemStack s) { return bow(s) || crossbow(s); }
    public static boolean loaded(ItemStack s) {
        return s.getItem() instanceof CrossbowItem ? CrossbowItem.isCharged(s) : tools.loaded(s);
    }
    public static int throwTicks(ItemStack s) {
        return s.getItem() instanceof TridentItem ? TridentItem.THROW_THRESHOLD_TIME : tools.throwTicks(s);
    }

    public static Draw draw(ItemStack s, Player user, int ticks) {
        if (ticks <= 0) return Draw.NONE;
        if (s.getItem() instanceof BowItem) {
            float power = BowItem.getPowerForTime(ticks);
            return new Draw(power, power);
        }
        return tools.draw(s, user, ticks);
    }

    public static boolean canRepeat(ItemStack s, Player user) {
        if (s.getItem() instanceof BowItem) return user.getAbilities().instabuild || !user.getProjectile(s).isEmpty();
        return tools.canRepeat(s, user);
    }
}
