package com.cybersicilian.exile_core.skills;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Ignore the equipped armour's speed penalties for a sprint. Other encumbrance and injuries still apply. */
final class HeavyFrame {
    private static final Map<ServerPlayer, Map<ResourceLocation, AttributeModifier>> PAUSED = new WeakHashMap<>();
    private static final EquipmentSlot[] ARMOUR = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    static void changed(LivingEquipmentChangeEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getSlot().isArmor()) restore(p);
    }

    static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (!p.isSprinting() || p.isSwimming() || p.isPassenger() || !SentinelPerks.plated(p)
                || !ExileSkills.has(p, SuperAndFightWaveOnePerks.HEAVY_FRAME)) {
            restore(p);
            return;
        }
        if (PAUSED.containsKey(p)) return;
        var paused = new HashMap<ResourceLocation, AttributeModifier>();
        var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        for (var slot : ARMOUR) {
            p.getItemBySlot(slot).forEachModifier(slot, (attr, mod) -> {
                if (attr.is(Attributes.MOVEMENT_SPEED) && mod.amount() < 0 && mod.equals(speed.getModifier(mod.id()))) {
                    paused.put(mod.id(), mod);
                    speed.removeModifier(mod.id());
                }
            });
        }
        PAUSED.put(p, paused);
    }

    private static void restore(ServerPlayer p) {
        var paused = PAUSED.remove(p);
        if (paused == null || paused.isEmpty()) return;
        var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        for (var slot : ARMOUR) {
            p.getItemBySlot(slot).forEachModifier(slot, (attr, mod) -> {
                if (attr.is(Attributes.MOVEMENT_SPEED) && mod.equals(paused.get(mod.id())) && !speed.hasModifier(mod.id()))
                    speed.addTransientModifier(mod);
            });
        }
    }
}
