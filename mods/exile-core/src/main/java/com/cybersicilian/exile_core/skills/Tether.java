package com.cybersicilian.exile_core.skills;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Pins a creature where it stands by taking its own pace to nothing, under a named modifier that saves with it, and
 * frees it again (#3461: Riding's Ground Tie, Husbandry's Knee Halter). Each verb pins under its own id, so freeing one
 * never frees another. The creature still turns, eats and looks about; it does not walk off.
 */
public final class Tether {
    private Tether() {}

    public static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("exile_core", path); }

    /** Pins {@code e} under {@code id}; false when it has no pace to take or is already pinned so. */
    public static boolean pin(LivingEntity e, ResourceLocation id) {
        AttributeInstance speed = e.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null || speed.hasModifier(id)) return false;
        speed.addPermanentModifier(new AttributeModifier(id, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        if (e instanceof net.minecraft.world.entity.Mob mob) mob.getNavigation().stop();
        return true;
    }

    /** Frees {@code e} from the pin under {@code id}; false when it was not pinned so. */
    public static boolean free(LivingEntity e, ResourceLocation id) {
        AttributeInstance speed = e.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null || !speed.hasModifier(id)) return false;
        speed.removeModifier(id);
        return true;
    }

    public static boolean pinned(LivingEntity e, ResourceLocation id) {
        AttributeInstance speed = e.getAttribute(Attributes.MOVEMENT_SPEED);
        return speed != null && speed.hasModifier(id);
    }
}
