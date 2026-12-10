package com.cybersicilian.exile_tinkers.bridge.gembonus;

import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import dev.shadowsoffire.apotheosis.socket.gem.GemInstance;
import dev.shadowsoffire.apotheosis.socket.gem.bonus.GemBonus;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** The gems an entity wears or wields (armour and the main hand) whose bonus is of one type. */
public final class WornGems {
    /** One socketed gem and its bonus. */
    public record Worn<B extends GemBonus>(GemInstance gem, B bonus) {
        /** The bonus's value at this gem's purity. */
        public float value() {
            return bonus instanceof HookBonus hook ? hook.value(gem.purity()) : 0;
        }
    }

    private WornGems() {
    }

    public static <B extends GemBonus> List<Worn<B>> of(LivingEntity who, Class<B> type) {
        List<Worn<B>> out = new ArrayList<>();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (!slot.isArmor() && slot != EquipmentSlot.MAINHAND) {
                continue;
            }
            ItemStack stack = who.getItemBySlot(slot);
            if (stack.isEmpty() || SocketHelper.getSockets(stack) == 0) {
                continue;
            }
            SocketHelper.getGems(stack).streamValidGems().forEach(gem -> gem.getBonus()
                    .filter(type::isInstance).ifPresent(b -> out.add(new Worn<>(gem, type.cast(b)))));
        }
        return out;
    }

    /** The largest value among the worn gems of this type, 0 with none. */
    public static float max(LivingEntity who, Class<? extends HookBonus> type) {
        float best = 0;
        for (Worn<? extends HookBonus> w : of(who, type)) {
            best = Math.max(best, w.value());
        }
        return best;
    }
}
