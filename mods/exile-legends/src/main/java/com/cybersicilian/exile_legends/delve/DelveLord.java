package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile_legends.ExileLegends;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * A delve's lord ({@code Rising.lord}), as a Skyrim tomb's overlord: the fiercest dead of its deepest risen room comes
 * up a head taller, three times as hard to put down, armoured by the grave and hard to shove, with their name shown
 * over them. Draft numbers under rule 10; tune in play.
 */
public final class DelveLord {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID, "delve_lord");
    /** Persistent data flag set on crowned delve lords so Haunts drop carved omens when they fall (#3240). */
    public static final String LORD_TAG = "exile_legends:delve_lord";

    private DelveLord() {
    }

    public static void crown(Mob mob) {
        add(mob, Attributes.MAX_HEALTH, 2.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        add(mob, Attributes.SCALE, 0.3, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        add(mob, Attributes.ARMOR, 6.0, AttributeModifier.Operation.ADD_VALUE);
        add(mob, Attributes.KNOCKBACK_RESISTANCE, 0.6, AttributeModifier.Operation.ADD_VALUE);
        add(mob, Attributes.ATTACK_DAMAGE, 3.0, AttributeModifier.Operation.ADD_VALUE);
        mob.setHealth(mob.getMaxHealth());
        mob.setCustomNameVisible(true);
        mob.getPersistentData().putBoolean(LORD_TAG, true);
    }

    private static void add(Mob mob, Holder<Attribute> attribute, double amount, AttributeModifier.Operation op) {
        AttributeInstance a = mob.getAttribute(attribute);
        if (a != null && !a.hasModifier(ID)) a.addPermanentModifier(new AttributeModifier(ID, amount, op));
    }
}
