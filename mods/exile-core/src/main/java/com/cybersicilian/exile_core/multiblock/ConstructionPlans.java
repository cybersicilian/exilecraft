package com.cybersicilian.exile_core.multiblock;

import com.cybersicilian.exile.rules.multiblock.plan.BlockPlan;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.ToIntFunction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/** One inventory-aware layout for the Ledger, hand building and automated builders. No machine or drone dependency. */
public final class ConstructionPlans {
    private ConstructionPlans() {}

    /** Implemented by plan items. The client asks to change the held page, never to place blocks remotely. */
    public interface Sheet {
        void requestPage(ResourceLocation id);
        boolean shows(ItemStack stack, ResourceLocation id);
    }

    public static BlockPlan resolve(MultiblockDefinition def, ToIntFunction<String> carried) {
        Map<String, List<String>> tags = new HashMap<>();
        return BlockPlan.of(def.pattern(), controllerBlock(def),
                tag -> tags.computeIfAbsent(tag, ConstructionPlans::tagMembers), ConstructionPlans::known, carried);
    }

    /** How many of each block (by id) the player's inventory holds as items. */
    public static Map<String, Integer> carried(Player player) {
        Map<String, Integer> out = new HashMap<>();
        for (ItemStack stack : player.getInventory().items) {
            if (stack.getItem() instanceof BlockItem bi) {
                out.merge(BuiltInRegistries.BLOCK.getKey(bi.getBlock()).toString(), stack.getCount(), Integer::sum);
            }
        }
        return out;
    }

    /** The controller block of a definition whose pattern has no key for its controller cell: {@code properties.plan.controller}. */
    static Optional<String> controllerBlock(MultiblockDefinition def) {
        JsonObject plan = def.section("plan");
        return plan.has("controller") ? Optional.of(plan.get("controller").getAsString()) : Optional.empty();
    }

    private static List<String> tagMembers(String tag) {
        ResourceLocation rl = ResourceLocation.tryParse(tag);
        if (rl == null) return List.of();
        List<String> out = new ArrayList<>();
        for (Holder<Block> h : BuiltInRegistries.BLOCK.getTagOrEmpty(TagKey.create(Registries.BLOCK, rl))) {
            h.unwrapKey().ifPresent(k -> out.add(k.location().toString()));
        }
        return out;
    }

    private static boolean known(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl != null && BuiltInRegistries.BLOCK.containsKey(rl);
    }

}
