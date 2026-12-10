package com.cybersicilian.exile_wilderness.entity;

import com.cybersicilian.exile.rules.wild.WildVoices;
import com.cybersicilian.exile_core.world.RoomClimates;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The singing insects and the mantis (#1778), jar critters all. A cricket chirps by night at the rate the air sets
 * ({@link WildVoices#cricketInterval}), and in a jar or a cage at any hour ({@link CagedCrickets}), so it reads the
 * temperature. Cicadas sing in the heat of the day, grasshoppers by day. The mantis hunts the other three.
 */
public class WildInsect extends PathfinderMob {
    public enum Kind {
        CRICKET, GRASSHOPPER, CICADA, MANTIS;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        boolean hops() {
            return this == CRICKET || this == GRASSHOPPER;
        }
    }

    public final Kind kind;
    private double celsius;

    public WildInsect(EntityType<? extends WildInsect> type, Level level, Kind kind) {
        super(type, level);
        this.kind = kind;
        if (level.isClientSide) return;
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, 1.4));
        if (kind == Kind.MANTIS) {
            goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2, false));
            targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, WildInsect.class, 40, true, false,
                    e -> e instanceof WildInsect prey && prey.kind != Kind.MANTIS));
        } else {
            goalSelector.addGoal(2, new AvoidEntityGoal<>(this, WildInsect.class, e -> e instanceof WildInsect i && i.kind == Kind.MANTIS,
                    4.0F, 1.1, 1.4, e -> true));
            goalSelector.addGoal(3, new AvoidEntityGoal<>(this, Player.class, 2.5F, 1.1, 1.4, e -> !e.isDiscrete()));
        }
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    public static AttributeSupplier.Builder attributes(Kind kind) {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, kind == Kind.MANTIS ? 2 : 1)
                .add(Attributes.MOVEMENT_SPEED, 0.18).add(Attributes.ATTACK_DAMAGE, 1.0);
    }

    /** In the open, on grass or leaves, in air warm enough for a cricket to chirp, so they go with the cold. */
    public static boolean checkSpawnRules(ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        BlockState below = level.getBlockState(pos.below());
        return (below.is(BlockTags.ANIMALS_SPAWNABLE_ON) || below.is(BlockTags.LEAVES)) && level.canSeeSky(pos)
                && RoomClimates.outdoor(level.getLevel(), pos).tempC() >= WildVoices.CRICKET_COLD;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel level)) return;
        if (kind.hops() && onGround() && !getNavigation().isDone() && random.nextInt(14) == 0) hop();
        if (tickCount % 100 == 1) celsius = RoomClimates.outdoor(level, blockPosition()).tempC();
        if (kind == Kind.CRICKET) {
            int every = WildVoices.cricketInterval(celsius);
            if (every > 0 && (tickCount + getId()) % every == 0 && WildVoices.night(WildChorus.timeOfDay(level, blockPosition()))) {
                playSound(WildSounds.CRICKET.get(), 0.35F, 1.0F);
            }
        }
    }

    private void hop() {
        Vec3 way = getDeltaMovement().multiply(1, 0, 1);
        if (way.lengthSqr() < 1e-5) way = Vec3.directionFromRotation(0, getYRot()).scale(0.1);
        Vec3 push = way.normalize().scale(0.25);
        setDeltaMovement(push.x, 0.32, push.z);
        hasImpulse = true;
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        if (!(level() instanceof ServerLevel level)) return null;
        double t = WildChorus.timeOfDay(level, blockPosition());
        return switch (kind) {
            case CICADA -> WildVoices.cicadas(t, celsius) ? WildSounds.CICADA.get() : null;
            case GRASSHOPPER -> WildVoices.day(t) ? WildSounds.GRASSHOPPER.get() : null;
            default -> null;
        };
    }

    @Override
    protected float getSoundVolume() {
        return 0.4F;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SILVERFISH_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SILVERFISH_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    /** How far a hop is stretched out, for the model: 0 on the ground. */
    public float leap() {
        return onGround() ? 0 : Mth.clamp(0.5F + (float) getDeltaMovement().y * 2, 0, 1);
    }
}
