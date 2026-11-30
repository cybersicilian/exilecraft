package com.cybersicilian.exile_scp.carbuncle;

import com.cybersicilian.exile_scp.ScpTags;
import com.cybersicilian.exile_scp.specimen.Specimen;
import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

/**
 * EX-001 Carbuncle: a land anemone that grips a ceiling in the dark and drops a sticky tentacle on whatever walks
 * beneath it, hauling it up to the mouth. It never moves. It grabs monsters as readily as people, ignores
 * {@code #exile_scp:carbuncle_ignores} (rats), can't sense a crouching player, and dies to a crouching player's
 * blow (the stomp). Fed raw meat it settles: it stays, never grabs a player again and takes only monsters
 * (containment by feeding). A settled one keeps that in a Supplementaries cage, and let go anywhere it climbs to the
 * nearest ceiling within {@link CarbuncleRules#REGRIP}: the living ward over a door (#823).
 * Numbers and reach are in {@link CarbuncleRules}.
 */
public class CarbuncleEntity extends Specimen {
    private static final EntityDataAccessor<Integer> HELD =
            SynchedEntityData.defineId(CarbuncleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SETTLED =
            SynchedEntityData.defineId(CarbuncleEntity.class, EntityDataSerializers.BOOLEAN);

    private int holdTicks;
    private int stun;

    public CarbuncleEntity(EntityType<? extends CarbuncleEntity> type, Level level) {
        super(type, level);
        this.xpReward = 3;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.ATTACK_DAMAGE, CarbuncleRules.GRIP_DAMAGE)
                .add(Attributes.FOLLOW_RANGE, CarbuncleRules.REACH + 2)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(HELD, -1);
        builder.define(SETTLED, false);
    }

    @Override
    protected void registerGoals() {
        // None: it never moves, and its whole behaviour is the grab in aiStep.
    }

    // --- the hold -------------------------------------------------------------------------------------------

    /** The entity in the tentacle's grip, or null. Works on both sides (the client draws the tentacle to it). */
    public LivingEntity held() {
        int id = entityData.get(HELD);
        return id < 0 ? null : level().getEntity(id) instanceof LivingEntity l ? l : null;
    }

    public boolean isSettled() { return entityData.get(SETTLED); }

    /** Fed and settled: it stays put for good, leaves players and their animals alone and takes only monsters. */
    public void settle() {
        entityData.set(SETTLED, true);
        setPersistenceRequired();
        if (held() instanceof Player) release();
    }

    /** Where the tentacle comes out: the bottom of the body. */
    public Vec3 mouth() { return new Vec3(getX(), getY() + 0.05, getZ()); }

    public void release() {
        entityData.set(HELD, -1);
        holdTicks = 0;
    }

