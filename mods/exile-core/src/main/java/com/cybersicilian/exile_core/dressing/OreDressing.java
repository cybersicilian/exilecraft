package com.cybersicilian.exile_core.dressing;

import com.cybersicilian.exile.rules.work.Rung;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Hand work takes just the guaranteed fraction of the shared machine recipe. */
public final class OreDressing {
    public static final TagKey<Item> CRUSHED = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("create", "crushed_raw_materials"));
    static final ResourceLocation CRUSHING = ResourceLocation.fromNamespaceAndPath("create", "crushing");
    static final ResourceLocation SPLASHING = ResourceLocation.fromNamespaceAndPath("create", "splashing");

    private OreDressing() {}

    /** A raw ore, by tag: the cheap test, before any recipe is looked up. */
    public static boolean isRaw(ItemStack stack) {
        return OreFlows.all().stream().anyMatch(f -> f.feed(stack, false));
    }

    /** A crushed ore, by tag. */
    public static boolean isCrushed(ItemStack stack) {
        return OreFlows.all().stream().anyMatch(f -> OreFlows.is(stack, f.crushed()));
    }

    /** The crushed ore one raw ore gives on Create's wheels (guaranteed result), or empty when it doesn't break. */
    public static ItemStack handBroken(ServerLevel level, ItemStack raw) {
        for (var f : OreFlows.all()) if (f.feed(raw, false)) return f.breakOre(level, raw);
        return ItemStack.EMPTY;
    }

    /** What one crushed ore washes into at Create's fan (guaranteed result), or empty when it doesn't wash. */
    public static ItemStack handWashed(ServerLevel level, ItemStack crushed) {
        for (var f : OreFlows.all()) if (OreFlows.is(crushed, f.crushed())) return f.separate(level, crushed);
        return ItemStack.EMPTY;
    }

    /** A field mesh retains two thirds of the heavy fraction. Keep the full batch for the planted box. */
    public static int sampleCount(int heavy) { return heavy * 2 / 3; }

    public static ItemStack sample(ItemStack heavy) {
        int count = sampleCount(heavy.getCount());
        return count > 0 ? heavy.copyWithCount(count) : ItemStack.EMPTY;
    }

    public static boolean breaks(ServerLevel level, ItemStack raw) {
        return !handBroken(level, raw).isEmpty();
    }

    public static boolean washes(ServerLevel level, ItemStack crushed) {
        return !handWashed(level, crushed).isEmpty();
    }

    /** The crushed ore one raw ore gives at {@code rung}. */
    public static ItemStack broken(ServerLevel level, ItemStack raw, Rung rung) {
        return at(handBroken(level, raw), rung);
    }

    /** What one crushed ore washes into at {@code rung}. */
    public static ItemStack washed(ServerLevel level, ItemStack crushed, Rung rung) {
        return at(handWashed(level, crushed), rung);
    }

    /** A crushed ore to show as the thing wanted (the tag's first; raw iron when Create is absent). */
    public static ItemStack crushedSample() {
        return BuiltInRegistries.ITEM.getTag(CRUSHED).flatMap(set -> set.stream().findFirst())
                .map(item -> new ItemStack(item.value())).orElseGet(() -> new ItemStack(Items.RAW_IRON));
    }

    /** {@code count} gangue: gravel, the rock that comes away from the ore. */
    public static ItemStack gangue(int count) {
        return count <= 0 ? ItemStack.EMPTY : new ItemStack(Items.GRAVEL, count);
    }

    private static ItemStack at(ItemStack hand, Rung rung) {
        return hand.isEmpty() ? hand : hand.copyWithCount(rung.yield(hand.getCount()));
    }

}
