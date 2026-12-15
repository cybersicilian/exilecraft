package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

/**
 * The Fire Eater (docs/plans/mob-rosters.md, wave 4; {@code Pyrosaura vorax}, the Nether's rare spawn, Acts 5-7):
 * the court's salamander grown as long as a cart. Its verb is <b>feed</b> ({@link Feed}): hurt, it leaves the fight
 * for the nearest fire, gapes over it and swallows it, and is healed by {@link #MEAL} of its health for each fire
 * it eats. The fire is gone afterwards. On netherrack that burns for ever, among Emberlings that light more, it
 * cannot be worn down. The answers: put the fires out first (strike them out, or throw water) or fight it on
 * ground that holds no fire; or break its jaw ({@link CinderParts#JAW}) and it cannot eat. It eats nothing where
 * mob griefing is off.
 */
public class FireEaterEntity extends RingBeast {
    static final float MEAL = 0.15F;

    public FireEaterEntity(EntityType<? extends FireEaterEntity> type, Level level) {
        super(type, level, "cinder_salamander", "gape", "gulp");
        setPathfindingMalus(PathType.DANGER_FIRE, 0.0F);
        setPathfindingMalus(PathType.DAMAGE_FIRE, 0.0F);
    }

    public static AttributeSupplier.Builder fireEater() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 110.0)
                .add(Attributes.MOVEMENT_SPEED, 0.26)
                .add(Attributes.ATTACK_DAMAGE, 8.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return CinderParts.FIRE_EATER;
    }

    @Override
    public boolean isSensitiveToWater() {
        return true;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(2, new Feed(this));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** Swallows the fire at {@code at}: the block is cleared and it heals. True when there was fire to eat. */
    boolean eat(BlockPos at) {
        Level level = level();
        if (!level.getBlockState(at).is(BlockTags.FIRE) || !EventHooks.canEntityGrief(level, this)) return false;
        act();
        level.removeBlock(at, false);
        heal(getMaxHealth() * MEAL);
        playSound(SoundEvents.GENERIC_EAT, 1.5F, 0.5F);
        playSound(SoundEvents.FIRE_EXTINGUISH, 1.0F, 0.7F);
        puff(ParticleTypes.FLAME, Vec3.atCenterOf(at), 12, 0.3);
        return true;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.BLAZE_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.BLAZE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.BLAZE_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.5F;
    }

    /**
     * <b>Feed.</b> Below full health, with a fire block ({@code #minecraft:fire}) within {@link #SMELL} blocks, it
     * walks to it for up to {@link #WALK} ticks, gapes over it for {@link #GAPE} ticks and eats it. A fire put out
     * in that time is a meal lost. It rests {@link #REST} ticks between meals, and looks again every {@link #LOOK}.
     */
    static final class Feed extends Goal {
        static final int GAPE = 20, REST = 60, LOOK = 20, WALK = 200, SMELL = 10;
        static final double REACH = 2.5;
        private final FireEaterEntity eater;
        private @Nullable BlockPos fire;
        private int wait, walked, rest;

        Feed(FireEaterEntity eater) {
            this.eater = eater;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (rest > 0) {
                rest -= 2; // canUse runs every other tick
                return false;
            }
            Level level = eater.level();
            if (eater.getHealth() >= eater.getMaxHealth() || eater.broken(CinderParts.JAW) || !EventHooks.canEntityGrief(level, eater)) {
                return false;
            }
            fire = BlockPos.findClosestMatch(eater.blockPosition(), SMELL, 4, at -> level.getBlockState(at).is(BlockTags.FIRE))
                    .orElse(null);
            if (fire == null) rest = LOOK;
            return fire != null;
        }

        @Override
        public boolean canContinueToUse() {
            return fire != null && walked < WALK && eater.isAlive() && !eater.broken(CinderParts.JAW)
                    && eater.level().getBlockState(fire).is(BlockTags.FIRE);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            wait = -1;
            walked = 0;
        }

        @Override
        public void tick() {
            BlockPos at = fire;
            if (at == null) return;
            Vec3 mid = Vec3.atCenterOf(at);
            if (wait < 0) {
                walked++;
                if (eater.position().closerThan(mid, REACH)) {
                    wait = GAPE;
                    eater.getNavigation().stop();
                    eater.tell();
                    eater.playSound(SoundEvents.BLAZE_BURN, 1.5F, 0.5F);
                } else if (eater.getNavigation().isDone()) {
                    eater.getNavigation().moveTo(mid.x, at.getY(), mid.z, 1.2);
                }
                return;
            }
            eater.getNavigation().stop();
            eater.face(mid);
            if (--wait <= 0) {
                eater.eat(at);
                fire = null;
            }
        }

        @Override
        public void stop() {
            fire = null;
            rest = REST;
        }
    }
}
