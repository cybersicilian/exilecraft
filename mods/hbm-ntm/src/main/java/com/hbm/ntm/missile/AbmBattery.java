package com.hbm.ntm.missile;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.Signal;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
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

/**
 * The anti-ballistic missile battery (#2528; upstream {@code EntityMissileAntiBallistic}, as a battery). It guards
 * {@link #GUARD} blocks round itself: a strategic missile coming down on that ground (past the top of its arc) and
 * within {@link #REACH} is met by an interceptor and bursts in the air, warhead lost. It needs eyes: a radar, any block
 * in {@code #hbm:abm_sensors} (the pack's one radar, Create Things and Misc's), within {@link #SENSOR_REACH} blocks.
 * Each shot spends one interceptor and {@link #SHOT_FE}; it reloads in {@link #RELOAD} ticks.
 */
public final class AbmBattery extends MissileMachine {
    public static final TagKey<net.minecraft.world.level.block.Block> SENSORS =
            TagKey.create(Registries.BLOCK, HbmNtm.id("abm_sensors"));
    public static final int GUARD = 256, REACH = 384, SENSOR_REACH = 3, SHOT_FE = 10_000, RELOAD = 40;

    private long ready;
    /** Cued without a radar (tests only: the radar's mod is not in the dev run). */
    boolean cued;

    public AbmBattery(BlockPos pos, BlockState state) {
        super(MissileRegistry.ABM_BATTERY_BE.get(), pos, state, 1, 50_000);
    }

    @Override
    boolean fits(int slot, ItemStack s) { return s.is(MissileRegistry.INTERCEPTOR.get()); }

    @Override
    int limit(int slot) { return 16; }

    /** Whether a radar stands near enough to cue it. */
    public boolean sees(Level level) {
        if (cued) return true;
        for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-SENSOR_REACH, -SENSOR_REACH, -SENSOR_REACH),
                worldPosition.offset(SENSOR_REACH, SENSOR_REACH, SENSOR_REACH))) {
            if (level.getBlockState(p).is(SENSORS)) return true;
        }
        return false;
    }

    /** One look at the sky: shoots the first missile coming down on its ground; true when it fired. */
    public boolean watch(ServerLevel level) {
        long now = level.getGameTime();
        if (now < ready || items.get(0).isEmpty() || energy.getEnergyStored() < SHOT_FE || !sees(level)) return false;
        Vec3 here = Vec3.atCenterOf(worldPosition);
        List<Flight> near = Flights.of(level).near(here, REACH, now);
        for (Flight f : near) {
            if (f.progress(now) < 0.5) continue;
            Vec3 aim = f.target();
            if (Math.hypot(aim.x - here.x, aim.z - here.z) > GUARD) continue;
            energy.use(SHOT_FE);
            items.get(0).shrink(1);
            ready = now + RELOAD;
            setChanged();
            Vec3 at = f.at(now);
            level.playSound(null, worldPosition, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.BLOCKS, 6f, 0.6f);
            int steps = 24;
            for (int i = 1; i <= steps; i++) {
                Vec3 p = here.lerp(at, i / (double) steps);
                level.sendParticles(ParticleTypes.FIREWORK, p.x, p.y, p.z, 2, 0.1, 0.1, 0.1, 0);
            }
            Flights.of(level).intercept(level, f);
            return true;
        }
        return false;
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, AbmBattery battery) {
        if (level instanceof ServerLevel sl && sl.getGameTime() % 10 == 0) battery.watch(sl);
    }

    /** The battery's block: interceptors go in by hand or by any pipe; an empty hand reads it. */
    public static final class Block extends BaseEntityBlock {
        private static final MapCodec<Block> CODEC = simpleCodec(Block::new);

        public Block(Properties props) { super(props); }

        @Override
        protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

        @Override
        protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new AbmBattery(pos, state); }

        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            return level.isClientSide ? null : createTickerHelper(type, MissileRegistry.ABM_BATTERY_BE.get(), AbmBattery::serverTick);
        }

        @Override
        protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                                  InteractionHand hand, BlockHitResult hit) {
            if (!(level.getBlockEntity(pos) instanceof AbmBattery b)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (level.isClientSide) return ItemInteractionResult.SUCCESS;
            if (stack.isEmpty()) {
                if (player.isShiftKeyDown()) b.empty(player);
                // An empty hand reads it: blind (no radar in reach) is refused; watching, the lamps are how full its
                // rack of interceptors is. No words: the pack shows no action-bar text.
                else if (!b.sees(level)) Signal.no((ServerLevel) level, pos);
                else Signal.gauge((ServerLevel) level, pos,
                        b.items.get(0).getCount() / (double) Math.max(1, b.items.get(0).getMaxStackSize()));
                return ItemInteractionResult.CONSUME;
            }
            return b.offer(player, stack) ? ItemInteractionResult.CONSUME : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        @Override
        protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
            if (!next.is(this) && level.getBlockEntity(pos) instanceof MissileMachine m) m.drop(level);
            super.onRemove(state, level, pos, next, moving);
        }
    }
}
