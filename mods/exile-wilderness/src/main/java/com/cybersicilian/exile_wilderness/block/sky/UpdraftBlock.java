package com.cybersicilian.exile_wilderness.block.sky;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * An updraft off a floating island's windward rim (docs/sky-life.md, "Rim updrafts"): air rising up the island's flank.
 * It has no body and nothing to break; what shows is a thread of wisps drifting up. Paragliders lifts a glider in it
 * as over a fire (its wind source, {@code data/exile_wilderness/paraglider/wind_sources/updraft.json}), so a glider
 * climbs from island to island. Islands place it at generation ({@code SkyIslandPiece}); a player can't get it.
 */
public class UpdraftBlock extends Block {
    public static final MapCodec<UpdraftBlock> CODEC = simpleCodec(UpdraftBlock::new);

    public UpdraftBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return true;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.CLOUD, pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(),
                    pos.getZ() + random.nextDouble(), 0, 0.12 + random.nextDouble() * 0.08, 0);
        }
    }
}
