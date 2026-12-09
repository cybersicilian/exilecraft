package com.cybersicilian.exile_core.power.digester;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.google.gson.JsonObject;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.registries.datamaps.builtin.Compostable;
import net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps;

/**
 * What a biogas digester eats and makes (#2356), read from the composter's own table and the definition's
 * {@code properties.digester} block, so no feed list of its own: anything that composts rots in the tank at its compost
 * chance, and {@link #RICH} (night soil, rot, rotten flesh) at a whole unit each. Each unit digested gives
 * {@code gas_per_unit} mB of the gas held by {@code gas_bucket} (ChemLib's methane: the pack's gases are fluids) and a
 * share of sludge; every {@code units_per_sludge} units of sludge leave the outlet as one {@code sludge} item
 * (bone meal: the Reclaimer's input, #2349).
 */
final class DigesterFeed {
    /** Feed worth a whole unit whatever its compost chance: {@code data/exile_core/tags/item/digester_feed.json}. */
    static final TagKey<Item> RICH = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "digester_feed"));

    /** The definition's numbers; defaults when it names none. */
    record Spec(ResourceLocation gasBucket, int gasPerUnit, int unitsPerSludge, Item sludge) {
        static final Spec DEFAULT = new Spec(ResourceLocation.fromNamespaceAndPath("chemlib", "methane_bucket"), 250, 4, Items.BONE_MEAL);

        static Spec of(ResourceLocation definition) {
            Optional<JsonObject> o = MultiblockTable.INSTANCE.get(definition)
                    .map(d -> GsonHelper.getAsJsonObject(d.properties(), "digester", new JsonObject()));
            if (o.isEmpty()) return DEFAULT;
            JsonObject j = o.get();
            ResourceLocation bucket = ResourceLocation.tryParse(GsonHelper.getAsString(j, "gas_bucket", DEFAULT.gasBucket().toString()));
            ResourceLocation sludge = ResourceLocation.tryParse(GsonHelper.getAsString(j, "sludge", "minecraft:bone_meal"));
            Item sludgeItem = sludge == null ? Items.BONE_MEAL : BuiltInRegistries.ITEM.get(sludge);
            return new Spec(bucket == null ? DEFAULT.gasBucket() : bucket, Math.max(1, GsonHelper.getAsInt(j, "gas_per_unit", DEFAULT.gasPerUnit())),
                    Math.max(1, GsonHelper.getAsInt(j, "units_per_sludge", DEFAULT.unitsPerSludge())),
                    sludgeItem == Items.AIR ? Items.BONE_MEAL : sludgeItem);
        }

        /** {@code mb} of the gas, or empty when its bucket (and so its fluid) is not in this pack. */
        Optional<FluidStack> gas(int mb) {
            Item bucket = BuiltInRegistries.ITEM.get(gasBucket);
            if (bucket == Items.AIR) return Optional.empty();
            return FluidUtil.getFluidContained(new ItemStack(bucket)).map(f -> f.copyWithAmount(mb));
        }

        /** The gas's bucket, for icons. */
        ItemStack bucket() {
            Item bucket = BuiltInRegistries.ITEM.get(gasBucket);
            return new ItemStack(bucket == Items.AIR ? Items.BUCKET : bucket);
        }
    }

    private DigesterFeed() {}

    /** Units of load one of {@code stack} adds: 1 for rich feed, else its compost chance, 0 when it doesn't rot. */
    static float value(ItemStack stack) {
        if (stack.isEmpty()) return 0f;
        if (stack.is(RICH)) return 1f;
        Compostable c = stack.getItemHolder().getData(NeoForgeDataMaps.COMPOSTABLES);
        return c == null ? 0f : Math.max(0f, c.chance());
    }
}