    /** Whether the block above is a ceiling it can grip. */
    public boolean attached() {
        BlockPos ceiling = BlockPos.containing(getX(), getBoundingBox().maxY + 0.05, getZ());
        return level().getBlockState(ceiling).isFaceSturdy(level(), ceiling, Direction.DOWN);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide()) return;
        if (tickCount % 10 == 0) {
            if (isSettled() && !attached()) regrip();
            setNoGravity(attached());
        }
        if (stun > 0) {
            stun--;
            if (held() != null) release();
            return;
        }
        LivingEntity target = held();
        if (target == null) {
            if (tickCount % 5 == 0 && attached()) grab(findPrey());
            return;
        }
        if (!canHold(target)) {
            release();
            return;
        }
        Vec3 mouth = mouth();
        Vec3 top = new Vec3(target.getX(), target.getY() + target.getBbHeight() * 0.9, target.getZ());
        Vec3 toMouth = mouth.subtract(top);
        double dist = toMouth.length();
        if (dist > CarbuncleRules.TEAR_FREE) {
            release();
            return;
        }
        // Haul the target up, cancelling gravity; at the mouth, hold it there.
        Vec3 pull = dist < 0.4 ? toMouth.scale(0.5) : toMouth.normalize().scale(CarbuncleRules.LIFT);
        target.setDeltaMovement(pull.x, pull.y + 0.08, pull.z);
        target.hurtMarked = true;
        target.resetFallDistance();
        if (++holdTicks % 20 == 0) {
            float damage = CarbuncleRules.gripDamage(dist);
            if (target.hurt(damageSources().mobAttack(this), damage)) landHit(target);
            playSound(SoundEvents.SLIME_SQUISH, 0.8F, 0.5F + random.nextFloat() * 0.2F);
        }
    }

    /** A settled carbuncle let go below a ceiling climbs to it and grips there. */
    private void regrip() {
        BlockPos ceiling = ceilingAbove(level(), blockPosition());
        if (ceiling == null || ceiling.getY() - getY() > CarbuncleRules.REGRIP) return;
        moveTo(getX(), ceiling.getY() - getBbHeight() - 0.001, getZ(), getYRot(), 0);
        setDeltaMovement(Vec3.ZERO);
        playSound(SoundEvents.SLIME_SQUISH, 0.6F, 0.5F);
    }

    private void grab(LivingEntity target) {
        if (target == null) return;
        entityData.set(HELD, target.getId());
        holdTicks = 0;
        level().playSound(null, blockPosition(), SoundEvents.SLIME_JUMP, SoundSource.HOSTILE, 1.0F, 0.4F);
    }

    private LivingEntity findPrey() {
        Vec3 mouth = mouth();
        double r = CarbuncleRules.CONE_BASE + CarbuncleRules.CONE_SLOPE * CarbuncleRules.REACH;
        AABB box = new AABB(mouth.x - r, mouth.y - CarbuncleRules.REACH - 2, mouth.z - r, mouth.x + r, mouth.y, mouth.z + r);
        return level().getEntitiesOfClass(LivingEntity.class, box, this::canGrab).stream()
                .filter(e -> CarbuncleRules.inReach(e.getX() - mouth.x, e.getY() + e.getBbHeight() - mouth.y, e.getZ() - mouth.z))
                .filter(this::hasLineOfSight)
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(mouth)))
                .orElse(null);
    }

    /** Whether it would start a grab on this entity. */
    public boolean canGrab(LivingEntity e) {
        if (!canHold(e)) return false;
        return !(e instanceof Player p) || !crouching(p);
    }

    /** Whether it keeps hold of this entity. */
    private boolean canHold(LivingEntity e) {
        if (e == this || !e.isAlive() || e instanceof CarbuncleEntity || e instanceof ArmorStand) return false;
        if (e.getType().is(ScpTags.CARBUNCLE_IGNORES) || e.getType().is(Tags.EntityTypes.BOSSES)) return false;
        if (e.getBbWidth() > CarbuncleRules.MAX_PREY_WIDTH) return false;
        if (isSettled()) return e instanceof Enemy;
        if (e instanceof Player p) return !p.isCreative() && !p.isSpectator();
        return true;
    }

    private static boolean crouching(Player p) { return p.isCrouching() || p.isShiftKeyDown(); }

    // --- being hit, fed, saved ------------------------------------------------------------------------------

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide()) return false;
        if (source.getDirectEntity() instanceof Player p && source.getEntity() == p
                && CarbuncleRules.isStomp(crouching(p), true, held() == p)) {
            amount = getMaxHealth() * 10;
        } else if (source.is(DamageTypeTags.IS_PROJECTILE)) {
            amount *= CarbuncleRules.RANGED_MULTIPLIER;
        }
        boolean hurt = super.hurt(source, amount);
        if (hurt) {
            release();
            stun = CarbuncleRules.STUN_TICKS;
        }
        return hurt;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!isSettled() && stack.is(ItemTags.MEAT)) {
            if (!level().isClientSide()) {
                settle();
                stack.consume(1, player);
                ((ServerLevel) level()).sendParticles(ParticleTypes.HEART, getX(), getY(), getZ(), 5, 0.3, 0.2, 0.3, 0);
                playSound(SoundEvents.GENERIC_EAT, 1.0F, 0.6F);
            }
            return InteractionResult.sidedSuccess(level().isClientSide());
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public boolean isPushable() { return false; }

    @Override
    protected void doPush(Entity entity) {}

    @Override
    public boolean isPushedByFluid() { return false; }

    @Override
    public void travel(Vec3 input) {
        if (attached()) {
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        super.travel(new Vec3(0, input.y, 0));
    }

    @Override
    public boolean removeWhenFarAway(double distance) { return !isSettled() && super.removeWhenFarAway(distance); }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        SpawnGroupData data) {
        BlockPos ceiling = ceilingAbove(level, blockPosition());
        if (ceiling != null) {
            moveTo(getX(), ceiling.getY() - getBbHeight() - 0.001, getZ(), getYRot(), 0);
            setNoGravity(true);
        }
        return super.finalizeSpawn(level, difficulty, reason, data);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("settled", isSettled());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(SETTLED, tag.getBoolean("settled"));
    }

    @Override
    protected SoundEvent getAmbientSound() { return SoundEvents.SLIME_SQUISH_SMALL; }

    @Override
    public int getAmbientSoundInterval() { return 160; }

    @Override
    public float getVoicePitch() { return 0.45F + random.nextFloat() * 0.1F; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SLIME_HURT_SMALL; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.SLIME_DEATH; }

    // --- spawning -------------------------------------------------------------------------------------------

    /** The first sturdy ceiling within reach above {@code pos} with open air between, or null. */
    public static BlockPos ceilingAbove(LevelAccessor level, BlockPos pos) {
        for (int i = 0; i <= CarbuncleRules.CEILING_SEARCH; i++) {
            BlockPos p = pos.above(i);
            if (level.getBlockState(p).isFaceSturdy(level, p, Direction.DOWN)) return i == 0 ? null : p;
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty() || !level.getFluidState(p).isEmpty()) return null;
        }
        return null;
    }

    /** Natural spawns: deep, dark, dry, and under a ceiling. */
    public static boolean checkSpawn(EntityType<CarbuncleEntity> type, ServerLevelAccessor level, MobSpawnType reason,
                                     BlockPos pos, RandomSource random) {
        if (reason == MobSpawnType.SPAWNER || reason == MobSpawnType.SPAWN_EGG || reason == MobSpawnType.COMMAND) return true;
        return pos.getY() < CarbuncleRules.MAX_SPAWN_Y
                && Monster.checkMonsterSpawnRules(type, level, reason, pos, random)
                && level.getFluidState(pos).isEmpty()
                && ceilingAbove(level, pos) != null;
    }
}
