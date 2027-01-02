package com.hbm.ntm.rbmk;

import com.hbm.ntm.rbmk.sim.ColumnType;
import com.hbm.ntm.rbmk.sim.Rod;
import com.mojang.serialization.MapCodec;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * The RBMK fuel crane (#2774; upstream {@code TileEntityCraneConsole} and {@code TileEntityRBMKAutoloader}, merged into
 * one block): it serves the running reactor whose console is within {@value PanelBlock#REACH} blocks, so nobody has to
 * stand at a hot lid. Each move takes {@value #MOVE_TICKS} ticks, shortened by the speed upgrade
 * ({@link com.hbm.ntm.rbmk.sim.Boost#rodSpeed}): quicker refuelling, never a hotter core. In order, one move at a time:
 * <ol>
 *   <li>a spent rod (a fuel rod down to {@value #SPENT_SHARE} of its fuel, a breeder fully bred) is lifted from its
 *   fuel column into a storage column with room, however hot (the crane is shielded);</li>
 *   <li>a rod from the rack's in-slots (the autoloader: hoppers and pipes feed it) is lowered into an empty fuel column;</li>
 *   <li>a stored rod cool enough for a hand is lifted out to the rack's out-slots, for hoppers to take away.</li>
 * </ol>
 */
public final class Crane {
    /** Ticks one move takes with no speed upgrade. */
    public static final int MOVE_TICKS = 80;
    /** A fuel rod with this share of its fuel left or less counts as spent. */
    public static final double SPENT_SHARE = 0.05;
    /** Rack slots: fresh rods in, cooled rods out. */
    public static final int IN = 4, OUT = 4;

    private Crane() {}

    /** Whether the crane should lift this rod out of its fuel column. */
    static boolean spent(Rod rod) { return rod.spec.breeder() ? rod.spent() : rod.enrichment() <= SPENT_SHARE; }

    public static final class CraneBlock extends BaseEntityBlock {
        public static final MapCodec<CraneBlock> CODEC = simpleCodec(CraneBlock::new);

        public CraneBlock(Properties props) { super(props); }

        @Override
        protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

        @Override
        protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

        @Nullable
        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new CraneEntity(pos, state); }

        @Nullable
        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            return level.isClientSide ? null
                    : createTickerHelper(type, RbmkRegistry.CRANE_BE.get(), (l, p, s, be) -> be.tick((ServerLevel) l));
        }

        @Override
        protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
            if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof CraneEntity crane) crane.drop(level, pos);
            super.onRemove(state, level, pos, newState, movedByPiston);
        }
    }

    /** The rack: slots below {@link #IN} take rods in, the rest only give cooled rods out. */
    static final class Rack extends ItemStackHandler {
        private final Runnable changed;

        Rack(Runnable changed) {
            super(IN + OUT);
            this.changed = changed;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot < IN && stack.getItem() instanceof FuelRodItem && !spent(FuelRodItem.rodOf(stack));
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot < IN ? ItemStack.EMPTY : super.extractItem(slot, amount, simulate);
        }

        @Override
        protected void onContentsChanged(int slot) { changed.run(); }
    }

    public static final class CraneEntity extends BlockEntity {
        private boolean rackChanged = true;
        private final Rack rack = new Rack(() -> {
            rackChanged = true;
            setChanged();
        });
        private double progress;

        public CraneEntity(BlockPos pos, BlockState state) { super(RbmkRegistry.CRANE_BE.get(), pos, state); }

        Rack rack() { return rack; }

        /** One tick: the move under way advances by the reactor's rod speed; at {@link #MOVE_TICKS} the next move is made. */
        void tick(ServerLevel level) {
            Optional<RbmkReactor> reactor = RbmkReactors.near(level, worldPosition, PanelBlock.REACH);
            if (reactor.isEmpty()) {
                progress = 0;
                return;
            }
            long now = level.getGameTime();
            if (rackChanged || now % 10 == 0) {
                reactor.get().activity().rack(worldPosition, now, rackChanged);
                rackChanged = false;
            }
            progress += reactor.get().boost().rodSpeed();
            if (progress < MOVE_TICKS) return;
            progress = 0;
            if (move(level, reactor.get())) {
                level.playSound(null, worldPosition, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.5f, 0.6f);
                setChanged();
            }
        }

        /** Makes the first move there is to make; false when there was none. */
        private boolean move(ServerLevel level, RbmkReactor reactor) {
            ColumnBlockEntity spentFuel = null, emptyFuel = null, roomy = null, cool = null;
            for (ColumnBlockEntity c : reactor.columns()) {
                if (c == null || c.isRemoved() || !level.isLoaded(c.getBlockPos())
                        || level.getBlockEntity(c.getBlockPos()) != c) continue;
                Rod rod = c.peekRod();
                if (c.type() == ColumnType.FUEL) {
                    if (rod == null && emptyFuel == null) emptyFuel = c;
                    else if (rod != null && spentFuel == null && spent(rod)) spentFuel = c;
                } else if (c.type() == ColumnType.STORAGE) {
                    if (roomy == null && c.state.stored.size() < ColumnType.STORAGE.rodSlots()) roomy = c;
                    if (cool == null && rod != null && rod.handSafe()) cool = c;
                }
            }
            var activity = reactor.activity();
            long now = level.getGameTime();
            int period = Math.max(1, (int) Math.ceil(MOVE_TICKS / reactor.boost().rodSpeed()));
            if (spentFuel != null && roomy != null) {
                var original = spentFuel.state.rod;
                ItemStack taken = spentFuel.takeRod();
                if (taken.isEmpty() || !roomy.insertRod(taken)) {
                    // A completed breeder can change identity at the hatch. Restore the original rod.
                    spentFuel.state.rod = original;
                    spentFuel.setChanged();
                    return false;
                }
                activity.moved(ReactorActivity.Kind.SPENT, now, period, spentFuel.getBlockPos(),
                        roomy.getBlockPos(), worldPosition, -1, taken, 1);
                clank(level, spentFuel, roomy);
                return true;
            }
            int in = firstSlot(0, IN, false);
            if (emptyFuel != null && in >= 0 && emptyFuel.insertRod(rack.getStackInSlot(in))) {
                ItemStack loaded = rack.getStackInSlot(in);
                rack.setStackInSlot(in, loaded.copyWithCount(loaded.getCount() - 1));
                activity.moved(ReactorActivity.Kind.LOAD, now, period, worldPosition,
                        emptyFuel.getBlockPos(), worldPosition, in, loaded, 1);
                clank(level, null, emptyFuel);
                return true;
            }
            int out = firstSlot(IN, IN + OUT, true);
            if (cool != null && out >= 0) {
                ItemStack taken = cool.takeRod();
                if (taken.isEmpty()) return false;
                rack.setStackInSlot(out, taken);
                activity.moved(ReactorActivity.Kind.UNLOAD, now, period, cool.getBlockPos(),
                        worldPosition, worldPosition, out, taken, 1);
                clank(level, cool, null);
                return true;
            }
            return false;
        }

        /** The first slot in {@code [from, to)} that is empty ({@code empty}) or holds something. */
        private int firstSlot(int from, int to, boolean empty) {
            for (int i = from; i < to; i++) if (rack.getStackInSlot(i).isEmpty() == empty) return i;
            return -1;
        }

        /** The hatch sounds where a rod was lifted and where it was lowered. */
        private static void clank(ServerLevel level, @Nullable ColumnBlockEntity from, @Nullable ColumnBlockEntity to) {
            if (from != null) level.playSound(null, from.getBlockPos().above(), SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.8f, 0.6f);
            if (to != null) level.playSound(null, to.getBlockPos().above(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.8f, 0.6f);
        }

        void drop(Level level, BlockPos pos) {
            for (int i = 0; i < rack.getSlots(); i++) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), rack.getStackInSlot(i));
            for (int i = 0; i < rack.getSlots(); i++) rack.setStackInSlot(i, ItemStack.EMPTY);
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider regs) {
            super.saveAdditional(tag, regs);
            tag.put("rack", rack.serializeNBT(regs));
            tag.putDouble("progress", progress);
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider regs) {
            super.loadAdditional(tag, regs);
            if (tag.contains("rack")) rack.deserializeNBT(regs, tag.getCompound("rack"));
            progress = tag.getDouble("progress");
        }
    }
}
