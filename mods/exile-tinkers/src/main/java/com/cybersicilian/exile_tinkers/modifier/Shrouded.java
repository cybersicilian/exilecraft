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
 *
 * <p>Veiled, the ghostveil prefab's born trait (Hexalia, #1497), is the same lever in any light: mobs notice the
 * wearer only at {@value #VEIL_SEEN} of their range, so they lose a veiled player who keeps their distance.
 */
public final class Shrouded {
    public static final ModifierId SHROUDED = new ModifierId(ExileTinkers.id("shrouded"));
    /** The brightest light the shroud still works in. */
    static final int DARK = 7;
    /** How far a mob sees a shrouded wearer in the dark, as a share of its usual range. */
    static final double SEEN = 0.25;
    public static final ModifierId VEILED = new ModifierId(ExileTinkers.id("veiled"));
    /** How far a mob sees a veiled wearer, in any light. */
    static final double VEIL_SEEN = 0.4;

    private Shrouded() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Shrouded::onVisibility);
    }

    /** Players only (#2261): the event fires for every targeting check on any living thing. */
    static void onVisibility(LivingEvent.LivingVisibilityEvent event) {
        if (!(event.getEntity() instanceof net.minecraft.world.entity.player.Player)) {
            return;
        }
        if (hidden(event.getEntity())) {
            event.modifyVisibility(SEEN);
        }
        if (Worn.any(event.getEntity(), VEILED)) {
            event.modifyVisibility(VEIL_SEEN);
        }
    }

    /** Whether the entity wears a shroud and stands in the dark. */
    static boolean hidden(LivingEntity entity) {
        return Worn.any(entity, SHROUDED) && entity.level().getMaxLocalRawBrightness(entity.blockPosition()) <= DARK;
    }
}
