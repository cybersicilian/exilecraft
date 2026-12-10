package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.keep.KeepsState;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

/**
 * A wire tile: up to four colours, a mode per colour and side ({@link WireMode}), the links worked out from them and
 * the neighbours, and an optional facade. Moving energy is {@link WireEnergy}'s. Wires and facade drop as their own
 * items when the tile breaks; the side modes belong to the place.
 */
@KeepsState.Exempt("Its wires and facade drop as their own items; the side modes belong to where the wire runs.")
public class WireBundleBlockEntity extends BlockEntity {
    public static final ModelProperty<WireLook> LOOK = new ModelProperty<>();

    private int colours;
    private final byte[] modes = new byte[24];
    private long links;
    private @Nullable BlockState facade;
    private @Nullable FacadeKind kind;
    private boolean stale = true;
    /** False until the first relink after load, which tells the wire grid the tile is back (#2261 item 4). */
    private boolean linked;
    private final WireEnergy energy = new WireEnergy(this);

    public WireBundleBlockEntity(BlockPos pos, BlockState state) {
        super(Wiring.BUNDLE_BE.get(), pos, state);
    }

    public WireLook look() { return new WireLook(colours, links, WireLook.sockets(links, modes), facade, kind); }

    public boolean has(WireColour c) { return (colours & 1 << c.ordinal()) != 0; }

    public boolean empty() { return colours == 0; }

    public WireMode mode(WireColour c, Direction d) { return WireMode.of(modes[c.ordinal() * 6 + d.get3DDataValue()]); }

    /** Adds a colour; false when the tile already holds it. */
    public boolean add(WireColour c) {
        if (has(c)) return false;
        colours |= 1 << c.ordinal();
        for (Direction d : Direction.values()) modes[c.ordinal() * 6 + d.get3DDataValue()] = 0;
        rewired();
        return true;
    }

    /** Takes a colour out; false when the tile doesn't hold it. */
    public boolean remove(WireColour c) {
        if (!has(c)) return false;
        colours &= ~(1 << c.ordinal());
        rewired();
        return true;
    }

    public void setMode(WireColour c, Direction d, WireMode m) {
        modes[c.ordinal() * 6 + d.get3DDataValue()] = (byte) m.ordinal();
        rewired();
    }

    public void setFacade(@Nullable BlockState paint, @Nullable FacadeKind k) {
        facade = paint == null || k == null ? null : paint;
        kind = facade == null ? null : k;
        changed();
    }

    /** The facade as an item (painted), or empty. */
    public ItemStack facadeItem() {
        return facade == null || kind == null ? ItemStack.EMPTY : FacadeItem.painted(kind, facade.getBlock());
    }

    /** Everything the tile drops: a wire item per colour, then its facade. */
    public List<ItemStack> drops() {
        List<ItemStack> out = new ArrayList<>();
        for (WireColour c : WireColour.values()) if (has(c)) out.add(new ItemStack(Wiring.wire(c)));
        ItemStack f = facadeItem();
        if (!f.isEmpty()) out.add(f);
        return out;
    }

    /** What a neighbour pushing FE in on {@code side} sees, or null when no colour takes energy from that side. */
    public @Nullable IEnergyStorage energyFace(@Nullable Direction side) { return energy.face(side); }

    /** Colours or modes changed: work the links out again and tell the neighbours, which do the same. */
    private void rewired() {
        if (level != null) WireGrid.bump(level, worldPosition);
        relink();
        changed();
        if (level != null && !level.isClientSide) level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
    }

    /** Works out each colour's links from its modes and the neighbours. Server side. */
    public void relink() {
        stale = false;
        if (level == null || level.isClientSide) return;
        long next = 0;
        for (WireColour c : WireColour.values()) {
            if (!has(c)) continue;
            int wires = 0, blocks = 0;
            for (Direction d : Direction.values()) {
                BlockPos n = worldPosition.relative(d);
                if (mode(c, d) == WireMode.OFF || !level.isLoaded(n)) continue;
                if (level.getBlockEntity(n) instanceof WireBundleBlockEntity o) {
                    if (o.has(c) && o.mode(c, d.getOpposite()) != WireMode.OFF) wires |= 1 << d.get3DDataValue();
                } else if (level.getCapability(Capabilities.EnergyStorage.BLOCK, n, d.getOpposite()) != null) {
                    blocks |= 1 << d.get3DDataValue();
                }
            }
            next |= WireLook.pack(c, wires, blocks);
        }
        boolean first = !linked;
        linked = true;
        if (next == links) {
            // back from a chunk load: a network walked while this tile was unloaded stopped at it
            if (first) WireGrid.bump(level, worldPosition);
            return;
        }
        links = next;
        WireGrid.bump(level, worldPosition);
        level.invalidateCapabilities(worldPosition);
        changed();
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, WireBundleBlockEntity be) {
        if (be.stale) be.relink();
        be.energy.pull();
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null) WireGrid.bump(level, worldPosition);
        WireReveal.untrack(worldPosition);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("colours", colours);
        tag.putByteArray("modes", modes.clone());
        tag.putLong("links", links);
        if (facade != null && kind != null) {
            tag.put("facade", NbtUtils.writeBlockState(facade));
            tag.putString("facade_kind", kind.id());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        colours = tag.getInt("colours") & 15;
        byte[] m = tag.getByteArray("modes");
        System.arraycopy(m, 0, modes, 0, Math.min(m.length, modes.length));
        links = tag.getLong("links");
        kind = FacadeKind.byId(tag.getString("facade_kind")).orElse(null);
        facade = kind != null && tag.contains("facade")
                ? NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), tag.getCompound("facade")) : null;
        stale = true;
        if (level != null && level.isClientSide) refreshClient();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveWithoutMetadata(registries); }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider registries) {
        super.onDataPacket(net, pkt, registries);
        refreshClient();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && level.isClientSide) refreshClient();
    }

    private void refreshClient() {
        if (level == null) return;
        WireReveal.track(worldPosition, facade != null);
        requestModelDataUpdate();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
    }

    @Override
    public ModelData getModelData() { return ModelData.builder().with(LOOK, look()).build(); }
}
