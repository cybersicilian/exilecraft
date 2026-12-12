package com.hbm.ntm.laser;

import com.hbm.ntm.api.ReactorCrew;
import com.hbm.ntm.cycle.CycleBlock;
import com.hbm.ntm.fuel.NuclearFluids;
import com.hbm.ntm.fuel.NuclearItems;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * SILEX (upstream {@code MachineSILEX}; plan § 2 keep row 4, #2530): Act 8 laser isotope separation fed by the pack's
 * laser grid (NTM's free-electron laser is cut). Pipe natural or reactor-grade UF6 in (or use a sealed bucket on it)
 * and aim an Enderic Laser at the block; each pass raises UF6 one grade ({@code NATURAL -> REACTOR -> WEAPONS}) in one
 * compact block with higher yield than the centrifuge cascade, dropping depleted uranium tails for hand pickup or a
 * hopper. Exposes no {@code EnergyStorage} capability so Oritech's laser delivers straight into {@link LaserBridge}.
 */
public final class Silex {
    /** Internal tank size for feed and enriched UF6 (mB). */
    public static final int TANK_MB = 4_000;
    /** UF6 taken per laser pass (mB). */
    public static final int FEED_MB = 1_000;
    /** Next-grade UF6 yielded per pass (mB; higher selectivity than the 250 mB centrifuge). */
    public static final int PRODUCT_MB = 350;
    /** Depleted uranium tails per pass. */
    public static final int TAILS_COUNT = 1;
    /** Maximum laser beam energy buffered (FE). */
    public static final long BEAM_CAPACITY = 40_000L;
    /** Laser energy spent per tick while separating (FE). */
    public static final long FE_PER_TICK = 160L;
    /** Ticks per separation pass (5 s, total 16,000 FE of beam light). */
    public static final int TICKS = 100;
    /** Total laser energy spent per pass (FE). */
    public static final long WORK_FE = FE_PER_TICK * TICKS;
    static final double WORK_XP = 6;

    private Silex() {}

    /** The enriched fluid one SILEX pass makes from {@code feed}, or null if {@code feed} cannot be enriched further. */
    @Nullable
    public static Fluid nextGrade(Fluid feed) {
        if (feed.isSame(NuclearFluids.URANIUM_HEXAFLUORIDE.source().get())) return NuclearFluids.REACTOR_GRADE_UF6.source().get();
        if (feed.isSame(NuclearFluids.REACTOR_GRADE_UF6.source().get())) return NuclearFluids.WEAPONS_GRADE_UF6.source().get();
        return null;
    }

    public static final class SilexBlock extends CycleBlock {
        public SilexBlock(Properties props) { super(props, SilexBlock::new); }

        @Nullable
        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Entity(pos, state); }

        @Override
        protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                                  InteractionHand hand, BlockHitResult hit) {
            if (!(level.getBlockEntity(pos) instanceof Entity silex)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (level.isClientSide) return ItemInteractionResult.SUCCESS;
            if (FluidUtil.interactWithFluidHandler(player, hand, silex)) {
                level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.7f, 1.1f);
                ReactorCrew.get().trained((ServerPlayer) player, WORK_XP);
                return ItemInteractionResult.CONSUME;
            }
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!(level.getBlockEntity(pos) instanceof Entity silex)) return InteractionResult.PASS;
            if (level.isClientSide) return InteractionResult.SUCCESS;
            ItemStack taken = silex.takeTails();
            if (taken.isEmpty()) ReactorCrew.get().refused((ServerPlayer) player, pos, ReactorCrew.Refusal.EMPTY);
            else {
                if (!player.getInventory().add(taken)) player.drop(taken, false);
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6f, 0.9f);
                ReactorCrew.get().trained((ServerPlayer) player, WORK_XP);
            }
            return InteractionResult.CONSUME;
        }

        @Override
        protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
            if (!state.is(now.getBlock()) && level.getBlockEntity(pos) instanceof Entity silex) silex.dropContents(level, pos);
            super.onRemove(state, level, pos, now, moved);
        }
    }

    /** SILEX's state: its laser charge, UF6 feed tank, enriched product tank, depleted tails, and batch progress. */
    public static final class Entity extends BlockEntity implements CycleBlock.Ticking, IFluidHandler, IItemHandler {
        private long beamCharge;
        private FluidStack feed = FluidStack.EMPTY;
        private FluidStack product = FluidStack.EMPTY;
        private ItemStack tails = ItemStack.EMPTY;
        private int progress;

        public Entity(BlockPos pos, BlockState state) { super(LaserRegistry.SILEX_BE.get(), pos, state); }

        /** {@code BeamSinks} callback: accepts up to {@code fe} into the laser buffer. */
        static long acceptBeam(BlockEntity be, long fe) {
            return be instanceof Entity silex ? silex.acceptBeam(fe) : 0L;
        }

        public long acceptBeam(long fe) {
            if (fe <= 0) return 0L;
            long room = BEAM_CAPACITY - beamCharge;
            long took = Math.min(room, fe);
            if (took > 0) {
                beamCharge += took;
                setChanged();
            }
            return took;
        }

        public long beamCharge() { return beamCharge; }

        public FluidStack feed() { return feed; }

        public FluidStack product() { return product; }

        public ItemStack tails() { return tails; }

        public ItemStack takeTails() {
            if (tails.isEmpty()) return ItemStack.EMPTY;
            ItemStack out = tails;
            tails = ItemStack.EMPTY;
            setChanged();
            return out;
        }

        private boolean ready() {
            if (feed.getAmount() < FEED_MB) return false;
            Fluid next = nextGrade(feed.getFluid());
            if (next == null) return false;
            if (!product.isEmpty() && (!product.getFluid().isSame(next) || product.getAmount() + PRODUCT_MB > TANK_MB)) return false;
            if (!tails.isEmpty() && tails.getCount() + TAILS_COUNT > tails.getMaxStackSize()) return false;
            return true;
        }

        @Override
        public void serverTick() {
            if (!ready()) {
                progress = 0;
                return;
            }
            if (beamCharge < FE_PER_TICK) return;
            beamCharge -= FE_PER_TICK;
            progress++;
            if (progress % 25 == 0 && level instanceof ServerLevel sl) {
                sl.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.4f, 1.5f);
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, worldPosition.getX() + 0.5, worldPosition.getY() + 1.05,
                        worldPosition.getZ() + 0.5, 4, 0.2, 0.05, 0.2, 0.01);
            }
            if (progress >= TICKS) finish();
            setChanged();
        }

        private void finish() {
            Fluid next = nextGrade(feed.getFluid());
            if (next == null) {
                progress = 0;
                return;
            }
            feed.shrink(FEED_MB);
            if (feed.isEmpty()) feed = FluidStack.EMPTY;
            if (product.isEmpty()) product = new FluidStack(next, PRODUCT_MB);
            else product.grow(PRODUCT_MB);
            if (tails.isEmpty()) tails = new ItemStack(NuclearItems.DEPLETED_URANIUM.get(), TAILS_COUNT);
            else tails.grow(TAILS_COUNT);
            progress = 0;
            if (level instanceof ServerLevel sl) {
                sl.playSound(null, worldPosition, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.5f, 1.6f);
            }
        }

        void dropContents(Level level, BlockPos pos) {
            if (!tails.isEmpty()) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), tails);
                tails = ItemStack.EMPTY;
            }
        }

        // IFluidHandler: tank 0 feed (in), tank 1 enriched product (out).

        @Override
        public int getTanks() { return 2; }

        @Override
        public FluidStack getFluidInTank(int tank) { return tank == 0 ? feed : product; }

        @Override
        public int getTankCapacity(int tank) { return TANK_MB; }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tank == 0 && !stack.isEmpty() && nextGrade(stack.getFluid()) != null;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || nextGrade(resource.getFluid()) == null) return 0;
            if (!feed.isEmpty() && !FluidStack.isSameFluidSameComponents(feed, resource)) return 0;
            int moved = Math.min(TANK_MB - feed.getAmount(), resource.getAmount());
            if (moved <= 0) return 0;
            if (action.execute()) {
                if (feed.isEmpty()) feed = resource.copyWithAmount(moved);
                else feed.grow(moved);
                setChanged();
            }
            return moved;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || product.isEmpty() || !FluidStack.isSameFluidSameComponents(product, resource)) {
                return FluidStack.EMPTY;
            }
            return drain(resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            if (maxDrain <= 0 || product.isEmpty()) return FluidStack.EMPTY;
            int moved = Math.min(maxDrain, product.getAmount());
            FluidStack out = product.copyWithAmount(moved);
            if (action.execute()) {
                product.shrink(moved);
                if (product.isEmpty()) product = FluidStack.EMPTY;
                setChanged();
            }
            return out;
        }

        // IItemHandler: slot 0 depleted uranium tails (extract only).

        @Override
        public int getSlots() { return 1; }

        @Override
        public ItemStack getStackInSlot(int slot) { return slot == 0 ? tails : ItemStack.EMPTY; }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (slot != 0 || amount <= 0 || tails.isEmpty()) return ItemStack.EMPTY;
            int moved = Math.min(amount, tails.getCount());
            ItemStack out = tails.copyWithCount(moved);
            if (!simulate) {
                tails.shrink(moved);
                if (tails.isEmpty()) tails = ItemStack.EMPTY;
                setChanged();
            }
            return out;
        }

        @Override
        public int getSlotLimit(int slot) { return 64; }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) { return false; }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider regs) {
            super.saveAdditional(tag, regs);
            tag.putLong("beam", beamCharge);
            tag.putInt("progress", progress);
            if (!feed.isEmpty()) tag.put("feed", feed.save(regs));
            if (!product.isEmpty()) tag.put("product", product.save(regs));
            if (!tails.isEmpty()) tag.put("tails", tails.save(regs));
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider regs) {
            super.loadAdditional(tag, regs);
            beamCharge = Math.max(0L, Math.min(BEAM_CAPACITY, tag.getLong("beam")));
            progress = tag.getInt("progress");
            feed = tag.contains("feed") ? FluidStack.parseOptional(regs, tag.getCompound("feed")) : FluidStack.EMPTY;
            product = tag.contains("product") ? FluidStack.parseOptional(regs, tag.getCompound("product")) : FluidStack.EMPTY;
            tails = tag.contains("tails") ? ItemStack.parseOptional(regs, tag.getCompound("tails")) : ItemStack.EMPTY;
        }
    }
}
