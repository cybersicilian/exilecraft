package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Slag Regent's slag (#2086): what its molten globs and organ jets leave where they burst, in place of vanilla
 * fire. A thin layer on the floor that cools through four looks ({@link #AGE}): molten, cooling and setting slag glows,
 * hisses and burns whoever stands in it, each look less than the one before; then a black crust that harms nobody and
 * crumbles away on its own. It never spreads, and it goes whether or not the Regent lives (its ticks are the block's
 * own). Only standing in it burns: a player who leaps over it, or steps out, is not set alight, so the floor is a
 * choice, not a constant (the trailer's player burned through most of phase 3).
 */
public class RegentSlagBlock extends Block {
    public static final MapCodec<RegentSlagBlock> CODEC = simpleCodec(RegentSlagBlock::new);
    /** 0 molten, 1 cooling, 2 setting, 3 crust. */
    public static final IntegerProperty AGE = BlockStateProperties.AGE_3;
    static final int CRUST = 3;
    /** Ticks each look lasts: molten, cooling, setting, crust. About 5.5 s hot, as the globs' fire burned. */
    private static final int[] LASTS = {40, 40, 30, 40};
    /** One touch's burn in each look; a player is touched at most twice a second (their hurt time). */
    private static final float[] BURN = {4.0F, 3.0F, 2.0F, 0.0F};
    /** The light it gives in each look. */
    static final int[] LIGHT = {13, 11, 7, 0};
    private static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 1.0, 16.0);
    /** Feet this little above the layer stand in it; higher, they are leaping over. */
    private static final double WADE = 0.3;
    /** The Regent this near takes the blame for a burn (its fight log, the death message). */
    private static final double OWNER = 48.0;
    /** The Regent's own particles (boss_particles/slag_regent.json). */
    private static final BossParticles.Set FX = BossParticles.of("slag_regent");

    public RegentSlagBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AGE, 0));
    }

    @Override
    public MapCodec<RegentSlagBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** It lies only on a floor. */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level,
            BlockPos pos, BlockPos neighbourPos) {
        return direction == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!old.is(this)) level.scheduleTick(pos, this, LASTS[state.getValue(AGE)]);
    }

    /** It cools a look, or, crusted, crumbles away. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int age = state.getValue(AGE);
        if (age < CRUST) {
            level.setBlock(pos, state.setValue(AGE, age + 1), Block.UPDATE_CLIENTS);
            level.scheduleTick(pos, this, LASTS[age + 1]);
            if (age + 1 == CRUST) {
                level.playSound(null, pos, BossSound.event("entity.slag_regent.slag_hiss"), SoundSource.BLOCKS, 0.5F,
                        0.6F);
                level.sendParticles(FX.get("fume"), pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5, 4, 0.3, 0.05, 0.3, 0.01);
            }
            return;
        }
        level.sendParticles(FX.get("ash"), pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5, 6, 0.35, 0.05, 0.35, 0.01);
        level.destroyBlock(pos, false); // the crust breaks up in its own bits
    }

    /** Whoever stands in it (not leaping over it) is burned, as on a hot floor: fire resistance keeps it off. */
    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        int age = state.getValue(AGE);
        if (level.isClientSide || age >= CRUST || !(entity instanceof LivingEntity living) || entity.fireImmune()
                || entity instanceof BossPartEntity || entity.getY() > pos.getY() + WADE) return;
        if (living.hurt(burn(level, pos), BURN[age]) && level instanceof ServerLevel server) {
            server.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                    BossSound.event("entity.slag_regent.slag_hiss"),
                    SoundSource.HOSTILE, 0.5F, 1.4F + server.random.nextFloat() * 0.3F);
            server.sendParticles(FX.get("fume"), entity.getX(), entity.getY() + 0.1, entity.getZ(), 3, 0.2, 0.05, 0.2, 0.01);
            server.sendParticles(FX.get("cinder"), entity.getX(), entity.getY() + 0.2, entity.getZ(), 4, 0.25, 0.1, 0.25, 0.02);
        }
    }

    /** A hot floor's burn, laid at the feet of the nearest live Regent if one is in the fight. */
    private static DamageSource burn(Level level, BlockPos pos) {
        var type = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.HOT_FLOOR);
        List<SlagRegentEntity> near = level.getEntitiesOfClass(SlagRegentEntity.class, new AABB(pos).inflate(OWNER),
                LivingEntity::isAlive);
        return new DamageSource(type, near.isEmpty() ? null : near.get(0));
    }

    /** Client: hot slag glows, bubbles and fumes, and hisses now and then; the crust only sheds a little ash. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        int age = state.getValue(AGE);
        double x = pos.getX() + random.nextDouble();
        double y = pos.getY() + 0.08;
        double z = pos.getZ() + random.nextDouble();
        if (age >= CRUST) {
            if (random.nextInt(4) == 0) level.addParticle(FX.get("ash"), x, y, z, 0.0, 0.01, 0.0);
            return;
        }
        if (random.nextInt(age + 1) == 0) level.addParticle(FX.get("fume"), x, y, z, 0.0, 0.02, 0.0);
        if (age == 0 && random.nextInt(3) == 0) level.addParticle(FX.get("spatter"), x, y, z, 0.0, 0.08, 0.0);
        if (random.nextInt(2 + age) == 0) level.addParticle(FX.get("cinder"), x, y, z, 0.0, 0.03, 0.0);
        if (random.nextInt(age == 0 ? 6 : 14) == 0) {
            String hiss = age == 0 ? "entity.slag_regent.slag_pop" : "entity.slag_regent.slag_hiss";
            level.playLocalSound(x, y, z, BossSound.event(hiss), SoundSource.BLOCKS,
                    0.25F, 0.8F + random.nextFloat() * 0.6F, false);
        }
    }
}
