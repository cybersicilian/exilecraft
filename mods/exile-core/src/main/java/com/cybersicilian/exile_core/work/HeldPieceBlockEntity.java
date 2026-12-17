package com.cybersicilian.exile_core.work;

import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.part.PartState;
import com.cybersicilian.exile_core.part.Shows;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A {@link HandStationBlock} that holds its one piece itself, not as a {@code worktop/Worktop} item, so the piece can
 * move with the parts (docs/station-work.md § What a station shows): the ore rocks with the rocker box's cradle, the
 * wool thins as the spinning wheel draws it out. The strokes done on the piece are kept with it.
 */
@KeepsState.Exempt("its one piece spills when it is broken, and the strokes on it are a moment's work")
public final class HeldPieceBlockEntity extends HandStationBlockEntity implements Shows {
    /** How the piece stands at {@code now}, by where the station's parts are. */
    @FunctionalInterface
    public interface Pose {
        Shown at(PartState parts, ItemStack piece, double now);
    }

    private final Pose pose;
    private ItemStack piece = ItemStack.EMPTY;
    private int worked;

    public HeldPieceBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int parts, Pose pose) {
        super(type, pos, state, parts);
        this.pose = pose;
    }

    /** What is on the station, or {@link ItemStack#EMPTY}; not to be changed. */
    public ItemStack piece() { return piece; }

    /** The strokes done on it. */
    public int worked() { return worked; }

    /** Sets a new piece on the station, no work done on it. */
    public void put(ItemStack one) {
        piece = one;
        worked = 0;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** Takes the piece off. */
    public ItemStack take() {
        ItemStack was = piece;
        put(ItemStack.EMPTY);
        return was;
    }

    /** Adds {@code strokes} to the work on the piece; returns all that is done. */
    public int work(int strokes) {
        worked += strokes;
        setChanged();
        return worked;
    }

    /** For the block's {@code onRemove}: the piece falls when the station goes. */
    public static void spill(Level level, BlockPos pos, BlockState state, BlockState next) {
        if (state.is(next.getBlock()) || !(level.getBlockEntity(pos) instanceof HeldPieceBlockEntity be) || be.piece.isEmpty()) return;
        Block.popResource(level, pos, be.piece);
        be.piece = ItemStack.EMPTY;
    }

    @Override
    public List<Shown> shown() { return shown(level == null ? 0 : level.getGameTime()); }

    @Override
    public List<Shown> shown(double now) { return piece.isEmpty() ? List.of() : List.of(pose.at(parts(), piece, now)); }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveCustomOnly(registries); }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("piece", piece.saveOptional(registries));
        tag.putInt("worked", worked);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        piece = ItemStack.parseOptional(registries, tag.getCompound("piece"));
        worked = tag.getInt("worked");
    }
}
