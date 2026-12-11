package com.cybersicilian.exile_scp.stalker;

import com.cybersicilian.exile_scp.specimen.Specimen;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

/**
 * EX-006 Stalker (#1058): the thing in the ruins that follows you and is only ever seen at the edge of the light. Its
 * one verb is the stalk. It follows its prey at a distance through the dark and never stays on lit ground (block
 * light {@link StalkerRules#LIT} or more): light falling on it, or being looked at squarely for a second, sends it
 * slipping away to dark ground nearby, or out of the world when there is none. It strikes only prey that stands in the
 * dark with its back turned, one heavy blow, then hangs back. So a torch kept lit around you keeps it off, and a
 * glance over your shoulder buys a moment. Numbers in {@link StalkerRules}.
 */
public class StalkerEntity extends Specimen {
    private int watched;
    private int hangBack;

    public StalkerEntity(EntityType<? extends StalkerEntity> type, Level level) {
        super(type, level);
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, StalkerRules.HEALTH)
                .add(Attributes.MOVEMENT_SPEED, StalkerRules.SPEED)
                .add(Attributes.ATTACK_DAMAGE, StalkerRules.STRIKE)
                .add(Attributes.FOLLOW_RANGE, StalkerRules.SIGHT);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new StalkGoal(this));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    /** Light where it stands, or a long look from its prey, sends it into the dark. */
    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide()) return;
        if (hangBack > 0) hangBack--;
        if (StalkerRules.lit(level().getBrightness(LightLayer.BLOCK, blockPosition()))) {
            slip();
            return;
        }
        LivingEntity prey = getTarget();
        watched = prey != null && watches(prey) ? watched + 1 : 0;
        if (watched >= StalkerRules.WATCHED_TICKS) {
            watched = 0;
            slip();
        }
    }

    /** Whether {@code prey} looks squarely at it and can see it. */
    boolean watches(LivingEntity prey) {
        Vec3 look = prey.getViewVector(1.0F);
        Vec3 to = getEyePosition().subtract(prey.getEyePosition());
        return StalkerRules.watched(look.x, look.y, look.z, to.x, to.y, to.z) && prey.hasLineOfSight(this);
    }

    /** Whether {@code prey} stands on lit ground. */
    boolean preyLit(LivingEntity prey) {
        return StalkerRules.lit(level().getBrightness(LightLayer.BLOCK, prey.blockPosition()));
    }

    /** Slips to dark, solid ground within reach, out of its prey's sight if it can; with none, it is gone. */
    void slip() {
        RandomSource r = getRandom();
        LivingEntity prey = getTarget();
        for (int i = 0; i < StalkerRules.SLIP_TRIES; i++) {
            BlockPos at = blockPosition().offset(r.nextInt(2 * StalkerRules.SLIP_RANGE + 1) - StalkerRules.SLIP_RANGE,
                    r.nextInt(9) - 4, r.nextInt(2 * StalkerRules.SLIP_RANGE + 1) - StalkerRules.SLIP_RANGE);
            if (!level().getBlockState(at.below()).isSolid() || !level().getBlockState(at).isAir()
                    || !level().getBlockState(at.above()).isAir()
                    || StalkerRules.lit(level().getBrightness(LightLayer.BLOCK, at))) continue;
            Vec3 old = position();
            teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            if (prey != null && i < StalkerRules.SLIP_TRIES / 2 && prey.hasLineOfSight(this)) {
                teleportTo(old.x, old.y, old.z);   // seen there too: try elsewhere
                continue;
            }
            getNavigation().stop();
            playSound(SoundEvents.SOUL_ESCAPE.value(), 0.6F, 0.6F);
            return;
        }
        playSound(SoundEvents.SOUL_ESCAPE.value(), 0.6F, 0.4F);
        discard();
    }

    @Override
    public boolean doHurtTarget(net.minecraft.world.entity.Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) hangBack = StalkerRules.AFTER_STRIKE;
        return hit;
    }

    @Override
    protected SoundEvent getAmbientSound() { return null; }   // it is never heard coming

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.WARDEN_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.SOUL_ESCAPE.value(); }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        // no footfalls
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("hang_back", hangBack);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        hangBack = tag.getInt("hang_back");
    }

    /** Natural spawns: low and dark like any monster. */
    public static boolean checkSpawn(EntityType<StalkerEntity> type, ServerLevelAccessor level, MobSpawnType reason,
                                     BlockPos pos, RandomSource random) {
        if (reason == MobSpawnType.SPAWNER || reason == MobSpawnType.SPAWN_EGG || reason == MobSpawnType.COMMAND) return true;
        return pos.getY() < StalkerRules.MAX_SPAWN_Y && Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
    }

    /**
     * The stalk: keep {@link StalkerRules#KEEP_OFF} from prey that stands in light, watches, or was just struck; close
     * and strike prey in the dark with its back turned.
     */
    static final class StalkGoal extends Goal {
        private final StalkerEntity self;

        StalkGoal(StalkerEntity self) {
            this.self = self;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity prey = self.getTarget();
            return prey != null && prey.isAlive();
        }

        @Override
        public void stop() {
            self.getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity prey = self.getTarget();
            if (prey == null) return;
            self.getLookControl().setLookAt(prey, 30.0F, 30.0F);
            double dist = self.distanceTo(prey);
            boolean open = self.hangBack == 0 && !self.preyLit(prey) && !self.watches(prey);
            if (open) {
                if (dist <= 2.0 && self.hasLineOfSight(prey)) {
                    self.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                    self.doHurtTarget(prey);
                } else {
                    self.getNavigation().moveTo(prey, 1.2);
                }
                return;
            }
            if (dist < StalkerRules.KEEP_OFF - 2) {
                Vec3 away = self.position().subtract(prey.position()).normalize().scale(StalkerRules.KEEP_OFF);
                Vec3 to = prey.position().add(away);
                self.getNavigation().moveTo(to.x, to.y, to.z, 1.1);
            } else if (dist > StalkerRules.KEEP_OFF + 4) {
                self.getNavigation().moveTo(prey, 0.9);
            } else {
                self.getNavigation().stop();
            }
        }
    }
}
