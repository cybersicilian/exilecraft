package com.cybersicilian.exile_frontier.boss.matriarch;

import com.cybersicilian.exile_frontier.boss.BossFx;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * One of the Splinter Matriarch's egg sacs (docs/bosses/03-splinter-matriarch.md § Brood): a glassy sac she drops
 * on a silk line, which falls to the floor and pulses, faster as it nears hatching. Pop it with two hits before
 * {@link #HATCH} ticks are up, or it bursts and her splinterlings run out of it ({@link SplinterlingEntity}). Not a
 * mob: no health bar and no AI, only its hits. Its model and clips ({@code egg_sac}: pulse, hatch) come from her rig;
 * the hatch clip bursts the sac at 0.7 s, so the brood comes out {@link #BURST} ticks into it.
 */
public class EggSac extends Entity implements GeoEntity {
    /** Her own particles (boss_particles/splinter_matriarch.json). */
    private static final BossParticles.Set FX = BossParticles.of("splinter_matriarch");
    /** Ticks from laying to the hatch clip; the brood leaves {@link #BURST} ticks into it, and the sac is gone at 20. */
    static final int HATCH = 100, BURST = 14, GONE = 20;
    /** Hits that pop it. */
    static final int HITS = 2;
    private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(EggSac.class, EntityDataSerializers.INT);
    private static final byte HATCHING = 70;
    private static final RawAnimation PULSE = RawAnimation.begin().thenLoop("animation.egg_sac.pulse");
    private static final RawAnimation HATCH_CLIP = RawAnimation.begin().thenPlayAndHold("animation.egg_sac.hatch");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int hits;
    private int brood = MatriarchStrikes.BROOD;

    public EggSac(EntityType<? extends EggSac> type, Level level) {
        super(type, level);
    }

    /** She lays a sac at {@code at} (her abdomen): it drops to the floor and hatches {@code brood} splinterlings. */
    static void lay(ServerLevel level, SplinterMatriarchEntity her, Vec3 at, int brood) {
        EggSac sac = new EggSac(FrontierRegistries.EGG_SAC.get(), level);
        sac.setPos(at.x, at.y - 0.3, at.z);
        sac.brood = brood;
        level.addFreshEntity(sac);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SLIME_BLOCK_PLACE, SoundSource.HOSTILE, 2.0F, 0.6F);
    }

    /** Splinterlings alive within 32 blocks of {@code at}. */
    static int broodNear(ServerLevel level, Vec3 at) {
        return level.getEntitiesOfClass(SplinterlingEntity.class, new AABB(at, at).inflate(32.0), Entity::isAlive).size();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(AGE, 0);
    }

    /** Ticks since it was laid, on both sides (the client's pulse quickens with it). */
    public int age() {
        return entityData.get(AGE);
    }

    @Override
    public void tick() {
        super.tick();
        // It falls on its silk line and settles on the floor.
        if (!onGround()) setDeltaMovement(getDeltaMovement().add(0.0, -0.04, 0.0));
        move(MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().multiply(0.6, 0.98, 0.6));
        if (onGround()) setDeltaMovement(Vec3.ZERO);
        if (!(level() instanceof ServerLevel level)) return;
        int age = age() + 1;
        entityData.set(AGE, age);
        if (age == HATCH) {
            level.broadcastEntityEvent(this, HATCHING);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.SNIFFER_EGG_CRACK, SoundSource.HOSTILE, 2.0F, 0.8F);
        }
        if (age == HATCH + BURST) hatch(level);
        if (age >= HATCH + GONE) discard();
        if (age < HATCH && age % Math.max(4, 20 - age / 6) == 0) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.HOSTILE, 0.8F,
                    0.5F + age / (float) HATCH * 0.5F);
        }
    }

    /** The sac bursts and its brood runs out, up to her cap of six alive. */
    private void hatch(ServerLevel level) {
        int room = Math.max(0, MatriarchStrikes.BROOD_CAP - broodNear(level, position()));
        Player near = level.getNearestPlayer(this, 32.0);
        for (int i = 0; i < Math.min(brood, room); i++) {
            SplinterlingEntity s = FrontierRegistries.SPLINTERLING.get().create(level);
            if (s == null) continue;
            float yaw = random.nextFloat() * 360.0F;
            s.moveTo(getX() + Mth.sin(yaw) * 0.4, getY() + 0.1, getZ() + Mth.cos(yaw) * 0.4, yaw, 0.0F);
            s.finalizeSpawn(level, level.getCurrentDifficultyAt(blockPosition()), MobSpawnType.MOB_SUMMONED, null);
            if (near != null && !near.isCreative() && !near.isSpectator()) s.setTarget(near);
            level.addFreshEntity(s);
        }
        burst(level, SoundEvents.SLIME_DEATH);
    }

    /** Hit: two hits pop it, and nothing hatches. Her own blows and her brood's don't count. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isInvulnerableTo(source) || isRemoved() || !(level() instanceof ServerLevel level) || age() >= HATCH) return false;
        Entity by = source.getEntity();
        if (by instanceof SplinterMatriarchEntity || by instanceof SplinterlingEntity) return false;
        if (++hits >= HITS) {
            burst(level, SoundEvents.SLIME_DEATH_SMALL);
            discard();
        } else {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.SLIME_HURT_SMALL, SoundSource.HOSTILE, 1.0F, 1.2F);
        }
        return true;
    }

    private void burst(ServerLevel level, net.minecraft.sounds.SoundEvent sound) {
        level.sendParticles(FX.get("silk"),
                getX(), getY() + 0.3, getZ(), 16, 0.2, 0.2, 0.2, 0.1);
        level.sendParticles(FX.get("gel"), getX(), getY() + 0.3, getZ(), 10, 0.2, 0.2, 0.2, 0.05);
        level.playSound(null, getX(), getY(), getZ(), sound, SoundSource.HOSTILE, 1.5F, 0.8F);
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean canBeHitByProjectile() {
        return !isRemoved();
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == HATCHING) triggerAnim("hatch", "hatch");
        else super.handleEntityEvent(id);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "pulse", 2, state -> {
            if (age() >= HATCH) return PlayState.STOP;
            // The pulse quickens from once in 1.5 s to three times as fast as it nears hatching.
            state.getController().setAnimationSpeed(1.0 + 2.0 * Math.min(1.0, age() / (double) HATCH));
            return state.setAndContinue(PULSE);
        }));
        // The swell's drips, the shudder and the tether: boss_drafts/egg_sac.effects.json (#1992).
        controllers.add(BossFx.on(new AnimationController<>(this, "hatch", 0, state -> PlayState.STOP).triggerableAnim("hatch", HATCH_CLIP)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Age", age());
        tag.putInt("Hits", hits);
        tag.putInt("Brood", brood);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(AGE, tag.getInt("Age"));
        hits = tag.getInt("Hits");
        brood = tag.contains("Brood") ? tag.getInt("Brood") : MatriarchStrikes.BROOD;
    }
}
