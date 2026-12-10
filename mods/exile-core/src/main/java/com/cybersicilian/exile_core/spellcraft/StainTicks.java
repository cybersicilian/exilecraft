package com.cybersicilian.exile_core.spellcraft;

import com.cybersicilian.exile_core.event.EntityTicks;
import net.minecraft.server.level.ServerLevel;
import com.cybersicilian.exile.rules.spellcraft.Stain;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * The world's own stains (docs/progression/spellcraft.md, Stains): rain, snow and water make a creature Wet, which
 * stays a while after it leaves. Once a second per creature, staggered by entity id so a crowd isn't checked in one
 * tick. Through {@link Stains#apply}, so getting wet also douses fire and washes off oil.
 */
final class StainTicks {
    private StainTicks() {}

    private static final int EVERY = 20;

    static void init() {
        EntityTicks.server(LivingEntity.class, StainTicks::tick);
    }

    private static void tick(LivingEntity e, ServerLevel level) {
        if ((e.tickCount + e.getId()) % EVERY != 0 || !e.isAlive()) return;
        if (e.isInWaterRainOrBubble()) Stains.apply(e, Stain.WET);
    }
}
