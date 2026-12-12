package com.hbm.ntm.laser;

import com.hbm.ntm.api.ReactorCrew;
import com.hbm.ntm.cycle.CycleBlock;
import com.hbm.ntm.rbmk.RbmkRegistry;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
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
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Inertial Confinement Fusion chamber (upstream {@code ICF*}; plan § 2 keep row 12, #2530): Act 9 laser-driven fusion
 * power, a second road beside CelesTech's stars and the laser grid's biggest sink. Feed deuterium-tritium fuel either
 * as crafted {@code hbm:dt_pellet} items or by piping {@code #c:deuterium} gas alongside {@code hbm:tritium_cell}s;
 * Enderic Laser beams charge its capacitor bank through {@link LaserBridge}. Each {@value #SHOT_FE} FE shot crushes
 * one pellet and yields {@value #SHOT_YIELD_FE} FE of net electricity pushed out to adjacent wires on every face.
 *
 * <p>{@link LaserRegistry} exposes {@code EnergyStorage} only on non-null sides ({@code side != null}), keeping the
 * null side absent so Oritech's {@code LaserArmBlockBehavior} always routes beams through {@code BeamSinks}.
 */
public final class Icf {
    /** Any deuterium gas the pack provides (CelesTech's centrifuge output). */
    public static final TagKey<Fluid> DEUTERIUM_FLUID = TagKey.create(Registries.FLUID,
            ResourceLocation.fromNamespaceAndPath("c", "deuterium"));

    /** Laser capacitor capacity (FE). */
    public static final long BEAM_CAPACITY = 200_000L;
    /** Laser energy spent per ignition shot (FE). */
    public static final long SHOT_FE = 100_000L;
    /** Net electrical output per ignition shot (FE; 3.2x gain over the laser pulse). */
    public static final int SHOT_YIELD_FE = 320_000;
    /** Maximum FE buffered for grid push-out. */
    public static final int ENERGY_CAPACITY = 1_000_000;
    /** Maximum FE pushed per face per tick. */
    public static final int PUSH = 32_000;
    /** Deuterium gas taken per direct-fuel shot (mB). */
    public static final int DEUTERIUM_PER_SHOT = 250;
    /** Internal deuterium gas buffer (mB). */
    public static final int TANK_MB = 4_000;
    /** Maximum pellets or tritium cells held in the chamber magazine. */
    public static final int FUEL_MAX = 64;
    static final double WORK_XP = 8;

    private Icf() {}

    public static final class IcfBlock extends CycleBlock {
        public IcfBlock(Properties props) { super(props, IcfBlock::new); }

        @Nullable
        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Entity(pos, state); }

        @Override
        protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                                  InteractionHand hand, BlockHitResult hit) {
            if (!(level.getBlockEntity(pos) instanceof Entity icf)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            boolean pellet = stack.is(LaserRegistry.DT_PELLET.get());
            boolean tritium = stack.is(RbmkRegistry.TRITIUM_CELL.get());
            if (pellet || tritium) {
                if (level.isClientSide) return ItemInteractionResult.SUCCESS;
                int moved = pellet ? icf.addPellets(stack) : icf.addTritium(stack);
                if (moved > 0) {
                    level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.7f, 1.3f);
                    ReactorCrew.get().trained((ServerPlayer) player, WORK_XP);
                } else {
                    ReactorCrew.get().refused((ServerPlayer) player, pos, ReactorCrew.Refusal.FULL);
                }
                return ItemInteractionResult.CONSUME;
            }
            if (level.isClientSide) return ItemInteractionResult.SUCCESS;
            if (FluidUtil.interactWithFluidHandler(player, hand, icf.deuteriumHandler)) {
                level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.7f, 1.2f);
                ReactorCrew.get().trained((ServerPlayer) player, WORK_XP);
                return ItemInteractionResult.CONSUME;
            }
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!(level.getBlockEntity(pos) instanceof Entity icf)) return InteractionResult.PASS;
            if (level.isClientSide) return InteractionResult.SUCCESS;
            ItemStack out = icf.takeFuel();
            if (out.isEmpty()) ReactorCrew.get().refused((ServerPlayer) player, pos, ReactorCrew.Refusal.EMPTY);
            else {
                if (!player.getInventory().add(out)) player.drop(out, false);
                level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.7f, 1.2f);
            }
            return InteractionResult.CONSUME;
        }

        @Override
        protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
            if (!state.is(now.getBlock()) && level.getBlockEntity(pos) instanceof Entity icf) icf.dropContents(level, pos);
            super.onRemove(state, level, pos, now, moved);
        }
    }

    /** ICF state: laser capacitor charge, D-T pellets, direct tritium/deuterium fuel, and FE output buffer. */
    public static final class Entity extends BlockEntity implements CycleBlock.Ticking, IItemHandler {
        /** Extract-only FE buffer pushed to wires on every non-null face. */
        public final CycleBlock.Store energy = new CycleBlock.Store(ENERGY_CAPACITY, 0, PUSH);
        private long beamCharge;
        private int pellets;
        private int tritium;
        private FluidStack deuterium = FluidStack.EMPTY;
        private int shots;

        /** Fluid handler accepting {@code #c:deuterium} gas for direct-fuel ignition beside pellets. */
        public final IFluidHandler deuteriumHandler = new IFluidHandler() {
            @Override
            public int getTanks() { return 1; }

            @Override
            public FluidStack getFluidInTank(int tank) { return tank == 0 ? deuterium : FluidStack.EMPTY; }

            @Override
            public int getTankCapacity(int tank) { return TANK_MB; }

            @Override
            public boolean isFluidValid(int tank, FluidStack stack) {
                return tank == 0 && !stack.isEmpty() && stack.is(DEUTERIUM_FLUID);
            }

            @Override
            public int fill(FluidStack resource, FluidAction action) {
                if (!isFluidValid(0, resource)) return 0;
                if (!deuterium.isEmpty() && !FluidStack.isSameFluidSameComponents(deuterium, resource)) return 0;
                int moved = Math.min(TANK_MB - deuterium.getAmount(), resource.getAmount());
                if (moved <= 0) return 0;
                if (action.execute()) {
                    if (deuterium.isEmpty()) deuterium = resource.copyWithAmount(moved);
                    else deuterium.grow(moved);
                    setChanged();
                }
                return moved;
            }

            @Override
            public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }

            @Override
            public FluidStack drain(int maxDrain, FluidAction action) { return FluidStack.EMPTY; }
        };

        public Entity(BlockPos pos, BlockState state) { super(LaserRegistry.ICF_BE.get(), pos, state); }

        static long acceptBeam(BlockEntity be, long fe) {
            return be instanceof Entity icf ? icf.acceptBeam(fe) : 0L;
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

        public int addPellets(ItemStack stack) {
            int moved = Math.min(FUEL_MAX - pellets, stack.getCount());
            if (moved <= 0) return 0;
            pellets += moved;
            stack.shrink(moved);
            setChanged();
            return moved;
        }

        public int addTritium(ItemStack stack) {
            int moved = Math.min(FUEL_MAX - tritium, stack.getCount());
            if (moved <= 0) return 0;
            tritium += moved;
            stack.shrink(moved);
            setChanged();
            return moved;
        }

        /** Direct deuterium fill for tests where CelesTech is absent. */
        public void setDeuterium(FluidStack stack) {
            deuterium = stack.isEmpty() ? FluidStack.EMPTY : stack.copyWithAmount(Math.min(TANK_MB, stack.getAmount()));
            setChanged();
        }

        public ItemStack takeFuel() {
            if (pellets > 0) {
                pellets--;
                setChanged();
                return new ItemStack(LaserRegistry.DT_PELLET.get());
            }
            if (tritium > 0) {
                tritium--;
                setChanged();
                return new ItemStack(RbmkRegistry.TRITIUM_CELL.get());
            }
            return ItemStack.EMPTY;
        }

        public long beamCharge() { return beamCharge; }

        public int pellets() { return pellets; }

        public int tritium() { return tritium; }

        public FluidStack deuterium() { return deuterium; }

        public int shots() { return shots; }

        private boolean hasFuel() {
            return pellets > 0 || (tritium > 0 && deuterium.getAmount() >= DEUTERIUM_PER_SHOT);
        }

        private boolean consumeFuel() {
            if (pellets > 0) {
                pellets--;
                return true;
            }
            if (tritium > 0 && deuterium.getAmount() >= DEUTERIUM_PER_SHOT) {
                tritium--;
                deuterium.shrink(DEUTERIUM_PER_SHOT);
                if (deuterium.isEmpty()) deuterium = FluidStack.EMPTY;
                return true;
            }
            return false;
        }

        @Override
        public void serverTick() {
            if (beamCharge >= SHOT_FE && energy.getEnergyStored() + SHOT_YIELD_FE <= energy.getMaxEnergyStored() && hasFuel()) {
                if (consumeFuel()) {
                    beamCharge -= SHOT_FE;
                    energy.generate(SHOT_YIELD_FE);
                    shots++;
                    if (level instanceof ServerLevel sl) {
                        sl.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.9f, 1.4f);
                        sl.sendParticles(ParticleTypes.END_ROD, worldPosition.getX() + 0.5, worldPosition.getY() + 1.1,
                                worldPosition.getZ() + 0.5, 10, 0.25, 0.15, 0.25, 0.04);
                    }
                    setChanged();
                }
            }
            if (level != null && energy.getEnergyStored() > 0) push();
        }

        private void push() {
            boolean movedAny = false;
            for (Direction d : Direction.values()) {
                int have = energy.getEnergyStored();
                if (have <= 0) break;
                IEnergyStorage n = level.getCapability(Capabilities.EnergyStorage.BLOCK, worldPosition.relative(d), d.getOpposite());
                if (n == null || !n.canReceive()) continue;
                int moved = n.receiveEnergy(Math.min(have, PUSH), false);
                if (moved > 0) {
                    energy.use(moved);
                    movedAny = true;
                }
            }
            if (movedAny) setChanged();
        }

        void dropContents(Level level, BlockPos pos) {
            if (pellets > 0) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(),
                        new ItemStack(LaserRegistry.DT_PELLET.get(), pellets));
                pellets = 0;
            }
            if (tritium > 0) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(),
                        new ItemStack(RbmkRegistry.TRITIUM_CELL.get(), tritium));
                tritium = 0;
            }
        }

        // IItemHandler: slot 0 D-T pellets (in), slot 1 tritium cells (in).

        @Override
        public int getSlots() { return 2; }

        @Override
        public ItemStack getStackInSlot(int slot) {
            if (slot == 0 && pellets > 0) return new ItemStack(LaserRegistry.DT_PELLET.get(), pellets);
            if (slot == 1 && tritium > 0) return new ItemStack(RbmkRegistry.TRITIUM_CELL.get(), tritium);
            return ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.isEmpty() || !isItemValid(slot, stack)) return stack;
            if (slot == 0) {
                int moved = Math.min(FUEL_MAX - pellets, stack.getCount());
                if (moved <= 0) return stack;
                if (!simulate) {
                    pellets += moved;
                    setChanged();
                }
                return stack.copyWithCount(stack.getCount() - moved);
            }
            int moved = Math.min(FUEL_MAX - tritium, stack.getCount());
            if (moved <= 0) return stack;
            if (!simulate) {
                tritium += moved;
                setChanged();
            }
            return stack.copyWithCount(stack.getCount() - moved);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }

        @Override
        public int getSlotLimit(int slot) { return FUEL_MAX; }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (slot == 0) return stack.is(LaserRegistry.DT_PELLET.get());
            return slot == 1 && stack.is(RbmkRegistry.TRITIUM_CELL.get());
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider regs) {
            super.saveAdditional(tag, regs);
            tag.putInt("fe", energy.getEnergyStored());
            tag.putLong("beam", beamCharge);
            tag.putInt("pellets", pellets);
            tag.putInt("tritium", tritium);
            tag.putInt("shots", shots);
            if (!deuterium.isEmpty()) tag.put("deuterium", deuterium.save(regs));
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider regs) {
            super.loadAdditional(tag, regs);
            energy.set(tag.getInt("fe"));
            beamCharge = Math.max(0L, Math.min(BEAM_CAPACITY, tag.getLong("beam")));
            pellets = Math.max(0, Math.min(FUEL_MAX, tag.getInt("pellets")));
            tritium = Math.max(0, Math.min(FUEL_MAX, tag.getInt("tritium")));
            shots = tag.getInt("shots");
            deuterium = tag.contains("deuterium") ? FluidStack.parseOptional(regs, tag.getCompound("deuterium")) : FluidStack.EMPTY;
        }
    }
}
