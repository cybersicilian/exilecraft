package com.cybersicilian.terramity.entity.sniffer;

import com.cybersicilian.terramity.block.StygianBlood;
import com.cybersicilian.terramity.entity.MobAnims;
import com.cybersicilian.terramity.entity.boss.PortBoss;
import com.cybersicilian.terramity.entity.boss.Shockwave;
import com.cybersicilian.terramity.entity.boss.SlowTurnMoveControl;
import com.cybersicilian.terramity.registry.PortEffects;
import com.cybersicilian.terramity.registry.PortParticles;
import com.cybersicilian.terramity.registry.PortSounds;
import java.util.function.Supplier;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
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
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What the Super and Ultra Sniffer share (specs/sniffers.md §2-3): two phases, the second won by surviving a death in
 * the first (a cinematic, then a full heal); a move clock that rolls a move when it reaches 40 ticks (20 in phase 2)
 * and keeps rolling until one fits the range; one finisher below a third of phase 2's health; the dash's contact
 * damage; the stomp and slam blows (a thud, a shake and a {@link Shockwave} ring); and the teleport beside the target.
 * After death the sniffer shrinks back to a plain vanilla sniffer.
 * <p>
 * Fixed from upstream (§12): a move is a numbered run of steps, so a phase change or death cancels what was left of
 * it, and nothing floats or stays electrified after a reload; the despawn takes the boss, not the killer (PortBoss).
 */
public abstract class SnifferBoss extends PortBoss {
    private static final EntityDataAccessor<Boolean> PHASE2 = SynchedEntityData.defineId(SnifferBoss.class, EntityDataSerializers.BOOLEAN);
    /** Upstream's 3.2-block melee reach, measured centre to centre. */
    static final double REACH_SQR = 10.24;
    /** Upstream's beams and teleports reach this far, and its visual lightning lands this far out. */
    static final double ARENA = 96;

    /** A stomp or slam: thud, trembling for players within 24 blocks, and a ring along the floor. */
    protected record Blow(int radius, int ticksPerRadius, float damage, int tremble, float thudPitch) {}

    protected int timer;
    /** Contact damage every two ticks while it charges or lands. */
    protected boolean dashing;
    /** A beam or the spirit bomb is out: the boss stands and turns to its target. */
    protected boolean beam;
    /** The phase-change cinematic (upstream: Resistance 255): nothing hurts it. */
    protected boolean transforming;
    /** The once-a-fight finisher (Spirit Bomb, Final Kamehameha) has been used. */
    protected boolean finisherUsed;
    private int move;

    protected SnifferBoss(EntityType<? extends SnifferBoss> type, Level level, BossEvent.BossBarColor colour,
                          BossEvent.BossBarOverlay overlay, MobAnims anims) {
        super(type, level, colour, overlay, anims, 99);
        this.moveControl = new SlowTurnMoveControl(this);
    }

