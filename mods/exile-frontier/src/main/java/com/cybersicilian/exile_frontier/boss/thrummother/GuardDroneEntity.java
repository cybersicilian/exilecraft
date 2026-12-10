package com.cybersicilian.exile_frontier.boss.thrummother;

import com.cybersicilian.exile_frontier.boss.BossDamage;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A guard drone, the Thrummother's add (docs/bosses/04-thrummother.md § Adds): piped out of a cracked wall cell, it
 * flies at the nearest player and darts. The dart has a fair tell ({@link #WINDUP} ticks: it rears back and its buzz
 * rises), then a straight {@link #DART_LENGTH}-block line for 8%; then it hovers {@link #OPEN} ticks, open to a hit.
 * One or two blows kill it. It dies with her and drops nothing. It never darts in her chamber's smoke (#2580).
 */
public class GuardDroneEntity extends Monster implements GeoEntity {
    static final int WINDUP = 12, DART_TICKS = 8, OPEN = 30;
    static final double CHASE = 0.3, DART_LENGTH = 5.0, HOVER = 1.6, REACH = 5.5;
    private static final byte WIND = 70, DART = 71;
    /** Its own sounds (sounds.json; vanilla stand-ins there, #2652). */
    private static final SoundEvent BUZZ = SoundEvent.createVariableRangeEvent(
            com.cybersicilian.exile_frontier.ExileFrontier.id("entity.guard_drone.buzz"));
    private static final SoundEvent DART_WINDUP = SoundEvent.createVariableRangeEvent(
            com.cybersicilian.exile_frontier.ExileFrontier.id("entity.guard_drone.dart_windup"));
    private static final RawAnimation FLY = RawAnimation.begin().thenLoop("animation.thrummother_drone.idle");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private @Nullable UUID queen;
    private int t = -1, rest;
    private Vec3 dartFrom = Vec3.ZERO, dartDir = Vec3.ZERO;
    private boolean landed;

    public GuardDroneEntity(EntityType<? extends GuardDroneEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        xpReward = 0;
    }

    /** About 8% of an on-band player's health a dart; 10 health, so one or two blows kill it. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 10.0)
                .add(Attributes.ARMOR, 1.0)
                .add(Attributes.FLYING_SPEED, 0.6)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 1.9)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    void serve(ThrummotherEntity mother) {
        queen = mother.getUUID();
    }

    boolean serves(ThrummotherEntity mother) {
        return mother.getUUID().equals(queen);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) return;
        if (queen != null && !(level.getEntity(queen) instanceof ThrummotherEntity q && q.isAlive())) {
            kill(); // she is gone: her guards go with her
            return;
        }
        Player target = level.getNearestPlayer(this, 32.0);
        if (target != null && (target.isCreative() || target.isSpectator())) target = null;
        if (t >= 0) {
            dart(level);
            return;
        }
        if (rest > 0) {
            rest--;
            setDeltaMovement(getDeltaMovement().scale(0.8));
            return;
        }
        if (target == null) {
            setDeltaMovement(getDeltaMovement().scale(0.8));
            return;
        }
        Vec3 want = target.position().add(0.0, HOVER, 0.0).subtract(position());
        lookAt(target, 30.0F, 30.0F);
        if (want.length() <= REACH && hasLineOfSight(target) && !smoked(level, target)) { // smoke stops their darts
            t = 0;
            dartFrom = position();
            Vec3 aim = target.getEyePosition().subtract(position());
            dartDir = aim.lengthSqr() < 1.0E-4 ? Vec3.ZERO : aim.normalize();
            landed = false;
            level.broadcastEntityEvent(this, WIND);
            level.playSound(null, getX(), getY(), getZ(), DART_WINDUP, SoundSource.HOSTILE, 1.0F, 1.6F);
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        Vec3 step = want.normalize().scale(CHASE);
        setDeltaMovement(getDeltaMovement().scale(0.5).add(step.scale(0.5)));
    }

    /** Whether its queen's chamber has smoke round it or its target: no dart into smoke (#2580). */
    private boolean smoked(ServerLevel level, Player target) {
        if (queen == null || !(level.getEntity(queen) instanceof ThrummotherEntity q)) return false;
        return q.chamber().smoke(position()) || q.chamber().smoke(target.position());
    }

    /** The tell (reared back, still), the dart along the line it locked, then it hangs there open. */
    private void dart(ServerLevel level) {
        if (t < WINDUP) {
            setDeltaMovement(dartDir.scale(-0.02));
        } else if (t == WINDUP) {
            level.broadcastEntityEvent(this, DART);
        } else if (t <= WINDUP + DART_TICKS) {
            Vec3 at = dartFrom.add(dartDir.scale(DART_LENGTH * (t - WINDUP) / DART_TICKS));
            setDeltaMovement(at.subtract(position()));
            if (!landed) {
                for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(0.3))) {
                    if (p.isCreative() || p.isSpectator()) continue;
                    p.hurt(BossDamage.blow(this, "thrummother_drone"), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
                    landed = true;
                }
            }
        } else {
            setDeltaMovement(Vec3.ZERO);
            t = -1;
            rest = OPEN;
            return;
        }
        t++;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == WIND) triggerAnim("action", "dart_windup");
        else if (id == DART) triggerAnim("action", "dart");
        else super.handleEntityEvent(id);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return BUZZ;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.BEE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.BEE_DEATH;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        return false; // only its dart hurts
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (queen != null) tag.putUUID("Queen", queen);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        queen = tag.hasUUID("Queen") ? tag.getUUID("Queen") : null;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 0, state -> state.setAndContinue(FLY)));
        controllers.add(new AnimationController<>(this, "action", 0, state -> PlayState.STOP)
                .triggerableAnim("dart_windup", RawAnimation.begin().thenPlay("animation.thrummother_drone.dart_windup"))
                .triggerableAnim("dart", RawAnimation.begin().thenPlay("animation.thrummother_drone.dart")));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
