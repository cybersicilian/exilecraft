package com.cybersicilian.exile_frontier.carving;

import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The lines cut in a carved stone's face, top to bottom, styled (Urun's script keeps its font). Sent to clients. */
@KeepsState.Exempt("Unbreakable scenery with no item: a cairn's epitaph stays where it was cut.")
public class CarvedStoneBlockEntity extends BlockEntity {
    public static final int MAX_LINES = 6;

    private List<Component> lines = List.of();

    public CarvedStoneBlockEntity(BlockPos pos, BlockState state) {
        super(FrontierRegistries.CARVED_STONE_ENTITY.get(), pos, state);
    }

    public List<Component> lines() {
        return lines;
    }

    public void carve(List<Component> text) {
        lines = List.copyOf(text.subList(0, Math.min(MAX_LINES, text.size())));
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag list = new ListTag();
        for (Component line : lines) {
            list.add(StringTag.valueOf(Component.Serializer.toJson(line, registries)));
        }
        tag.put("Lines", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        List<Component> read = new ArrayList<>();
        for (Tag t : tag.getList("Lines", Tag.TAG_STRING)) {
            Component c = Component.Serializer.fromJson(t.getAsString(), registries);
            read.add(c == null ? Component.empty() : c);
        }
        lines = List.copyOf(read);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
