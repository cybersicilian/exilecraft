package com.cybersicilian.terramity.block;

import com.cybersicilian.terramity.item.PortItems;
import com.cybersicilian.terramity.registry.PortDamage;
import com.cybersicilian.terramity.registry.PortEffects;
import com.cybersicilian.terramity.registry.PortParticles;
import com.cybersicilian.terramity.registry.PortSounds;
import com.cybersicilian.terramity.util.Delayed;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * The Moondrill Cannon (specs/moondrill-cannon.md, #3263 / #668 S1b): charges by consuming a {@link SpireBlocks#BATTERY}
 * directly beneath it on redstone pulse, then fires an upward beam on the next redstone pulse. Fired at midnight in the
 * Overworld (17500 &lt; dayTime % 24000 &lt; 18500), it rains Moonstone blocks and Moonstone Rocks 70 ticks later.
 */
public final class MoondrillCannon {
    /** Upstream property: 0 = uncharged, 1 = charged (glowing yellow), 2 = cooling down (60s). */
    public static final IntegerProperty STAGE = IntegerProperty.create("blockstate", 0, 2);
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public static final int COOLDOWN_TICKS = 1200;
    public static final int MOONFALL_DELAY = 70;
    public static final int BEAM_HEIGHT = 250;

    public static final DeferredBlock<Block> CANNON = PortBlocks.block("moondrill_cannon", () -> new CannonBlock(
            BlockBehaviour.Properties.of()
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .sound(SoundType.METAL)
                    .strength(15.0F, 50.0F)
                    .requiresCorrectToolForDrops()
                    .lightLevel(s -> switch (s.getValue(STAGE)) {
                        case 1 -> 10;
                        case 2 -> 5;
                        default -> 0;
                    })));

    private MoondrillCannon() {}

    /** Loads the class so the block joins {@link PortBlocks}; called from the mod constructor. */
    public static void init() {}

    static final class CannonBlock extends Block {
        static final MapCodec<CannonBlock> CODEC = simpleCodec(CannonBlock::new);

        CannonBlock(Properties props) {
            super(props);
            registerDefaultState(stateDefinition.any().setValue(STAGE, 0).setValue(POWERED, false));
        }

        @Override
        protected MapCodec<? extends Block> codec() {
            return CODEC;
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(STAGE, POWERED);
        }

        @Override
        protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
            super.onPlace(state, level, pos, oldState, moved);
            if (!oldState.is(state.getBlock())) {
                neighborChanged(state, level, pos, oldState.getBlock(), pos, moved);
            }
        }

        @Override
        protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor,
                                       BlockPos fromPos, boolean moved) {
            super.neighborChanged(state, level, pos, neighbor, fromPos, moved);
            if (!(level instanceof ServerLevel sl)) return;
            boolean powered = sl.hasNeighborSignal(pos);
            if (powered == state.getValue(POWERED)) return;
            state = state.setValue(POWERED, powered);
            sl.setBlock(pos, state, Block.UPDATE_CLIENTS);
            if (!powered) return;
            if (state.getValue(STAGE) == 0) {
                tryCharge(sl, pos, state);
            } else if (state.getValue(STAGE) == 1) {
                fire(sl, pos, state);
            }
        }

        @Override
        protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            if (state.getValue(STAGE) == 2) {
                level.setBlock(pos, state.setValue(STAGE, 0), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.NOTE_BLOCK_GUITAR.value(), SoundSource.BLOCKS, 2.0F, 1.0F);
            }
        }

        private static void tryCharge(ServerLevel level, BlockPos pos, BlockState state) {
            BlockPos below = pos.below();
            BlockState belowState = level.getBlockState(below);
            if (!belowState.is(SpireBlocks.BATTERY.get())) return;
            level.setBlock(pos, state.setValue(STAGE, 1), Block.UPDATE_CLIENTS);
            level.setBlock(below, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, below, Block.getId(belowState));
        }

        private void fire(ServerLevel level, BlockPos pos, BlockState state) {
            level.setBlock(pos, state.setValue(STAGE, 2), Block.UPDATE_ALL);
            level.scheduleTick(pos, this, COOLDOWN_TICKS);

            level.playSound(null, pos, PortSounds.get("moondrill_cannon"), SoundSource.BLOCKS, 12.0F, 1.0F);
            double cx = pos.getX() + 0.5;
            double cy = pos.getY() + 1.0;
            double cz = pos.getZ() + 0.5;
            level.sendParticles(ParticleTypes.LARGE_SMOKE, cx, cy, cz, 24, 0.4, 0.3, 0.4, 0.08);
            level.sendParticles(PortParticles.Kind.electric_shock_particle.type(), cx, cy, cz, 35, 0.2, 0.2, 0.2, 0.225);

            boolean grief = level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
            int maxY = Math.min(level.getMaxBuildHeight() - 1, pos.getY() + BEAM_HEIGHT);
            AABB column = new AABB(pos.getX() - 0.5, pos.getY() + 1, pos.getZ() - 0.5,
                    pos.getX() + 1.5, maxY + 1.0, pos.getZ() + 1.5);
            for (Entity entity : level.getEntitiesOfClass(Entity.class, column)) {
                entity.hurt(PortDamage.of(level, PortDamage.ELECTRIC_SHOCK, null), 50.0F);
                if (entity instanceof LivingEntity living) {
                    living.addEffect(new MobEffectInstance(PortEffects.ELECTRIC_SHOCK, 60, 0));
                }
            }

            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            for (int y = pos.getY() + 1; y <= maxY; y++) {
                if ((y - pos.getY()) % 3 == 0) {
                    level.sendParticles(ParticleTypes.FIREWORK, cx, y + 0.5, cz, 3, 0.1, 0.2, 0.1, 0.01);
                    level.sendParticles(PortParticles.Kind.electric_shock_particle.type(), cx, y + 0.5, cz, 3, 0.1, 0.2, 0.1, 0.01);
                }
                if (grief) {
                    for (int dx = -2; dx <= 2; dx++) {
                        for (int dz = -2; dz <= 2; dz++) {
                            if (dx * dx + dz * dz > 4) continue;
                            cursor.set(pos.getX() + dx, y, pos.getZ() + dz);
                            BlockState target = level.getBlockState(cursor);
                            if (target.isAir() || target.getDestroySpeed(level, cursor) < 0.0F
                                    || level.getBlockEntity(cursor) != null) {
                                continue;
                            }
                            level.setBlock(cursor, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                        }
                    }
                }
            }

            Delayed.after(MOONFALL_DELAY, () -> level.isLoaded(pos), () -> {
                long timeOfDay = level.getDayTime() % 24000L;
                if (level.dimension() == Level.OVERWORLD && timeOfDay > 17500L && timeOfDay < 18500L) {
                    rainMoonstone(level, pos);
                }
            });
        }

        private static void rainMoonstone(ServerLevel level, BlockPos origin) {
            RandomSource rng = level.getRandom();
            level.playSound(null, origin, PortSounds.get("moon_exploding"), SoundSource.BLOCKS, 12.0F, 1.0F);

            AABB shakeBox = new AABB(origin).inflate(40.0);
            for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, shakeBox)) {
                living.addEffect(new MobEffectInstance(PortEffects.TREMBLING, 60, 0, true, false, false));
            }

            int dropY = Math.min(level.getMaxBuildHeight() - 4, Math.max(origin.getY() + 96, 220));
            BlockState moonstone = PortBlocks.get("moonstone").get().defaultBlockState();
            int blocks = Mth.nextInt(rng, 30, 40);
            for (int i = 0; i < blocks; i++) {
                int sx = origin.getX() + Mth.nextInt(rng, -40, 40);
                int sz = origin.getZ() + Mth.nextInt(rng, -40, 40);
                BlockPos spawnPos = new BlockPos(sx, dropY, sz);
                if (!level.isLoaded(spawnPos) || !level.isEmptyBlock(spawnPos)) continue;
                FallingBlockEntity falling = FallingBlockEntity.fall(level, spawnPos, moonstone);
                falling.setDeltaMovement(
                        Mth.nextDouble(rng, -1.5, 1.5),
                        Mth.nextDouble(rng, -1.0, 0.2),
                        Mth.nextDouble(rng, -1.5, 1.5));
            }

            int rocks = Mth.nextInt(rng, 60, 90);
            for (int i = 0; i < rocks; i++) {
                double sx = origin.getX() + 0.5 + Mth.nextDouble(rng, -55.0, 55.0);
                double sz = origin.getZ() + 0.5 + Mth.nextDouble(rng, -55.0, 55.0);
                ItemEntity item = new ItemEntity(level, sx, dropY, sz, new ItemStack(PortItems.MOONSTONE_ROCK.get()));
                item.setDeltaMovement(
                        Mth.nextDouble(rng, -1.5, 1.5),
                        Mth.nextDouble(rng, -1.0, 0.2),
                        Mth.nextDouble(rng, -1.5, 1.5));
                item.setDefaultPickUpDelay();
                level.addFreshEntity(item);
            }
        }
    }
}
