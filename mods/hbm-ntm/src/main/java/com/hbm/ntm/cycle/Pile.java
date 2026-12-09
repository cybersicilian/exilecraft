package com.hbm.ntm.cycle;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.ContaminationSink;
import com.hbm.ntm.api.ReactorCrew;
import com.hbm.ntm.rbmk.FuelRodItem;
import com.hbm.ntm.rbmk.RbmkRegistry;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Chicago Pile (upstream {@code pile/}; plan § 2, keep row 7), built block by block with no GUI and no controller:
 * graphite blocks stacked in a lattice, some of them drilled into channels ({@link ChannelBlock}). Use natural uranium
 * on a channel to load a slug, a Ra-226Be source rod to start it, or a control rod to hold it down; use it with an
 * empty hand to lift out what it holds once it is under {@value PileRules#HAND_SAFE} °C. A control rod is in unless
 * the channel has a redstone signal (a held rod falls in when the power fails). The channel's top shows what it holds,
 * so the pile reads at a glance. The rules are {@link PileRules}; every channel steps once a second on its own.
 */
public final class Pile {
    /** What a pile counts as graphite: the pack's graphite block and the channels themselves. */
    public static final TagKey<Block> MODERATOR = TagKey.create(Registries.BLOCK, HbmNtm.id("pile_moderator"));
    /** What a channel takes as a slug: natural uranium ({@code #c:ingots/uranium}; PUREX's recovered uranium too). */
    public static final TagKey<Item> FUEL = TagKey.create(Registries.ITEM, HbmNtm.id("pile/fuel"));
    /** Engineering XP for loading or unloading a channel. */
    static final double WORK_XP = 3;

    /** What a channel holds; its top shows it. */
    public enum Content implements StringRepresentable {
        EMPTY, FUEL, BRED, SOURCE, CONTROL;

        @Override
        public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }

        public boolean fuel() { return this == FUEL || this == BRED; }
    }

    public static final EnumProperty<Content> CONTENT = EnumProperty.create("content", Content.class);

    private Pile() {}

    public static final class ChannelBlock extends CycleBlock {
        public ChannelBlock(Properties props) {
            super(props, ChannelBlock::new);
            registerDefaultState(stateDefinition.any().setValue(CONTENT, Content.EMPTY));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(CONTENT); }

        @Nullable
        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Entity(pos, state); }

        @Override
        protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                                  InteractionHand hand, BlockHitResult hit) {
            Content c = contentOf(stack);
            if (c == null || !(level.getBlockEntity(pos) instanceof Entity ch)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (level.isClientSide) return ItemInteractionResult.SUCCESS;
            ServerPlayer sp = (ServerPlayer) player;
            if (!ch.load(c, stack)) {
                ReactorCrew.get().refused(sp, pos, ReactorCrew.Refusal.FULL);
                return ItemInteractionResult.CONSUME;
            }
            stack.shrink(1);
            level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.8f, 0.8f);
            ReactorCrew.get().trained(sp, WORK_XP);
            return ItemInteractionResult.CONSUME;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!(level.getBlockEntity(pos) instanceof Entity ch)) return InteractionResult.PASS;
            if (level.isClientSide) return InteractionResult.SUCCESS;
            ServerPlayer sp = (ServerPlayer) player;
            if (ch.content() == Content.EMPTY) ReactorCrew.get().refused(sp, pos, ReactorCrew.Refusal.EMPTY);
            else if (ch.heat() > PileRules.HAND_SAFE) ReactorCrew.get().refused(sp, pos, ReactorCrew.Refusal.HOT);
            else {
                give(player, ch.take());
                level.playSound(null, pos, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 0.8f, 1.1f);
                ReactorCrew.get().trained(sp, WORK_XP);
            }
            return InteractionResult.CONSUME;
        }

        @Override
        protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
            if (!state.is(now.getBlock()) && !now.is(RbmkRegistry.DEBRIS.get()) && level.getBlockEntity(pos) instanceof Entity ch
                    && ch.content() != Content.EMPTY)
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), ch.take());
            super.onRemove(state, level, pos, now, moved);
        }

        /** What loading {@code stack} would put in a channel, or null when a channel doesn't take it. */
        @Nullable
        static Content contentOf(ItemStack stack) {
            if (stack.is(FUEL)) return Content.FUEL;
            if (stack.is(CycleRegistry.IRRADIATED_URANIUM.get())) return Content.BRED;
            if (stack.is(CycleRegistry.PILE_CONTROL_ROD.get())) return Content.CONTROL;
            if (stack.getItem() instanceof FuelRodItem rod && rod.spec.source()) return Content.SOURCE;
            return null;
        }
    }

    /** One channel: what it holds, its heat, the flux it took in, and how far its slug has bred. */
    public static final class Entity extends BlockEntity implements CycleBlock.Ticking {
        /** The slug or source rod as it went in, so it comes back the same. */
        private ItemStack held = ItemStack.EMPTY;
        private double heat = PileRules.AMBIENT, incoming, received, bred;

        public Entity(BlockPos pos, BlockState state) { super(CycleRegistry.PILE_BE.get(), pos, state); }

        public Content content() { return getBlockState().getValue(CONTENT); }

        public double heat() { return heat; }

        /** Flux taken in the last second. */
        public double received() { return received; }

        public double bred() { return bred; }

        /** Whether its control rod is in: it holds one and has no redstone signal. */
        public boolean controlIn() {
            return content() == Content.CONTROL && (level == null || !level.hasNeighborSignal(worldPosition));
        }

        /** Loads {@code c} from {@code stack} (the caller shrinks it); false when the channel is not empty. */
        public boolean load(Content c, ItemStack stack) {
            if (content() != Content.EMPTY || c == Content.EMPTY || level == null) return false;
            if (c == Content.SOURCE || c == Content.FUEL) held = stack.copyWithCount(1);
            bred = c == Content.BRED ? PileRules.BREED_DOSE : 0;
            setContent(c);
            return true;
        }

        /** Empties the channel; returns what it held. */
        public ItemStack take() {
            ItemStack out = switch (content()) {
                case FUEL, SOURCE -> held;
                case BRED -> new ItemStack(CycleRegistry.IRRADIATED_URANIUM.get());
                case CONTROL -> new ItemStack(CycleRegistry.PILE_CONTROL_ROD.get());
                case EMPTY -> ItemStack.EMPTY;
            };
            held = ItemStack.EMPTY;
            bred = 0;
            if (level != null) setContent(Content.EMPTY);
            return out;
        }

        private void setContent(Content c) {
            if (level != null) level.setBlock(worldPosition, getBlockState().setValue(CONTENT, c), Block.UPDATE_ALL);
            setChanged();
        }

        @Override
        public void serverTick() {
            if (level != null && Math.floorMod(level.getGameTime() + worldPosition.asLong(), 20L) == 0) pulse();
        }

        /** One second: take in last second's flux, heat and breed, then send neutrons out. */
        public void pulse() {
            double got = incoming;
            incoming = 0;
            received = got;
            Content c = content();
            double out = 0;
            if (c.fuel()) {
                heat = PileRules.heat(heat, got);
                if (heat >= PileRules.MELT) {
                    melt();
                    return;
                }
                if (c == Content.FUEL) {
                    bred += got;
                    if (bred >= PileRules.BREED_DOSE) setContent(Content.BRED);
                }
                out = PileRules.fuelEmit(got);
            } else {
                heat = PileRules.heat(heat, 0);
                if (c == Content.SOURCE) out = PileRules.SOURCE_EMIT;
            }
            if (out > 0) cast(out);
            setChanged();
        }

        /** Sends {@code flux} down each axis to the first fuel channel past at least one block of graphite. */
        private void cast(double flux) {
            if (level == null) return;
            for (Direction d : Direction.values()) {
                int crossed = 0;
                BlockPos.MutableBlockPos p = worldPosition.mutable();
                for (int i = 0; i < PileRules.RANGE; i++) {
                    p.move(d);
                    BlockState s = level.getBlockState(p);
                    if (!s.is(MODERATOR)) break;
                    if (level.getBlockEntity(p) instanceof Entity ch) {
                        if (ch.controlIn()) break;
                        if (ch.content().fuel()) {
                            if (crossed >= PileRules.MODERATION) ch.incoming += flux;
                            break;
                        }
                    }
                    crossed++;
                }
            }
        }

        /** The slug melts: the channel slumps to debris (the slug is lost in it), its graphite catches, and the land takes the spill. */
        private void melt() {
            if (!(level instanceof ServerLevel sl)) return;
            held = ItemStack.EMPTY;
            ContaminationSink.get().contaminate(sl, worldPosition, ContaminationSink.Kind.SPILL, PileRules.MELT_SPILL);
            BlockPos above = worldPosition.above();
            sl.setBlock(worldPosition, RbmkRegistry.DEBRIS.get().defaultBlockState(), Block.UPDATE_ALL);
            if (sl.getBlockState(above).isAir()) sl.setBlock(above, Blocks.FIRE.defaultBlockState(), Block.UPDATE_ALL);
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, worldPosition.getX() + 0.5, worldPosition.getY() + 1.0, worldPosition.getZ() + 0.5,
                    20, 0.3, 0.3, 0.3, 0.02);
            sl.playSound(null, worldPosition, SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.BLOCKS, 1f, 0.5f);
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider regs) {
            super.saveAdditional(tag, regs);
            tag.putDouble("heat", heat);
            tag.putDouble("incoming", incoming);
            tag.putDouble("bred", bred);
            if (!held.isEmpty()) tag.put("held", held.save(regs));
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider regs) {
            super.loadAdditional(tag, regs);
            heat = Math.max(PileRules.AMBIENT, tag.getDouble("heat"));
            incoming = tag.getDouble("incoming");
            bred = tag.getDouble("bred");
            held = tag.contains("held") ? ItemStack.parseOptional(regs, tag.getCompound("held")) : ItemStack.EMPTY;
        }
    }
}
