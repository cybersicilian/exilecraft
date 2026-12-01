package com.cybersicilian.exile_core.combat;

import com.cybersicilian.exile.rules.Scaling;
import com.cybersicilian.exile_core.mixin.RangedAttributeAccess;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;

/**
 * Raises vanilla's 1024 ceiling on max health to {@link Scaling#MAX_HEALTH_CEILING} (#1020). Vanilla clamps
 * {@code generic.max_health} to 1024 whenever it computes the value, so the Slag Regent's 1400 and every party-scaled
 * boss past 1024 (the Gale Orrery is 1560 for four, an invasion leader x3 more) were quietly flattened; nothing in the
 * pack lifted it (Apothic Attributes leaves attribute ranges alone; AttributeFix, which does, is not in the pack).
 * Runs at mod construction on both sides, before any entity computes its health, so the client's health bars agree.
 * It only ever raises the ceiling, so a mod that sets a higher one keeps it. Everything in the pack that reads max
 * health takes a ratio (boss bars, HUD plates, the roster) or scales with it (coin drops), so nothing assumes 1024.
 */
public final class HealthCeiling {
    private HealthCeiling() {}

    static void lift() {
        Attribute health = Attributes.MAX_HEALTH.value();
        if (health instanceof RangedAttribute ranged && ranged.getMaxValue() < Scaling.MAX_HEALTH_CEILING) {
            ((RangedAttributeAccess) ranged).exile$setMaxValue(Scaling.MAX_HEALTH_CEILING);
        }
    }
}