    protected static AttributeSupplier.Builder attributes(double speed, double health, double armor, double damage) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MOVEMENT_SPEED, speed).add(Attributes.MAX_HEALTH, health).add(Attributes.ARMOR, armor)
                .add(Attributes.ATTACK_DAMAGE, damage).add(Attributes.FOLLOW_RANGE, ARENA)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.ATTACK_KNOCKBACK, 3)
                .add(Attributes.STEP_HEIGHT, 1);
    }

    public boolean phase2() {
        return entityData.get(PHASE2);
    }

    protected void setPhase2(boolean on) {
        entityData.set(PHASE2, on);
    }

    /**
     * Where its beams and bomb go: the middle of its target's body, or null with no target or mid-transformation.
     * Read straight from the target, because the look control resets the boss's pitch every tick and turns its
     * head only 30° a tick, and only while it can chase.
     */
    @javax.annotation.Nullable
    public Vec3 aim() {
        LivingEntity target = getTarget();
        return transforming || !alive(target) ? null : new Vec3(target.getX(), target.getY(0.5), target.getZ());
    }

    /** A beam the boss holds goes out when it dies or begins to transform. */
    public boolean holdsBeam() {
        return isAlive() && !transforming;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PHASE2, false);
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false, false));
        // Phase 2's chase; phase 1's also runs while a beam is out, so the boss keeps facing and swatting.
        goalSelector.addGoal(2, melee(1.5, () -> !busy() && phase2()));
        goalSelector.addGoal(3, melee(1.1, () -> beam || (!busy() && !phase2())));
        targetSelector.addGoal(4, new HurtByTargetGoal(this));
        goalSelector.addGoal(5, new FloatGoal(this));
    }

    private MeleeAttackGoal melee(double speed, java.util.function.BooleanSupplier when) {
        return new MeleeAttackGoal(this, speed, true) {
            @Override
            public boolean canUse() {
                return when.getAsBoolean() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return when.getAsBoolean() && super.canContinueToUse();
            }
        };
    }

    @Override
    public boolean isWithinMeleeAttackRange(LivingEntity target) {
        return distanceToSqr(target) <= REACH_SQR;
    }

    // ---- the clock

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity target = getTarget();
        if (alive(target)) {
            if (!busy() && getHealth() > 10) {
                if (!transforming && !finisherUsed && phase2() && getHealth() < getMaxHealth() * 0.33F) {
                    finisherUsed = true;
                    finisher(target);
                } else if (timer >= (phase2() ? 20 : 40)) {
                    roll(target, distanceTo(target));
                } else {
                    timer++;
                }
            }
            if (!transforming) lookAt(EntityAnchorArgument.Anchor.EYES, target.position());
        }
        if (dashing && tickCount % 2 == 0) {
            around(position(), 2.5, false).forEach(e -> e.hurt(damageSources().mobAttack(this), dashDamage()));
        }
        if (getHealth() > 0) ambient();
    }

    /** One roll of the move table; a move whose range doesn't hold does nothing, and the clock rolls again next tick. */
    protected abstract void roll(LivingEntity target, double distance);

    /** Phase 2's once-a-fight move below a third of its health. */
    protected abstract void finisher(LivingEntity target);

    protected abstract float dashDamage();

    /** Phase sounds, glints and far lightning, every tick the boss lives. */
    protected abstract void ambient();

    /** The phase 1 to 2 cinematic: starts with {@link #begin} on its clip, ends with {@link #transformed}. */
    protected abstract void transform();

    /** The floor ring's damage: a fall for the Super (Feather Falling helps), a plain hit for the Ultra. */
    protected abstract Supplier<DamageSource> waveDamage();

    // ---- moves

    /** Starts a move: its clip, its lock, and a fresh step count that cancels whatever was left of the last one. */
    protected void begin(String clip, int lock) {
        move++;
        timer = 0;
        dashing = beam = false;
        setNoGravity(false);
        visible();
        if (clip != null) play(clip);
        busyFor(lock);
    }

    /** A step of the current move {@code t} ticks in; skipped if the boss died or began another move meanwhile. */
    protected void step(int t, Runnable work) {
        int mine = move;
        after(t, () -> {
            if (move == mine) work.run();
        });
    }

    /** The floor one block ahead of the boss's eyes, at {@code y}. */
    protected Vec3 ahead(double y) {
        Vec3 hit = aimPoint(1);
        return new Vec3(Math.floor(hit.x), y, Math.floor(hit.z));
    }

    protected void blow(Vec3 at, Blow b) {
        PortEffects.shakePlayers(this, new AABB(at, at).inflate(24), PortEffects.TREMBLING, b.tremble());
        level().playSound(null, at.x, at.y, at.z, PortSounds.get("massive_thud"), SoundSource.HOSTILE, 3F, b.thudPitch());
        Shockwave.ring(server(), BlockPos.containing(at.x, at.y - 1, at.z), b.radius(), b.ticksPerRadius(), b.damage(),
                waveDamage(), e -> e.getClass() == getClass());
    }

    /** Whether there is floor within two blocks under the boss (a slam from the air only lands on something). */
    protected boolean grounded() {
        BlockPos feet = blockPosition();
        return !level().getBlockState(feet.below()).isAir() || !level().getBlockState(feet.below(2)).isAir();
    }

    /**
     * Upstream's TeleportMath: a free corner 1.5 blocks from the target on solid floor, then a blink of invisibility.
     * Upstream re-rolled the four corners 250 times and went to the last one anyway; with none free, this stays put
     * rather than teleport into a wall.
     */
    protected void teleportNear(LivingEntity target) {
        int first = random.nextInt(4);
        for (int i = 0; i < 4; i++) {
            int corner = (first + i) % 4;
            Vec3 spot = new Vec3(target.getX() + ((corner & 1) == 0 ? 1.5 : -1.5), target.getY(),
                    target.getZ() + ((corner & 2) == 0 ? 1.5 : -1.5));
            if (standable(BlockPos.containing(spot))) {
                teleportTo(spot.x, spot.y, spot.z);
                invisible(6);
                return;
            }
        }
    }

    private boolean standable(BlockPos feet) {
        BlockState floor = level().getBlockState(feet.below());
        BlockState at = level().getBlockState(feet);
        return floor.isSolidRender(level(), feet.below()) && at.getCollisionShape(level(), feet).isEmpty()
                && !at.is(StygianBlood.BLOCK.get());
    }

    protected void invisible(int ticks) {
        addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, ticks, 0, true, false));
    }

    protected void visible() {
        removeEffect(MobEffects.INVISIBILITY);
    }

    /** Launches every living thing in the box straight up, keeping its sideways speed. */
    protected static void launch(LivingEntity e, double up) {
        Vec3 v = e.getDeltaMovement();
        e.setDeltaMovement(v.x, up, v.z);
        e.hurtMarked = true;
    }

    protected void halt() {
        setDeltaMovement(Vec3.ZERO);
        hurtMarked = true;
    }

    protected void fling(Vec3 velocity) {
        setDeltaMovement(velocity);
        hurtMarked = true;
    }

    protected void neutral(SoundEvent sound, float volume, float pitch) {
        level().playSound(null, getX(), getY(), getZ(), sound, SoundSource.NEUTRAL, volume, pitch);
    }

    protected void spray(ParticleOptions type, Vec3 at, int count, double dx, double dy, double dz, double speed) {
        server().sendParticles(type, at.x, at.y, at.z, count, dx, dy, dz, speed);
    }

    protected void glints(PortParticles.Kind kind) {
        spray(kind.type(), position().add(0, 4, 0), 2, 1, 0.3, 1, 0.075 + random.nextDouble() * 0.075);
    }

    /** A harmless bolt somewhere in the arena (visual-only: it never sets fire or calls {@code thunderHit}). */
    protected void farLightning(double dy) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level());
        if (bolt == null) return;
        bolt.setVisualOnly(true);
        bolt.moveTo(getX() + (random.nextDouble() * 2 - 1) * ARENA, getY() + dy, getZ() + (random.nextDouble() * 2 - 1) * ARENA);
        level().addFreshEntity(bolt);
    }

    /** {@code min..max} far bolts at random moments within {@code from..to} ticks (the phase-change storms). */
    protected void storm(int min, int max, int from, int to) {
        int n = min + random.nextInt(max - min + 1);
        for (int i = 0; i < n; i++) after(from + random.nextInt(to - from + 1), () -> farLightning(0));
    }

    /** Shakes every player within {@code radius} blocks of the boss. */
    protected void shake(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect, double radius, int ticks) {
        PortEffects.shakePlayers(this, new AABB(position(), position()).inflate(radius), effect, ticks);
    }

    // ---- phase change and death

    @Override
    public void die(DamageSource source) {
        if (!phase2() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            setHealth(1);
            if (!transforming) {
                transforming = true;
                dashing = beam = false;
                setNoGravity(false);
                transform();
            }
            return;
        }
        dashing = false;
        setNoGravity(false);
        neutral(PortSounds.get("super_sniffer_death"), 5F, 1F);
        super.die(source);
    }

    /** Ends the cinematic: the boss can be hurt and act again. */
    protected void transformed() {
        transforming = false;
    }

    @Override
    protected boolean immuneTo(DamageSource source) {
        return super.immuneTo(source) || source.is(DamageTypes.IN_FIRE) || source.is(DamageTypes.LIGHTNING_BOLT)
                || (transforming && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY));
    }

    /** After the death clip: a puff, and the sniffer it was stands there again. */
    @Override
    protected void deathDone(Vec3 at) {
        spray(ParticleTypes.POOF, at, 100, 1, 1, 1, 0.2);
        level().playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.HOSTILE, 2F, 1F);
        EntityType.SNIFFER.spawn(server(), BlockPos.containing(at), MobSpawnType.MOB_SUMMONED);
    }

    /** The despawn when a player dies near it: the warp and a puff, upstream's. */
    @Override
    protected void vanish(Vec3 at) {
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.POOF, at.x, at.y, at.z, 100, 1, 1, 1, 0.2);
            sl.playSound(null, at.x, at.y, at.z, PortSounds.get("super_sniffer_warp"), SoundSource.NEUTRAL, 6F, 1F);
        }
    }

    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity victim) {
        neutral(PortSounds.get("super_sniffer_kill"), 6F, 1F);
        return super.killedEntity(level, victim);
    }

    // ---- save, sounds

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Datatimer", timer);
        tag.putBoolean("Dataphase_two", phase2());
        tag.putBoolean("DataFinisher", finisherUsed);
    }

    /** A move in flight is not saved, so its lifts and charges are undone on load. */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        timer = tag.getInt("Datatimer");
        setPhase2(tag.getBoolean("Dataphase_two"));
        finisherUsed = tag.getBoolean("DataFinisher");
        setNoGravity(false);
        setInvulnerable(false);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SNIFFER_IDLE;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SNIFFER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SNIFFER_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.IRON_GOLEM_STEP, 0.15F, 1F);
    }
}
