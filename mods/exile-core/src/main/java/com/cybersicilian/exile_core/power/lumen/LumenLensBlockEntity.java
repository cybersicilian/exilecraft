package com.cybersicilian.exile_core.power.lumen;

import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile.rules.belt.Lumen;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import java.util.ArrayList;
import java.util.List;
import java.util.ListIterator;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

/**
 * The Lumen Lens's block entity (#2419): the one block entity a lumen has. It traces the lumen's cells
 * ({@link LumenPath}), keeps the beam's last shot and the phase ({@link Lumen#phase}), carries {@link LumenCargo} (tracked
 * stacks and parcels, never item entities), and moves creatures by one box sweep a tick while loaded. Items and fluids
 * come in by its sides ({@link #items}, {@link #fluids}) or by entering the channel; they go into the inventory or tank
 * at the far end, or drop (items) and are lost (fluids, gases) in the open. A signal beside it reverses the flow: things
 * then run back to the lens and out into what stands on its sides, and the far end's inventory or tank feeds it.
 */
@KeepsState.Exempt("Working state: the traced path, the beam's phase and cargo in flight; a lens set down again traces its lumen afresh.")
public class LumenLensBlockEntity extends BlockEntity {
    /** Ticks between re-traces of the cells (a block placed in the channel far from the lens). */
    private static final int RETRACE = 20;
    /** Ticks between looks for a signal, loose items in the channel, and (reversed) the far end's stock. */
    private static final int LOOK = 4;
    /** Most things in transit at once: a full lumen at one a block, both ways. */
    private static final int MAX_CARGO = Lumen.REACH * 2;
    /** Marks an item a lumen dropped, so the lumen does not gather it straight back up. */
    static final String DROPPED = "exile_core:lumen_dropped";
    /** Pull toward the channel's axis, per tick, of a carried creature's offset. */
    private static final double CENTRE = 0.25;
    /** Lenses whose cargo is with the factory engine now (#3178): they hold still while loaded on their own. */
    private static volatile Predicate<LumenLensBlockEntity> held = be -> false;

    private LumenPath path;
    private boolean retrace = true;
    private long landed = -1;
    private long shot;
    private long lastLit = -1;
    private Lumen.Phase phase = Lumen.Phase.OUT;
    private boolean reversed;
    /** The emitter the beam's last shot came from (the fork's {@code BeamSinks.source()}); null when none was seen. */
    private @Nullable BlockPos from;
    /** Set on load: the beam gets its 2-second warning to land again before a reloaded lumen goes out. */
    private boolean waking = true;
    private final List<LumenCargo> cargo = new ArrayList<>();
    private final IItemHandler itemFace = new ItemFace();
    private final IFluidHandler fluidFace = new FluidFace();

    public LumenLensBlockEntity(BlockPos pos, BlockState state) {
        super(LumenLens.BE.get(), pos, state);
        this.path = LumenPath.empty(pos);
    }

    public LumenPath path() {
        return path;
    }

    public Lumen.Phase phase() {
        return phase;
    }

    public boolean reversed() {
        return reversed;
    }

    /** What is in transit now, for the renderer. */
    public List<LumenCargo> cargo() {
        return cargo;
    }

    /** The emitter the beam's last shot came from, or null (#3178: the factory engine bills the lumen to its store). */
    public @Nullable BlockPos beamFrom() {
        return from;
    }

    /** The tick the beam last lit the lens (negative: never). */
    public long lastLit() {
        return lastLit;
    }

    /**
     * Installs the test of whether a lens holds still (#3178): Exile Compat's {@code ManifoldLumens} holds a lens whose
     * cargo went with a Manifold line, so nothing runs in two places. Server side only.
     */
    public static void holdWith(Predicate<LumenLensBlockEntity> test) {
        held = test;
    }

