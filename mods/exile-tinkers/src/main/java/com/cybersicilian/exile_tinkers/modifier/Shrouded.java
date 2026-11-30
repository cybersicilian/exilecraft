package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;

/**
 * Shrouded, shadow silk's verb (Alex's Caves, Act 6, #347): darkness worn. While the wearer stands where the light is
 * {@value #DARK} or less, mobs notice them only at a quarter of their usual range, as a creeper head hides its wearer
 * from creepers, but from everything and only in the dark. Hushed hides your sound; this hides your shape. One shrouded
 * piece is enough. The modifier itself is data ({@code tinkering/modifiers/shrouded.json}, no modules).
 */
public final class Shrouded {
    public static final ModifierId SHROUDED = new ModifierId(ExileTinkers.id("shrouded"));
    /** The brightest light the shroud still works in. */
    static final int DARK = 7;
    /** How far a mob sees a shrouded wearer in the dark, as a share of its usual range. */
    static final double SEEN = 0.25;

    private Shrouded() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Shrouded::onVisibility);
    }

    static void onVisibility(LivingEvent.LivingVisibilityEvent event) {
        if (hidden(event.getEntity())) {
            event.modifyVisibility(SEEN);
        }
    }

    /** Whether the entity wears a shroud and stands in the dark. */
    static boolean hidden(LivingEntity entity) {
        return Worn.any(entity, SHROUDED) && entity.level().getMaxLocalRawBrightness(entity.blockPosition()) <= DARK;
    }
}
