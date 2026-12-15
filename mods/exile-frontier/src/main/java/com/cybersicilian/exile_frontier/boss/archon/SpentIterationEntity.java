package com.cybersicilian.exile_frontier.boss.archon;

import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A Spent Iteration (docs/bosses/22-archon.md § Adds; #3112): the frost shape of an earlier waker who didn't last,
 * let out of a wall pod when its vent ends. It walks at the nearest player in the Archon's room; at
 * {@link #REACH} blocks it raises both arms for {@link #RAISE} ticks with a creak of ice, then closes them on
 * whoever is still within {@link #HUG_R}: 12% and Rime for {@link #RIME} ticks, and no hold. Step back out of its
 * arms while they rise. Two on-band hits break it (no single hit takes more than half of it); it drops nothing,
 * ignores patterns, passes the Seal Arc, and crumbles with the shell at Iteration One, at his death and when he walks
 * home. Without its Archon it crumbles too.
 *
 * <p>Drawn for now as a stray's frame with its arms out ({@code client/SpentIterationRenderer}); its own hunched
 * model (the plan's sizes) is art to come.
 */
public class SpentIterationEntity extends Monster {
    static final double REACH = 2.0, HUG_R = 2.5, SPEED = 0.20;
    static final int RAISE = 20, RIME = 60, AFTER = 40, ORPHAN = 40;
    static final float HUG = 0.12F, HEALTH = 24.0F, HIT_CAP = HEALTH / 2.0F;

    private static final EntityDataAccessor<Boolean> RAISING =
            SynchedEntityData.defineId(SpentIterationEntity.class, EntityDataSerializers.BOOLEAN);

    private @Nullable UUID owner;
    /** Ticks its arms have been rising, or -1. */
    private int raise = -1;
    private int wait;
    private int orphan;

    public SpentIterationEntity(EntityType<? extends SpentIterationEntity> type, Level level) {
        super(type, level);
        xpReward = 0;
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, HEALTH)
                .add(Attributes.MOVEMENT_SPEED, SPEED)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5)
                .add(Attributes.ATTACK_DAMAGE, 0.0);
    }

    /** One walks out of a pod at {@code at}, turned to the middle of the room. */
    static SpentIterationEntity walkOut(ServerLevel level, ArchonEntity archon, Vec3 at) {
        SpentIterationEntity spent = new SpentIterationEntity(ArchonRegistry.SPENT_ITERATION.get(), level);
        spent.owner = archon.getUUID();
        Vec3 c = archon.centre();
        float yaw = (float) (Math.atan2(c.z - at.z, c.x - at.x) * (180.0 / Math.PI)) - 90.0F;
        spent.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        spent.wait = 20; // it stands in the pod's frost a second before it walks
        level.addFreshEntity(spent);
        level.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y + 1.0, at.z, 30, 0.4, 0.9, 0.4, 0.04);
        BossSound.play(level, at, ArchonRig.S_SPENT_STEP, 1.5F, 0.7F);
        return spent;
    }

    private static List<SpentIterationEntity> of(ServerLevel level, ArchonEntity archon) {
        return level.getEntitiesOfClass(SpentIterationEntity.class,
                archon.getBoundingBox().inflate(ArchonEntity.ROOM * 2.0, 24.0, ArchonEntity.ROOM * 2.0),
                s -> s.isAlive() && archon.getUUID().equals(s.owner));
    }

    /** How many of {@code archon}'s walk his room. */
    static int count(ServerLevel level, ArchonEntity archon) {
        return of(level, archon).size();
    }

    /** All of {@code archon}'s crumble (Iteration One, his death, his walk home). */
    static void crumbleAll(ServerLevel level, ArchonEntity archon) {
        for (SpentIterationEntity s : of(level, archon)) s.crumble();
    }

    /** Client and server: its arms are rising for the hug. */
    public boolean raising() {
        return entityData.get(RAISING);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(RAISING, false);
    }

    /** It falls to frost, with nothing left behind. */
    void crumble() {
        if (isRemoved()) return;
        if (level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY() + 1.0, getZ(), 40, 0.3, 0.8, 0.3, 0.06);
            BossSound.play(level, position(), ArchonRig.S_SPENT_CRUMBLE, 1.2F, 1.0F);
        }
        discard();
    }

    private @Nullable ArchonEntity archon(ServerLevel level) {
        return owner != null && level.getEntity(owner) instanceof ArchonEntity a && a.isAlive() ? a : null;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) return;
        ArchonEntity archon = archon(level);
        if (archon == null) {
            if (++orphan > ORPHAN) crumble();
            return;
        }
        orphan = 0;
        if (wait > 0) wait--;
        Player near = null;
        for (Player p : archon.players()) {
            if (near == null || p.distanceToSqr(this) < near.distanceToSqr(this)) near = p;
        }
        if (near == null) {
            stand();
            return;
        }
        getLookControl().setLookAt(near);
        if (raise >= 0) {
            getNavigation().stop();
            if (++raise < RAISE) return;
            stand();
            wait = AFTER;
            BossSound.play(level, position(), ArchonRig.S_SPENT_HUG, 1.5F, 1.0F);
            for (Player p : archon.players()) {
                if (p.distanceToSqr(this) > HUG_R * HUG_R || Math.abs(p.getY() - getY()) > 2.0) continue;
                if (archon.attacks().hit(level, p, ArchonAttacks.Blow.HUG, HUG, true, position(), 0.0)) {
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, RIME, 1, false, true)); // Rime
                }
            }
            return;
        }
        if (wait == 0 && near.distanceToSqr(this) <= REACH * REACH) {
            raise = 0;
            entityData.set(RAISING, true);
            getNavigation().stop();
            BossSound.play(level, position(), ArchonRig.S_SPENT_HUG, 1.5F, 0.6F); // the creak of ice as the arms rise
            return;
        }
        if (wait == 0 && tickCount % 10 == 0) getNavigation().moveTo(near, 1.0);
        if (tickCount % 12 == 0 && getNavigation().isInProgress()) BossSound.play(level, position(), ArchonRig.S_SPENT_STEP, 0.8F, 1.0F);
    }

    private void stand() {
        raise = -1;
        if (raising()) entityData.set(RAISING, false);
    }

    /** No one hit takes more than half of it, so two on-band hits break it; nothing of the Archon's hurts it. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof ArchonEntity || source.getEntity() instanceof SpentIterationEntity) return false;
        return super.hurt(source, Math.min(amount, HIT_CAP));
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY() + 1.0, getZ(), 40, 0.3, 0.8, 0.3, 0.06);
            BossSound.play(level, position(), ArchonRig.S_SPENT_CRUMBLE, 1.2F, 1.0F);
        }
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    public boolean canFreeze() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (owner != null) tag.putUUID("Archon", owner);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        owner = tag.hasUUID("Archon") ? tag.getUUID("Archon") : null;
    }
}
