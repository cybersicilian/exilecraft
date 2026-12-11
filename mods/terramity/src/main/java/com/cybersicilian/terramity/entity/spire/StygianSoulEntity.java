package com.cybersicilian.terramity.entity.spire;

import com.cybersicilian.terramity.entity.MobAnims;
import com.cybersicilian.terramity.registry.PortDamage;
import com.cybersicilian.terramity.registry.PortParticles;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A stygian soul (specs/trial-spire.md §3.3), clapped out by the Trial Guardian: it drifts at the nearest player,
 * slowing as it nears, and bursts on touch for 36 and a hex, or by itself after 150 ticks. Four health; an arrow
 * ends it. Upstream let it chase any mob; here it hunts players only.
 */
public class StygianSoulEntity extends Monster implements GeoEntity {
    static final MobAnims ANIMS = new MobAnims("idle", "idle", null, null, 4);
    static final int LIFE = 150;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public StygianSoulEntity(EntityType<? extends StygianSoulEntity> type, Level level) {
        super(type, level);
        this.xpReward = 0;
        setNoGravity(true);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.MAX_HEALTH, 4)
                .add(Attributes.FOLLOW_RANGE, 50).add(Attributes.FLYING_SPEED, 0.2);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (tickCount >= LIFE) {
            burst(level);
            return;
        }
        Player prey = level.getNearestPlayer(this, 32);
        if (prey == null || prey.isCreative() || prey.isSpectator()) return;
        setDeltaMovement(prey.position().add(0, prey.getBbHeight() / 2, 0).subtract(position()).scale(0.05));
        getLookControl().setLookAt(prey);
        setTarget(prey);
    }

    @Override
    public void playerTouch(Player player) {
        if (!(level() instanceof ServerLevel level) || player.isCreative() || player.isSpectator()) return;
        player.hurt(PortDamage.of(level, PortDamage.BLOOD_BOILING, this), 36F);
        Hexed.hex(player, 20);
        burst(level);
    }

    private void burst(ServerLevel level) {
        level.sendParticles(PortParticles.Kind.stygian_particle.type(), getX(), getY(0.5), getZ(), 30, 0.2, 0.2, 0.2, 0.1);
        discard();
    }

    @Override
    protected void tickDeath() {
        if (level() instanceof ServerLevel level && !isRemoved()) {
            level.sendParticles(PortParticles.Kind.stygian_particle.type(), getX(), getY() + 0.66, getZ(), 25, 0.2, 0.2, 0.2, 0.1);
            remove(RemovalReason.KILLED);
        }
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SOUL_ESCAPE.value();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SOUL_ESCAPE.value();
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
