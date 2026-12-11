package com.cybersicilian.exile_legends.haunt;

import com.cybersicilian.exile.rules.story.delve.HauntRules;
import com.cybersicilian.exile_core.keep.KeepsState;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * State of a placed Haunt Lantern (#3240): its highest cleared depth, up to {@link HauntRules#MAX_OMENS} socketed
 * omens, its bound delve site, and its currently active Haunt plot (if any). Implements {@link KeepsState} so breaking
 * the lantern keeps its depth and omens on the dropped item.
 */
public class HauntLanternBlockEntity extends BlockEntity implements KeepsState {
    private int depth = 0;
    private final List<String> omens = new ArrayList<>();
    private int boundSite = -1;
    private int activePlot = -1;

    public HauntLanternBlockEntity(BlockPos pos, BlockState state) {
        super(HauntInit.HAUNT_LANTERN_ENTITY.get(), pos, state);
    }

    public int depth() {
        return depth;
    }

    public List<String> omens() {
        return List.copyOf(omens);
    }

    public int boundSite() {
        return boundSite;
    }

    public int activePlot() {
        return activePlot;
    }

    public LanternState snapshot() {
        return new LanternState(depth, omens, boundSite);
    }

    public boolean socketOmen(String omenId) {
        Optional<LanternState> next = snapshot().withOmen(omenId);
        if (next.isEmpty()) return false;
        omens.clear();
        omens.addAll(next.get().omens());
        setChanged();
        syncState();
        return true;
    }

    public Optional<String> popOmen() {
        if (omens.isEmpty()) return Optional.empty();
        String removed = omens.remove(omens.size() - 1);
        setChanged();
        syncState();
        return Optional.of(removed);
    }

    public void setActiveRun(int site, int plot) {
        this.boundSite = site;
        this.activePlot = plot;
        setChanged();
        syncState();
    }

    public void recordClear(int clearedDepth) {
        this.depth = Math.max(this.depth, clearedDepth);
        this.activePlot = -1;
        setChanged();
        syncState();
    }

    public void syncState() {
        if (level == null || level.isClientSide) return;
        BlockState current = getBlockState();
        BlockState next = current;
        if (next.hasProperty(HauntLanternBlock.OMENS)) {
            next = next.setValue(HauntLanternBlock.OMENS, Math.min(HauntRules.MAX_OMENS, omens.size()));
        }
        if (next.hasProperty(HauntLanternBlock.LIT)) {
            next = next.setValue(HauntLanternBlock.LIT, activePlot >= 0 || depth > 0);
        }
        if (next != current) {
            level.setBlock(worldPosition, next, Block.UPDATE_ALL);
        }
        level.sendBlockUpdated(worldPosition, next, next, Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        write(tag);
    }

    private void write(CompoundTag tag) {
        tag.putInt("Depth", depth);
        tag.putInt("BoundSite", boundSite);
        tag.putInt("ActivePlot", activePlot);
        ListTag list = new ListTag();
        for (String o : omens) list.add(StringTag.valueOf(o));
        tag.put("Omens", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        depth = Math.max(0, tag.getInt("Depth"));
        boundSite = tag.contains("BoundSite") ? tag.getInt("BoundSite") : -1;
        activePlot = tag.contains("ActivePlot") ? tag.getInt("ActivePlot") : -1;
        omens.clear();
        ListTag list = tag.getList("Omens", Tag.TAG_STRING);
        for (int i = 0; i < Math.min(list.size(), HauntRules.MAX_OMENS); i++) {
            omens.add(list.getString(i));
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        LanternState state = snapshot();
        if (!state.isEmpty()) {
            components.set(HauntInit.LANTERN_STATE.get(), state);
        }
    }

    @Override
    protected void applyImplicitComponents(BlockEntity.DataComponentInput input) {
        super.applyImplicitComponents(input);
        LanternState state = input.get(HauntInit.LANTERN_STATE.get());
        if (state != null) {
            depth = state.depth();
            boundSite = state.boundSite();
            omens.clear();
            for (int i = 0; i < Math.min(state.omens().size(), HauntRules.MAX_OMENS); i++) {
                omens.add(state.omens().get(i));
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        write(tag);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
