package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/**
 * The Caretaker (Ian, 2026-12-02): the Wake Hall's old steam automaton, one arm gone and its boiler cold, still
 * shuffling from pod to pod. It does nothing else and has four lines to say; as often as not it only creaks. Part of
 * the hall, like the pods: nothing hurts it, leads it off or shoves it about. {@link WakeDevices} seats it.
 */
public class CaretakerEntity extends PathfinderMob {
    /** How many lines it has, {@code exile_frontier.caretaker.line.1} and on. */
    private static final int LINES = 4;
    private static final double SHUFFLE = 0.55;
    /** Ticks it stands at a pod before moving on to another: one to three minutes. */
    private static final int STAND_MIN = 1200, STAND_MAX = 3600;
    /** Ticks before it answers again. */
    private static final int SLOW = 60;
    /** Where its chimney ends, in its own frame (blocks; +x its left, +z forward). */
    private static final Vec3 CHIMNEY = new Vec3(-0.28, 1.98, -0.05);

    /** Client-side, read by the model. */
    public final AnimationState idleAnimation = new AnimationState();
    private int answersAt;
    private int said;

    public CaretakerEntity(EntityType<? extends CaretakerEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setInvulnerable(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 40.0).add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.FOLLOW_RANGE, 32.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    /** Stands it on this spot. */
    static void seat(ServerLevel level, BlockPos at) {
        FrontierRegistries.CARETAKER.get().spawn(level, at, MobSpawnType.STRUCTURE);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new Rounds());
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && level() instanceof ServerLevel level && tickCount >= answersAt) {
            answersAt = tickCount + SLOW;
            getLookControl().setLookAt(player);
            Vec3 top = chimney();
            level.sendParticles(ParticleTypes.WHITE_SMOKE, top.x, top.y, top.z, 4, 0.05, 0.05, 0.05, 0.01);
            playSound(FrontierRegistries.CARETAKER_STEAM.get(), 0.6F, 1.0F);
            if (random.nextBoolean()) {
                Cue.say(this, Component.translatable("exile_frontier.caretaker.line." + (said + 1)),
                        FrontierRegistries.CARETAKER_CREAK.get());
                said = (said + 1) % LINES;
            } else {
                playAmbientSound();
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) {
            return;
        }
        idleAnimation.startIfStopped(tickCount);
        if (random.nextInt(60) == 0) {
            Vec3 top = chimney();
            level().addParticle(ParticleTypes.WHITE_SMOKE, top.x, top.y, top.z, 0.0, 0.03, 0.0);
        }
    }

    private Vec3 chimney() {
        return position().add(CHIMNEY.yRot(-yBodyRot * Mth.DEG_TO_RAD));
    }

    // ---- Part of the hall -------------------------------------------------------------------------------------

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    // ---- Sounds and saving ------------------------------------------------------------------------------------

    @Override
    protected SoundEvent getAmbientSound() {
        return FrontierRegistries.CARETAKER_CREAK.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 500;
    }

    @Override
    protected float getSoundVolume() {
        return 0.5F;
    }

    @Override
    public float getVoicePitch() {
        return 0.55F + random.nextFloat() * 0.15F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.COPPER_STEP, 0.3F, 0.6F);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Said", said);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        said = Math.floorMod(tag.getInt("Said"), LINES);
    }

    /** Its one habit: shuffles to a pod, stands looking at it (or at whoever is near), then goes on to another. */
    private final class Rounds extends Goal {
        private long standUntil;
        private CryoData.Pod pod;

        Rounds() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!(level() instanceof ServerLevel level) || level != level.getServer().overworld()
                    || level.getGameTime() < standUntil) {
                return false;
            }
            standUntil = level.getGameTime() + STAND_MIN + random.nextInt(STAND_MAX - STAND_MIN);
            List<CryoData.Pod> pods = CryoData.get(level.getServer()).pods();
            if (pods.isEmpty()) {
                return false;
            }
            pod = pods.get(random.nextInt(pods.size()));
            // Three out from the door, so a sleeper can step out past it.
            Path path = getNavigation().createPath(pod.at().relative(pod.out(), 3), 1);
            return path != null && path.canReach() && getNavigation().moveTo(path, SHUFFLE);
        }

        @Override
        public boolean canContinueToUse() {
            return level().getGameTime() < standUntil;
        }

        @Override
        public void tick() {
            if (!getNavigation().isDone()) {
                return;
            }
            Player near = level().getNearestPlayer(CaretakerEntity.this, 5.0);
            if (near != null) {
                getLookControl().setLookAt(near);
            } else {
                getLookControl().setLookAt(Vec3.atCenterOf(pod.at()).add(0, 0.6, 0));
            }
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }
    }
}
