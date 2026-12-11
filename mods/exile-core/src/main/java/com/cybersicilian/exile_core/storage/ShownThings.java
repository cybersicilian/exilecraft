package com.cybersicilian.exile_core.storage;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * What a block holds on show, read without knowing its mod: a pedestal's or shelf's items, a jar's bug, a tank's fish.
 * A {@link Container} gives its items directly; anything else gives them through its saved data, where every held
 * item is a compound with an {@code id} and a {@code count}. A held creature is a saved compound whose {@code id}
 * names an entity type and that has no {@code count} (a jar's or hive's mob). Reading saves the block entity, so it is
 * for a scan or an event, never per tick. Used by trophy stands ({@code hunt/TrophyStands}) and Curating
 * ({@code house/HomeCollections}).
 */
public final class ShownThings {
    private ShownThings() {}

    /** Items held, and creatures kept, by entity type id. */
    public record Shown(List<ItemStack> items, List<ResourceLocation> creatures) {}

    /** Everything {@code be} holds. */
    public static Shown of(BlockEntity be) {
        Shown out = new Shown(new ArrayList<>(), new ArrayList<>());
        boolean container = be instanceof Container;
        if (be instanceof Container c) {
            for (int i = 0; i < c.getContainerSize(); i++) {
                if (!c.getItem(i).isEmpty()) out.items().add(c.getItem(i));
            }
        }
        if (be.getLevel() == null) return out;
        HolderLookup.Provider registries = be.getLevel().registryAccess();
        walk(be.saveWithoutMetadata(registries), registries, !container, out);
        return out;
    }

    /** The first item {@code be} holds that {@code wanted} accepts, or {@link ItemStack#EMPTY}. */
    public static ItemStack first(BlockEntity be, Predicate<ItemStack> wanted) {
        return of(be).items().stream().filter(wanted).findFirst().orElse(ItemStack.EMPTY);
    }

    private static void walk(Tag tag, HolderLookup.Provider registries, boolean items, Shown out) {
        if (tag instanceof CompoundTag c) {
            if (c.contains("id", Tag.TAG_STRING)) {
                ResourceLocation id = ResourceLocation.tryParse(c.getString("id"));
                if (id != null && c.contains("count")) {
                    if (items) ItemStack.parse(registries, c).filter(s -> !s.isEmpty()).ifPresent(out.items()::add);
                    return;
                }
                if (id != null && BuiltInRegistries.ENTITY_TYPE.containsKey(id)) {
                    out.creatures().add(id);
                    return;
                }
            }
            for (String k : c.getAllKeys()) walk(c.get(k), registries, items, out);
        } else if (tag instanceof ListTag l) {
            for (Tag e : l) walk(e, registries, items, out);
        }
    }
}
