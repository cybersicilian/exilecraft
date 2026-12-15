package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * The cairn wights (docs/plans/mob-rosters.md, wave 2; genus {@code Tumulicola}), after the mound-dwellers of the
 * northern sagas: a tall dead man with a band on its brow.
 * <ul>
 *   <li><b>Barrow Thrall</b> ({@code T. servus}, common, Acts 2-3): <b>rise again</b>. The blow that should kill
 *   it only fells it (its pose) for {@link #DOWN} ticks, and then it gets up once at half its health. Any blow on
 *   the fallen body finishes it, and so does fire: a Thrall that is burning, or felled by fire, stays down.</li>
 *   <li><b>Cairn Warden</b> ({@code T. custos}, the Shards' rare spawn, Acts 2-4): <b>hoard</b>. It sleeps (its
 *   pose) where it spawned. Break a block within {@link #CAIRN} blocks of it, or strike it, and it wakes and hunts
 *   whoever did it, however far. Set a block back down by the cairn and it goes home to sleep; so it does when it
 *   has lost them for {@link #LOST} ticks. {@link RingFauna} hears the blocks.</li>
 * </ul>
 */
public class WightEntity extends RingBeast {
    static final int DOWN = 80, LOST = 200;
    static final double CAIRN = 6.0;
    private boolean risen;
    private int down, lost;
    private @Nullable BlockPos cairn;

    public WightEntity(EntityType<? extends WightEntity> type, Level level) {
        super(type, level, "wight", type == RingFauna.CAIRN_WARDEN.get() ? "wake" : "fall", "rise");
    }

    public static AttributeSupplier.Builder barrowThrall() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 26.0)
                .add(Attributes.MOVEMENT_SPEED, 0.23)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    public static AttributeSupplier.Builder cairnWarden() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 120.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ATTACK_DAMAGE, 8.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.FOLLOW_RANGE, 64.0);
    }

    public boolean warden() {
        return getType() == RingFauna.CAIRN_WARDEN.get();
    }

    /** GameTests: whether a Thrall has had its second life. */
    boolean risen() {
        return risen;
    }

    @Override
    protected BossParts.Spec partSpec() {
        return warden() ? RingParts.CAIRN_WARDEN : RingParts.BARROW_THRALL;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        if (getType() == RingFauna.CAIRN_WARDEN.get()) return; // the Warden goes for no one it was not woken by
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** The Warden's cairn is where it first stood; it sleeps there from the start. */
    private void settle() {
        cairn = blockPosition();
        setPosed(true);
    }

    /** Whether {@code at} is by this Warden's cairn. */
    boolean guards(BlockPos at) {
        return warden() && cairn != null && cairn.closerThan(at, CAIRN);
    }

    /** Something was taken: it wakes onto {@code taker}. */
    void rouse(@Nullable LivingEntity taker) {
        if (!warden()) return;
        if (posed()) {
            setPosed(false);
            tell();
            playSound(SoundEvents.WARDEN_EMERGE, 1.5F, 1.4F);
        }
        lost = 0;
        if (taker != null) setTarget(taker);
    }

    /** It was put back: the Warden lets them go and walks home. */
    void appease() {
        if (!warden() || posed()) return;
        setTarget(null);
        lost = LOST;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide) return super.hurt(source, amount);
        if (warden()) {
            boolean hit = super.hurt(source, amount);
            if (hit) rouse(source.getEntity() instanceof LivingEntity living ? living : null);
            return hit;
        }
        if (posed()) return super.hurt(source, Math.max(amount, getMaxHealth())); // a blow on the fallen finishes it
        boolean fire = source.is(DamageTypeTags.IS_FIRE) || isOnFire();
        if (!risen && !fire && amount >= getHealth() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            setHealth(1.0F);
            down = DOWN;
            setPosed(true);
            getNavigation().stop();
            tell();
            playSound(SoundEvents.SKELETON_DEATH, 1.0F, 0.6F);
            return true;
        }
        return super.hurt(source, amount);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) return;
        if (warden()) {
            if (cairn == null) settle();
            if (posed()) return;
            LivingEntity target = getTarget();
            if (target != null && target.isAlive()) {
                lost = 0;
                return;
            }
            if (++lost < LOST || cairn == null) return;
            if (cairn.closerToCenterThan(position(), 1.5)) setPosed(true);
            else if (getNavigation().isDone()) getNavigation().moveTo(cairn.getX() + 0.5, cairn.getY(), cairn.getZ() + 0.5, 1.0);
            return;
        }
        if (!posed()) return;
        if (isOnFire()) {
            hurt(damageSources().onFire(), getMaxHealth());
            return;
        }
        if (--down > 0) return;
        risen = true;
        setPosed(false);
        setHealth(getMaxHealth() * 0.5F);
        act();
        puff(ParticleTypes.SOUL, position().add(0.0, 1.0, 0.0), 12, 0.4);
        playSound(SoundEvents.ZOMBIE_VILLAGER_CONVERTED, 1.0F, 0.6F);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Risen", risen);
        tag.putInt("Down", down);
        if (cairn != null) tag.put("Cairn", NbtUtils.writeBlockPos(cairn));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        risen = tag.getBoolean("Risen");
        down = tag.getInt("Down");
        cairn = NbtUtils.readBlockPos(tag, "Cairn").orElse(null);
    }

    /** A sleeping Warden does not despawn from under its cairn. */
    @Override
    public boolean removeWhenFarAway(double distance) {
        return !warden();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return posed() ? null : SoundEvents.HUSK_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SKELETON_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SKELETON_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return warden() ? 0.5F : 0.8F;
    }
}
