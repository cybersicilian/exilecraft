package com.cybersicilian.exile_scp.gemcrab;

import com.cybersicilian.exile_scp.ScpTags;
import com.cybersicilian.exile_scp.specimen.Specimen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

/**
 * EX-005 Gem crab: a crab from the echo worlds that lies on the floor of a dark, still pool with its crust of rough
 * gem showing, so the pool looks worth wading into. Its one verb is the hold: whatever wades within
 * {@link GemCrabRules#REACH} of it in the water is clamped, dragged down and toward it, and pinched every
 * {@link GemCrabRules#PINCH_EVERY} ticks until it drowns or something prises the claw open (a blow to the crab).
 * Out of water it can do nothing but crawl, so the safe way to take one is a fishing rod: hook it, reel it ashore and
 * clean it there for its gem (its loot table; the opaline form from opal country carries rough opal too).
 * Numbers in {@link GemCrabRules}.
 */
public class GemCrabEntity extends Specimen {
    private static final EntityDataAccessor<Integer> HELD =
            SynchedEntityData.defineId(GemCrabEntity.class, EntityDataSerializers.INT);

    private int holdTicks;

    public GemCrabEntity(EntityType<? extends GemCrabEntity> type, Level level) {
        super(type, level);
        this.xpReward = 4;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, GemCrabRules.HEALTH)
                .add(Attributes.MOVEMENT_SPEED, GemCrabRules.SPEED)
                .add(Attributes.ATTACK_DAMAGE, GemCrabRules.PINCH)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.FOLLOW_RANGE, 8.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(HELD, -1);
    }

    @Override
    protected void registerGoals() {
        // No float goal: it sinks and keeps to the pool floor. No attack goal: its only attack is the hold.
        goalSelector.addGoal(6, new RandomStrollGoal(this, 0.6, 200));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    // --- the hold -------------------------------------------------------------------------------------------

    /** What its claw holds, or null. Works on both sides (the model raises the claw). */
    public LivingEntity held() {
        int id = entityData.get(HELD);
        return id < 0 ? null : level().getEntity(id) instanceof LivingEntity l ? l : null;
    }

    public void release() {
        entityData.set(HELD, -1);
        holdTicks = 0;
    }

    /**
     * Whether it would clamp {@code target}: both of them in water, the target within reach, alive, not another
     * specimen and not a fish or squid (it is waiting for waders), and not a creative or spectating player.
     */
    public boolean canHold(LivingEntity target) {
        if (target == this || !target.isAlive() || !isInWater() || !target.isInWater()) return false;
        if (target.getType().is(ScpTags.SPECIMENS) || target instanceof WaterAnimal) return false;
        if (target instanceof Player p && (p.isCreative() || p.isSpectator())) return false;
        return distanceTo(target) <= GemCrabRules.REACH;
    }

    /** Clamps {@code target} if it can. Returns whether it now holds it. */
    public boolean clamp(LivingEntity target) {
        if (target == null || !canHold(target)) return false;
        entityData.set(HELD, target.getId());
        holdTicks = 0;
        playSound(SoundEvents.TURTLE_EGG_CRACK, 0.8F, 0.6F);
        return true;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity target = held();
        if (target == null) {
            if (tickCount % GemCrabRules.LOOK_EVERY == 0) clamp(nearestWader());
            return;
        }
        if (!target.isAlive() || !isInWater() || !target.isInWater() || distanceTo(target) > GemCrabRules.LET_GO_RANGE) {
            release();
            return;
        }
        getNavigation().stop();
        getLookControl().setLookAt(target);
        pull(target);
        if (++holdTicks % GemCrabRules.PINCH_EVERY == 0) doHurtTarget(target);
    }

    /** One tick of the hold: drags {@code target} down and toward the crab, overriding its own swimming. */
    private void pull(LivingEntity target) {
        Vec3 to = position().subtract(target.position());
        Vec3 dm = target.getDeltaMovement();
        target.setDeltaMovement(dm.x * 0.5 + to.x * GemCrabRules.DRAG, Math.min(dm.y, -GemCrabRules.SINK),
                dm.z * 0.5 + to.z * GemCrabRules.DRAG);
        target.hurtMarked = true;
        if (holdTicks % 10 == 0 && level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.BUBBLE, target.getX(), target.getY() + 0.5, target.getZ(), 4, 0.2, 0.3, 0.2, 0.02);
        }
    }

    private LivingEntity nearestWader() {
        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(GemCrabRules.REACH),
                this::canHold)) {
            double d = distanceToSqr(e);
            if (d < bestDist) {
                best = e;
                bestDist = d;
            }
        }
        return best;
    }

    /** A blow prises the claw open. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && held() != null) release();
        return hurt;
    }

    // --- a pool creature ------------------------------------------------------------------------------------

    // Breathes underwater by the minecraft:can_breathe_under_water entity tag (the method is final since 1.21).

    @Override
    public boolean isPushedByFluid() { return false; }

    /** Spawns in water, as the drowned do: only solid blocks obstruct it (a mob's default refuses any liquid). */
    @Override
    public boolean checkSpawnObstruction(LevelReader level) { return level.isUnobstructed(this); }

    @Override
    protected SoundEvent getAmbientSound() { return null; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.TURTLE_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.TURTLE_DEATH; }

    /** Natural spawns: in water the sky can't see, below {@link GemCrabRules#SPAWN_BELOW}, in the dark. */
    public static boolean checkSpawn(EntityType<GemCrabEntity> type, ServerLevelAccessor level, MobSpawnType reason,
                                     BlockPos pos, RandomSource random) {
        if (reason == MobSpawnType.SPAWNER || reason == MobSpawnType.SPAWN_EGG || reason == MobSpawnType.COMMAND) return true;
        return level.getDifficulty() != Difficulty.PEACEFUL && pos.getY() < GemCrabRules.SPAWN_BELOW
                && level.getFluidState(pos).is(FluidTags.WATER) && !level.canSeeSky(pos)
                && Monster.isDarkEnoughToSpawn(level, pos, random);
    }
}
