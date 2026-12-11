package com.cybersicilian.terramity.entity.spire;

import com.cybersicilian.terramity.block.PortBlocks;
import com.cybersicilian.terramity.entity.MobAnims;
import com.cybersicilian.terramity.entity.PortEntities;
import com.cybersicilian.terramity.entity.boss.PortBoss;
import com.cybersicilian.terramity.entity.boss.SlowTurnMoveControl;
import com.cybersicilian.terramity.registry.PortDamage;
import com.cybersicilian.terramity.registry.PortEffects;
import com.cybersicilian.terramity.registry.PortParticles;
import com.cybersicilian.terramity.registry.PortSounds;
import java.util.List;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Trial Guardian, Bulwark of the Spire (specs/trial-spire.md §2): an optional side boss called at the Trial
 * Spire's padlock with a spire key. Every 80 ticks of its clock it picks one of six moves: a spinning beam that runs
 * through it, an alarm and blast, a rise-teleport-slam onto the nearest player, an effigy summons, a short blood
 * breath that hexes, and a clap of homing stygian souls. At half health it turns: the spire's soul lamps go to omen
 * lamps, and every move hits harder or more often. Arrows, fire, falls and blasts don't hurt it; melee does.
 * <p>
 * Kept: every number and timeline. Fixed (§10): it faces its target level instead of pitching at y 0; the teleport
 * picks the nearest player, not any entity; one Guardian per padlock at a time (SpireLocks); the Hexed payload
 * lands once.
 */
public class TrialGuardianEntity extends PortBoss {
    static final MobAnims ANIMS = new MobAnims("idle", "walk", "attack", "death", 0,
            "phase", "breath", "clap", "summon", "explode", "laser", "teleport");
    public static final float SCALE = 1.7F;
    static final double LAMP_RADIUS = 49;
    private static final EntityDataAccessor<Boolean> PHASE2 = SynchedEntityData.defineId(TrialGuardianEntity.class, EntityDataSerializers.BOOLEAN);

    private int timer = -20;
    private boolean laser;
    private boolean breath;

