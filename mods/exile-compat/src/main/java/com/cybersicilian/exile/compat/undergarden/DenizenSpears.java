package com.cybersicilian.exile.compat.undergarden;

import com.cybersicilian.exile.compat.ExileCompat;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * What an Undergarden Denizen may throw. The Undergarden's spear AI throws only while the Denizen holds
 * {@code undergarden:spear}, and always launches a fresh spear. The pack cuts that spear for Tinkers' javelin, which
 * Denizens spawn holding (Tinkers mob equipment, {@code undergarden/tinkering/mob_equipment/denizen.json}). So the goal
 * also accepts anything in {@code #exile_compat:denizen_spears}, and the projectile carries a copy of what is held, so
 * the thrown weapon looks like the held one. A mob-thrown spear can't be picked up, so nothing new reaches a player.
 */
public final class DenizenSpears {
    public static final TagKey<Item> TAG =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCompat.MOD_ID, "denizen_spears"));

    private DenizenSpears() {
    }

    /** The stack the thrown spear carries: a copy of the held weapon when it is a Denizen spear, else the mod's own. */
    public static ItemStack thrown(LivingEntity thrower, ItemStack original) {
        ItemStack held = thrower.getMainHandItem();
        return held.is(TAG) ? held.copyWithCount(1) : original;
    }
}
