package com.cybersicilian.exile.compat.benches;

import earth.terrarium.handcrafted.common.blocks.BenchBlock;
import earth.terrarium.handcrafted.common.blocks.base.properties.OptionalColorProperty;
import earth.terrarium.handcrafted.common.tags.ModItemTags;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Containers;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public final class CompactBench extends BenchBlock implements EntityBlock {
    public static final BooleanProperty CUSHIONED = BooleanProperty.create("cushioned");

    public CompactBench(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(CUSHIONED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CUSHIONED);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(CUSHIONED) ? new BenchCushion(pos, state) : null;
    }

    public static OptionalColorProperty color(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof BenchCushion cushion
                ? cushion.color() : OptionalColorProperty.NONE;
    }

    public static ItemInteractionResult useCushion(BlockState state, Level level, BlockPos pos,
            Player player, ItemStack held) {
        if (level.isClientSide) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        OptionalColorProperty previous = color(level, pos);
        OptionalColorProperty next = held.is(ModItemTags.CUSHIONS)
                ? OptionalColorProperty.fromCushion(held.getItem()) : OptionalColorProperty.NONE;
        if (next != OptionalColorProperty.NONE && next != previous) {
            if (!state.getValue(CUSHIONED)) {
                if (!level.setBlockAndUpdate(pos, state.setValue(CUSHIONED, true))) return ItemInteractionResult.FAIL;
            }
            if (!(level.getBlockEntity(pos) instanceof BenchCushion cushion)) {
                throw new IllegalStateException("Missing cushion data at " + pos);
            }
            cushion.setColor(next);
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
                drop(level, pos, previous);
            }
            if (previous != OptionalColorProperty.NONE) {
                level.playSound(null, pos, SoundEvents.WOOL_BREAK, player.getSoundSource(), 1, 1);
            }
            level.playSound(null, pos, SoundEvents.WOOL_PLACE, player.getSoundSource(), 1, 1);
            return ItemInteractionResult.SUCCESS;
        }
        if (previous != OptionalColorProperty.NONE && player.isShiftKeyDown()) {
            if (!level.setBlockAndUpdate(pos, state.setValue(CUSHIONED, false))) return ItemInteractionResult.FAIL;
            drop(level, pos, previous);
            level.playSound(null, pos, SoundEvents.WOOL_BREAK, player.getSoundSource(), 1, 1);
            return ItemInteractionResult.SUCCESS;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    private static void drop(Level level, BlockPos pos, OptionalColorProperty color) {
        if (color != OptionalColorProperty.NONE) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), color.toCushion());
        }
    }
}
