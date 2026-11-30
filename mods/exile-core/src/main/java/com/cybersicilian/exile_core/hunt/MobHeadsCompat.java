package com.cybersicilian.exile_core.hunt;

import com.cybersicilian.exile_core.ExileCore;
import com.serilum.justmobheads_common_neoforge.util.HeadData;
import com.serilum.justmobheads_common_neoforge.util.MobHeads;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * The only class that names Just Mob Heads (load it only when the mod is present). Its heads are vanilla player heads
 * with a texture per mob, and per variant (a black horse, a tabby cat); they cover vanilla mobs only. Its own random
 * drops are off in the pack ({@code config/serilum/justmobheads.json}); a trophy is its only source.
 */
final class MobHeadsCompat {
    private static boolean warned;

    private MobHeadsCompat() {}

    /** The Just Mob Heads head for a vanilla mob, or empty when it has none. */
    static ItemStack head(LivingEntity victim) {
        if (!"minecraft".equals(BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).getNamespace())) return ItemStack.EMPTY;
        try {
            String name = MobHeads.getName(victim);
            if (name == null || HeadData.headTextureData == null || !HeadData.headTextureData.containsKey(name)) return ItemStack.EMPTY;
            ItemStack head = MobHeads.getMobHead(name, 1);
            return head == null ? ItemStack.EMPTY : head;
        } catch (RuntimeException | LinkageError e) {
            if (!warned) {
                warned = true;
                ExileCore.LOGGER.warn("Just Mob Heads did not give a head ({}); hunt trophies fall back to banners", e.toString());
            }
            return ItemStack.EMPTY;
        }
    }
}
