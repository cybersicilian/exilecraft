package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.FishingRules;
import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;

/**
 * The Fishing perk nodes that work on any rod, Tide's or vanilla's (#819), beside the catch gates in
 * {@link Fishing}:
 * <ul>
 *   <li>Clean Gut ({@code fishing.clean_gut}): every fish also gives one of each item in
 *       {@code #exile_core:fishing/gut_yield} (fish meal as bone meal, fish oil).</li>
 * </ul>
 * Trophy Mounts is data ({@code exile/perk_uses/tide.json}, {@code exile/furniture/tide.json}).
 */
public final class FishingPerks {
    public static final String CLEAN_GUT = "fishing.clean_gut";
    public static final TagKey<Item> GUT_YIELD = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "fishing/gut_yield"));

    private FishingPerks() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(FishingPerks::onFished);
    }

    private static void onFished(ItemFishedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        for (ItemStack stack : event.getDrops()) {
            FishingRules.Catch kind = Fishing.kindOf(stack);
            if (kind == FishingRules.Catch.FISH && ExileSkills.has(player, CLEAN_GUT)) give(player, gutYield());
        }
    }

    /** One of each item in {@code #exile_core:fishing/gut_yield}. */
    public static List<ItemStack> gutYield() {
        return BuiltInRegistries.ITEM.getTag(GUT_YIELD)
                .map(set -> set.stream().map(Holder::value).map(ItemStack::new).toList()).orElse(List.of());
    }

    private static void give(ServerPlayer player, List<ItemStack> stacks) {
        stacks.forEach(player.getInventory()::placeItemBackInInventory);
    }
}
