package com.cybersicilian.exile_frontier.boss.ooze;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Seep's gel ({@code regent_gel_fill}, docs/bosses/02-ooze-regent.md § Arena, Digging in): the Regent's gel filling
 * a hole a player dug in its island, as thick as honey and swum through, not walked. Anyone in it moves at
 * {@link #THICK} of their pace and sinks slowly; it is in {@code minecraft:climbable}, so jumping or pushing against the
 * hole's side carries them up and out, as a ladder does. No collision, so no suffocation, and no damage. It is the
 * fight's: laid by {@link OozeGround} and taken up when the fight ends.
 */
public class GelFillBlock extends Block {
    public static final MapCodec<GelFillBlock> CODEC = simpleCodec(GelFillBlock::new);
    /** How much of their pace a swimmer keeps across and up/down. */
    static final Vec3 THICK = new Vec3(0.45, 0.8, 0.45);

    public GelFillBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        entity.makeStuckInBlock(state, THICK);
        entity.resetFallDistance();
    }
}
