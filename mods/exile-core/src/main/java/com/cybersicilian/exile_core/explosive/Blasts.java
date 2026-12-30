package com.cybersicilian.exile_core.explosive;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import org.joml.Vector3f;
import org.jetbrains.annotations.Nullable;

/**
 * What a charge does when it goes off, one method a {@link ChargeKind.Burst}. Blasts that break blocks go through
 * vanilla's explosion (its drops, its events, so the pack's protections and Bomb Squad see them); bursts that place
 * or change blocks fire a place event per block, so whatever guards a place guards it from a fill or a splash too.
 */
public final class Blasts {
    /** The hardest block black powder heaves: stone and cobblestone, not deepslate. */
    static final float HEAVE_HARDNESS = 2.0F;
    /** The hardest block dynamite or a bore cuts: deepslate's ores and iron blocks, not obsidian. */
    static final float SHATTER_HARDNESS = 5.0F;
    /** Within dynamite's reach hard rock stops the blast no more than stone does. */
    private static final float SHATTER_RESISTANCE = 1.5F;
    /** How far the bees look for hostiles. */
    private static final double SWARM_REACH = 12;
    private static final int SWARM_TICKS = 400, SMOKE_TICKS = 200, MAGMA_COOL_TICKS = 200, FIRE_TICKS = 160;

    private Blasts() {}

    /**
     * Sets off a charge of {@code kind} at {@code at}. {@code source} is what went off (the thrown charge, a bomb
     * rabbit), {@code owner} who lit it, and {@code heading} which way a bore cuts.
     */
    public static void burst(ServerLevel level, Entity source, @Nullable Entity owner, ChargeKind kind, Vec3 at, Direction heading) {
        burst(level, source, owner, kind, at, heading, 1.0F);
    }

    /** {@link #burst}, scaled by {@code powder}, the grade of the black powder in it ({@link BlackPowder#power}, #986). */
    public static void burst(ServerLevel level, Entity source, @Nullable Entity owner, ChargeKind kind, Vec3 at, Direction heading,
                             float powder) {
        float size = ChargeTable.size(kind) * (kind.burst == ChargeKind.Burst.BEES || kind.burst == ChargeKind.Burst.CONFETTI
                ? 1.0F : Defusing.strength(owner) * powder);   // Siegecraft's charge strength, the powder's grade
        switch (kind.burst) {
            case FRAG -> level.explode(source, damage(level, source, owner), null, at.x, at.y, at.z, size, false, Level.ExplosionInteraction.NONE);
            case HEAVE -> level.explode(source, damage(level, source, owner), new Cap(HEAVE_HARDNESS, false), at.x, at.y, at.z, size,
                    false, Level.ExplosionInteraction.TNT);
            case SHATTER -> level.explode(source, damage(level, source, owner), new Cap(SHATTER_HARDNESS, true), at.x, at.y, at.z,
                    size, false, Level.ExplosionInteraction.BLOCK);
            case BORE -> bore(level, source, owner, at, heading, Math.round(size));
            case FILL -> fill(level, source, owner, at, size);
            case WET -> wet(level, source, owner, at, size);
            case HONEY -> honey(level, source, at, size);
            case MAGMA -> magma(level, source, owner, at, size);
            case DRY -> dry(level, source, owner, at, size);
            case BEES -> bees(level, at, Math.round(size));
            case SMOKE -> smoke(level, at, size);
            case CONFETTI -> confetti(level, at);
        }
    }

    private static DamageSource damage(ServerLevel level, Entity source, @Nullable Entity owner) {
        return level.damageSources().explosion(source, owner);
    }

    /** Breaks only blocks no harder than its cap; a shattering cap also lets the blast through them as through stone. */
    static final class Cap extends ExplosionDamageCalculator {
        private final float hardness;
        private final boolean shatter;

        Cap(float hardness, boolean shatter) {
            this.hardness = hardness;
            this.shatter = shatter;
        }

        private boolean within(BlockGetter level, BlockPos pos, BlockState state) {
            float h = state.getDestroySpeed(level, pos);
            return h >= 0 && h <= hardness;
        }

