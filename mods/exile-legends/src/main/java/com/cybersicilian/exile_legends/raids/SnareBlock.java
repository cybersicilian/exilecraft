package com.cybersicilian.exile_legends.raids;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * {@code exile_legends:snare}: a twine noose pegged to the ground, laid by a band on its march (the kobold warrens',
 * #1284). The first player or townsperson to walk into it is held fast for a few seconds and the snare is spent;
 * monsters step over it. World-only: it drops nothing, and an unsprung snare rots away after a day. Seen in time, it
 * can be walked round or broken with a swing.
 */
public class SnareBlock extends Block {
    /** How long a caught creature is held (ticks): slowness VII takes its walking speed to nothing. */
    static final int HOLD = 60;
    /** An unsprung snare rots after a day. */
    static final int ROT = 24000;
    private static final VoxelShape SHAPE = Block.box(1, 0, 3, 13, 3, 13);

    public SnareBlock(Properties properties) {
        super(properties);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!old.is(this)) level.scheduleTick(pos, this, ROT);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.removeBlock(pos, false);
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (level.isClientSide || !catches(entity)) return;
        LivingEntity caught = (LivingEntity) entity;
        com.cybersicilian.exile_core.skills.KnackPerks.caught(caught,
                new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,HOLD,6,false,false),null);
        level.playSound(null, pos, SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.BLOCKS, 1F, 0.8F);
        level.removeBlock(pos, false);
    }

    /** Players (not in creative or spectating) and the town's people; never monsters, the band among them. */
    static boolean catches(Entity e) {
        if (!(e instanceof LivingEntity) || e instanceof Enemy || !e.isAlive()) return false;
        return !(e instanceof Player p) || !(p.isCreative() || p.isSpectator());
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level,
                                  BlockPos pos, BlockPos neighborPos) {
        return dir == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, dir, neighbor, level, pos, neighborPos);
    }
}
