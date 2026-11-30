package com.cybersicilian.exile_ramps;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a ramp is made of: a stairs block (Ian: "basically, any thing that has a stair"). Every block in
 * {@code #minecraft:stairs}, vanilla or modded, makes a ramp that looks, sounds, breaks and burns like the block the
 * stairs are cut from, so ramps come in exactly the materials stairs do and never in natural blocks that have none.
 */
public final class RampMaterial {
    private RampMaterial() {}

    /** A ramp with no material (an old or creative-spawned stack) is oak. */
    public static final Block DEFAULT = Blocks.OAK_STAIRS;

    private static final Map<Block, BlockState> BASES = new ConcurrentHashMap<>();

    /** True if {@code stack} is a stairs block a ramp can be made from. */
    public static boolean isStairs(ItemStack stack) {
        return stack.getItem() instanceof BlockItem && stack.is(ItemTags.STAIRS);
    }

    /** The stairs block a stack of stairs places. */
    public static Block stairsOf(ItemStack stack) {
        return ((BlockItem) stack.getItem()).getBlock();
    }

    /**
     * The block a ramp of {@code stairs} copies: the stairs' own base block (oak planks for oak stairs), read through
     * {@link StairBlock#CODEC} since the field is not public. Stairs that aren't a {@link StairBlock} stand for
     * themselves.
     */
    public static BlockState base(Block stairs) {
        return BASES.computeIfAbsent(stairs, RampMaterial::readBase);
    }

    private static BlockState readBase(Block stairs) {
        if (stairs instanceof StairBlock stair) {
            JsonElement encoded = StairBlock.CODEC.codec().encodeStart(JsonOps.INSTANCE, stair).result().orElse(null);
            if (encoded != null && encoded.isJsonObject() && encoded.getAsJsonObject().has("base_state")) {
                BlockState base = BlockState.CODEC.parse(JsonOps.INSTANCE, encoded.getAsJsonObject().get("base_state"))
                        .result().orElse(null);
                if (base != null && !base.isAir()) return base;
            }
        }
        return stairs.defaultBlockState();
    }

    /** "Oak Planks Ramp", "Stone Bricks Ramp": the base block's own name, so it reads right in any language. */
    public static Component rampName(Block stairs) {
        return Component.translatable("block.exile_ramps.ramp.of", base(stairs).getBlock().getName());
    }

    /** Every stairs item in the game, in registry order (needs tags bound: a loaded world). */
    public static Iterable<Item> allStairs() {
        return BuiltInRegistries.ITEM.stream()
                .filter(item -> item instanceof BlockItem && item.builtInRegistryHolder().is(ItemTags.STAIRS))
                .toList();
    }
}
