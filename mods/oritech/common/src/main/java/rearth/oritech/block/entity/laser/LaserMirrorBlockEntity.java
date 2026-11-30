package rearth.oritech.block.entity.laser;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import rearth.oritech.api.networking.NetworkedBlockEntity;
import rearth.oritech.api.networking.SyncField;
import rearth.oritech.init.BlockEntitiesContent;

/** What a Laser Mirror's renderer needs: when a beam last hit it and the block its beam went on to (pack change 13). */
public class LaserMirrorBlockEntity extends NetworkedBlockEntity {
    
    /** Ticks a mirror keeps glowing after the last hit; the laser fires every couple of ticks. */
    public static final int LIT_TICKS = 10;
    
    @SyncField
    private long litAt = Long.MIN_VALUE;
    @SyncField
    private BlockPos beamTo = BlockPos.ZERO;
    
    public LaserMirrorBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntitiesContent.LASER_MIRROR_ENTITY, pos, state);
    }
    
    /** A beam hit this mirror at {@code time} and went on to {@code next} (null: into open air). */
    public void light(long time, @Nullable BlockPos next) {
        var to = next == null ? BlockPos.ZERO : next;
        // only resync when the picture changes: a new end, or a mirror that had gone dark
        if (!to.equals(beamTo) || time - litAt > LIT_TICKS / 2) {
            beamTo = to;
            litAt = time;
            setChanged();
        }
    }
    
    public boolean isLit(long time) {
        return time - litAt <= LIT_TICKS;
    }
    
    /** The block the beam leaves toward, or null when it goes into open air. */
    public @Nullable BlockPos beamTo() {
        return beamTo.equals(BlockPos.ZERO) ? null : beamTo;
    }
    
    @Override
    public void serverTick(Level world, BlockPos pos, BlockState state, NetworkedBlockEntity blockEntity) {}
}
