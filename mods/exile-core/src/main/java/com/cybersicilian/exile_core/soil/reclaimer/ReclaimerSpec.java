package com.cybersicilian.exile_core.soil.reclaimer;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.google.gson.JsonObject;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.registries.datamaps.builtin.Compostable;
import net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps;

/**
 * What the reclaimer (#2349) takes and gives, from its definition's {@code properties.reclaimer} block, with defaults
 * when it names none. Sewage ({@link #SEWAGE}) settles into water and a unit of solids; scraps (the digester's
 * {@link #SCRAPS} tag, or anything that composts at its compost chance) rot into solids; the sludge item (the biogas
 * digester's bone meal) is kept apart. The press makes one {@link Product} from solids and sludge.
 */
record ReclaimerSpec(Fluid water, int waterPerSewage, int load, Item sludge, Product fertiliser, Product soil) {
    /** {@code exile_core:sewage}: settles into water and solids. */
    static final TagKey<Item> SEWAGE = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "sewage"));
    /** {@code exile_core:digester_feed}: scraps worth a whole unit of solids, the same list the biogas digester rots. */
    static final TagKey<Item> SCRAPS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "digester_feed"));

    /** One pressing: {@code solids} and {@code sludge} make one {@code item}; empty item when its mod is absent. */
    record Product(Item item, int solids, int sludge) {
        boolean present() { return item != Items.AIR; }

        static Product of(JsonObject j, String key, String item, int solids, int sludge) {
            JsonObject o = GsonHelper.getAsJsonObject(j, key, new JsonObject());
            return new Product(ReclaimerSpec.item(GsonHelper.getAsString(o, "item", item)), Math.max(1, GsonHelper.getAsInt(o, "solids", solids)),
                    Math.max(0, GsonHelper.getAsInt(o, "sludge", sludge)));
        }
    }

    static ReclaimerSpec of(ResourceLocation definition) {
        JsonObject j = MultiblockTable.INSTANCE.get(definition)
                .map(d -> GsonHelper.getAsJsonObject(d.properties(), "reclaimer", new JsonObject())).orElseGet(JsonObject::new);
        ResourceLocation waterId = ResourceLocation.tryParse(GsonHelper.getAsString(j, "water", "minecraft:water"));
        Fluid water = waterId == null ? Fluids.WATER : BuiltInRegistries.FLUID.get(waterId);
        Item sludge = item(GsonHelper.getAsString(j, "sludge", "minecraft:bone_meal"));
        return new ReclaimerSpec(water == Fluids.EMPTY ? Fluids.WATER : water, Math.max(0, GsonHelper.getAsInt(j, "water_per_sewage", 250)),
                Math.max(1, GsonHelper.getAsInt(j, "load", 64)), sludge == Items.AIR ? Items.BONE_MEAL : sludge,
                Product.of(j, "fertiliser", "createbiomass:mechanical_fertilizer", 2, 1), Product.of(j, "soil", "farmersdelight:rich_soil", 8, 0));
    }

    private static Item item(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? Items.AIR : BuiltInRegistries.ITEM.getOptional(rl).orElse(Items.AIR);
    }

    /** What one of {@code stack} is to the reclaimer. */
    enum Kind { SEWAGE, SCRAPS, SLUDGE, NONE }

    Kind kind(ItemStack stack) {
        if (stack.isEmpty()) return Kind.NONE;
        if (stack.is(SEWAGE)) return Kind.SEWAGE;
        if (stack.is(sludge)) return Kind.SLUDGE;
        return solids(stack) > 0 ? Kind.SCRAPS : Kind.NONE;
    }

    /** Solids one scrap adds: 1 for {@link #SCRAPS}, else its compost chance. */
    static float solids(ItemStack stack) {
        if (stack.is(SCRAPS)) return 1f;
        Compostable c = stack.getItemHolder().getData(NeoForgeDataMaps.COMPOSTABLES);
        return c == null ? 0f : Math.max(0f, c.chance());
    }

    /** The pressing a Press option picks (0 fertiliser, 1 soil). */
    Product product(int option) { return option == 1 ? soil : fertiliser; }
}
