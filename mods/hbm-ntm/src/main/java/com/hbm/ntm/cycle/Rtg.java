package com.hbm.ntm.cycle;

import com.hbm.ntm.api.ReactorCrew;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * The RTG (upstream {@code MachineRTG}; plan § 2, keep row 11): power for a far post on decay heat. Use Pu-238 pellets
 * on it to load up to {@value #PELLETS}; it gives each pellet's current ({@link RtgDecay}) as FE into any wire or
 * machine against its faces, with no fuel to feed, and runs down over in-game years. Use it with an empty hand to lift
 * out the oldest pellet. It radiates (an Exile Core exposure row on {@code hbm:rtg}). It joins the electricity grid
 * (ladder Power, Act 3: Create Crafts & Additions' FE and the pack's wiring), the same FE any lamp or machine draws.
 */
public final class Rtg {
    /** Pellets one RTG holds: 60 FE a tick fresh. */
    public static final int PELLETS = 6;
    /** It pushes every {@value #PUSH_EVERY} ticks, at most {@value #PUSH} FE to each face. */
    static final int PUSH_EVERY = 5, PUSH = 1_000;
    static final double WORK_XP = 2;

    private Rtg() {}

    /** A Pu-238 pellet; the data component {@code hbm:pellet_made} holds the game time it first met a world. */
    public static final class PelletItem extends Item {
        public PelletItem(Properties props) { super(props.stacksTo(1)); }

        /** The pellet's age stamp, written once. */
        public static long made(ItemStack stack, long now) {
            Long made = stack.get(CycleRegistry.PELLET_MADE.get());
            if (made == null) {
                stack.set(CycleRegistry.PELLET_MADE.get(), now);
                return now;
            }
            return made;
        }

        @Override
        public void inventoryTick(ItemStack stack, Level level, net.minecraft.world.entity.Entity holder, int slot, boolean selected) {
            if (!level.isClientSide) made(stack, level.getGameTime());
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
            Long made = stack.get(CycleRegistry.PELLET_MADE.get());
            Level level = ctx.level();
            int fe = made == null || level == null ? RtgDecay.FRESH_FE : RtgDecay.power(made, level.getGameTime());
            // Standalone mod. One FE per tick supplies 100 J × 20/s, or 2 kW.
            lines.add(Component.translatable("item.hbm.rtg_pellet.power", fe * 2, RtgDecay.FRESH_FE * 2)
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    public static final class RtgBlock extends CycleBlock {
        public RtgBlock(Properties props) { super(props, RtgBlock::new); }

        @Nullable
        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Entity(pos, state); }

        @Override
        protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                                  InteractionHand hand, BlockHitResult hit) {
            if (!(stack.getItem() instanceof PelletItem) || !(level.getBlockEntity(pos) instanceof Entity rtg))
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (level.isClientSide) return ItemInteractionResult.SUCCESS;
            if (!rtg.insert(PelletItem.made(stack, level.getGameTime()))) ReactorCrew.get().refused((ServerPlayer) player, pos, ReactorCrew.Refusal.FULL);
            else {
                stack.shrink(1);
                level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.7f, 1.2f);
                ReactorCrew.get().trained((ServerPlayer) player, WORK_XP);
            }
            return ItemInteractionResult.CONSUME;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!(level.getBlockEntity(pos) instanceof Entity rtg)) return InteractionResult.PASS;
            if (level.isClientSide) return InteractionResult.SUCCESS;
            ItemStack out = rtg.takeOldest();
            if (out.isEmpty()) ReactorCrew.get().refused((ServerPlayer) player, pos, ReactorCrew.Refusal.EMPTY);
            else {
                give(player, out);
                level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.7f, 1.2f);
            }
            return InteractionResult.CONSUME;
        }

        @Override
        protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
            if (!state.is(now.getBlock()) && level.getBlockEntity(pos) instanceof Entity rtg)
                for (ItemStack s = rtg.takeOldest(); !s.isEmpty(); s = rtg.takeOldest())
                    Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), s);
            super.onRemove(state, level, pos, now, moved);
        }
    }

    /** The RTG's pellets (their age stamps) and its FE buffer. */
    public static final class Entity extends BlockEntity implements CycleBlock.Ticking {
        public final CycleBlock.Store energy = new CycleBlock.Store(20_000, 0, PUSH);
        private final List<Long> pellets = new ArrayList<>();

        public Entity(BlockPos pos, BlockState state) { super(CycleRegistry.RTG_BE.get(), pos, state); }

        /** Loads a pellet stamped {@code made}; false when full. */
        public boolean insert(long made) {
            if (pellets.size() >= PELLETS) return false;
            pellets.add(made);
            setChanged();
            return true;
        }

        /** Takes the oldest pellet out as a stack, its stamp kept. */
        public ItemStack takeOldest() {
            if (pellets.isEmpty()) return ItemStack.EMPTY;
            int oldest = 0;
            for (int i = 1; i < pellets.size(); i++) if (pellets.get(i) < pellets.get(oldest)) oldest = i;
            ItemStack s = new ItemStack(CycleRegistry.RTG_PELLET.get());
            s.set(CycleRegistry.PELLET_MADE.get(), pellets.remove(oldest));
            setChanged();
            return s;
        }

        public int pellets() { return pellets.size(); }

        /** FE a tick it makes now. */
        public int output() {
            long now = level == null ? 0 : level.getGameTime();
            int fe = 0;
            for (long made : pellets) fe += RtgDecay.power(made, now);
            return fe;
        }

        @Override
        public void serverTick() {
            int fe = output();
            if (fe > 0) {
                energy.generate(fe);
                setChanged();
            }
            if (level != null && level.getGameTime() % PUSH_EVERY == 0 && energy.getEnergyStored() > 0) push();
        }

        /** Gives FE to whatever takes it against its faces. */
        private void push() {
            for (Direction d : Direction.values()) {
                int have = energy.getEnergyStored();
                if (have <= 0) return;
                IEnergyStorage n = level.getCapability(Capabilities.EnergyStorage.BLOCK, worldPosition.relative(d), d.getOpposite());
                if (n == null || !n.canReceive()) continue;
                int moved = n.receiveEnergy(Math.min(have, PUSH), false);
                if (moved > 0) energy.use(moved);
            }
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider regs) {
            super.saveAdditional(tag, regs);
            tag.putInt("fe", energy.getEnergyStored());
            tag.put("pellets", new LongArrayTag(pellets.stream().mapToLong(Long::longValue).toArray()));
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider regs) {
            super.loadAdditional(tag, regs);
            energy.set(tag.getInt("fe"));
            pellets.clear();
            for (long made : tag.getLongArray("pellets")) pellets.add(made);
        }
    }
}
