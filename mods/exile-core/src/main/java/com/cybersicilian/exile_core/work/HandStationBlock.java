package com.cybersicilian.exile_core.work;

import com.cybersicilian.exile_core.part.FacingEntityBlock;
import com.cybersicilian.exile_core.part.Turned;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

/**
 * A station worked by hand that holds its piece as a {@code worktop/Worktop} item and shows the work by its moving parts
 * (docs/station-work.md § What a station shows): the rocker box, bench vise, sawhorse, spalling stone and spinning wheel.
 */
public abstract class HandStationBlock extends FacingEntityBlock {
    /** A worktop item lies this far over the point it is given, in texels (a hair, so it doesn't flicker). */
    private static final double LIFT = 0.5;

    private final int parts;
    private final Supplier<? extends BlockEntityType<?>> type;

    /** {@code north}: its shape as it faces north; {@code parts}: how many parts move. */
    protected HandStationBlock(VoxelShape north, int parts, Supplier<? extends BlockEntityType<?>> type, Properties props) {
        super(north, props);
        this.parts = parts;
        this.type = type;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new HandStationBlockEntity(type.get(), pos, state, parts); }

    /** Nothing hangs on its sides but where it is solid. */
    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return getCollisionShape(state, level, pos, CollisionContext.empty());
    }

    /** The worktop offset that lays an item at a point of the station, in texels as it faces north. */
    protected static Vector3f at(BlockState state, double x, double y, double z) {
        Vec3 spot = Turned.spot(BlockPos.ZERO, state, x, y - LIFT, z);
        return new Vector3f((float) spot.x - 0.5f, (float) spot.y - 1, (float) spot.z - 0.5f);
    }
}
