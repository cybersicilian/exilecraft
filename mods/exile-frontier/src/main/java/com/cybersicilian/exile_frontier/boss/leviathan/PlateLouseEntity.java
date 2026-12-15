package com.cybersicilian.exile_frontier.boss.leviathan;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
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
 * A plate louse (docs/bosses/13-sapper-leviathan.md § Adds, #2999): a palm-sized bronze-backed louse that lives under
 * the Leviathan's plates, its own model ({@code geo/entity/plate_louse.geo.json}). Two scuttle out of a seam each time
 * a plate breaks, {@link #CAP} at most. A louse bites (5% of an on-band player's health). One that reaches a bare
 * segment and clings there {@link #CRUST} ticks crusts it over again: the plate is whole, and shrugs blows off as
 * before. One hit kills one.
 */
public class PlateLouseEntity extends Monster implements GeoEntity {
    static final int CAP = 6, CRUST = 200;
    /** How near a bare segment a louse must be to crust it, and how far it will go for one. */
    static final double CLING = 2.5, SEEK = 40.0;

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.plate_louse.idle"),
            WALK = RawAnimation.begin().thenLoop("animation.plate_louse.walk"),
            ATTACK = RawAnimation.begin().thenPlay("animation.plate_louse.attack");

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private @Nullable UUID worm;
    /** The plate it is crusting ({@code -1} for none) and how long it has clung there. */
    private int plate = -1, clung;

    public PlateLouseEntity(EntityType<? extends PlateLouseEntity> type, Level level) {
        super(type, level);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 1.0).add(Attributes.MOVEMENT_SPEED, 0.34)
                .add(Attributes.ATTACK_DAMAGE, 3.4).add(Attributes.FOLLOW_RANGE, 32.0);
    }

    /** A louse scuttles out of the seam at {@code from}, the Leviathan's own. */
    static PlateLouseEntity loose(ServerLevel level, SapperLeviathanEntity worm, Vec3 from) {
        PlateLouseEntity louse = new PlateLouseEntity(LeviathanRegistry.PLATE_LOUSE.get(), level);
        louse.moveTo(from.x, from.y, from.z, worm.getRandom().nextFloat() * 360.0F, 0.0F);
        louse.worm = worm.getUUID();
        louse.setPersistenceRequired();
        level.addFreshEntity(louse);
        return louse;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, false));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    private @Nullable SapperLeviathanEntity worm() {
        return worm != null && level() instanceof ServerLevel level
                && level.getEntity(worm) instanceof SapperLeviathanEntity w && w.isAlive() ? w : null;
    }

    /** The plate it clings to now, or -1 (for the GameTests). */
    int crusting() {
        return plate;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        SapperLeviathanEntity w = worm();
        if (w == null) {
            if (worm != null) discard(); // its worm gone, it dries up
            return;
        }
        if (plate < 0 || !w.parts().broken(LeviathanRig.plate(plate))) {
            plate = w.barePlateNear(position(), SEEK);
            clung = 0;
        }
        if (plate < 0) return; // nothing bare: it bites whoever is near
        Vec3 at = w.plateAt(plate);
        if (position().distanceToSqr(at.x, getY(), at.z) > CLING * CLING) {
            clung = 0;
            if (tickCount % 10 == 0) getNavigation().moveTo(at.x, at.y, at.z, 1.2);
            return;
        }
        getNavigation().stop();
        setTarget(null);
        if (++clung >= CRUST) {
            w.crust(plate);
            plate = -1;
            clung = 0;
        }
    }

    /** One hit kills one. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        return super.hurt(source, source.getEntity() != null ? Math.max(amount, getMaxHealth()) : amount);
    }

    @Override
    public boolean doHurtTarget(net.minecraft.world.entity.Entity target) {
        triggerAnim("bite", "attack");
        return super.doHurtTarget(target);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (worm != null) tag.putUUID("Worm", worm);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        worm = tag.hasUUID("Worm") ? tag.getUUID("Worm") : null;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 3, state -> state.setAndContinue(state.isMoving() ? WALK : IDLE)));
        controllers.add(new AnimationController<>(this, "bite", 0, state -> PlayState.STOP).triggerableAnim("attack", ATTACK));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
