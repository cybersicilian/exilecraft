package com.cybersicilian.exile_core.pollution;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * An air scrubber (design bible: scrubbers and filters come at Act 3, better ones later). Its pollution row in
 * {@code data/<ns>/exile/pollution} is negative, so it lowers the air of its chunk while it stands. The block has
 * an empty block entity only because emitters are found among block entities. Empty-handed use shows the air here.
 */
public final class ScrubberBlock extends BaseEntityBlock {
    public static final MapCodec<ScrubberBlock> CODEC = simpleCodec(ScrubberBlock::new);

    public ScrubberBlock(Properties props) { super(props); }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new ScrubberBlockEntity(pos, state); }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        double air = PollutionService.INSTANCE.airAt(level, pos);
        player.displayClientMessage(Component.translatable("exile_core.pollution.air_here", String.format("%.1f", air),
                String.format("%.0f", 100 * PollutionTable.INSTANCE.effects().pressure(air))), true);
        return InteractionResult.CONSUME;
    }
}
