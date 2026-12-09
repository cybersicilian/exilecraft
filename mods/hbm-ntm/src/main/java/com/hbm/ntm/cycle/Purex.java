package com.hbm.ntm.cycle;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.ReactorCrew;
import com.hbm.ntm.rbmk.FuelRodItem;
import com.hbm.ntm.rbmk.sim.Rod;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * PUREX (upstream {@code MachinePUREX}; plan § 2, keep row 5): reprocessing on the electricity grid. Use a spent RBMK
 * rod on it to lower the rod in, use nitric acid on it to fill its acid; with both and FE on its wire it dissolves the
 * rod and parts out uranium, plutonium, neptunium and waste ({@link Reprocessing}). Use it with an empty hand to take
 * what it parted out. Pipes and hoppers reach the same slots ({@link Entity} is an item handler): rod and acid in, the
 * products out, so the waste can run straight on to a drum.
 */
public final class Purex {
    /** What counts as nitric acid (ChemLib's, made in the retort from saltpeter and green vitriol). */
    public static final TagKey<Item> NITRIC_ACID = TagKey.create(Registries.ITEM, HbmNtm.id("purex/nitric_acid"));
    /** Acid it holds. */
    public static final int ACID_MAX = 8;
    /** Engineering XP for loading it or emptying it. */
    static final double WORK_XP = 6;

    private Purex() {}

    public static final class PurexBlock extends CycleBlock {
        public PurexBlock(Properties props) { super(props, PurexBlock::new); }

        @Nullable
        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Entity(pos, state); }

