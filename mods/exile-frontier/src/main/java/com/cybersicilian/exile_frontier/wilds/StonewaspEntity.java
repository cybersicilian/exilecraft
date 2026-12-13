package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A stonewasp (#2487, docs/progression/balance/roster.json): a colonial rock-boring wasp whose hive sleeps in sealed
 * jelly cells in deep stone and is woken by percussion.
 * <ul>
 *   <li><b>Stonewasp Grub</b> ({@code Petrovespa larva}, swarm, Acts 6-7): blind and fast. It does not spawn on its
 *   own: eight pour out of a cell that deep digging has split ({@link WildWakes}).</li>
 *   <li><b>Stonewasp Warder</b> ({@code P. custos}, bruiser, Acts 5-7): its head plate turns every blow from the
 *   front ({@link #turns}); its back is soft, and it turns slowly ({@link #TURN} degrees a tick), so get behind it
 *   or draw it past a partner.</li>
 *   <li><b>Stonewasp Spitter</b> ({@code P. sputator}, skirmisher, Acts 6-8): rears, its abdomen pulsing twice, and
 *   spits jelly that sticks feet to the floor where it lands ({@link SpitterGum}).</li>
 * </ul>
 * The Warder's plate ({@link WildParts#PLATE}) cracks by the blows it turns and can be broken through.
 */
public class StonewaspEntity extends WildBeast {
    /** How far the Warder turns in a tick: a half turn takes it over two seconds. */
    static final float TURN = 4.0F;
    /** Half the arc its plate covers, in degrees either side of where it faces. */
    static final double PLATE_ARC = 75.0;

    /** Set in {@link #registerGoals}, which the Mob constructor calls: no initializer, so it keeps that value. */
    private @Nullable Goal verb;
    private boolean turning;

    public StonewaspEntity(EntityType<? extends StonewaspEntity> type, Level level) {
        super(type, level, "stonewasp",
                type == WildFauna.STONEWASP_WARDER.get() ? "lower" : type == WildFauna.STONEWASP_SPITTER.get() ? "pulse" : "writhe",
                type == WildFauna.STONEWASP_WARDER.get() ? "grind" : type == WildFauna.STONEWASP_SPITTER.get() ? "spit" : "bite");
    }

    /** The Grub: a swarm mob of Acts 6 and 7. */
    public static AttributeSupplier.Builder grub() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.MOVEMENT_SPEED, 0.36)
                .add(Attributes.ATTACK_DAMAGE, 5.5)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    /** The Warder: a bruiser of Acts 5 to 7. */
    public static AttributeSupplier.Builder warder() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 200.0)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.9)
                .add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.ATTACK_DAMAGE, 17.0)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    /** The Spitter: a skirmisher of Acts 6 to 8; its bite is poor, its gum is the danger. */
    public static AttributeSupplier.Builder spitter() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 70.0)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ATTACK_DAMAGE, 9.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    /** The Warder's form: it carries the head plate. */
    public boolean plated() {
        return getType() == WildFauna.STONEWASP_WARDER.get();
    }

    @Nullable Goal verb() {
        return verb;
    }

    @Override
    protected BossParts.Spec partSpec() {
        return plated() ? WildParts.WARDER : getType() == WildFauna.STONEWASP_SPITTER.get() ? WildParts.SPITTER : WildParts.GRUB;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        if (getType() == WildFauna.STONEWASP_SPITTER.get()) {
            verb = new SpitterGum(this);
            goalSelector.addGoal(2, verb);
        }
        goalSelector.addGoal(3, new MeleeAttackGoal(this, getType() == WildFauna.STONEWASP_GRUB.get() ? 1.2 : 1.0, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /**
     * Whether the Warder's plate turns a blow by {@code source}: the plate is whole and the blow comes from within
     * {@link #PLATE_ARC} degrees of where its body faces. A blow with no place it came from (fire, a fall) is not
     * turned.
     */
    boolean turns(DamageSource source) {
        if (!plated() || broken(WildParts.PLATE)) return false;
        Vec3 from = source.getSourcePosition();
        if (from == null) return false;
        Vec3 to = new Vec3(from.x - getX(), 0.0, from.z - getZ());
        if (to.lengthSqr() < 1.0E-4) return false;
        Vec3 facing = Vec3.directionFromRotation(0.0F, yBodyRot);
        return to.normalize().dot(facing) >= Math.cos(Math.toRadians(PLATE_ARC));
    }

    /** A blow from the front lands on the plate, which lets a twentieth through and cracks by the whole of it. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!turning && !level().isClientSide && source.getEntity() != null && turns(source)) {
            turning = true;
            try {
                playSound(SoundEvents.SHIELD_BLOCK, 1.0F, 0.6F);
                tell();
                return parts().hurtAway(WildParts.PLATE, source, amount);
            } finally {
                turning = false;
            }
        }
        return super.hurt(source, amount);
    }

    /** The Warder grinds forward: its bite plays its act. */
    @Override
    public boolean doHurtTarget(Entity victim) {
        boolean hit = super.doHurtTarget(victim);
        if (hit) act();
        return hit;
    }

    /** The Warder comes round slowly; the Spitter's gum keeps its own time. */
    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) return;
        if (plated()) {
            float yaw = Mth.approachDegrees(yRotO, getYRot(), TURN);
            setYRot(yaw);
            yBodyRot = yaw;
            yHeadRot = yaw;
        }
        if (verb instanceof SpitterGum gum) gum.tickGum();
    }

    @Override
    public int getMaxHeadYRot() {
        return plated() ? 10 : super.getMaxHeadYRot();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.BEE_LOOP;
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
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.SPIDER_STEP, 0.15F, plated() ? 0.5F : 1.4F);
    }

    @Override
    public float getVoicePitch() {
        return plated() ? 0.4F : getType() == WildFauna.STONEWASP_GRUB.get() ? 1.8F : 0.9F;
    }
}
