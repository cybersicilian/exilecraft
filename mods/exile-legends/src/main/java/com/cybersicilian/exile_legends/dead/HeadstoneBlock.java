package com.cybersicilian.exile_legends.dead;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** A headstone. Set beside a coffin it makes a grave; right-click it to carve the name of the one who lies there. */
public class HeadstoneBlock extends GraveBlock {
    public static final MapCodec<HeadstoneBlock> CODEC = simpleCodec(HeadstoneBlock::new);

    public HeadstoneBlock(Properties properties) {
        super(properties, Block.box(2, 0, 6, 14, 14, 10), Block.box(6, 0, 2, 10, 14, 14));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HeadstoneBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel server) DeadHooks.tryBury(server, pos, placer instanceof Player p ? p : null);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) DeadHooks.carve(server, pos, player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