        @Override
        protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                                  InteractionHand hand, BlockHitResult hit) {
            if (!(level.getBlockEntity(pos) instanceof Entity purex)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            boolean rod = stack.getItem() instanceof FuelRodItem, acid = stack.is(NITRIC_ACID);
            if (!rod && !acid) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (level.isClientSide) return ItemInteractionResult.SUCCESS;
            ServerPlayer sp = (ServerPlayer) player;
            if (rod) {
                Rod r = FuelRodItem.rodOf(stack);
                if (!r.handSafe()) ReactorCrew.get().refused(sp, pos, ReactorCrew.Refusal.HOT);
                else if (!Reprocessing.takes(r.spec, r.enrichment())) ReactorCrew.get().refused(sp, pos, ReactorCrew.Refusal.WRONG_ITEM);
                else if (!purex.insertRod(stack)) ReactorCrew.get().refused(sp, pos, ReactorCrew.Refusal.FULL);
                else {
                    stack.shrink(1);
                    worked(level, pos, sp);
                }
            } else if (purex.addAcid(stack) > 0) worked(level, pos, sp);
            else ReactorCrew.get().refused(sp, pos, ReactorCrew.Refusal.FULL);
            return ItemInteractionResult.CONSUME;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!(level.getBlockEntity(pos) instanceof Entity purex)) return InteractionResult.PASS;
            if (level.isClientSide) return InteractionResult.SUCCESS;
            List<ItemStack> out = purex.takeOutputs();
            if (out.isEmpty()) ReactorCrew.get().refused((ServerPlayer) player, pos, ReactorCrew.Refusal.EMPTY);
            else {
                out.forEach(s -> give(player, s));
                worked(level, pos, (ServerPlayer) player);
            }
            return InteractionResult.CONSUME;
        }

        @Override
        protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
            if (!state.is(now.getBlock()) && level.getBlockEntity(pos) instanceof Entity purex) purex.dropContents(level, pos);
            super.onRemove(state, level, pos, now, moved);
        }

        private static void worked(Level level, BlockPos pos, ServerPlayer player) {
            level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.6f, 0.8f);
            ReactorCrew.get().trained(player, WORK_XP);
        }
    }

    /** PUREX's state: the rod in it, its acid, its FE, the products waiting, and how far the batch is. */
    public static final class Entity extends BlockEntity implements CycleBlock.Ticking, IItemHandler {
        /** Product stacks it holds before it stops. */
        public static final int OUT_SLOTS = 6;

        public final CycleBlock.Store energy = new CycleBlock.Store(40_000, 1_000, 0);
        private ItemStack rod = ItemStack.EMPTY;
        private int acid, progress;
        private final List<ItemStack> out = new ArrayList<>();

        public Entity(BlockPos pos, BlockState state) { super(CycleRegistry.PUREX_BE.get(), pos, state); }

        /** Lowers {@code stack}'s rod in (the caller shrinks the stack); false when one is already in. */
        public boolean insertRod(ItemStack stack) {
            if (!rod.isEmpty()) return false;
            rod = stack.copyWithCount(1);
            setChanged();
            return true;
        }

        /** Pours acid in from {@code stack}, shrinking it; returns how much went in. */
        public int addAcid(ItemStack stack) {
            int moved = Math.min(ACID_MAX - acid, stack.getCount());
            if (moved <= 0) return 0;
            acid += moved;
            stack.shrink(moved);
            setChanged();
            return moved;
        }

        /** Sets its acid (tests: ChemLib's acid may be absent). */
        public void setAcid(int n) { acid = Math.max(0, Math.min(ACID_MAX, n)); }

        public int acid() { return acid; }

        public List<ItemStack> outputs() { return out; }

        /** Takes every product out. */
        public List<ItemStack> takeOutputs() {
            List<ItemStack> taken = new ArrayList<>(out);
            out.clear();
            setChanged();
            return taken;
        }

        /** Whether a batch can run (power aside). */
        private boolean ready() { return !rod.isEmpty() && acid >= Reprocessing.ACID && out.isEmpty(); }

        @Override
        public void serverTick() {
            if (!ready()) {
                progress = 0;
                return;
            }
            if (!energy.use(Reprocessing.FE_PER_TICK)) return;
            progress++;
            if (progress % 40 == 0 && level instanceof ServerLevel sl) {
                sl.playSound(null, worldPosition, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS, 0.5f, 0.7f);
                sl.sendParticles(ParticleTypes.BUBBLE_POP, worldPosition.getX() + 0.5, worldPosition.getY() + 1.05, worldPosition.getZ() + 0.5,
                        4, 0.2, 0, 0.2, 0);
            }
            if (progress >= Reprocessing.TICKS) finish();
            setChanged();
        }

        private void finish() {
            Rod r = FuelRodItem.rodOf(rod);
            for (Reprocessing.Out o : Reprocessing.products(r.spec)) {
                for (String id : o.items()) {
                    ItemStack s = CycleBlock.stack(id, o.count());
                    if (s.isEmpty()) continue;
                    out.add(s);
                    break;
                }
            }
            rod = ItemStack.EMPTY;
            acid -= Reprocessing.ACID;
            progress = 0;
        }

        void dropContents(Level level, BlockPos pos) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), rod);
            out.forEach(s -> Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), s));
            rod = ItemStack.EMPTY;
            out.clear();
        }

        // Item handler: slot 0 the rod (in), slot 1 the acid (in), slots 2.. the products (out).

        @Override
        public int getSlots() { return 2 + OUT_SLOTS; }

        @Override
        public ItemStack getStackInSlot(int slot) {
            if (slot == 0) return rod;
            if (slot == 1) return ItemStack.EMPTY;
            int i = slot - 2;
            return i < out.size() ? out.get(i) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.isEmpty() || !isItemValid(slot, stack)) return stack;
            if (slot == 0) {
                if (!rod.isEmpty()) return stack;
                if (!simulate) insertRod(stack);
                return stack.copyWithCount(stack.getCount() - 1);
            }
            int moved = Math.min(ACID_MAX - acid, stack.getCount());
            if (moved <= 0) return stack;
            if (!simulate) {
                acid += moved;
                setChanged();
            }
            return stack.copyWithCount(stack.getCount() - moved);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            int i = slot - 2;
            if (i < 0 || i >= out.size() || amount <= 0) return ItemStack.EMPTY;
            ItemStack s = out.get(i);
            ItemStack taken = s.copyWithCount(Math.min(amount, s.getCount()));
            if (!simulate) {
                s.shrink(taken.getCount());
                if (s.isEmpty()) out.remove(i);
                setChanged();
            }
            return taken;
        }

        @Override
        public int getSlotLimit(int slot) { return slot == 0 ? 1 : 64; }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (slot == 0) {
                if (!(stack.getItem() instanceof FuelRodItem)) return false;
                Rod r = FuelRodItem.rodOf(stack);
                return r.handSafe() && Reprocessing.takes(r.spec, r.enrichment());
            }
            return slot == 1 && stack.is(NITRIC_ACID);
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider regs) {
            super.saveAdditional(tag, regs);
            tag.putInt("fe", energy.getEnergyStored());
            tag.putInt("acid", acid);
            tag.putInt("progress", progress);
            if (!rod.isEmpty()) tag.put("rod", rod.save(regs));
            ListTag list = new ListTag();
            for (ItemStack s : out) list.add(s.save(regs));
            tag.put("out", list);
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider regs) {
            super.loadAdditional(tag, regs);
            energy.set(tag.getInt("fe"));
            acid = tag.getInt("acid");
            progress = tag.getInt("progress");
            rod = tag.contains("rod") ? ItemStack.parseOptional(regs, tag.getCompound("rod")) : ItemStack.EMPTY;
            out.clear();
            for (Tag t : tag.getList("out", Tag.TAG_COMPOUND)) {
                ItemStack s = ItemStack.parseOptional(regs, (CompoundTag) t);
                if (!s.isEmpty()) out.add(s);
            }
        }
    }
}
