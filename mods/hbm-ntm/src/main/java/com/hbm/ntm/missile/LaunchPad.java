package com.hbm.ntm.missile;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.Signal;
import com.hbm.ntm.api.FlightPath;
import com.hbm.ntm.api.StrikeGuard;
import com.mojang.serialization.MapCodec;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The launch pad (#2528; upstream {@code TileEntityLaunchPad}, with {@code MachineMissileAssembly} and the launch table
 * folded in: one block to build at, load and fire). Its four slots take the airframe, the sustainer stage (Superb
 * Warfare's missile engine, {@code #hbm:missile_engines}), a warhead ({@link Warhead}) and fuel
 * ({@code #hbm:missile_fuel}, {@link #BLOCKS_PER_FUEL} blocks of range each, up to {@link #MAX_RANGE}). The target is
 * handed over with a {@link Designator}; a rising redstone signal fires it, spending {@link #LAUNCH_FE} and the fuel the
 * trip needs. Ground the pack's guard forbids is refused before anything is spent.
 */
public final class LaunchPad extends MissileMachine {
    public static final TagKey<Item> ENGINES = TagKey.create(Registries.ITEM, HbmNtm.id("missile_engines"));
    public static final TagKey<Item> FUEL = TagKey.create(Registries.ITEM, HbmNtm.id("missile_fuel"));
    public static final int BLOCKS_PER_FUEL = 250;
    public static final int MAX_RANGE = 4000;
    public static final int LAUNCH_FE = 50_000;
    static final int AIRFRAME = 0, ENGINE = 1, WARHEAD = 2, FUEL_SLOT = 3;

    /** Why a launch went or did not. */
    public enum Result {
        LAUNCHED, NO_AIRFRAME, NO_ENGINE, NO_WARHEAD, NO_TARGET, OUT_OF_RANGE, NO_POWER, FORBIDDEN;

        Component message() { return Component.translatable("hbm.launch_pad." + name().toLowerCase(Locale.ROOT)); }
    }

    private @Nullable BlockPos target;
    private @Nullable UUID owner;
    private boolean powered;

    public LaunchPad(BlockPos pos, BlockState state) {
        super(MissileRegistry.LAUNCH_PAD_BE.get(), pos, state, 4, 100_000);
    }

    @Override
    boolean fits(int slot, ItemStack s) {
        return switch (slot) {
            case AIRFRAME -> s.is(MissileRegistry.AIRFRAME.get());
            case ENGINE -> s.is(ENGINES);
            case WARHEAD -> Warhead.of(s) != null;
            case FUEL_SLOT -> s.is(FUEL);
            default -> false;
        };
    }

    @Override
    int limit(int slot) { return slot == FUEL_SLOT ? MAX_RANGE / BLOCKS_PER_FUEL : 1; }

    /** Blocks the loaded fuel reaches. */
    public int range() { return Math.min(MAX_RANGE, items.get(FUEL_SLOT).getCount() * BLOCKS_PER_FUEL); }

    public @Nullable BlockPos target() { return target; }

    /** Takes the designator's mark (and whoever handed it over answers for the strike). */
    public void aim(@Nullable BlockPos to, @Nullable UUID by) {
        target = to == null ? null : to.immutable();
        owner = by;
        setChanged();
    }

    Vec3 start() { return Vec3.atCenterOf(worldPosition).add(0, 1, 0); }

    /** Fires, if it can. */
    public Result launch(ServerLevel level) {
        if (items.get(AIRFRAME).isEmpty()) return Result.NO_AIRFRAME;
        if (items.get(ENGINE).isEmpty()) return Result.NO_ENGINE;
        Warhead warhead = Warhead.of(items.get(WARHEAD));
        if (warhead == null) return Result.NO_WARHEAD;
        if (target == null) return Result.NO_TARGET;
        Vec3 to = Vec3.atBottomCenterOf(target);
        double length = FlightPath.get().length(start(), to);
        int fuel = Math.max(1, Mth.ceil(length / BLOCKS_PER_FUEL));
        if (length > MAX_RANGE || fuel > items.get(FUEL_SLOT).getCount()) return Result.OUT_OF_RANGE;
        if (StrikeGuard.get().forbids(level, target)) return Result.FORBIDDEN;
        if (!energy.use(LAUNCH_FE)) return Result.NO_POWER;
        items.get(AIRFRAME).shrink(1);
        items.get(ENGINE).shrink(1);
        items.get(WARHEAD).shrink(1);
        items.get(FUEL_SLOT).shrink(fuel);
        setChanged();
        Flights.of(level).add(Flight.launch(start(), to, warhead, owner, level.getGameTime()));
        level.playSound(null, worldPosition, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.BLOCKS, 6f, 0.5f);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, start().x, start().y, start().z, 60, 1.5, 0.3, 1.5, 0.05);
        return Result.LAUNCHED;
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, LaunchPad pad) {
        boolean signal = level.hasNeighborSignal(pos);
        // A signal that fires nothing is answered at the pad (a missing stage, no mark, no power, forbidden ground).
        if (signal && !pad.powered && level instanceof ServerLevel sl && pad.launch(sl) != Result.LAUNCHED) Signal.no(sl, pos);
        pad.powered = signal;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider regs) {
        super.saveAdditional(tag, regs);
        if (target != null) tag.putLong("target", target.asLong());
        if (owner != null) tag.putUUID("owner", owner);
        tag.putBoolean("powered", powered);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider regs) {
        super.loadAdditional(tag, regs);
        target = tag.contains("target") ? BlockPos.of(tag.getLong("target")) : null;
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        powered = tag.getBoolean("powered");
    }

    /** The pad's block: a designator aims it, an item goes in its slot, an empty hand reads it, sneaking empties it. */
    public static final class Block extends BaseEntityBlock {
        private static final MapCodec<Block> CODEC = simpleCodec(Block::new);

        public Block(Properties props) { super(props); }

        @Override
        protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

        @Override
        protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new LaunchPad(pos, state); }

        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            return level.isClientSide ? null : createTickerHelper(type, MissileRegistry.LAUNCH_PAD_BE.get(), LaunchPad::serverTick);
        }

        @Override
        protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                                  InteractionHand hand, BlockHitResult hit) {
            if (!(level.getBlockEntity(pos) instanceof LaunchPad pad)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (level.isClientSide) return ItemInteractionResult.SUCCESS;
            if (stack.getItem() instanceof Designator) {
                BlockPos to = Designator.target(stack);
                pad.aim(to, player.getUUID());
                // No mark on the designator: refused. Else the lamps show how much of the way the loaded fuel reaches
                // (all green: it gets there), since the pack shows no action-bar text.
                if (to == null) Signal.no((ServerLevel) level, pos);
                else Signal.gauge((ServerLevel) level, pos,
                        pad.range() / Math.max(1.0, FlightPath.get().length(pad.start(), Vec3.atBottomCenterOf(to))));
                return ItemInteractionResult.CONSUME;
            }
            if (stack.isEmpty()) {
                if (player.isShiftKeyDown()) pad.empty(player);
                // An empty hand reads the charge: the lamps are the share of one launch's power it holds.
                else Signal.gauge((ServerLevel) level, pos, pad.energy.getEnergyStored() / (double) LAUNCH_FE);
                return ItemInteractionResult.CONSUME;
            }
            return pad.offer(player, stack) ? ItemInteractionResult.CONSUME : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        @Override
        protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
            if (!next.is(this) && level.getBlockEntity(pos) instanceof MissileMachine m) m.drop(level);
            super.onRemove(state, level, pos, next, moving);
        }
    }
}
