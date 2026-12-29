package com.cybersicilian.exile_core.skills;

import java.util.ArrayList;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;

/** A taste uses the actual stack. A fitting borrows its stats without minting a tradeable item. */
final class StallTrial {
    private record Bonus(Holder<Attribute> attribute, AttributeModifier modifier) {}
    private record Fitting(EquipmentSlot slot, long expires, ArrayList<Bonus> bonuses) {}
    private static final Map<ServerPlayer, Fitting> active = new WeakHashMap<>();

    private static boolean edible(ItemStack stack) {
        return stack.has(DataComponents.FOOD) || stack.is(Items.POTION);
    }

    private static ArrayList<Bonus> bonuses(ServerPlayer p, ItemStack stack, EquipmentSlot slot) {
        ArrayList<Bonus> effects = new ArrayList<>();
        stack.forEachModifier(slot, (attribute, original) -> {
            if (p.getAttribute(attribute) == null) return;
            var id = ResourceLocation.fromNamespaceAndPath("exile_core", "fitting/" + effects.size());
            effects.add(new Bonus(attribute, new AttributeModifier(id, original.amount(), original.operation())));
        });
        return effects;
    }

    static boolean eligible(ServerPlayer p, ItemStack stack) {
        if (edible(stack)) return true;
        if (active.containsKey(p)) return false;
        var slot = p.getEquipmentSlotForItem(stack);
        return p.getItemBySlot(slot).isEmpty() && !bonuses(p, stack, slot).isEmpty();
    }

    static void tryOne(ServerPlayer p, ItemStack offered) {
        var sample = offered.copyWithCount(1);
        if (edible(sample)) {
            var before = sample.copy();
            var remainder = sample.finishUsingItem(p.level(), p);
            NeoForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Finish(p, before, 0, remainder));
            return;
        }
        var slot = p.getEquipmentSlotForItem(sample);
        var effects = bonuses(p, sample, slot);
        for (var effect : effects) p.getAttribute(effect.attribute()).addTransientModifier(effect.modifier());
        active.put(p, new Fitting(slot, p.level().getGameTime() + 200, effects));
    }

    static void tick(ServerPlayer p) {
        if (active.isEmpty()) return;
        var fitting = active.get(p);
        if (fitting == null || p.level().getGameTime() < fitting.expires() && p.getItemBySlot(fitting.slot()).isEmpty())
            return;
        for (var effect : fitting.bonuses()) {
            var instance = p.getAttribute(effect.attribute());
            if (instance != null) instance.removeModifier(effect.modifier().id());
        }
        active.remove(p);
    }
}