    /**
     * The factory engine's cargo back on the lens (#3178): what was in transit is replaced by {@code back}. A lit lens gets
     * the beam's 2-second warning afresh, as on a load.
     */
    public void putBack(List<LumenCargo> back) {
        cargo.clear();
        for (LumenCargo c : back) if (cargo.size() < MAX_CARGO) cargo.add(c);
        waking = true;
        sync();
    }

    public Direction facing() {
        return getBlockState().getValue(LumenLens.FACING);
    }

    /** The beam's shot (from Oritech's {@code BeamSinks}): takes the lens's need of it, or none when short. */
    long take(long fe, long now) {
        if (fe < Lumen.BEAM_FE_PER_TICK) return 0;
        landed = now;
        shot = fe;
        // A paid shot without an identified emitter must not retain an older source.
        from = BeamCharge.source();
        setChanged();
        return Lumen.BEAM_FE_PER_TICK;
    }

    void retrace() {
        retrace = true;
    }

    /** The item face on {@code side}: the lens's four sides, never its front (the lumen) or back (the beam). */
    static @Nullable IItemHandler items(LumenLensBlockEntity be, @Nullable Direction side) {
        return side == null || side.getAxis() == be.facing().getAxis() ? null : be.itemFace;
    }

    static @Nullable IFluidHandler fluids(LumenLensBlockEntity be, @Nullable Direction side) {
        return side == null || side.getAxis() == be.facing().getAxis() ? null : be.fluidFace;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, LumenLensBlockEntity be) {
        be.tick(level, pos);
    }

    private void tick(Level level, BlockPos pos) {
        if (held.test(this)) return; // its cargo is with the factory engine (#3178)
        long now = level.getGameTime();
        if (waking) {
            waking = false;
            if (phase != Lumen.Phase.OUT) lastLit = Math.max(lastLit, now);
        }
        if (retrace || now % RETRACE == 0) {
            retrace = false;
            LumenPath traced = LumenPath.trace(level, pos, facing());
            if (!traced.same(path)) {
                path = traced;
                sync();
            }
        }
        if (now % LOOK == 0) {
            boolean signal = level.hasNeighborSignal(pos);
            if (signal != reversed) reverse(now);
        }
        boolean lit = Lumen.lit(now, landed, shot);
        if (lit) lastLit = now;
        Lumen.Phase next = Lumen.phase(lit, now, lastLit);
        if (next != phase) {
            Lumen.Phase was = phase;
            phase = next;
            onPhase(level, pos, was, next);
        }
        if (phase == Lumen.Phase.OUT) return;
        if (phase == Lumen.Phase.FLICKER && (now - lastLit) % 10 == 1) sound(level, pos, SoundEvents.BEACON_AMBIENT, 1.6f);
        move(level, pos, now);
        carryCreatures(level, now);
        if (phase == Lumen.Phase.LIT && now % LOOK == 0) {
            gather(level, now);
            if (reversed) pullFromEnd(level, now);
        }
    }

    private void onPhase(Level level, BlockPos pos, Lumen.Phase was, Lumen.Phase now) {
        if (was == Lumen.Phase.OUT && now == Lumen.Phase.LIT) sound(level, pos, SoundEvents.BEACON_ACTIVATE, 1.4f);
        if (now == Lumen.Phase.FLICKER) sound(level, pos, SoundEvents.BEACON_AMBIENT, 1.6f);
        if (now == Lumen.Phase.OUT) {
            sound(level, pos, SoundEvents.BEACON_DEACTIVATE, 1.4f);
            collapse(level);
        }
        sync();
    }

    /** The lumen goes out: items drop where they are, fluids and gases are lost. Creatures fall of themselves. */
    private void collapse(Level level) {
        long now = level.getGameTime();
        for (LumenCargo c : cargo) {
            if (c.isItem()) drop(level, path.point(c.at(now, path.length(), reversed)), c.item());
        }
        cargo.clear();
    }

    /** A reversal: everything in transit is re-based where it is, then runs the other way. */
    private void reverse(long now) {
        double length = path.length();
        cargo.replaceAll(c -> c.rebase(c.at(now, length, reversed), now));
        reversed = !reversed;
        sync();
    }