        @Override
        public Optional<Float> getBlockExplosionResistance(Explosion explosion, BlockGetter level, BlockPos pos, BlockState state, FluidState fluid) {
            Optional<Float> base = super.getBlockExplosionResistance(explosion, level, pos, state, fluid);
            if (!shatter || state.isAir() || !fluid.isEmpty() || !within(level, pos, state)) return base;
            return base.map(r -> Math.min(r, SHATTER_RESISTANCE));
        }

        @Override
        public boolean shouldBlockExplode(Explosion explosion, BlockGetter level, BlockPos pos, BlockState state, float power) {
            return within(level, pos, state) && super.shouldBlockExplode(explosion, level, pos, state, power);
        }
    }

    /** A pop at the mouth, then a 1x2 tunnel (a 1x1 shaft up or down) cut {@code length} blocks on, stopping at what's too hard or wet. */
    static void bore(ServerLevel level, Entity source, @Nullable Entity owner, Vec3 at, Direction dir, int length) {
        level.explode(source, damage(level, source, owner), null, at.x, at.y, at.z, 1.0F, false, Level.ExplosionInteraction.NONE);
        BlockPos start = BlockPos.containing(at);
        List<BlockPos> cut = new ArrayList<>();
        for (int i = 1; i <= length; i++) {
            BlockPos p = start.relative(dir, i);
            if (!boreable(level, p)) break;
            if (!level.getBlockState(p).isAir()) cut.add(p);
            BlockPos up = p.above();
            if (dir.getAxis().isHorizontal() && boreable(level, up) && !level.getBlockState(up).isAir()) cut.add(up);
        }
        if (cut.isEmpty()) return;
        Explosion e = new Explosion(level, source, damage(level, source, owner), null, at.x, at.y, at.z, 1.0F, false,
                Explosion.BlockInteraction.DESTROY, ParticleTypes.EXPLOSION, ParticleTypes.EXPLOSION_EMITTER, SoundEvents.GENERIC_EXPLODE);
        e.getToBlow().addAll(cut);
        EventHooks.onExplosionDetonate(level, e, new ArrayList<>(), 2.0);
        e.finalizeExplosion(false);
        for (BlockPos p : cut) level.sendParticles(ParticleTypes.POOF, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 2, 0.3, 0.3, 0.3, 0.02);
    }

    private static boolean boreable(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        if (!s.getFluidState().isEmpty()) return false;
        float h = s.getDestroySpeed(level, p);
        return h >= 0 && h <= SHATTER_HARDNESS;
    }

