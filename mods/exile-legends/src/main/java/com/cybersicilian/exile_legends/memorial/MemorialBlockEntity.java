package com.cybersicilian.exile_legends.memorial;

import com.cybersicilian.exile_core.keep.KeepsState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a memorial says: the Chronicle entry carved into it (its id, and its line as it read when carved, so the
 * words stay put even if the templates change), and who carved it. Synced to clients for a future text renderer.
 * While uncarved it also remembers which entry the chisel is showing (not saved).
 */
public class MemorialBlockEntity extends BlockEntity implements KeepsState {
    private long entryId;
    private String text = "";
    private String carver = "";
    private long shown;
    /** The line the chisel is showing, scratched faintly on the face until it is carved (sent to clients, not saved). */
    private String preview = "";

    public MemorialBlockEntity(BlockPos pos, BlockState state) {
        super(MemorialInit.MEMORIAL_ENTITY.get(), pos, state);
    }

    public boolean carved() {
        return entryId != 0;
    }

    public long entryId() {
        return entryId;
    }

    public String text() {
        return text;
    }

    public String carver() {
        return carver;
    }

    public long shown() {
        return shown;
    }

    public void show(long id) {
        shown = id;
    }

    public String preview() {
        return preview;
    }

    /** Shows a line faintly on the face (the chisel's choice), for everyone looking. */
    public void preview(long id, String line) {
        shown = id;
        preview = line == null ? "" : line;
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** Carves it for good. */
    public void carve(long id, String line, String by) {
        if (carved()) return;
        entryId = id;
        text = line;
        carver = by;
        shown = 0;
        preview = "";
        setChanged();
        if (level != null && !level.isClientSide) {
            BlockState state = getBlockState();
            if (state.hasProperty(MemorialBlock.CARVED)) {
                state = state.setValue(MemorialBlock.CARVED, true);
                level.setBlock(worldPosition, state, Block.UPDATE_ALL);
            }
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        write(tag);
    }

    private void write(CompoundTag tag) {
        tag.putLong("Entry", entryId);
        tag.putString("Text", text);
        tag.putString("Carver", carver);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        entryId = tag.getLong("Entry");
        text = tag.getString("Text");
        carver = tag.getString("Carver");
        preview = tag.getString("Preview");
    }

    /** A broken carved memorial keeps its carving on the item (the loot table copies it). */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (carved()) components.set(MemorialInit.CARVING.get(), new Carving(entryId, text, carver));
    }

    /** Setting a carved memorial back down restores its words. */
    @Override
    protected void applyImplicitComponents(BlockEntity.DataComponentInput input) {
        super.applyImplicitComponents(input);
        Carving c = input.get(MemorialInit.CARVING.get());
        if (c != null) {
            entryId = c.entryId();
            text = c.text();
            carver = c.carver();
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        write(tag);
        if (!preview.isEmpty()) tag.putString("Preview", preview);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
