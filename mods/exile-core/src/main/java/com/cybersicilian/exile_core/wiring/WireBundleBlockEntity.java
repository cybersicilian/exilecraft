package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile_core.multiblock.form.FrameTelemetry;
import com.cybersicilian.exile_core.multiblock.form.MachineFrame;
import com.cybersicilian.exile_core.multiblock.panel.DisplaySources;
import com.cybersicilian.exile_core.part.Stir;
import com.cybersicilian.exile_core.hints.ScenePose;
import com.cybersicilian.exile.rules.wiring.SignalLevels;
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
import net.minecraft.world.level.block.entity.BlockEntityType;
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
 *
 * <p>A signal tile ({@link Wiring#SIGNAL_BUNDLE}, #3382) is the same tile carrying signal wires: its links run only to
 * other signal tiles, sources and machine contacts. It moves no energy and keeps each colour’s level
 * ({@link WireSignals}). Toward a block a side's mode reads as: extract takes a trigger in, insert gives the signal out.
 */
@KeepsState.Exempt("Its wires and facade drop as their own items; the side modes belong to where the wire runs.")
public class WireBundleBlockEntity extends BlockEntity implements ScenePose {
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
    private SignalLevels levels = SignalLevels.OFF;
    /** Local source samples and colours that need polling. Rebuilt on the server after load. */
    SignalLevels inputs = SignalLevels.OFF;
    int watched;
    /** Signal tiles: each colour's kept network walk, for {@link WireSignals}. Server side. */
    final WireGrid.Net[] signalNets = new WireGrid.Net[4];
    private final boolean signal;

    public WireBundleBlockEntity(BlockPos pos, BlockState state) {
        this(Wiring.BUNDLE_BE.get(), pos, state, false);
    }

    private WireBundleBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, boolean signal) {
        super(type, pos, state);
        this.signal = signal;
    }

    /** A tile of signal wires (#3382). */
    public static WireBundleBlockEntity signalTile(BlockPos pos, BlockState state) {
        return new WireBundleBlockEntity(Wiring.SIGNAL_BUNDLE_BE.get(), pos, state, true);
    }

    /** Whether this tile carries signal wires rather than energy wires. */
    public boolean isSignal() { return signal; }

    public int strength(WireColour c) { return has(c) ? levels.get(c) : 0; }

    public boolean lit(WireColour c) { return strength(c) > 0; }

    /** WireSignals notifies listeners after setting all tiles of a colour. */
    boolean setStrength(WireColour c, int value) {
        SignalLevels next = levels.with(c, value);
        if (next == levels) return false;
        levels = next;
        return true;
    }

    /** Only colours that give out on this face compete to drive its single output. */
    public int signalOut(Direction side) {
        if (!signal || levels.packed() == 0) return 0;
        int strongest = 0;
        for (WireColour c : WireColour.values()) {
            if (mode(c, side).inserts()) strongest = Math.max(strongest, strength(c));
        }
        return strongest;
    }

    public WireLook look() { return new WireLook(colours, links, WireLook.sockets(links, modes), facade, kind); }

    int transferred(long tick, WireColour colour) { return energy.transferred(tick, colour); }

    public boolean has(WireColour c) { return (colours & 1 << c.ordinal()) != 0; }

    public boolean empty() { return colours == 0; }

    public WireMode mode(WireColour c, Direction d) { return WireMode.of(modes[c.ordinal() * 6 + d.get3DDataValue()]); }

    /**
     * Ponder (#2544): a wire of this tile's kind joins it, as using the wire on the tile does; a facade paints it
     * (an unpainted one as plain stone).
     */
    @Override
    public boolean pose(ItemStack used) {
        if (used.getItem() instanceof WireItem w && w.signal == signal) return add(w.colour);
        if (used.getItem() instanceof FacadeItem f) {
            net.minecraft.world.level.block.Block paint = used.get(Wiring.FACADE_PAINT.get());
            setFacade((paint == null ? net.minecraft.world.level.block.Blocks.STONE : paint).defaultBlockState(), f.kind);
            return true;
        }
        return false;
    }

    /** A hand was at its strands (#3571): they quiver, and tug at the wires they run on into. Call it before a cut, after a join. */
    void pluck() {
        if (level == null) return;
        if (facade == null) Stir.at(level, worldPosition, Stir.Kind.PLUCK);
        WireLook look = look();
        for (Direction d : Direction.values()) {
            for (WireColour c : WireColour.values()) {
                if (!has(c) || !look.toWire(c, d)) continue;
                BlockPos n = worldPosition.relative(d);
                if (level.getBlockEntity(n) instanceof WireBundleBlockEntity o && o.facade == null) Stir.at(level, n, Stir.Kind.TUG);
                break;
            }
        }
    }

    /** Adds a colour; false when the tile already holds it. */
    public boolean add(WireColour c) {
        if (has(c)) return false;
        colours |= 1 << c.ordinal();
        for (Direction d : Direction.values()) modes[c.ordinal() * 6 + d.get3DDataValue()] = 0;
        rewired();
        return true;
    }

    /** Change a conductor in one network update, retaining all six socket settings. */
    boolean splice(WireColour old, WireColour replacement) {
        if (signal || !has(old) || has(replacement)) return false;
        colours = (colours & ~(1 << old.ordinal())) | (1 << replacement.ordinal());
        System.arraycopy(modes, old.ordinal() * 6, modes, replacement.ordinal() * 6, 6);
        rewired();
        return true;
    }

    /** Takes a colour out; false when the tile doesn't hold it. */
    public boolean remove(WireColour c) {
        if (!has(c)) return false;
        colours &= ~(1 << c.ordinal());
        levels = levels.with(c, 0);
        inputs = inputs.with(c, 0);
        signalNets[c.ordinal()] = null;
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
        for (WireColour c : WireColour.values()) if (has(c)) out.add(new ItemStack(Wiring.wire(c, signal)));
        ItemStack f = facadeItem();
        if (!f.isEmpty()) out.add(f);
        return out;
    }

    /** What a neighbour pushing FE in on {@code side} sees, or null when no colour takes energy from that side. */
    public @Nullable IEnergyStorage energyFace(@Nullable Direction side) { return signal ? null : energy.face(side); }

    /** Colours or modes changed: work the links out again and tell the neighbours, which do the same. */
    private void rewired() {
        if (level != null) WireGrid.bump(level, worldPosition);
        relink();
        changed();
        if (level != null && !level.isClientSide) {
            if (signal) WireSignals.around(level, worldPosition);
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
    }

    /** Works out each colour's links from its modes and the neighbours. Server side. */
    public void relink() {
        stale = false;
        if (level == null || level.isClientSide) return;
        long next = 0;
        watched = 0;
        for (WireColour c : WireColour.values()) {
            if (!has(c)) continue;
            int wires = 0, blocks = 0;
            for (Direction d : Direction.values()) {
                BlockPos n = worldPosition.relative(d);
                if (mode(c, d) == WireMode.OFF || !level.isLoaded(n)) continue;
                if (level.getBlockEntity(n) instanceof WireBundleBlockEntity o) {
                    if (o.signal == signal && o.has(c) && o.mode(c, d.getOpposite()) != WireMode.OFF) wires |= 1 << d.get3DDataValue();
                } else if (signal) {
                    var state = level.getBlockState(n);
                    Direction face = d.getOpposite();
                    if (WireSignals.watch(state, face, mode(c, d))) watched |= 1 << c.ordinal();
                    if (state.getBlock() instanceof MachineFrame ? FrameTelemetry.contact(level, n, face)
                            : state.isSignalSource() || WireSignals.dial(state, face) || DisplaySources.contact(level, n, face))
                        blocks |= 1 << d.get3DDataValue();
                } else if (level.getCapability(Capabilities.EnergyStorage.BLOCK, n, d.getOpposite()) != null) {
                    blocks |= 1 << d.get3DDataValue();
                }
            }
            next |= WireLook.pack(c, wires, blocks);
        }
        boolean first = !linked;
        if (first && !signal) Substations.invalidate(this);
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
        else if (be.signal) WireSignals.tick(level, be);
        if (!be.signal) be.energy.pull();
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
        if (levels.packed() != 0) tag.putInt("signal_levels", levels.packed());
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
        levels = tag.contains("signal_levels") ? new SignalLevels(tag.getInt("signal_levels"))
                : SignalLevels.fromLit(tag.getInt("lit"));
        inputs = SignalLevels.OFF;
        linked = false;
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
