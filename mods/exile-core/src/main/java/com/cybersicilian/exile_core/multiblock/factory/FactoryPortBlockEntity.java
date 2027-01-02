package com.cybersicilian.exile_core.multiblock.factory;

import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.multiblock.service.ServicePorts;
import com.cybersicilian.exile_core.multiblock.factory.FactoryPortBlock.Role;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * One end of a port pair: where its twin is (the other dimension and position), which side its own neighbour is on
 * ({@link #face}: away from the building outside, into the room inside), and whether it is the inside end. Its
 * capabilities are the twin's neighbour's, filtered by role so things only flow the way the role says: an item-in
 * port takes items in from outside and lets machines inside pull them. A pair whose ends no longer name each other
 * (the building broke, a port was moved) passes nothing.
 */
@KeepsState.Exempt("A port's link is set by its factory each time the building forms; a carried port pairs afresh.")
public final class FactoryPortBlockEntity extends BlockEntity implements ServicePorts.Directional {
    /** How many ports deep a pass-through may chain (a port whose neighbour is another factory's port). */
    private static final int MAX_CHAIN = 8;
    private static final ThreadLocal<int[]> CHAIN = ThreadLocal.withInitial(() -> new int[1]);

    private boolean inside;
    @Nullable private ResourceKey<Level> twinDim;
    @Nullable private BlockPos twinPos;
    private Direction face = Direction.NORTH;

    public FactoryPortBlockEntity(BlockPos pos, BlockState state) {
        super(FactoryRegistry.PORT_BE.get(), pos, state);
    }

    public boolean inside() { return inside; }

    Role role() { return getBlockState().getValue(FactoryPortBlock.ROLE); }

    /** Pairs this end with its twin. */
    void link(boolean inside, ResourceKey<Level> twinDim, BlockPos twinPos, Direction face) {
        this.inside = inside;
        this.twinDim = twinDim;
        this.twinPos = twinPos.immutable();
        this.face = face;
        setChanged();
        if (level != null) level.invalidateCapabilities(worldPosition);
    }

    void unlink() {
        if (twinPos == null) return;
        twinDim = null;
        twinPos = null;
        setChanged();
        if (level != null) level.invalidateCapabilities(worldPosition);
    }

    boolean linkedTo(ResourceKey<Level> dim, BlockPos pos) { return dim.equals(twinDim) && pos.equals(twinPos); }

    /** Sets the role here and on the twin. */
    void setRole(Role role) {
        apply(role);
        FactoryPortBlockEntity twin = twin();
        if (twin != null) twin.apply(role);
    }

    private void apply(Role role) {
        if (level == null || getBlockState().getValue(FactoryPortBlock.ROLE) == role) return;
        level.setBlock(worldPosition, getBlockState().setValue(FactoryPortBlock.ROLE, role), Block.UPDATE_ALL);
        level.invalidateCapabilities(worldPosition);
    }

    boolean paired() {
        var other = twin();
        return other != null && other.role() == role() && other.inside != inside;
    }

    /** The twin, when it is loaded and names this end back. */
    @Nullable
    private FactoryPortBlockEntity twin() {
        if (!(level instanceof ServerLevel sl) || twinDim == null || twinPos == null) return null;
        ServerLevel other = sl.getServer().getLevel(twinDim);
        if (other == null || !other.isLoaded(twinPos)) return null;
        return other.getBlockEntity(twinPos) instanceof FactoryPortBlockEntity t && t.linkedTo(sl.dimension(), worldPosition) ? t : null;
    }

    private long nextPulse;

    /** One short outward trail per pair. Requests, failed transfers and unloaded twins stay quiet. */
    private void pulse() {
        if (!(level instanceof ServerLevel sl) || !sl.getServer().isSameThread() || sl.getGameTime() < nextPulse) return;
        FactoryPortBlockEntity other = twin();
        if (other == null) return;
        trail(sl);
        if (other.level instanceof ServerLevel far) other.trail(far);
    }

    private void trail(ServerLevel sl) {
        nextPulse = sl.getGameTime() + 10;
        com.cybersicilian.exile_core.progress.OperatorCredit.finish(this, "exile_core:factory_hall");
        var origin = net.minecraft.world.phys.Vec3.atCenterOf(worldPosition);
        var direction = net.minecraft.world.phys.Vec3.atLowerCornerOf(face.getNormal());
        var tip = origin.add(direction.scale(.55));
        sl.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
                tip.x, tip.y, tip.z, 0, direction.x, direction.y, direction.z, .065);
    }

    /** The capability of whatever touches the twin on its far side, or null. */
    @Nullable
    private <T> T far(BlockCapability<T, Direction> cap, Role expected) {
        if (isRemoved() || role() != expected) return null;
        FactoryPortBlockEntity t = twin();
        if (t == null || t.role() != expected || t.inside == inside || !(t.level instanceof ServerLevel other)) return null;
        BlockPos n = t.worldPosition.relative(t.face);
        if (!other.isLoaded(n)) return null;
        int[] chain = CHAIN.get();
        if (chain[0] >= MAX_CHAIN) return null;
        chain[0]++;
        try {
            return other.getCapability(cap, n, t.face.getOpposite());
        } finally {
            chain[0]--;
        }
    }

    /** Whether putting into this end is allowed by the role (outside: the role takes in; inside: it gives out). */
    @Override public boolean puts() { return inside ? role().rule.givesOut() : role().rule.takesIn(); }

    @Override public boolean takes() { return inside ? role().rule.takesIn() : role().rule.givesOut(); }

    @Nullable
    IItemHandler items() {
        var expected = role();
        return twinPos != null && expected.items() ? new FactoryPortProxies.Items(() -> far(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, expected), puts(), takes(), this::pulse) : null;
    }

    @Nullable
    IFluidHandler fluids() {
        var expected = role();
        return twinPos != null && expected.fluids() ? new FactoryPortProxies.Fluids(() -> far(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, expected), puts(), takes(), this::pulse) : null;
    }

    @Nullable
    IEnergyStorage energy() {
        var expected = role();
        return twinPos != null && expected.power() ? new FactoryPortProxies.Energy(() -> far(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, expected), this::pulse) : null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("inside", inside);
        tag.putString("face", face.getSerializedName());
        if (twinDim != null && twinPos != null) {
            tag.putString("twin_dim", twinDim.location().toString());
            tag.putLong("twin", twinPos.asLong());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        inside = tag.getBoolean("inside");
        Direction d = Direction.byName(tag.getString("face"));
        face = d == null ? Direction.NORTH : d;
        ResourceLocation dim = ResourceLocation.tryParse(tag.getString("twin_dim"));
        if (dim != null && tag.contains("twin")) {
            twinDim = ResourceKey.create(Registries.DIMENSION, dim);
            twinPos = BlockPos.of(tag.getLong("twin"));
        } else {
            twinDim = null;
            twinPos = null;
        }
    }
}
