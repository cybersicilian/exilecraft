package io.github.stainlessstasis.satiscraftory.factory_component.power_pole;

import io.github.stainlessstasis.manifold.multiblock.MultiblockShape;
import io.github.stainlessstasis.satiscraftory.registry.block.SCBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The transmission tower's end of the grid (#1351): two connections, a 128-block span to another tower. */
public class PowerTowerBlockEntity extends PowerPoleBlockEntity {
    public static final Vec3 CABLE_ANCHOR_LOCAL_OFFSET = new Vec3(0, 6.9, 0);
    public static final double CABLE_SPAN = 128.0;

    public PowerTowerBlockEntity(BlockPos pos, BlockState state) {
        this(SCBlockEntities.POWER_TOWER.get(), pos, state);
    }

    public PowerTowerBlockEntity(BlockEntityType<?> type, BlockPos worldPosition, BlockState state) {
        super(type, worldPosition, state);
    }

    @Override
    protected MultiblockShape getConduitShape() {
        return PowerTowerBlock.MULTIBLOCK_SHAPE;
    }

    @Override
    protected Vec3 getLocalCableAnchorOffset() {
        return CABLE_ANCHOR_LOCAL_OFFSET;
    }

    @Override
    public int getMaxPowerConnections() {
        return 2;
    }

    @Override
    public double getMaxCableSpan() {
        return CABLE_SPAN;
    }
}
