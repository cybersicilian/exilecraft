package com.cybersicilian.exile_core.body;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;

/** Optional vehicle adapter: unknown hulls and missing damage state fail closed. */
final class FathomHull {
    private static final ResourceLocation SUBMARINE = ResourceLocation.parse("alexscaves:submarine");

    private FathomHull() {}

    static boolean leaking(Entity vehicle) {
        if (!SUBMARINE.equals(BuiltInRegistries.ENTITY_TYPE.getKey(vehicle.getType())) || !vehicle.isAlive()) return true;
        CompoundTag state = vehicle.saveWithoutId(new CompoundTag());
        return !state.contains("DamageLevel", Tag.TAG_INT) || leakingLevel(state.getInt("DamageLevel"));
    }

    // The submarine ejects its passengers at damage level 4; 1–3 remain repairable and sealed.
    static boolean leakingLevel(int damage) {
        return damage < 0 || damage >= 4;
    }
}
