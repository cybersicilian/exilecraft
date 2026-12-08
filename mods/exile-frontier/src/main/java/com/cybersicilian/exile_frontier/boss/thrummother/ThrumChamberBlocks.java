package com.cybersicilian.exile_frontier.boss.thrummother;

import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The Royal Chamber's working blocks (docs/bosses/04-thrummother.md § Summon and arena, #2580): the dome's lit comb
 * the Swarming covers, the Sealed Royal Comb only the Uncapping Knife opens, and the smoke pots anyone can light. The
 * plain ones (royal and honeyed wax, glow propolis, comb wall, soft wax) are plain blocks in {@link ThrumRegistry}.
 */
public final class ThrumChamberBlocks {
    private ThrumChamberBlocks() {
    }

    /** A lit cell of the dome: light 12, or 4 while the swarm covers it ({@link ThrumChamber#lights}). */
    public static final class CombLight extends Block {
        public static final MapCodec<CombLight> CODEC = simpleCodec(CombLight::new);
        public static final BooleanProperty COVERED = BooleanProperty.create("covered");

        public CombLight(Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any().setValue(COVERED, false));
        }

        @Override
        protected MapCodec<? extends Block> codec() {
            return CODEC;
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(COVERED);
        }
    }

    /**
     * The Sealed Royal Comb, 3 x 5 cells in the chamber's north wall. Only the knife opens it ({@link #uncap}): it hums
     * for {@link #HUM_TICKS}, rising, and then she crawls out (her reveal, 40 ticks). She climbs back in on a reset or
     * when she falls, and it seals again ({@link #seal}). It can't be broken any other way.
     */
    public static final class SealedComb extends Block {
        public static final MapCodec<SealedComb> CODEC = simpleCodec(SealedComb::new);
        /** 0 sealed, 1 humming, 2 open (she is out). */
        public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 2);
        /** The hum's step, 0-6, on the cell the knife opened: ten ticks a step. */
        public static final IntegerProperty HUM = IntegerProperty.create("hum", 0, 6);
        static final int HUM_STEP = 10, HUM_TICKS = HUM_STEP * 6;

        public SealedComb(Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any().setValue(STAGE, 0).setValue(HUM, 0));
        }

        @Override
        protected MapCodec<? extends Block> codec() {
            return CODEC;
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(STAGE, HUM);
        }

        /** The comb's cells round {@code pos}: the sealed comb blocks in its wall, 3 wide and 5 tall at most. */
        static List<BlockPos> cells(Level level, BlockPos pos) {
            List<BlockPos> out = new ArrayList<>();
            for (BlockPos p : BlockPos.betweenClosed(pos.offset(-2, -4, -1), pos.offset(2, 4, 1))) {
                if (level.getBlockState(p).getBlock() instanceof SealedComb) out.add(p.immutable());
            }
            return out;
        }

        /** The knife's work done: the comb hums. False if it isn't sealed (she is out, or it hums already). */
        static boolean uncap(ServerLevel level, BlockPos pos) {
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof SealedComb) || state.getValue(STAGE) != 0) return false;
            for (BlockPos p : cells(level, pos)) level.setBlock(p, level.getBlockState(p).setValue(STAGE, 1), UPDATE_ALL);
            level.setBlock(pos, level.getBlockState(pos).setValue(HUM, 0), UPDATE_ALL);
            level.scheduleTick(pos, state.getBlock(), HUM_STEP);
            ThrumRig.sound(level, Vec3.atCenterOf(pos), "uncap", 1.5F, 1.0F);
            return true;
        }

        /** Every cell back to sealed: she climbed back in, or she fell. */
        static void seal(ServerLevel level, BlockPos pos) {
            for (BlockPos p : cells(level, pos)) {
                level.setBlock(p, level.getBlockState(p).setValue(STAGE, 0).setValue(HUM, 0), UPDATE_ALL);
            }
        }

        @Override
        protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            if (state.getValue(STAGE) != 1) return;
            int hum = state.getValue(HUM) + 1;
            ThrumRig.sound(level, Vec3.atCenterOf(pos), "royal_comb_wake", 2.0F, 0.6F + 0.15F * hum);
            level.sendParticles(ThrumRig.WAX_DUST, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 1.0, 6 * hum,
                    1.2, 2.0, 0.2, 0.02);
            if (hum < 6) {
                level.setBlock(pos, state.setValue(HUM, hum), UPDATE_ALL);
                level.scheduleTick(pos, this, HUM_STEP);
                return;
            }
            List<BlockPos> cells = cells(level, pos);
            for (BlockPos p : cells) level.setBlock(p, level.getBlockState(p).setValue(STAGE, 2).setValue(HUM, 0), UPDATE_ALL);
            RoyalChamber.release(level, cells);
        }
    }

    /**
     * A wax censer at radius 10 on spokes 0, 4 and 8. Flint and steel, a fire charge or a burning arrow lights it: a
     * smoke column of radius {@link ThrumChamber#SMOKE} for {@link #BURN} ticks; then its wick takes {@link #REGROW}
     * ticks to grow back. The Fan puts it out early ({@link #douse}).
     */
    public static final class SmokePot extends Block {
        public static final MapCodec<SmokePot> CODEC = simpleCodec(SmokePot::new);
        public static final BooleanProperty LIT = BooleanProperty.create("lit");
        public static final BooleanProperty WICK = BooleanProperty.create("wick");
        static final int BURN = 300, REGROW = 400;
        private static final VoxelShape SHAPE = Block.box(3.0, 0.0, 3.0, 13.0, 12.0, 13.0);

        public SmokePot(Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any().setValue(LIT, false).setValue(WICK, true));
        }

        @Override
        protected MapCodec<? extends Block> codec() {
            return CODEC;
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(LIT, WICK);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }

        static boolean lightable(BlockState state) {
            return state.getBlock() instanceof SmokePot && !state.getValue(LIT) && state.getValue(WICK);
        }

        static boolean lit(BlockState state) {
            return state.getBlock() instanceof SmokePot && state.getValue(LIT);
        }

        /** Lights it, if its wick is grown; true when it lit. */
        static boolean light(Level level, BlockPos pos, @Nullable Player by) {
            BlockState state = level.getBlockState(pos);
            if (!lightable(state)) return false;
            level.setBlock(pos, state.setValue(LIT, true), UPDATE_ALL);
            level.scheduleTick(pos, state.getBlock(), BURN);
            level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 1.0F, 1.2F);
            level.gameEvent(by, GameEvent.BLOCK_CHANGE, pos);
            return true;
        }

        /** Puts it out early: the Fan's wind. Its wick starts to grow back. */
        static void douse(ServerLevel level, BlockPos pos) {
            BlockState state = level.getBlockState(pos);
            if (!lit(state)) return;
            level.setBlock(pos, state.setValue(LIT, false).setValue(WICK, false), UPDATE_ALL);
            level.scheduleTick(pos, state.getBlock(), REGROW); // the burn's own tick finds it unlit and is ignored
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.0F, 1.0F);
        }

        @Override
        protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                Player player, InteractionHand hand, BlockHitResult hit) {
            boolean flint = stack.is(Items.FLINT_AND_STEEL), charge = stack.is(Items.FIRE_CHARGE);
            if (!flint && !charge) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (!lightable(state)) return ItemInteractionResult.CONSUME;
            if (!level.isClientSide) {
                light(level, pos, player);
                if (flint) stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
                else stack.consume(1, player);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        /** A burning arrow (or any burning projectile) lights it from across the chamber. */
        @Override
        protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile) {
            if (!level.isClientSide && projectile.isOnFire()) light(level, hit.getBlockPos(), null);
        }

        @Override
        protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            if (state.getValue(LIT)) {
                level.setBlock(pos, state.setValue(LIT, false).setValue(WICK, false), UPDATE_ALL);
                level.scheduleTick(pos, this, REGROW);
            } else if (!state.getValue(WICK)) {
                level.setBlock(pos, state.setValue(WICK, true), UPDATE_ALL);
            }
        }

        /** The column: thick smoke rising to the dome, spread over its radius. */
        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (!state.getValue(LIT)) return;
            for (int i = 0; i < 4; i++) {
                double a = random.nextDouble() * Math.PI * 2.0, r = random.nextDouble() * ThrumChamber.SMOKE;
                level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, pos.getX() + 0.5 + Math.cos(a) * r,
                        pos.getY() + 0.8 + random.nextDouble() * 2.0, pos.getZ() + 0.5 + Math.sin(a) * r, 0.0, 0.05, 0.0);
            }
        }
    }
}
