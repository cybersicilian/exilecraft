package com.cybersicilian.exile_core.geo.bore;

import com.cybersicilian.exile_core.bestiary.GemStacks;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/**
 * What the Deep Bore (#2347) brings up, from its definition's {@code properties.deep_bore} block: the rubble every cut
 * gives, the share of cuts a lens turns to its ore ({@link #oreShare}), and the lenses. A lens accepts a retained material sample or a cut gem named by
 * its Apotheosis gem id ({@link GemStacks#gem}) or an exact item id; it brings up either an ore (spoil) or a fluid.
 */
record BoreSpec(List<Item> rubble, double oreShare, List<Lens> lenses) {
    /** A sample is an exact item, separate from the existing gem and legacy item matchers. */
    record Lens(String gem, String sample, Item spoil, Fluid fluid, int mb) {
        boolean fluidLens() { return fluid != Fluids.EMPTY; }

        boolean isSample(ItemStack stack) {
            return !sample.isEmpty() && !stack.isEmpty()
                    && sample.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        }

        boolean matches(ItemStack stack) {
            if (isSample(stack)) return true;
            if (gem.isEmpty() || stack.isEmpty()) return false;
            if (GemStacks.gem(stack).map(gem::equals).orElse(false)) return true;
            return gem.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        }
    }

    static BoreSpec of(ResourceLocation definition) {
        JsonObject j = MultiblockTable.INSTANCE.get(definition)
                .map(d -> GsonHelper.getAsJsonObject(d.properties(), "deep_bore", new JsonObject())).orElseGet(JsonObject::new);
        List<Item> rubble = new ArrayList<>();
        for (JsonElement e : GsonHelper.getAsJsonArray(j, "rubble", new JsonArray())) {
            Item it = item(e.getAsString());
            if (it != Items.AIR) rubble.add(it);
        }
        if (rubble.isEmpty()) rubble.add(Items.COBBLED_DEEPSLATE);
        List<Lens> lenses = new ArrayList<>();
        for (JsonElement e : GsonHelper.getAsJsonArray(j, "lenses", new JsonArray())) {
            if (!e.isJsonObject()) continue;
            JsonObject o = e.getAsJsonObject();
            String gem = GsonHelper.getAsString(o, "gem", "");
            String sample = GsonHelper.getAsString(o, "sample", "");
            if (gem.isEmpty() && sample.isEmpty()) continue;
            Item spoil = item(GsonHelper.getAsString(o, "spoil", ""));
            ResourceLocation fid = ResourceLocation.tryParse(GsonHelper.getAsString(o, "fluid", ""));
            Fluid fluid = fid == null || fid.getPath().isEmpty() ? Fluids.EMPTY : BuiltInRegistries.FLUID.get(fid);
            if (spoil == Items.AIR && fluid == Fluids.EMPTY) continue;
            lenses.add(new Lens(gem, sample, spoil, fluid, Math.max(1, GsonHelper.getAsInt(o, "mb", 250))));
        }
        return new BoreSpec(List.copyOf(rubble), Math.max(0, Math.min(1, GsonHelper.getAsDouble(j, "ore_share", 0.25))), List.copyOf(lenses));
    }

    private static Item item(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null || rl.getPath().isEmpty() ? Items.AIR : BuiltInRegistries.ITEM.getOptional(rl).orElse(Items.AIR);
    }

    /** The lens {@code stack} is, if any. */
    Optional<Lens> lens(ItemStack stack) {
        for (Lens l : lenses) if (l.matches(stack)) return Optional.of(l);
        return Optional.empty();
    }

    /** One cut's spoil through {@code lens} (or none): its ore on {@link #oreShare} of cuts, else rubble. */
    Item roll(Optional<Lens> lens, RandomSource random) {
        if (lens.isPresent() && lens.get().spoil() != Items.AIR && random.nextDouble() < oreShare) return lens.get().spoil();
        return rubble.get(random.nextInt(rubble.size()));
    }
}
