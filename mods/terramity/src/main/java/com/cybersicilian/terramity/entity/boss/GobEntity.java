package com.cybersicilian.terramity.entity.boss;

import com.cybersicilian.terramity.entity.GnomeEntity;
import com.cybersicilian.terramity.entity.MobAnims;
import com.cybersicilian.terramity.entity.PortEntities;
import com.cybersicilian.terramity.entity.SoulshotEntity;
import com.cybersicilian.terramity.registry.PortEffects;
import com.cybersicilian.terramity.registry.PortParticles;
import com.cybersicilian.terramity.registry.PortSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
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
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Gob, King of Gnomes (specs/gnomes.md §3): an optional side boss summoned at the Court of Gnomes' golden statue with
 * a gnome's red hat. Every 50 ticks with a target it picks one of six moves at random: a soulshot volley, a spin, a
 * leap, a summons of royal gnomes, a punch that sends a shockwave rolling out, and a slam that throws a cone of fangs.
 * <p>
 * Kept: every number and timeline. Fixed (specs §10): the fangs are Gob's, so they spare it; at most
 * {@link #ROYAL_CAP} royal gnomes stand near Gob at once; the shockwave honours mobGriefing and leaves block entities be.
 */
public class GobEntity extends PortBoss {
    static final MobAnims ANIMS = new MobAnims("idle", "walk", "attack", "death", 0,
            "projectile", "spin", "jump", "point", "punch", "slam");
    /** Upstream scales a 0.8 × 1.8 body by 2.2: the hitbox (PortEntities) and the model (the renderer) alike. */
    public static final float SCALE = 2.2F;
    /** Royal gnomes near Gob beyond which a summons calls no more (upstream had no cap). */
    static final int ROYAL_CAP = 8;

    private int timer;

    public GobEntity(EntityType<? extends GobEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_12, ANIMS, 95);
        this.moveControl = new SlowTurnMoveControl(this);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.MAX_HEALTH, 450)
                .add(Attributes.ARMOR, 4)
                .add(Attributes.ATTACK_DAMAGE, 19)
                .add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.ATTACK_KNOCKBACK, 2);
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false, false));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true) {
            @Override
            public boolean canUse() {
                return !busy() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !busy() && super.canContinueToUse();
            }
        });
        targetSelector.addGoal(3, new HurtByTargetGoal(this));
        goalSelector.addGoal(4, new FloatGoal(this));
    }

    /** Upstream's fixed 2.8-block reach (7.84 squared), not the hitbox's. */
    @Override
    public boolean isWithinMeleeAttackRange(LivingEntity target) {
        return distanceToSqr(target) <= 7.84;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity target = getTarget();
        if (target == null || busy() || getHealth() <= 10) return;
        if (timer < 50) {
            timer++;
            return;
        }
        timer = 0;
        lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, target.position());
        switch (random.nextInt(6)) {
            case 0 -> projectile();
            case 1 -> spin();
            case 2 -> jump();
            case 3 -> summon();
            case 4 -> punch();
            default -> slam();
        }
    }

    // ---- the six moves; tick offsets are upstream's

    private void projectile() {
        play("projectile");
        timer = -50;
        after(17, () -> {
            sound(SoundEvents.FIRECHARGE_USE, 2F, 0.8F);
            Vec3 hit = Vec3.atLowerCornerOf(BlockPos.containing(aimPoint(3)));
            around(hit, 2, false).forEach(e -> e.hurt(damageSources().mobAttack(this), 32F));
            Vec3 from = new Vec3(getX(), getEyeY() - 0.1, getZ());
            for (int i = 0; i < 5; i++) SoulshotEntity.fire(this, from, getLookAngle(), 1F, 25F, 15);
        });
    }

    private void spin() {
        play("spin");
        busyFor(45);
        for (int at : new int[] {25, 31, 36}) {
            boolean first = at == 25;
            after(at, () -> {
                particles(PortParticles.Kind.shiny_glint.type(), position().add(0, 0.8, 0), 5, 0, 0);
                around(position(), 4.5, false).forEach(e -> e.hurt(damageSources().mobAttack(this), 25F));
                if (first) sound(PortSounds.get("sword_sharpen"), 2F, 1F);
            });
        }
        after(40, () -> {
            timer = 0;
            if (random.nextBoolean()) jump();
        });
    }

    private void jump() {
        play("jump");
        busyFor(35);
        after(16, () -> {
            LivingEntity target = getTarget();
            if (!alive(target)) return;
            level().playSound(null, getX(), getY(), getZ(), PortSounds.get("poof"), SoundSource.NEUTRAL, 2F, 1F);
            setDeltaMovement((target.getX() - getX()) / 6, 1.0, (target.getZ() - getZ()) / 6);
            hurtMarked = true;
            particles(ParticleTypes.SPIT, position().add(0, 0.5, 0), 50, 0.3, 0.05);
        });
        after(40, () -> timer = 30);
    }

    private void summon() {
        play("point");
        busyFor(40);
        double startY = getY();
        after(20, () -> {
            for (SoundEvent s : new SoundEvent[] {SoundEvents.EVOKER_CELEBRATE, SoundEvents.ILLUSIONER_AMBIENT,
                    SoundEvents.VILLAGER_TRADE, SoundEvents.ILLUSIONER_CAST_SPELL}) {
                level().playSound(null, getX(), startY, getZ(), s, SoundSource.NEUTRAL, 2F, 1F);
            }
            int near = level().getEntitiesOfClass(GnomeEntity.class, getBoundingBox().inflate(24),
                    g -> g.kind() == GnomeEntity.Kind.royal).size();
            for (int i = 0; i < 4 && near + i < ROYAL_CAP; i++) {
                Vec3 hit = aimPoint(3.8);
                Vec3 at = new Vec3(Math.floor(hit.x), startY, Math.floor(hit.z));
                particles(PortParticles.Kind.bomb_smoke.type(), at, 8, 0.3, 0.2);
                particles(PortParticles.Kind.bomb_smoke_dark.type(), at, 8, 0.3, 0.2);
                BlockPos pos = BlockPos.containing(at.x + random.nextDouble() - 0.5, startY, at.z + random.nextDouble() - 0.5);
                PortEntities.ROYAL_GNOME.get().spawn(server(), pos, MobSpawnType.MOB_SUMMONED);
            }
        });
        after(40, () -> timer = -10);
    }

    private void punch() {
        play("punch");
        busyFor(35);
        sound(SoundEvents.ILLUSIONER_PREPARE_MIRROR, 2F, 1F);
        setNoGravity(true);
        double startY = getY();
        after(20, () -> {
            Vec3 hit = aimPoint(2);
            slamEffect(new Vec3(Math.floor(hit.x), startY, Math.floor(hit.z)));
        });
        after(40, () -> {
            timer = -20;
            setNoGravity(false);
        });
    }

    /** Trembling for everyone near, a thud, and a ring rolling out eight blocks along the floor. */
    private void slamEffect(Vec3 at) {
        PortEffects.shakePlayers(this, new AABB(at, at).inflate(24), PortEffects.TREMBLING, 40);
        level().playSound(null, at.x, at.y, at.z, PortSounds.get("massive_thud"), SoundSource.HOSTILE, 5F, 0.8F);
        Shockwave.ring(server(), BlockPos.containing(at.x, at.y - 1, at.z), 8, 4, 20F,
                () -> damageSources().fall(), e -> e instanceof GobEntity);
    }

    private void slam() {
        play("slam");
        busyFor(35);
        setNoGravity(true);
        double startY = getY();
        Vec3 start = position();
        after(25, () -> {
            after(4, () -> level().playSound(null, start.x, start.y, start.z, PortSounds.get("massive_thud"),
                    SoundSource.HOSTILE, 2F, 1F));
            fangCone(startY);
            PortEffects.shakePlayers(this, new AABB(start, start).inflate(24), PortEffects.TREMBLING, 40);
        });
        after(40, () -> {
            timer = -20;
            setNoGravity(false);
        });
    }

    /** 25 to 30 pairs of fangs: one just ahead, one scattered further out each time, a cone out to about 22 blocks. */
    private void fangCone(double y) {
        double reach = 4;
        int n = Mth.nextInt(random, 25, 30);
        for (int i = 0; i < n; i++) {
            reach += 0.6;
            Vec3 near = aimPoint(2 + reach * (random.nextDouble() - 0.5) * 0.1);
            fang(Math.floor(near.x), y, Math.floor(near.z));
            Vec3 far = aimPoint(reach);
            fang(Math.floor(far.x) + reach * (random.nextDouble() - 0.5) * 0.6, y,
                    Math.floor(far.z) + reach * (random.nextDouble() - 0.5) * 0.6);
        }
    }

    private void fang(double x, double y, double z) {
        level().addFreshEntity(new EvokerFangs(level(), x, y, z, getYRot() * Mth.DEG_TO_RAD, 0, this));
    }

    // ---- the rest of Gob

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Datatimer", timer);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        timer = tag.getInt("Datatimer");
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.VINDICATOR_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.VINDICATOR_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.IRON_GOLEM_STEP, 0.15F, 1F);
    }

    /** For the summon: the statue's countdown spawns Gob ten blocks up; it falls, fall-immune. */
    public static void summonAt(ServerLevel level, BlockPos statue) {
        BlockPos at = statue.above(10);
        level.sendParticles(ParticleTypes.CLOUD, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 200, 0, 0, 0, 0.2);
        PortEntities.GOB.get().spawn(level, at, MobSpawnType.MOB_SUMMONED);
    }
}
