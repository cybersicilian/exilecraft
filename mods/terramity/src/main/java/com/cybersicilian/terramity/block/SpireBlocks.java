package com.cybersicilian.terramity.block;

import com.cybersicilian.terramity.registry.PortDamage;
import com.cybersicilian.terramity.registry.PortEffects;
import com.cybersicilian.terramity.registry.PortParticles;
import com.cybersicilian.terramity.registry.PortSounds;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The Trial Spire's working blocks (specs/trial-spire.md §4): spikes that a battery under them charges, the battery,
 * and the stygian bud. The padlock and keyholes are plain table blocks; their use is {@code entity/spire/SpireLocks}.
 * Stygian blood is {@link StygianBlood}.
 */
public final class SpireBlocks {
    public static final DeferredBlock<Block> BATTERY = PortBlocks.block("battery", () -> new Battery(
            BlockBehaviour.Properties.of().strength(1.5F, 6F).sound(SoundType.METAL)));
    public static final DeferredBlock<Block> SPIKES = PortBlocks.block("spikes", () -> new Spikes(
            BlockBehaviour.Properties.of().strength(1.5F, 6F).sound(SoundType.METAL).requiresCorrectToolForDrops()
                    .speedFactor(0.4F).jumpFactor(0.5F).noOcclusion()
                    .lightLevel(s -> s.getValue(Spikes.CHARGE) == 2 ? 4 : 0)));
    public static final DeferredBlock<Block> STYGIAN_BUD = PortBlocks.block("stygian_bud", () -> new Bud(
            BlockBehaviour.Properties.of().strength(1F, 6F).sound(SoundType.STONE).requiresCorrectToolForDrops()
                    .lightLevel(s -> 4).emissiveRendering((s, l, p) -> true).noCollission().noOcclusion()
                    .pushReaction(PushReaction.DESTROY)));

    private SpireBlocks() {}

    /** Loads the class so its blocks join the port's registers; called from the mod constructor. */
    public static void init() {
        StygianBlood.init();
    }

    /** A battery: powers redstone on every side, as a redstone block does, and charges spikes set on it. */
    static final class Battery extends HorizontalDirectionalBlock {
        static final MapCodec<Battery> CODEC = simpleCodec(Battery::new);

        Battery(Properties props) {
            super(props);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override
        protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
            return CODEC;
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
        }

        @Override
        protected boolean isSignalSource(BlockState state) {
            return true;
        }

        @Override
        protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
            return 15;
        }
    }

    /**
     * A one-pixel plate of spikes that slows and pricks whatever walks on it; on a battery it is charged, buzzing and
     * shocking. Upstream re-ticked every spike every 3 ticks to watch for the battery; here the charge follows the
     * block below when placed or when it changes, and the sparks are drawn on the client.
     */
    static final class Spikes extends Block implements SimpleWaterloggedBlock {
        static final MapCodec<Spikes> CODEC = simpleCodec(Spikes::new);
        /** Upstream's property: 0 the item's model, 1 plain, 2 charged. */
        static final IntegerProperty CHARGE = IntegerProperty.create("blockstate", 0, 2);
        static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
        static final VoxelShape PLATE = box(0, 0, 0, 16, 1, 16);

        Spikes(Properties props) {
            super(props);
            registerDefaultState(stateDefinition.any().setValue(CHARGE, 1).setValue(WATERLOGGED, false));
        }

        @Override
        protected MapCodec<? extends Block> codec() {
            return CODEC;
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(CHARGE, WATERLOGGED);
        }

        private static int charge(LevelReader level, BlockPos pos) {
            return level.getBlockState(pos.below()).is(BATTERY.get()) ? 2 : 1;
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            boolean wet = ctx.getLevel().getFluidState(ctx.getClickedPos()).getType() == Fluids.WATER;
            return defaultBlockState().setValue(CHARGE, charge(ctx.getLevel(), ctx.getClickedPos())).setValue(WATERLOGGED, wet);
        }

        @Override
        protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level,
                                         BlockPos pos, BlockPos neighborPos) {
            if (state.getValue(WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
            return dir == Direction.DOWN ? state.setValue(CHARGE, charge(level, pos)) : state;
        }

        @Override
        protected FluidState getFluidState(BlockState state) {
            return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return PLATE;
        }

        @Override
        protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
            if (level.isClientSide || !(entity instanceof LivingEntity living)) return;
            if (state.getValue(CHARGE) == 2) {
                living.hurt(PortDamage.of(level, PortDamage.ELECTRIC_SHOCK, null), 2F);
                if (!living.hasEffect(PortEffects.ELECTRIC_SHOCK)) {
                    living.addEffect(new MobEffectInstance(PortEffects.ELECTRIC_SHOCK, 40));
                }
            } else {
                living.hurt(level.damageSources().cactus(), 1F);
            }
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (state.getValue(CHARGE) != 2) return;
            level.addParticle(PortParticles.Kind.electric_shock_particle.type(), pos.getX() + 0.2 + random.nextDouble() * 0.6,
                    pos.getY() + 0.1, pos.getZ() + 0.2 + random.nextDouble() * 0.6, 0, 0.05, 0);
            if (random.nextFloat() < 0.01F) {
                level.playLocalSound(pos, PortSounds.get("buzz"), SoundSource.BLOCKS, 0.33F,
                        0.9F + random.nextFloat() * 0.2F, false);
            }
        }
    }

    /** A glowing bud that grows on solid floor around the spire's blood fountain; nothing more. */
    static final class Bud extends Block {
        static final MapCodec<Bud> CODEC = simpleCodec(Bud::new);
        static final VoxelShape SHAPE = box(1, 0, 1, 15, 10, 15);

        Bud(Properties props) {
            super(props);
        }

        @Override
        protected MapCodec<? extends Block> codec() {
            return CODEC;
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return SHAPE;
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
        }

        @Override
        protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level,
                                         BlockPos pos, BlockPos neighborPos) {
            return dir == Direction.DOWN && !canSurvive(state, level, pos)
                    ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()
                    : super.updateShape(state, dir, neighbor, level, pos, neighborPos);
        }
    }
}
