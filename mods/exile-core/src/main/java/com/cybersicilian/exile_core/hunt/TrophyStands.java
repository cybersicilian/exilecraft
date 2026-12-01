package com.cybersicilian.exile_core.hunt;

import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Trophy stands (#367): blocks that put an item on show, such as Supplementaries' pedestal and statue or Mannequins'
 * mannequin and statue ({@code #exile_core:hunt/trophy_stands}). A trophy held by a stand counts as mounted there, like
 * a placed head or banner. A stand is read without knowing its mod: a {@link Container} directly, anything else
 * through its saved data, where every held item keeps its components. Stands are only read when a trophy goes up,
 * a town is founded or a player looks, never per tick.
 */
public final class TrophyStands {
    private TrophyStands() {}

    /** The first trophy this stand holds, or {@link ItemStack#EMPTY}. */
    public static ItemStack held(BlockEntity stand) {
        if (stand instanceof Container c) {
            for (int i = 0; i < c.getContainerSize(); i++) {
                ItemStack s = c.getItem(i);
                if (HuntTrophies.species(s).isPresent()) return s;
            }
            return ItemStack.EMPTY;
        }
        if (stand.getLevel() == null) return ItemStack.EMPTY;
        HolderLookup.Provider registries = stand.getLevel().registryAccess();
        CompoundTag item = find(stand.saveWithoutMetadata(registries));
        return item == null ? ItemStack.EMPTY : ItemStack.parseOptional(registries, item);
    }

    /** The saved item stack, anywhere in {@code tag}, whose components carry a trophy. */
    @Nullable
    private static CompoundTag find(Tag tag) {
        if (tag instanceof CompoundTag c) {
            if (c.get("components") instanceof CompoundTag comps && comps.contains(HuntTrophies.TROPHY.getId().toString())) return c;
            for (String k : c.getAllKeys()) {
                CompoundTag hit = find(c.get(k));
                if (hit != null) return hit;
            }
        } else if (tag instanceof ListTag l) {
            for (Tag e : l) {
                CompoundTag hit = find(e);
                if (hit != null) return hit;
            }
        }
        return null;
    }
}
