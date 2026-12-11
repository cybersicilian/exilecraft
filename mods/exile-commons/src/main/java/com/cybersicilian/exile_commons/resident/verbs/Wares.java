package com.cybersicilian.exile_commons.resident.verbs;

import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.mojang.serialization.JsonOps;
import java.util.Optional;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A {@link ResidentDefinition.Ware} made into an item: its count and its components (read with the world's registries). */
public final class Wares {
    private Wares() {
    }

    public static ItemStack stack(ServerLevel level, ResidentDefinition.Ware ware) {
        Item item = BuiltInRegistries.ITEM.getOptional(ware.item()).orElse(Items.AIR);
        if (item == Items.AIR) return ItemStack.EMPTY;
        ItemStack stack = com.cybersicilian.exile_core.gear.Wares.make(item, Math.max(1, ware.count())); // made whole
        ware.components().flatMap(json -> DataComponentPatch.CODEC
                .parse(RegistryOps.create(JsonOps.INSTANCE, level.registryAccess()), json).result())
                .ifPresent(stack::applyComponents);
        return stack;
    }

    /** Whether the ware is sold in this town: open by its flag elsewhere; here, not when it grows wild around it. */
    public static boolean grownHere(ResidentDefinition.Ware ware, java.util.Set<String> townBiomes) {
        Optional<String> tag = ware.nativeTo();
        return tag.isPresent() && townBiomes.contains(tag.get().startsWith("#") ? tag.get().substring(1) : tag.get());
    }

    /** Whether the ware is sold in a town in this ring: any ring, unless it names one (null: a ringless place). */
    public static boolean inRing(ResidentDefinition.Ware ware, @javax.annotation.Nullable String ring) {
        return ware.ring().isEmpty() || ware.ring().get().equals(ring);
    }
}
