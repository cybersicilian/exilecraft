package com.cybersicilian.exile_tinkers.modifier;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.interaction.BlockInteractionModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InteractionSource;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Ritual Edge, the athame prefab's born trait (Hexalia's ritual knife as a Tinkers dagger, #1497). Its one verb is
 * herbcraft's cutting, the three cuts Hexalia's own athame made, so its rituals keep their inputs:
 * <ul>
 *   <li>a resin log ({@code #hexalia:resin_logs}: dark oak, cottonwood, willow) is bled: it is stripped, keeping its
 *       axis, and gives {@code hexalia:tree_resin};</li>
 *   <li>a lotus flower is cut for its {@code hexalia:lotus_blossom};</li>
 *   <li>sneaking, a plank block is carved into a {@code hexalia:ritual_brazier}.</li>
 * </ul>
 * Each cut costs a point of durability. Hexalia's blocks and items are looked up by id, so without Hexalia the trait
 * does nothing.
 */
public final class RitualEdgeModifier extends NoLevelsModifier implements BlockInteractionModifierHook {
    static final TagKey<Block> RESIN_LOGS = TagKey.create(Registries.BLOCK, hexalia("resin_logs"));
    static final ResourceLocation TREE_RESIN = hexalia("tree_resin");
    static final ResourceLocation LOTUS_FLOWER = hexalia("lotus_flower");
    static final ResourceLocation LOTUS_BLOSSOM = hexalia("lotus_blossom");
    static final ResourceLocation RITUAL_BRAZIER = hexalia("ritual_brazier");

    @Override
    protected void registerHooks(ModuleHookMap.Builder hookBuilder) {
        super.registerHooks(hookBuilder);
        hookBuilder.addHook(this, ModifierHooks.BLOCK_INTERACT);
    }

    @Override
    public InteractionResult beforeBlockUse(IToolStackView tool, ModifierEntry modifier, UseOnContext context,
            InteractionSource source) {
        Player player = context.getPlayer();
        if (player == null || source != InteractionSource.RIGHT_CLICK || tool.isBroken()) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!player.mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand())) {
            return InteractionResult.PASS;
        }
        BlockState state = level.getBlockState(pos);
        Optional<Cut> cut = cutFor(state, player.isShiftKeyDown());
        if (cut.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            Cut c = cut.get();
            level.playSound(null, pos, c.sound(), SoundSource.BLOCKS, 1.0F, 1.0F);
            level.setBlock(pos, c.leaves(), Block.UPDATE_ALL_IMMEDIATE);
            Block.popResource(level, pos, new ItemStack(c.gives()));
            ToolDamageUtil.damageAnimated(tool, 1, player, context.getHand());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** What a cut leaves in the block's place, what it gives and how it sounds. */
    record Cut(BlockState leaves, Item gives, SoundEvent sound) {
    }

    /** The cut the edge makes in {@code state}, if any; {@code sneaking} carves planks. */
    static Optional<Cut> cutFor(BlockState state, boolean sneaking) {
        if (sneaking && state.is(BlockTags.PLANKS)) {
            return item(RITUAL_BRAZIER).map(i -> new Cut(air(), i, SoundEvents.WOOD_BREAK));
        }
        if (state.is(RESIN_LOGS)) {
            Optional<BlockState> stripped = stripped(state);
            Optional<Item> resin = item(TREE_RESIN);
            if (stripped.isPresent() && resin.isPresent()) {
                return Optional.of(new Cut(stripped.get(), resin.get(), SoundEvents.AXE_STRIP));
            }
            return Optional.empty();
        }
        if (BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(LOTUS_FLOWER)) {
            return item(LOTUS_BLOSSOM).map(i -> new Cut(air(), i, SoundEvents.CROP_BREAK));
        }
        return Optional.empty();
    }

    /** The {@code stripped_} block of the same id, keeping the log's axis. */
    static Optional<BlockState> stripped(BlockState log) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(log.getBlock());
        ResourceLocation strippedId = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "stripped_" + id.getPath());
        return BuiltInRegistries.BLOCK.getOptional(strippedId).map(block -> {
            BlockState out = block.defaultBlockState();
            if (log.hasProperty(RotatedPillarBlock.AXIS) && out.hasProperty(RotatedPillarBlock.AXIS)) {
                out = out.setValue(RotatedPillarBlock.AXIS, log.getValue(RotatedPillarBlock.AXIS));
            }
            return out;
        });
    }

    private static Optional<Item> item(ResourceLocation id) {
        return BuiltInRegistries.ITEM.getOptional(id);
    }

    private static BlockState air() {
        return Blocks.AIR.defaultBlockState();
    }

    private static ResourceLocation hexalia(String path) {
        return ResourceLocation.fromNamespaceAndPath("hexalia", path);
    }
}