    /** Loose earth in every open cell of the ball, except where a creature's head is (feet get buried, nobody smothers). */
    static void fill(ServerLevel level, Entity source, @Nullable Entity owner, Vec3 at, float radius) {
        Set<BlockPos> heads = new HashSet<>();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at, radius * 2 + 2, radius * 2 + 2, radius * 2 + 2))) {
            heads.add(BlockPos.containing(e.getEyePosition()));
        }
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        for (BlockPos p : ball(at, radius, p -> level.getBlockState(p).canBeReplaced() && !heads.contains(p))) {
            place(level, who(source, owner), p, dirt);
        }
        sound(level, at, SoundEvents.ROOTED_DIRT_PLACE, 1.0F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, dirt), at.x, at.y, at.z, 60, radius / 2, radius / 2, radius / 2, 0.1);
    }

    /** A splash can reach a flame without quenching lava or changing farmland. */
    public static void extinguish(ServerLevel level, net.minecraft.server.level.ServerPlayer player, Vec3 at, float radius) {
        for (BlockPos pos : ball(at,radius,level::hasChunkAt)) {
            BlockState state = level.getBlockState(pos);
            if (!(state.is(BlockTags.FIRE) || state.getBlock() instanceof CampfireBlock
                    || state.getBlock() instanceof AbstractCandleBlock)) continue;
            if (player.mayBuild() && level.mayInteract(player,pos) && level.getWorldBorder().isWithinBounds(pos)
                    && player.mayUseItemAt(pos,Direction.UP,player.getMainHandItem()))
                putOut(level,player,pos,state);
        }
    }

    private static boolean putOut(ServerLevel level, Entity who, BlockPos pos, BlockState state) {
        if (state.is(BlockTags.FIRE)) return place(level,who,pos,Blocks.AIR.defaultBlockState());
        if ((state.getBlock() instanceof CampfireBlock || state.getBlock() instanceof AbstractCandleBlock)
                && state.hasProperty(BlockStateProperties.LIT) && state.getValue(BlockStateProperties.LIT))
            return place(level,who,pos,state.setValue(BlockStateProperties.LIT,false));
        return false;
    }

    /** Water: fire out, lava quenched (a source to obsidian, a flow to cobblestone), farmland wet, what water hurts scalded. */
    static void wet(ServerLevel level, Entity source, @Nullable Entity owner, Vec3 at, float radius) {
        Entity who = who(source, owner);
        for (BlockPos p : ball(at, radius, p -> true)) {
            BlockState s = level.getBlockState(p);
            if (putOut(level,who,p,s)) continue;
            if (s.getFluidState().is(FluidTags.LAVA)) place(level, who, p,
                    (s.getFluidState().isSource() ? Blocks.OBSIDIAN : Blocks.COBBLESTONE).defaultBlockState());
            else if (s.getBlock() instanceof FarmBlock && s.getValue(FarmBlock.MOISTURE) < FarmBlock.MAX_MOISTURE) {
                level.setBlock(p, s.setValue(FarmBlock.MOISTURE, FarmBlock.MAX_MOISTURE), 2);
            }
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at, radius * 2, radius * 2, radius * 2))) {
            if (e.distanceToSqr(at) > radius * radius) continue;
            e.clearFire();
            if (e.isSensitiveToWater()) e.hurt(level.damageSources().drown(), 4.0F);
        }
        sound(level, at, SoundEvents.GENERIC_SPLASH, 1.0F);
        sound(level, at, SoundEvents.GENERIC_EXTINGUISH_FIRE, 0.6F);
        level.sendParticles(ParticleTypes.SPLASH, at.x, at.y, at.z, 120, radius / 2, radius / 3, radius / 2, 0.2);
    }

    /** Honey: hostiles slowed six seconds, everyone else mended for five. */
    private static void honey(ServerLevel level, Entity source, Vec3 at, float radius) {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at, radius * 2, radius * 2, radius * 2))) {
            if (e.distanceToSqr(at) > radius * radius) continue;
            if (e instanceof Enemy) e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 1), source);
            else e.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0), source);
        }
        sound(level, at, SoundEvents.HONEY_BLOCK_BREAK, 1.0F);
        level.sendParticles(ParticleTypes.FALLING_HONEY, at.x, at.y + 0.5, at.z, 80, radius / 2, radius / 3, radius / 2, 0.0);
    }

    /** Magma: what stands near burns eight seconds; lava splashes on the ground round it and cools to stone in ten. */
    static void magma(ServerLevel level, Entity source, @Nullable Entity owner, Vec3 at, float radius) {
        double reach = radius + 2;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at, reach * 2, reach * 2, reach * 2))) {
            if (e.distanceToSqr(at) <= reach * reach) e.igniteForTicks(FIRE_TICKS);
        }
        Entity who = who(source, owner);
        long cool = level.getGameTime() + MAGMA_COOL_TICKS;
        for (BlockPos p : ball(at, radius, p -> level.getBlockState(p).canBeReplaced() && level.getFluidState(p).isEmpty()
                && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP))) {
            if (place(level, who, p, Blocks.LAVA.defaultBlockState())) Lingering.cool(level, p, cool);
        }
        sound(level, at, SoundEvents.LAVA_POP, 1.0F);
        sound(level, at, SoundEvents.BLAZE_SHOOT, 0.8F);
        level.sendParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 30, radius / 2, radius / 3, radius / 2, 0.1);
    }

    /** Quicklime: every liquid in the ball is drunk, waterlogged blocks dried. */
    static void dry(ServerLevel level, Entity source, @Nullable Entity owner, Vec3 at, float radius) {
        Entity who = who(source, owner);
        for (BlockPos p : ball(at, radius, p -> !level.getFluidState(p).isEmpty())) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof LiquidBlock || s.is(Blocks.BUBBLE_COLUMN)) place(level, who, p, Blocks.AIR.defaultBlockState());
            else if (s.hasProperty(BlockStateProperties.WATERLOGGED)) place(level, who, p, s.setValue(BlockStateProperties.WATERLOGGED, false));
        }
        sound(level, at, SoundEvents.FIRE_EXTINGUISH, 1.0F);
        level.sendParticles(ParticleTypes.WHITE_ASH, at.x, at.y, at.z, 120, radius / 2, radius / 2, radius / 2, 0.05);
        level.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 30, radius / 2, radius / 3, radius / 2, 0.02);
    }

    /** Bees, each sent at one of the nearest hostiles; the swarm is gone in twenty seconds ({@link Lingering}). */
    private static void bees(ServerLevel level, Vec3 at, int count) {
        List<Mob> foes = level.getEntitiesOfClass(Mob.class, AABB.ofSize(at, SWARM_REACH * 2, SWARM_REACH, SWARM_REACH * 2),
                m -> m instanceof Enemy && m.isAlive());
        foes.sort(Comparator.comparingDouble(m -> m.distanceToSqr(at)));
        long until = level.getGameTime() + SWARM_TICKS;
        for (int i = 0; i < count; i++) {
            Bee bee = EntityType.BEE.create(level);
            if (bee == null) return;
            bee.moveTo(at.x, at.y, at.z, level.random.nextFloat() * 360F, 0F);
            if (!foes.isEmpty()) {
                Mob foe = foes.get(i % foes.size());
                bee.setTarget(foe);
                bee.setPersistentAngerTarget(foe.getUUID());
                bee.startPersistentAngerTimer();
            }
            Lingering.swarm(bee, until);
            level.addFreshEntity(bee);
        }
        sound(level, at, SoundEvents.BEE_LOOP_AGGRESSIVE, 1.0F);
        sound(level, at, SoundEvents.GLASS_BREAK, 0.8F);
    }

    private static void smoke(ServerLevel level, Vec3 at, float radius) {
        Lingering.smoke(level, at, radius, level.getGameTime() + SMOKE_TICKS);
        sound(level, at, SoundEvents.FIRE_EXTINGUISH, 1.2F);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y, at.z, 40, radius / 2, radius / 3, radius / 2, 0.01);
    }

    private static void confetti(ServerLevel level, Vec3 at) {
        for (int i = 0; i < 12; i++) {
            int rgb = Mth.hsvToRgb(level.random.nextFloat(), 0.8F, 1.0F);
            ParticleOptions dust = new DustParticleOptions(new Vector3f((rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F), 1.2F);
            level.sendParticles(dust, at.x, at.y + 0.5, at.z, 8, 1.2, 1.0, 1.2, 0.0);
        }
        level.sendParticles(ParticleTypes.FIREWORK, at.x, at.y + 0.5, at.z, 20, 0.3, 0.3, 0.3, 0.15);
        sound(level, at, SoundEvents.FIREWORK_ROCKET_BLAST, 1.0F);
        sound(level, at, SoundEvents.FIREWORK_ROCKET_TWINKLE, 0.8F);
    }

    /** Every cell whose centre is within {@code radius} of {@code at} and passes {@code keep}. */
    static List<BlockPos> ball(Vec3 at, float radius, Predicate<BlockPos> keep) {
        List<BlockPos> out = new ArrayList<>();
        int r = (int) Math.ceil(radius);
        BlockPos c = BlockPos.containing(at);
        double r2 = radius * radius;
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) {
            if (p.getCenter().distanceToSqr(at) <= r2 && keep.test(p)) out.add(p.immutable());
        }
        return out;
    }

    /**
     * Sets a block the way a placing player would be judged: the block's place event is fired, and a cancelled one
     * puts the old block back. False when it was refused.
     */
    public static boolean place(ServerLevel level, @Nullable Entity who, BlockPos pos, BlockState state) {
        BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, pos);
        if (!level.setBlock(pos, state, 3)) return false;
        if (EventHooks.onBlockPlace(who, before, Direction.UP)) {
            before.restore(before.getFlags() | 2);
            return false;
        }
        return true;
    }

    private static Entity who(Entity source, @Nullable Entity owner) {
        return owner != null ? owner : source;
    }

    private static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, 1.0F, pitch);
    }
}
