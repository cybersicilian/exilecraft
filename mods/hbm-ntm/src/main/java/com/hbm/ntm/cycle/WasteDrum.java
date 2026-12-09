package com.hbm.ntm.cycle;

import com.hbm.ntm.api.ContaminationSink;
import com.hbm.ntm.api.ReactorCrew;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The waste drum (upstream {@code WasteDrum}; plan § 2, keep row 6): where PUREX's and the lab's waste goes to stay.
 * Use waste on it (or pipe it in) to fill it. It radiates (an Exile Core exposure row on {@code hbm:waste_drum}),
 * needs water against its faces while the waste is hot ({@link DrumRules}: sink it in a pond), steams and hisses while
 * it boils dry, and spills into land contamination if it stays dry or is broken with waste in it. Waste never comes
 * back out: a drum is storage for good, and its heat runs down on its own.
 */
public final class WasteDrum {
    private WasteDrum() {}

    public static final class DrumBlock extends CycleBlock {
        public DrumBlock(Properties props) { super(props, DrumBlock::new); }

        @Nullable
        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Entity(pos, state); }

        @Override
        protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                                  InteractionHand hand, BlockHitResult hit) {
            if (!stack.is(CycleRegistry.NUCLEAR_WASTE.get()) || !(level.getBlockEntity(pos) instanceof Entity drum))
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (level.isClientSide) return ItemInteractionResult.SUCCESS;
            int moved = drum.fill(stack.getCount());
            if (moved <= 0) ReactorCrew.get().refused((ServerPlayer) player, pos, ReactorCrew.Refusal.FULL);
            else {
                stack.shrink(moved);
                level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.8f, 0.5f);
            }
            return ItemInteractionResult.CONSUME;
        }

        /** Broken, blown up or pushed out of the world with waste in it, the drum spills. */
        @Override
        protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
            if (!state.is(now.getBlock()) && level.getBlockEntity(pos) instanceof Entity drum) drum.spill();
            super.onRemove(state, level, pos, now, moved);
        }
    }

    /** The drum's waste and its decay heat (lazy: worked out from the time it was last written). */
    public static final class Entity extends BlockEntity implements CycleBlock.Ticking, IItemHandler {
        private int waste, dry;
        private double heat;
        private long heatAt;

        public Entity(BlockPos pos, BlockState state) { super(CycleRegistry.DRUM_BE.get(), pos, state); }

        private long now() { return level == null ? 0 : level.getGameTime(); }

        /** Decay heat now. */
        public double heat() { return DrumRules.decayed(heat, now() - heatAt); }

        public int waste() { return waste; }

        public int dry() { return dry; }

        /** Puts up to {@code n} waste in; returns how many went in. */
        public int fill(int n) {
            int moved = Math.min(n, DrumRules.CAPACITY - waste);
            if (moved <= 0) return 0;
            heat = heat() + moved * DrumRules.HEAT_PER_WASTE;
            heatAt = now();
            waste += moved;
            setChanged();
            return moved;
        }

        /** Open water against its faces: water source blocks, or a waterlogged neighbour. */
        public int waterFaces() {
            if (level == null) return 0;
            int n = 0;
            for (Direction d : Direction.values()) {
                FluidState f = level.getFluidState(worldPosition.relative(d));
                if (f.is(FluidTags.WATER) && f.isSource()) n++;
            }
            return n;
        }

        @Override
        public void serverTick() {
            if (level != null && Math.floorMod(level.getGameTime() + worldPosition.asLong(), 20L) == 0) second();
        }

        /** One second: count the dry time when there is too little water, and spill once it has run out. */
        public void second() {
            if (waste <= 0) {
                dry = 0;
                return;
            }
            int needed = DrumRules.waterNeeded(heat());
            int was = dry;
            dry = DrumRules.dryAfter(dry, waterFaces(), needed);
            if (dry != was) setChanged();
            if (dry > 0 && level instanceof ServerLevel sl && dry % 5 == 0) {
                double x = worldPosition.getX() + 0.5, y = worldPosition.getY() + 1.0, z = worldPosition.getZ() + 0.5;
                sl.sendParticles(ParticleTypes.CLOUD, x, y, z, 3, 0.2, 0.1, 0.2, 0.01);
                sl.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.4f, 0.6f + 0.4f * dry / DrumRules.BOIL_DRY);
            }
            if (dry >= DrumRules.BOIL_DRY) spill();
        }

        /** Spills the waste into the land around the drum. */
        public void spill() {
            if (waste <= 0 || !(level instanceof ServerLevel sl)) return;
            ContaminationSink.get().contaminate(sl, worldPosition, ContaminationSink.Kind.SPILL, waste * DrumRules.SPILL_PER_WASTE);
            sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, worldPosition.getX() + 0.5, worldPosition.getY() + 1.0, worldPosition.getZ() + 0.5,
                    12, 0.3, 0.2, 0.3, 0.02);
            sl.playSound(null, worldPosition, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 1f, 0.5f);
            waste = 0;
            heat = 0;
            dry = 0;
            setChanged();
        }

        // Item handler: one slot that takes waste and gives nothing back.

        @Override
        public int getSlots() { return 1; }

        @Override
        public ItemStack getStackInSlot(int slot) { return ItemStack.EMPTY; }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!isItemValid(slot, stack)) return stack;
            int moved = Math.min(stack.getCount(), DrumRules.CAPACITY - waste);
            if (moved <= 0) return stack;
            if (!simulate) fill(moved);
            return stack.copyWithCount(stack.getCount() - moved);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }

        @Override
        public int getSlotLimit(int slot) { return DrumRules.CAPACITY; }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) { return stack.is(CycleRegistry.NUCLEAR_WASTE.get()); }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider regs) {
            super.saveAdditional(tag, regs);
            tag.putInt("waste", waste);
            tag.putInt("dry", dry);
            tag.putDouble("heat", heat);
            tag.putLong("heatAt", heatAt);
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider regs) {
            super.loadAdditional(tag, regs);
            waste = tag.getInt("waste");
            dry = tag.getInt("dry");
            heat = tag.getDouble("heat");
            heatAt = tag.getLong("heatAt");
        }
    }
}
