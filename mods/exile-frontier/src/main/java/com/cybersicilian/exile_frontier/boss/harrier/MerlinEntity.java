package com.cybersicilian.exile_frontier.boss.harrier;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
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
 * A merlin (docs/bosses/15-iron-harrier.md § Adds, #3001): a crow-sized brass ornithopter with flapping tin wings, its
 * own model ({@code geo/entity/merlin.geo.json}). In phase two the Harrier launches them from its bay, {@link #cap}
 * out at most, to harry whoever is climbing: a merlin hovers in front of a climber's face and pecks (8% of an on-band
 * player's health) every {@link #PECK} ticks. A peck never moves anyone, so nobody is knocked off a ladder. One hit
 * downs one. They are also the Eyrie's muster in the Act 9 plot (the realm thread sends the flock).
 */
public class MerlinEntity extends Monster implements GeoEntity {
    static final int PECK = 30;
    static final double PACE = 0.38, FACE = 1.5, BEAK = 2.2;

    private static final RawAnimation FLY = RawAnimation.begin().thenLoop("animation.merlin.fly"),
            ATTACK = RawAnimation.begin().thenPlay("animation.merlin.attack");

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private @Nullable UUID harrier;
    private int pecked;

    public MerlinEntity(EntityType<? extends MerlinEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 1.0).add(Attributes.ATTACK_DAMAGE, 5.5)
                .add(Attributes.FOLLOW_RANGE, 64.0);
    }

    /** How many merlins it keeps in the air: two, three with eight or more fighting. */
    static int cap(int crowd) {
        return crowd >= 8 ? 3 : 2;
    }

    /** A merlin leaves the Harrier's bay. */
    static MerlinEntity launch(ServerLevel level, IronHarrierEntity from) {
        MerlinEntity m = new MerlinEntity(HarrierRegistry.MERLIN.get(), level);
        m.moveTo(from.getX(), from.getY() - 1.0, from.getZ(), from.getYRot(), 0.0F);
        m.harrier = from.getUUID();
        m.setPersistenceRequired();
        level.addFreshEntity(m);
        return m;
    }

    private @Nullable IronHarrierEntity harrier() {
        return harrier != null && level() instanceof ServerLevel level
                && level.getEntity(harrier) instanceof IronHarrierEntity h && h.isAlive() ? h : null;
    }

    /** Whom it harries: whoever is on a ladder, the highest of them; with nobody climbing, whoever stands highest. */
    static @Nullable Player quarry(Iterable<Player> players) {
        Player best = null;
        for (Player p : players) {
            if (best == null || (p.onClimbable() && !best.onClimbable())
                    || (p.onClimbable() == best.onClimbable() && p.getY() > best.getY())) best = p;
        }
        return best;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        IronHarrierEntity h = harrier();
        if (h == null) {
            if (harrier != null) discard(); // its Harrier gone, it winds down
            return;
        }
        Player q = quarry(h.players());
        if (q == null) {
            steer(h.position().add(0.0, -3.0, 0.0));
            return;
        }
        Vec3 face = q.getEyePosition().add(q.getLookAngle().multiply(1.0, 0.0, 1.0).scale(FACE));
        steer(face);
        getLookControl().setLookAt(q);
        if (pecked > 0) pecked--;
        if (pecked == 0 && distanceToSqr(q.getEyePosition()) <= BEAK * BEAK) {
            pecked = PECK;
            triggerAnim("peck", "attack");
            q.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE)); // a peck: no shove
        }
    }

    private void steer(Vec3 to) {
        Vec3 d = to.subtract(position());
        double len = d.length();
        Vec3 step = len < 0.05 ? Vec3.ZERO : d.scale(Math.min(PACE, len) / len);
        move(MoverType.SELF, step);
        setDeltaMovement(Vec3.ZERO);
        if (step.horizontalDistanceSqr() > 1.0E-4) {
            float yaw = (float) (Math.atan2(step.z, step.x) * 180.0 / Math.PI) - 90.0F;
            setYRot(yaw);
            setYBodyRot(yaw);
        }
    }

    /** One hit downs one. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        return super.hurt(source, source.getEntity() != null ? Math.max(amount, getMaxHealth()) : amount);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (harrier != null) tag.putUUID("Harrier", harrier);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        harrier = tag.hasUUID("Harrier") ? tag.getUUID("Harrier") : null;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 2, state -> state.setAndContinue(FLY)));
        controllers.add(new AnimationController<>(this, "peck", 0, state -> PlayState.STOP).triggerableAnim("attack", ATTACK));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
