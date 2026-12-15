package com.cybersicilian.exile_frontier.wardens;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedMob;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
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
 * An Artificer automaton (#3486, docs/progression/balance/roster.json before it was built): a brass and glass warden
 * the old order left standing in its halls, wound for one office. Kingdom Automata, genus {@code Vigilator}.
 * <ul>
 *   <li><b>Winder</b> ({@code Vigilator clavicularius}, swarm, Acts 7-8): knee high, a key turning in its back. It
 *   runs for the nearest cold warden and winds it awake ({@link WinderWind}); its key broken, it runs down.</li>
 *   <li><b>Watchlamp</b> ({@code V. lucernarius}, skirmisher, Acts 7-8): a tall tripod with one glass eye. Its lamp
 *   narrows on one target before it burns ({@link WatchlampFix}); break its line of sight or strike the lamp and the
 *   count starts over.</li>
 *   <li><b>Usher</b> ({@code V. ostiarius}, common, Acts 7-8): two long arms and a bell. It rings, takes hold of
 *   whoever stands in its room and carries them out ({@link UsherEject}); it never strikes.</li>
 *   <li><b>Doorward</b> ({@code V. portarius}, bruiser, Act 8): as broad as the door it keeps. Its plated front turns
 *   every blow ({@link #turns}), it comes round slowly ({@link #TURN} degrees a tick) and it slams whoever stands
 *   before it ({@link DoorwardBar}); the cell on its back, broken or pulled out, turns it cold for good.</li>
 * </ul>
 *
 * <p><b>Cold.</b> Every warden stands {@linkplain #isCold cold} from the moment it is made, and stays so wherever it
 * is, loaded or not (it never despawns): it neither moves nor looks nor picks a target. It wakes by
 * {@link WardenWakes}, and waking takes {@link #WAKE_TICKS} ticks of ticking and shuddering first (the tell), so a
 * woken hall is never a surprise. A warden that has {@linkplain #spent run down} (the Winder's key, the Doorward's
 * cell) is cold for good and nothing winds it again.
 */
public class WardenEntity extends PartedMob implements GeoEntity {
    static final byte TELL = 71, ACT = 72, WAKE = 73;
    /** How long a waking warden ticks and shudders before it acts. */
    public static final int WAKE_TICKS = 40;
    /** How far the Doorward turns in a tick: a half turn takes it three seconds. */
    static final float TURN = 3.0F;
    /** Half the arc the Doorward's plates cover, in degrees either side of where it faces. */
    static final double PLATE_ARC = 80.0;
    private static final EntityDataAccessor<Boolean> COLD = SynchedEntityData.defineId(WardenEntity.class, EntityDataSerializers.BOOLEAN);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final String tellClip, actClip;
    /** Set in {@link #registerGoals}, which the Mob constructor calls: no initializer, so it keeps that value. */
    private @Nullable Goal verb;
    private @Nullable BlockPos post;
    private boolean spent, bracing;
    private int waking, lastWear;

    public WardenEntity(EntityType<? extends WardenEntity> type, Level level) {
        super(type, level);
        boolean winder = type == Wardens.WINDER.get(), lamp = type == Wardens.WATCHLAMP.get(), usher = type == Wardens.USHER.get();
        tellClip = winder ? "tick" : lamp ? "fix" : usher ? "ring" : "grind";
        actClip = winder ? "wind" : lamp ? "burn" : usher ? "carry" : "slam";
    }

    /** The Winder: a swarm mob of Acts 7 and 8; its nip is poor, its key is the danger. */
    public static AttributeSupplier.Builder winderAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 36.0)
                .add(Attributes.MOVEMENT_SPEED, 0.36)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    /** The Watchlamp: a skirmisher of Acts 7 and 8. */
    public static AttributeSupplier.Builder watchlampAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 80.0)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.MOVEMENT_SPEED, 0.26)
                .add(Attributes.ATTACK_DAMAGE, 10.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    /** The Usher: a common mob of Acts 7 and 8. It never strikes. */
    public static AttributeSupplier.Builder usherAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 130.0)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    /** The Doorward: a bruiser of Act 8. */
    public static AttributeSupplier.Builder doorwardAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 260.0)
                .add(Attributes.ARMOR, 12.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.ATTACK_DAMAGE, 22.0)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    public boolean winder() {
        return getType() == Wardens.WINDER.get();
    }

    public boolean watchlamp() {
        return getType() == Wardens.WATCHLAMP.get();
    }

    public boolean usher() {
        return getType() == Wardens.USHER.get();
    }

    public boolean doorward() {
        return getType() == Wardens.DOORWARD.get();
    }

    /** The one zone of this form that takes its verb away: key, lamp, arm or cell. */
    public String part() {
        return winder() ? WardenParts.KEY : watchlamp() ? WardenParts.LAMP : usher() ? WardenParts.ARM : WardenParts.CELL;
    }

    @Nullable Goal verb() {
        return verb;
    }

    @Override
    protected BossParts.Spec partSpec() {
        return winder() ? WardenParts.WINDER : watchlamp() ? WardenParts.WATCHLAMP : usher() ? WardenParts.USHER : WardenParts.DOORWARD;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(COLD, true);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new Still(this, EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP)));
        targetSelector.addGoal(0, new Still(this, EnumSet.of(Goal.Flag.TARGET)));
        if (winder()) {
            verb = new WinderWind(this);
        } else if (watchlamp()) {
            verb = new WatchlampFix(this);
        } else if (usher()) {
            verb = new UsherEject(this);
        } else {
            verb = new DoorwardBar(this);
        }
        goalSelector.addGoal(2, verb);
        if (winder() || watchlamp()) {
            goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true));
        } else {
            goalSelector.addGoal(4, new ToPost(this));
        }
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    // ---- cold, waking, run down ----

    /** Cold: standing where it was left, doing nothing. Synced, so the model holds its cold pose. */
    public boolean isCold() {
        return entityData.get(COLD);
    }

    /** Cold for good: its key or cell is gone, and nothing winds it again. */
    public boolean spent() {
        return spent;
    }

    /** Cold, and able to be woken: what a Winder runs for. */
    public boolean sleeping() {
        return isCold() && !spent && waking == 0;
    }

    /** In the {@link #WAKE_TICKS} ticks between being woken and acting. */
    public boolean rousing() {
        return waking > 0;
    }

    /** Neither moving, looking nor choosing a target: cold, or still waking. */
    boolean still() {
        return isCold() || waking > 0;
    }

    /** Server: begins to wake a sleeping warden. It ticks and shudders for {@link #WAKE_TICKS} ticks, then acts. */
    public void wake() {
        if (level().isClientSide || !sleeping()) return;
        waking = WAKE_TICKS;
        level().broadcastEntityEvent(this, WAKE);
        playSound(SoundEvents.IRON_TRAPDOOR_OPEN, 1.5F, 0.6F);
    }

    /** Server: runs it down for good, where it stands. */
    public void runDown() {
        if (level().isClientSide || spent) return;
        spent = true;
        waking = 0;
        bracing = false;
        entityData.set(COLD, true);
        getNavigation().stop();
        setTarget(null);
        playSound(SoundEvents.IRON_TRAPDOOR_CLOSE, 1.5F, 0.5F);
        puff(ParticleTypes.SMOKE, position().add(0.0, getBbHeight() * 0.6, 0.0), 12, 0.3);
    }

    /** GameTests: awake at once, with no tell. */
    void wakeNow() {
        waking = 0;
        entityData.set(COLD, false);
    }

    /** Where it stands its office: the block it was first seen on. */
    public BlockPos post() {
        if (post == null) post = blockPosition();
        return post;
    }

    /** Whether redstone power reaches the block it stands in or the floor under it. */
    boolean powered() {
        BlockPos at = blockPosition();
        return level().hasNeighborSignal(at) || level().hasNeighborSignal(at.below());
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false; // a cold hall waits for as long as it takes
    }

    @Override
    public boolean canDrownInFluidType(net.neoforged.neoforge.fluids.FluidType type) {
        return false; // a warden breathes under water (LivingEntity.canBreatheUnderwater is final under NeoForge)
    }

    // ---- blows ----

    /**
     * Whether the Doorward's plates turn a blow by {@code source}: the blow comes from within {@link #PLATE_ARC}
     * degrees of where its body faces. A blow with no place it came from (a fall, drowning) is not turned. The plates
     * do not break, and they turn blows whether it is awake or cold.
     */
    boolean turns(DamageSource source) {
        if (!doorward()) return false;
        Vec3 from = source.getSourcePosition();
        return from != null && inFront(from, PLATE_ARC);
    }

    /** Whether {@code at} lies within {@code arc} degrees either side of where its body faces. */
    boolean inFront(Vec3 at, double arc) {
        Vec3 to = new Vec3(at.x - getX(), 0.0, at.z - getZ());
        if (to.lengthSqr() < 1.0E-4) return false;
        Vec3 facing = Vec3.directionFromRotation(0.0F, yBodyRot);
        return to.normalize().dot(facing) >= Math.cos(Math.toRadians(arc));
    }

    /**
     * A blow by something living wakes a sleeping warden, and the Winders of its cluster with it (they run to wind
     * the rest). A blow on the Doorward's front lands on its plates, which let a twentieth through.
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && source.getEntity() instanceof LivingEntity) {
            if (sleeping()) {
                wake();
                WardenWakes.rouse((ServerLevel) level(), position(), WardenWakes.CLUSTER, true);
            }
            if (turns(source)) {
                playSound(SoundEvents.SHIELD_BLOCK, 1.0F, 0.5F);
                amount *= WardenParts.PLATE_LETS;
            }
        }
        return super.hurt(source, amount);
    }

    /** The Winder's key and the Doorward's cell: broken, it runs down. The Usher's arm: broken, it lets go. */
    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (zone.equals(WardenParts.KEY) || zone.equals(WardenParts.CELL)) runDown();
        else if (verb instanceof UsherEject eject) eject.letGo();
    }

    /** A blow of {@code weight} times its attack damage on {@code victim}, as its own melee. True when it landed. */
    boolean strike(LivingEntity victim, float weight) {
        return victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * weight);
    }

    // ---- each tick ----

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) return;
        post();
        if (waking > 0) {
            if (waking % 5 == 0) playSound(SoundEvents.COMPARATOR_CLICK, 1.0F, 0.6F + 0.02F * (WAKE_TICKS - waking));
            if (--waking == 0 && !spent) {
                entityData.set(COLD, false);
                playSound(SoundEvents.IRON_GOLEM_REPAIR, 1.0F, 1.4F);
            }
        } else if (sleeping() && tickCount % 10 == 0 && powered()) {
            WardenWakes.rouse((ServerLevel) level(), position(), WardenWakes.CLUSTER, false);
        }
        // A blow that cracked its part since the last tick: the Watchlamp's count starts over, the Usher lets go.
        int wear = parts().level(part());
        if (wear > lastWear) {
            if (verb instanceof WatchlampFix fix) fix.jolt();
            else if (verb instanceof UsherEject eject) eject.letGo();
        }
        lastWear = wear;
        if (doorward() && !still()) {
            LivingEntity target = getTarget();
            float yaw = bracing ? yRotO
                    : Mth.approachDegrees(yRotO, target == null ? getYRot() : yawTo(target.position()), TURN);
            setYRot(yaw);
            yBodyRot = yaw;
            yHeadRot = yaw;
        }
    }

    /** The Doorward stands braced through its grind: it does not turn until the slam has fallen. */
    void brace(boolean braced) {
        bracing = braced;
    }

    private float yawTo(Vec3 at) {
        double dx = at.x - getX(), dz = at.z - getZ();
        return dx * dx + dz * dz < 1.0E-4 ? getYRot() : (float) (Math.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
    }

    /** Turns body and head to face {@code at}. */
    void face(Vec3 at) {
        getLookControl().setLookAt(at.x, at.y, at.z);
        float yaw = yawTo(at);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    @Override
    public int getMaxHeadYRot() {
        return doorward() ? 10 : super.getMaxHeadYRot();
    }

    /** Plays the tell (server: to everyone watching). */
    void tell() {
        level().broadcastEntityEvent(this, TELL);
    }

    /** Plays the act. */
    void act() {
        level().broadcastEntityEvent(this, ACT);
    }

    /** Whether a zone of its body has broken (its verb is lost). */
    boolean broken(String zone) {
        return parts().broken(zone);
    }

    /** GameTests: its own goals stop, so a test drives its verb alone (its body and its waking still work). */
    void quietForTest() {
        goalSelector.removeAllGoals(goal -> true);
        targetSelector.removeAllGoals(goal -> true);
    }

    /** Living players within {@code reach} of {@code at} on the flat and {@code height} of it up or down. */
    List<Player> playersNear(Vec3 at, double reach, double height) {
        return level().getEntitiesOfClass(Player.class, new AABB(at, at).inflate(reach, height, reach),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative()
                        && Math.hypot(p.getX() - at.x, p.getZ() - at.z) <= reach);
    }

    /** Server: {@code count} particles spread {@code spread} round {@code at}. */
    void puff(ParticleOptions particle, Vec3 at, int count, double spread) {
        if (level() instanceof ServerLevel level) {
            level.sendParticles(particle, at.x, at.y, at.z, count, spread, spread * 0.5, spread, 0.02);
        }
    }

    // ---- saved ----

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Cold", isCold());
        tag.putBoolean("Spent", spent);
        tag.putInt("Waking", waking);
        if (post != null) tag.putLong("Post", post.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Cold")) entityData.set(COLD, tag.getBoolean("Cold"));
        spent = tag.getBoolean("Spent");
        waking = tag.getInt("Waking");
        if (tag.contains("Post")) post = BlockPos.of(tag.getLong("Post"));
        lastWear = parts().level(part());
    }

    // ---- drawn and heard ----

    @Override
    public void handleEntityEvent(byte id) {
        if (id == TELL) triggerAnim("action", "tell");
        else if (id == ACT) triggerAnim("action", "act");
        else if (id == WAKE) triggerAnim("action", "wake");
        else super.handleEntityEvent(id);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        String clip = "animation.vigilator.";
        RawAnimation idle = RawAnimation.begin().thenLoop(clip + "idle"), walk = RawAnimation.begin().thenLoop(clip + "walk"),
                cold = RawAnimation.begin().thenLoop(clip + "cold");
        controllers.add(new AnimationController<>(this, "move", 3,
                state -> state.setAndContinue(isCold() ? cold : state.isMoving() ? walk : idle)));
        controllers.add(new AnimationController<>(this, "action", 0, state -> PlayState.STOP)
                .triggerableAnim("tell", RawAnimation.begin().thenPlay(clip + tellClip))
                .triggerableAnim("act", RawAnimation.begin().thenPlay(clip + actClip))
                .triggerableAnim("wake", RawAnimation.begin().thenPlay(clip + "wake")));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return isCold() ? null : SoundEvents.COMPARATOR_CLICK;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.IRON_GOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.IRON_GOLEM_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.IRON_GOLEM_STEP, doorward() ? 0.6F : 0.2F, winder() ? 1.8F : doorward() ? 0.5F : 1.0F);
    }

    @Override
    public float getVoicePitch() {
        return winder() ? 1.8F : doorward() ? 0.5F : 1.0F;
    }

    /** Holds a cold or waking warden: nothing below it in either selector runs. */
    private static final class Still extends Goal {
        private final WardenEntity warden;

        Still(WardenEntity warden, EnumSet<Flag> flags) {
            this.warden = warden;
            setFlags(flags);
        }

        @Override
        public boolean canUse() {
            return warden.still();
        }

        @Override
        public void start() {
            warden.getNavigation().stop();
            warden.setTarget(null);
        }

        @Override
        public void tick() {
            warden.getNavigation().stop();
        }
    }

    /** The Usher and the Doorward go back to their posts when their verbs have nothing to do. */
    private static final class ToPost extends Goal {
        private final WardenEntity warden;

        ToPost(WardenEntity warden) {
            this.warden = warden;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return off() > 2.0 * 2.0;
        }

        @Override
        public boolean canContinueToUse() {
            return off() > 1.0;
        }

        private double off() {
            return warden.distanceToSqr(Vec3.atBottomCenterOf(warden.post()));
        }

        @Override
        public void tick() {
            if (warden.tickCount % 10 != 0 && warden.getNavigation().isInProgress()) return;
            Vec3 post = Vec3.atBottomCenterOf(warden.post());
            warden.getNavigation().moveTo(post.x, post.y, post.z, 1.0);
        }

        @Override
        public void stop() {
            warden.getNavigation().stop();
        }
    }
}