    public TrialGuardianEntity(EntityType<? extends TrialGuardianEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_12, ANIMS, 84);
        this.moveControl = new SlowTurnMoveControl(this);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MOVEMENT_SPEED, 0.255).add(Attributes.MAX_HEALTH, 800).add(Attributes.ARMOR, 9)
                .add(Attributes.ATTACK_DAMAGE, 30).add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.ATTACK_KNOCKBACK, 2.5);
    }

    public boolean phase2() {
        return entityData.get(PHASE2);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PHASE2, false);
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false, false) {
            @Override
            public boolean canUse() {
                return !laser && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !laser && super.canContinueToUse();
            }
        });
        goalSelector.addGoal(2, melee(1.4, true));
        goalSelector.addGoal(3, melee(1.2, false));
        targetSelector.addGoal(4, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                return !busy() && super.canUse();
            }
        });
        goalSelector.addGoal(5, new FloatGoal(this));
    }

    /** The chase: faster in phase 2. Neither runs while a move holds it. */
    private MeleeAttackGoal melee(double speed, boolean inPhase2) {
        return new MeleeAttackGoal(this, speed, true) {
            @Override
            public boolean canUse() {
                return phase2() == inPhase2 && !busy() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return phase2() == inPhase2 && !busy() && super.canContinueToUse();
            }
        };
    }

    @Override
    public boolean isWithinMeleeAttackRange(LivingEntity target) {
        return distanceToSqr(target) <= 16;
    }

    @Override
    protected boolean immuneTo(DamageSource source) {
        return super.immuneTo(source) || source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_EXPLOSION)
                || source.getDirectEntity() instanceof AbstractArrow;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity target = getTarget();
        if (getHealth() <= getMaxHealth() / 2 && !busy() && !phase2()) turn();
        if (getHealth() <= 15) return;
        if (target != null && !busy()) {
            if (timer >= 80) {
                timer = 0;
                switch (random.nextInt(6)) {
                    case 0 -> laserMove();
                    case 1 -> explode();
                    case 2 -> teleport();
                    case 3 -> summon();
                    case 4 -> breathMove();
                    default -> clap();
                }
            } else {
                timer++;
            }
        }
        if (laser) {
            setYRot(getYRot() + (phase2() ? 8F : 4F));
            yBodyRot = yHeadRot = getYRot();
            fireBeam();
        } else if (breath) {
            breathe();
        } else if (target != null) {
            getLookControl().setLookAt(target.getX(), getEyeY(), target.getZ());
        }
    }

    // ---- moves (tick offsets are upstream's)

    private void slide() {
        sound(PortSounds.get("stone_slide"), 1F, 0.9F);
    }

    private void laserMove() {
        play("laser");
        busyFor(176);
        slide();
        after(21, () -> {
            laser = true;
            sound(PortSounds.get("trail_guardian_laser"), 2F, 0.9F);
        });
        after(154, () -> {
            laser = false;
            slide();
        });
        after(176, () -> timer = 35);
    }

    /** The beam: 144 samples from 47.5 blocks behind to 24 ahead along its gaze; blocks stop each sample. */
    private void fireBeam() {
        Vec3 eye = getEyePosition();
        Vec3 look = getViewVector(1F);
        Vec3 back = eye.add(look.scale(-48)), ahead = eye.add(look.scale(24));
        List<LivingEntity> near = level().getEntitiesOfClass(LivingEntity.class, new AABB(back, ahead).inflate(1),
                e -> e != this && !(e instanceof TrialGuardianEntity) && e.isAlive());
        DamageSource beam = PortDamage.of(level(), PortDamage.ENERGY, this);
        for (int i = 0; i < 144; i++) {
            double d = -48 + 0.5 * (i + 1);
            Vec3 end = eye.add(look.scale(d));
            BlockPos hit = level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getBlockPos();
            Vec3 at = new Vec3(hit.getX(), hit.getY() - 1.2, hit.getZ());
            AABB cell = new AABB(at, at).inflate(0.2);
            for (LivingEntity e : near) if (e.getBoundingBox().intersects(cell)) e.hurt(beam, 30F);
            if (i % 3 == 0) particles(PortParticles.Kind.soul_laser.type(), at, 1, 0, 0.05);
        }
    }

    private void explode() {
        play("explode");
        busyFor(80);
        slide();
        Vec3 start = position();
        after(15, () -> {
            var effect = phase2() ? PortEffects.TREMOR : PortEffects.TREMBLING;
            around(start, 20, false).forEach(e -> e.addEffect(new MobEffectInstance(effect, 50, 0, false, false)));
            sound(PortSounds.get("trial_guardian_alarm"), 2F, 0.9F);
        });
        after(60, () -> {
            boolean p2 = phase2();
            Vec3 at = start.add(0, 1.8, 0);
            particles(PortParticles.Kind.stygian_particle.type(), at, p2 ? 65 : 35, 0, p2 ? 0.25 : 0.2);
            particles(ParticleTypes.EXPLOSION, at, p2 ? 120 : 80, p2 ? 5 : 4, 0.2);
            for (LivingEntity e : around(start, p2 ? 2.5 : 2.0, false)) {
                e.hurt(damageSources().explosion(this, this), p2 ? 42F : 36F);
                Hexed.hex(e, 1);
            }
            level().explode(this, start.x, start.y, start.z, p2 ? 7F : 6F, Level.ExplosionInteraction.MOB);
        });
        after(80, () -> timer = -10);
    }

    private void teleport() {
        play("teleport");
        busyFor(55);
        slide();
        Vec3 start = position();
        setNoGravity(true);
        setDeltaMovement(0, 0.15, 0);
        after(20, () -> {
            setDeltaMovement(Vec3.ZERO);
            addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.INVISIBILITY, 7, 0, false, false));
        });
        after(22, () -> {
            particles(PortParticles.Kind.stygian_particle.type(), position().add(0, 3, 0), 40, 0.5, 0.2);
            particles(ParticleTypes.SOUL_FIRE_FLAME, position().add(0, 3, 0), 40, 0.5, 0.2);
            Player near = level().getNearestPlayer(start.x, start.y, start.z, 32, p -> !((Player) p).isSpectator());
            LivingEntity to = near != null ? near : getTarget();
            if (alive(to)) teleportTo(to.getX(), to.getY() + 6, to.getZ());
            level().playSound(null, start.x, start.y, start.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 2F, 1F);
        });
        after(28, () -> {
            setNoGravity(false);
            setDeltaMovement(0, -0.1, 0);
        });
        after(42, () -> {
            around(position(), 3, false).forEach(e -> e.hurt(damageSources().explosion(this, this), 40F));
            sound(SoundEvents.ANVIL_LAND, 2F, 1F);
            BlockPos feet = blockPosition().below();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos p = feet.offset(dx, 0, dz);
                    level().levelEvent(2001, p, Block.getId(level().getBlockState(p)));
                }
            }
        });
        after(55, () -> timer = 40);
    }

    private void summon() {
        play("summon");
        busyFor(47);
        after(14, this::slide);
        double startY = getY();
        after(28, () -> {
            sound(PortSounds.get("ascendedbottom"), 1F, 0.9F);
            Vec3 hit = aimPoint(2);
            Vec3 p = new Vec3(Math.floor(hit.x), startY, Math.floor(hit.z));
            if (phase2()) {
                for (int i = 0; i < 2; i++) effigy(p.add(random.nextDouble() * 2 - 1, 0, random.nextDouble() * 2 - 1));
            }
            effigy(p);
        });
        after(47, () -> timer = 0);
    }

    private void effigy(Vec3 at) {
        var e = PortEntities.DUNGEON_EFFIGY.get().spawn(server(), BlockPos.containing(at), MobSpawnType.MOB_SUMMONED);
        if (e != null) e.setYRot(getYRot());
        particles(ParticleTypes.SOUL_FIRE_FLAME, at.add(0, 1, 0), 60, 0.5, 0.2);
    }

    private void breathMove() {
        play("breath");
        busyFor(60);
        slide();
        after(20, () -> {
            breath = true;
            sound(PortSounds.get("trial_guardian_scream"), 2F, 0.9F);
            level().getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(20))
                    .forEach(e -> e.addEffect(new MobEffectInstance(PortEffects.TREMBLING, 30, 0, false, false)));
        });
        after(50, () -> {
            breath = false;
            slide();
        });
        after(60, () -> timer = 50);
    }

    /** One tick of breath: six widening spheres out to 3 blocks, scalding and hexing. */
    private void breathe() {
        Vec3 eye = getEyePosition();
        Vec3 look = getViewVector(1F);
        Vec3 mouth = position().add(0, 1.2, 0);
        server().sendParticles(PortParticles.Kind.stygian_particle.type(), mouth.x, mouth.y, mouth.z, 4,
                look.x * 0.3, 0.1, look.z * 0.3, 0.3);
        DamageSource boil = PortDamage.of(level(), PortDamage.BLOOD_BOILING, this);
        for (int i = 1; i <= 6; i++) {
            double d = 0.5 * i;
            BlockPos hit = level().clip(new ClipContext(eye, eye.add(look.scale(d)), ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, this)).getBlockPos();
            Vec3 at = Vec3.atLowerCornerOf(hit);
            for (LivingEntity e : around(at, (0.75 * d + 0.5) / 2, true)) {
                e.hurt(boil, 10F);
                Hexed.hex(e, 10);
            }
        }
    }

    private void clap() {
        play("clap");
        busyFor(40);
        after(10, this::slide);
        Vec3 start = position();
        after(30, () -> {
            sound(PortSounds.get("clap"), 2F, 0.9F);
            for (int i = 0, n = phase2() ? 3 : 2; i < n; i++) {
                Vec3 at = start.add(random.nextDouble() * 2 - 1, 5.8 + random.nextDouble() * 2 - 1, random.nextDouble() * 2 - 1);
                var soul = PortEntities.STYGIAN_SOUL.get().create(level());
                if (soul != null) {
                    soul.moveTo(at.x, at.y, at.z, 0, 0);
                    level().addFreshEntity(soul);
                }
            }
            particles(PortParticles.Kind.stygian_particle.type(), start.add(0, 5.8, 0), 60, 0.5, 0.2);
        });
        after(40, () -> timer = 30);
    }

    /** Half health: knuckles, a scream, glass breaking, and the spire's soul lamps burn as omens. */
    private void turn() {
        entityData.set(PHASE2, true);
        play("phase");
        busyFor(85);
        BlockPos at = blockPosition();
        after(14, () -> sound(PortSounds.get("trial_guardian_knuckles"), 2F, 1F));
        after(34, () -> sound(PortSounds.get("trial_guardian_knuckles"), 2F, 0.95F));
        after(52, () -> {
            sound(PortSounds.get("trial_guardian_scream"), 2F, 1F);
            around(position(), 20, false).forEach(e -> e.addEffect(new MobEffectInstance(PortEffects.TREMOR, 50, 0, false, false)));
        });
        after(54, () -> {
            sound(SoundEvents.GLASS_BREAK, 2F, 1F);
            swapLamps(server(), at, "soul_lamp", "omen_lamp");
        });
    }

    /** Every {@code from} lamp within {@link #LAMP_RADIUS} becomes {@code to}. */
    static void swapLamps(ServerLevel level, BlockPos centre, String from, String to) {
        BlockState fromState = PortBlocks.get(from).get().defaultBlockState();
        BlockState toState = PortBlocks.get(to).get().defaultBlockState();
        int r = (int) LAMP_RADIUS;
        double r2 = LAMP_RADIUS * LAMP_RADIUS;
        for (BlockPos p : BlockPos.betweenClosed(centre.offset(-r, -r, -r), centre.offset(r, r, r))) {
            if (p.distSqr(centre) <= r2 && level.isLoaded(p) && level.getBlockState(p) == fromState) level.setBlock(p, toState, 3);
        }
    }

    @Override
    protected void vanish(Vec3 at) {
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 75, 1, 1, 1, 0.1);
            sl.sendParticles(ParticleTypes.SOUL, at.x, at.y, at.z, 75, 1, 1, 1, 0.1);
            sl.sendParticles(PortParticles.Kind.stygian_particle.type(), at.x, at.y, at.z, 75, 1, 1, 1, 0.1);
            sl.playSound(null, at.x, at.y, at.z, PortSounds.get("ascendedbottom"), SoundSource.NEUTRAL, 1F, 1F);
            sl.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.NEUTRAL, 1F, 1F);
            swapLamps(sl, BlockPos.containing(at), "omen_lamp", "soul_lamp");
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Datatimer", timer);
        tag.putBoolean("Dataphase2", phase2());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        timer = tag.getInt("Datatimer");
        entityData.set(PHASE2, tag.getBoolean("Dataphase2"));
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.IRON_GOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.IRON_GOLEM_DEATH;
    }
}
