package com.cybersicilian.exile_core.critters;

import com.cybersicilian.exile_core.keep.KeepsState;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The insects pinned in a specimen case, by bestiary page, in the order pinned: synced so the renderer draws them. The
 * pins travel on the case's item when it is broken ({@link KeepsState}).
 */
public class SpecimenCaseBlockEntity extends BlockEntity implements KeepsState {
    static final String PINNED = "Pinned";
    private final List<ResourceLocation> pinned = new ArrayList<>();

    public SpecimenCaseBlockEntity(BlockPos pos, BlockState state) {
        super(SpecimenCase.BE.get(), pos, state);
    }

    public List<ResourceLocation> pinned() { return Collections.unmodifiableList(pinned); }

    boolean holds(ResourceLocation page) { return pinned.contains(page); }

    /** Pins a page's insect: false when the case is full or already holds it. */
    boolean pin(ResourceLocation page) {
        if (pinned.size() >= SpecimenCase.SLOTS || pinned.contains(page)) return false;
        pinned.add(page);
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        return true;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (pinned.isEmpty()) return;
        ListTag list = new ListTag();
        pinned.forEach(p -> list.add(StringTag.valueOf(p.toString())));
        tag.put(PINNED, list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        pinned.clear();
        for (Tag t : tag.getList(PINNED, Tag.TAG_STRING)) {
            ResourceLocation id = ResourceLocation.tryParse(t.getAsString());
            if (id != null && pinned.size() < SpecimenCase.SLOTS) pinned.add(id);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveCustomOnly(registries); }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