    /** Delivers what has arrived at its end; what its end does not take waits there. */
    private void move(Level level, BlockPos pos, long now) {
        double length = path.length();
        boolean changed = false;
        for (ListIterator<LumenCargo> it = cargo.listIterator(); it.hasNext(); ) {
            LumenCargo c = it.next();
            if (!Lumen.arrived(c.at(now, length, reversed), length, reversed)) continue;
            LumenCargo rest = reversed ? intoSides(level, pos, c) : intoEnd(level, c);
            if (rest == null) {
                it.remove();
                changed = true;
            } else if (!rest.equals(c)) {
                it.set(rest);
                changed = true;
            }
        }
        if (changed) sync();
    }

    /** Into the inventory or tank at the far end; in the open (or a block that holds neither), dropped or lost. */
    private @Nullable LumenCargo intoEnd(Level level, LumenCargo c) {
        BlockPos end = path.end();
        Direction face = path.endFace();
        if (end != null && c.isItem()) {
            IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, end, face);
            if (h != null) return insert(h, c); // a full inventory holds it at the end
        } else if (end != null) {
            IFluidHandler h = level.getCapability(Capabilities.FluidHandler.BLOCK, end, face);
            if (h != null) return fill(h, c);
        }
        if (c.isItem()) drop(level, path.point(path.length()), c.item());
        return null;
    }

    /** Back at the lens: into what stands on its four sides, in order; held when none takes it. */
    private @Nullable LumenCargo intoSides(Level level, BlockPos pos, LumenCargo c) {
        LumenCargo rest = c;
        for (Direction d : Direction.values()) {
            if (d.getAxis() == facing().getAxis()) continue;
            BlockPos side = pos.relative(d);
            rest = rest.isItem()
                    ? insert(level.getCapability(Capabilities.ItemHandler.BLOCK, side, d.getOpposite()), rest)
                    : fill(level.getCapability(Capabilities.FluidHandler.BLOCK, side, d.getOpposite()), rest);
            if (rest == null) return null;
        }
        return rest;
    }

    /** What {@code h} leaves of the item; {@code c} itself when there is no handler. */
    private static @Nullable LumenCargo insert(@Nullable IItemHandler h, LumenCargo c) {
        if (h == null) return c;
        ItemStack rest = ItemHandlerHelper.insertItem(h, c.item().copy(), false);
        if (rest.isEmpty()) return null;
        return rest.getCount() == c.item().getCount() ? c : c.withItem(rest);
    }

    private static @Nullable LumenCargo fill(@Nullable IFluidHandler h, LumenCargo c) {
        if (h == null) return c;
        int took = h.fill(c.fluid().copy(), IFluidHandler.FluidAction.EXECUTE);
        if (took >= c.fluid().getAmount()) return null;
        return took <= 0 ? c : c.withFluid(c.fluid().copyWithAmount(c.fluid().getAmount() - took));
    }

    /** One sweep: every creature standing in a cell rides at a sprint along it, centred on the channel, with no gravity. */
    private void carryCreatures(Level level, long now) {
        AABB box = path.bounds();
        if (box == null) return;
        for (Entity e : level.getEntities((Entity) null, box, LumenLensBlockEntity::carriable)) {
            Integer i = path.index(BlockPos.containing(e.getBoundingBox().getCenter()));
            if (i == null) continue;
            Direction dir = reversed ? path.dir(i).getOpposite() : path.dir(i);
            BlockPos cell = path.cells().get(i);
            if (passSolid(e, i, dir)) continue;
            Vec3 axis = Vec3.atBottomCenterOf(cell);
            Vec3 at = e.position();
            Vec3 step = Vec3.atLowerCornerOf(dir.getNormal()).scale(Lumen.SPEED_PER_TICK);
            double vx = dir.getAxis() == Direction.Axis.X ? step.x : (axis.x - at.x) * CENTRE;
            double vy = dir.getAxis() == Direction.Axis.Y ? step.y : (axis.y - at.y) * CENTRE;
            double vz = dir.getAxis() == Direction.Axis.Z ? step.z : (axis.z - at.z) * CENTRE;
            e.setDeltaMovement(vx, vy, vz);
            e.fallDistance = 0;
            e.hurtMarked = true;
        }
    }

    /**
     * Glass and mirrors are solid to a creature but not to the light: one about to meet such a cell is moved across it to
     * the next open cell (into a sealed room without breaking the seal). True when it was moved.
     */
    private boolean passSolid(Entity e, int i, Direction dir) {
        Vec3 ahead = e.getBoundingBox().getCenter().add(Vec3.atLowerCornerOf(dir.getNormal()).scale(e.getBbWidth() / 2 + 0.35));
        Integer j = path.index(BlockPos.containing(ahead));
        if (j == null || j == i || !path.solid(j)) return false;
        int step = reversed ? -1 : 1;
        for (int k = j + step; k >= 0 && k < path.cells().size(); k += step) {
            if (path.solid(k)) continue;
            Vec3 to = Vec3.atBottomCenterOf(path.cells().get(k));
            e.teleportTo(to.x, to.y, to.z);
            e.fallDistance = 0;
            return true;
        }
        return false;
    }

    private static boolean carriable(Entity e) {
        return e instanceof LivingEntity && e.isAlive() && !e.isSpectator() && !e.isPassenger()
                && !(e instanceof Player p && p.getAbilities().flying);
    }

    /** Loose items in a cell join the lumen where they lie. */
    private void gather(Level level, long now) {
        AABB box = path.bounds();
        if (box == null || cargo.size() >= MAX_CARGO) return;
        boolean changed = false;
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, box, e -> e.isAlive() && !e.getPersistentData().getBoolean(DROPPED))) {
            Integer i = path.index(e.blockPosition());
            if (i == null || cargo.size() >= MAX_CARGO) continue;
            cargo.add(LumenCargo.ofItem(e.getItem().copy(), i + 1, now));
            e.discard();
            changed = true;
        }
        if (changed) sync();
    }

    /** Reversed: the far end's inventory or tank feeds the lumen, one stack or parcel a block of gap. */
    private void pullFromEnd(Level level, long now) {
        BlockPos end = path.end();
        double length = path.length();
        if (end == null || length <= 0 || cargo.size() >= MAX_CARGO || !clear(length, now)) return;
        IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, end, path.endFace());
        if (items != null) {
            for (int slot = 0; slot < items.getSlots(); slot++) {
                ItemStack took = items.extractItem(slot, 64, false);
                if (took.isEmpty()) continue;
                cargo.add(LumenCargo.ofItem(took, length, now));
                sync();
                return;
            }
        }
        IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, end, path.endFace());
        if (tank == null) return;
        FluidStack took = tank.drain(Lumen.PARCEL_MB, IFluidHandler.FluidAction.EXECUTE);
        if (took.isEmpty()) return;
        cargo.add(LumenCargo.ofFluid(took, length, now));
        sync();
    }

    /** Whether nothing in transit is within {@link Lumen#GAP} of {@code at}. */
    private boolean clear(double at, long now) {
        double length = path.length();
        for (LumenCargo c : cargo) {
            if (Math.abs(c.at(now, length, reversed) - at) < Lumen.GAP) return false;
        }
        return true;
    }

    /** Whether the sides may feed it now: lit, running outward, with a lumen, and room at the lens. */
    private boolean feeds() {
        return level != null && !held.test(this) && phase == Lumen.Phase.LIT && !reversed && !path.isEmpty() && cargo.size() < MAX_CARGO
                && clear(0, level.getGameTime());
    }

    private void feed(LumenCargo c) {
        cargo.add(c);
        sync();
    }

    /** Breaking the lens drops what it carried at the lens. */
    void spill(Level level) {
        for (LumenCargo c : cargo) {
            if (c.isItem()) drop(level, Vec3.atCenterOf(worldPosition), c.item());
        }
        cargo.clear();
    }

    private static void drop(Level level, Vec3 at, ItemStack stack) {
        ItemEntity e = new ItemEntity(level, at.x, at.y, at.z, stack.copy());
        e.setDeltaMovement(Vec3.ZERO);
        e.getPersistentData().putBoolean(DROPPED, true);
        level.addFreshEntity(e);
    }

    private static void sound(Level level, BlockPos pos, SoundEvent sound, float pitch) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 0.8f, pitch);
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("Landed", landed);
        tag.putLong("Shot", shot);
        tag.putLong("LastLit", lastLit);
        tag.putInt("Phase", phase.ordinal());
        tag.putBoolean("Reversed", reversed);
        if (from != null) tag.putLong("From", from.asLong());
        ListTag list = new ListTag();
        for (LumenCargo c : cargo) list.add(c.save(registries));
        tag.put("Cargo", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        // A paid emitter and cargo can persist. Only a fresh server delivery can light a restored lens.
        boolean clientUpdate = level != null && level.isClientSide;
        landed = clientUpdate && tag.contains("Landed") ? tag.getLong("Landed") : -1L;
        shot = tag.getLong("Shot");
        lastLit = tag.contains("LastLit") ? tag.getLong("LastLit") : -1;
        Lumen.Phase[] phases = Lumen.Phase.values();
        phase = phases[Math.floorMod(tag.getInt("Phase"), phases.length)];
        if (!clientUpdate && phase == Lumen.Phase.LIT) phase = Lumen.Phase.FLICKER;
        reversed = tag.getBoolean("Reversed");
        from = tag.contains("From") ? BlockPos.of(tag.getLong("From")) : null;
        cargo.clear();
        for (Tag t : tag.getList("Cargo", Tag.TAG_COMPOUND)) {
            LumenCargo c = LumenCargo.load((CompoundTag) t, registries);
            if (c != null) cargo.add(c);
        }
        if (tag.contains("Path")) {
            List<BlockPos> cells = new ArrayList<>();
            for (long l : tag.getLongArray("Path")) cells.add(BlockPos.of(l));
            path = LumenPath.ofCells(worldPosition, cells);
        }
        waking = true;
        retrace = true;
    }

    /** The client's copy: the saved state and the cells, so it draws the lumen and its cargo. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        tag.putLongArray("Path", path.cells().stream().mapToLong(BlockPos::asLong).toArray());
        return tag;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** The four sides take one stack at a time, while there is room at the lens. */
    private final class ItemFace implements IItemHandler {
        @Override public int getSlots() { return 1; }
        @Override public ItemStack getStackInSlot(int slot) { return ItemStack.EMPTY; }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }
        @Override public int getSlotLimit(int slot) { return 64; }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return true; }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.isEmpty() || level == null || !feeds()) return stack;
            if (!simulate) feed(LumenCargo.ofItem(stack.copy(), 0, level.getGameTime()));
            return ItemStack.EMPTY;
        }
    }

    /** The four sides take a parcel of fluid or gas at a time, up to {@link Lumen#PARCEL_MB}. */
    private final class FluidFace implements IFluidHandler {
        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int tank) { return FluidStack.EMPTY; }
        @Override public int getTankCapacity(int tank) { return Lumen.PARCEL_MB; }
        @Override public boolean isFluidValid(int tank, FluidStack stack) { return true; }
        @Override public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }
        @Override public FluidStack drain(int maxDrain, FluidAction action) { return FluidStack.EMPTY; }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || level == null || !feeds()) return 0;
            int amount = Math.min(resource.getAmount(), Lumen.PARCEL_MB);
            if (action.execute()) feed(LumenCargo.ofFluid(resource.copyWithAmount(amount), 0, level.getGameTime()));
            return amount;
        }
    }
}
