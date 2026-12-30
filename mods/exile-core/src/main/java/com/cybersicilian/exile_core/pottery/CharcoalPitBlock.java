package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile_core.part.Waits;
import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The firepit on top of a charcoal pit (By hand tab). Stack firewood (placed logs), seal the pile in earth so only
 * one top log shows, and light that log: this firepit appears on it and smoulders the pile. Keep the seal whole
 * until it goes out and the logs are charcoal; a gap lets the air in and the pile burns away. Use it with an empty
 * hand to see how far along it is.
 */
public class CharcoalPitBlock extends BaseEntityBlock {
    public static final MapCodec<CharcoalPitBlock> CODEC = simpleCodec(CharcoalPitBlock::new);
    private static final VoxelShape SHAPE = box(2, 0, 2, 14, 5, 14);

    public CharcoalPitBlock(Properties props) { super(props); }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new CharcoalPitBlockEntity(pos, state); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, PotteryRegistry.CHARCOAL_PIT_BE.get(), CharcoalPitBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof CharcoalPitBlockEntity pit && player instanceof ServerPlayer sp) pit.status(sp);
        return InteractionResult.CONSUME;
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (entity instanceof LivingEntity) entity.hurt(level.damageSources().inFire(), 1.0f);
        super.stepOn(level, pos, state, entity);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof CharcoalPitBlockEntity pit)) return;
        if (!com.cybersicilian.exile_core.food.campfire.Flues.vented(level, pos))
            Waits.smoke(level, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, pit.charred(level.getGameTime()), random);
        if (random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.SMALL_FLAME, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 0.3,
                    pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0, 0.01, 0);
        }
    }
}
