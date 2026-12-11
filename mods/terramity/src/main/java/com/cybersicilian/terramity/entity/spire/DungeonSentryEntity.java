package com.cybersicilian.terramity.entity.spire;

import com.cybersicilian.terramity.entity.MobAnims;
import com.cybersicilian.terramity.registry.PortSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The dungeon sentry (specs/trial-spire.md §3.2): a fixed turret, dry or drowned, that wakes when it sees a player
 * and fires a soul laser every 15 ticks after a 45-tick warm-up. It never moves, breathes underwater and can't be
 * pushed (it breathes through #minecraft:can_breathe_under_water); it stays put in the spire for good.
 */
public class DungeonSentryEntity extends Monster implements GeoEntity {
    static final MobAnims ANIMS = new MobAnims("idle", "idle", null, null, 4);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int timer;

    public DungeonSentryEntity(EntityType<? extends DungeonSentryEntity> type, Level level) {
        super(type, level);
        this.xpReward = 0;
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MOVEMENT_SPEED, 0).add(Attributes.MAX_HEALTH, 45).add(Attributes.ARMOR, 10)
                .add(Attributes.ATTACK_DAMAGE, 1).add(Attributes.FOLLOW_RANGE, 10).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 10F));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true, false));
        goalSelector.addGoal(3, new RandomLookAroundGoal(this));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(getTarget() instanceof Player target)) {
            timer = 0;
            return;
        }
        timer++;
        getLookControl().setLookAt(target.getX(), target.getY() + 1, target.getZ());
        if (timer == 1) playSound(PortSounds.get("turret_start"), 1F, 1F);
        if (timer > 35 && timer % 15 == 0) {
            playSound(PortSounds.get("laser"), 1F, 1F);
            SoulLaserEntity.fire(this, position().add(0, 1, 0), target.getEyePosition().subtract(getEyePosition()));
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getDirectEntity() instanceof ThrownPotion || source.getDirectEntity() instanceof AreaEffectCloud) return false;
        return super.hurt(source, amount);
    }

    @Override
    protected void tickDeath() {
        if (level() instanceof ServerLevel sl && !isRemoved()) {
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY(), getZ(), 75, 1, 1, 1, 0.1);
            sl.sendParticles(ParticleTypes.SOUL, getX(), getY(), getZ(), 75, 1, 1, 1, 0.1);
            sl.playSound(null, blockPosition(), PortSounds.get("ascendedbottom"), SoundSource.NEUTRAL, 1F, 1F);
            remove(RemovalReason.KILLED);
        }
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return PortSounds.get("ting");
    }

    @Override
    protected SoundEvent getDeathSound() {
        return PortSounds.get("ting");
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        ANIMS.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
