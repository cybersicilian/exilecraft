package com.cybersicilian.exile_frontier.boss.hollowstar;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.hollowstar.HollowStarRig.Act;
import com.cybersicilian.exile_frontier.boss.hollowstar.HollowStarRig.Force;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Hollow Star, Starving Sun (docs/bosses/20-hollow-star.md): a 24-block cube of Nullium in the Dark Realm with a
 * face for each of the four forces, holding every star it ever drew back. Its verb is the group's: <b>carry the stars
 * home</b>, knocking them loose and running them back to the Homeward Ring against its Draw.
 *
 * <p>Slice 1 (this class): the body, its parts ({@link HollowStarRig#PARTS}: four plates and an emblem on each face,
 * the heart), its synced turn (which face is awake, when the turn began), its three phases by the hoard's share (the
 * Cracking at 24 of 40, the Opening at 12) with their beats, its quarter turns every {@link #TURN_EVERY} ticks, its
 * reveal and omen, its death and flag, and its finisher (Drawn In, {@link HollowStarFinisher}). It never moves. The
 * hoard as stars (loose star entities, carrying, the Homeward Ring), the Draw, the four casts and the Lance, the
 * advance, the Slag Reefs, the petals as blocks, the lid and the sight radius are slice 2: they call {@link #act},
 * {@link #popPlate} and {@link #darken}.
 */
public class HollowStarEntity extends PartedBoss implements GeoEntity {
    public static final String FLAG = "boss/hollow_star";
    /** Hoard shares where its phases begin: the Cracking (24 of 40) and the Opening (12 of 40). */
    static final float CRACKING = 24.0F / 40.0F, OPENING = 12.0F / 40.0F;
    /** Ticks between quarter turns in phase 1 and phase 2. */
    static final int TURN_EVERY = 900, TURN_EVERY_P2 = 600;
    /** Hollow's seal: the arena box's reach from the Star. */
    static final double SEAL = 64.0;

    private static final EntityDataAccessor<Integer> FACING =
            SynchedEntityData.defineId(HollowStarEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TURN_START =
            SynchedEntityData.defineId(HollowStarEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> OPEN =
            SynchedEntityData.defineId(HollowStarEntity.class, EntityDataSerializers.BYTE);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private @Nullable Vec3 anchor;
    /** Ticks to the next quarter turn. */
    private int nextTurn = TURN_EVERY;

    public HollowStarEntity(EntityType<? extends HollowStarEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_20, SEAL);
        setNoGravity(true);
    }

    /** The Act 9 finale's band; the plan's hoard of 40 spills stands as health until slice 2 counts stars. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 4800.0)
                .add(Attributes.ARMOR, 16.0)
                .add(Attributes.FOLLOW_RANGE, 96.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.ATTACK_DAMAGE, 20.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return HollowStarRig.PARTS;
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FACING, 0);
        builder.define(TURN_START, Integer.MIN_VALUE / 2);
        builder.define(OPEN, (byte) 0);
    }

    // ---- its state, read by its model ----

    /** Client and server: quarter turns made so far (the shell's yaw is 90 degrees each). */
    public int facing() {
        return entityData.get(FACING);
    }

    /** Client and server: the game tick the latest turn began. */
    public int turnStart() {
        return entityData.get(TURN_START);
    }

    /** Ticks a turn takes in the current phase. */
    public int turnTicks() {
        return phase() >= 2 ? HollowStarRig.TURN_TICKS_P2 : HollowStarRig.TURN_TICKS_P1;
    }

    /** Client and server: the face toward the Landing. */
    public Force awake() {
        return Force.values()[Math.floorMod(facing(), 4)];
    }

    /** Client and server: 0 closed, 1 opening, 2 open (the petals are blocks and the model hides them). */
    public int open() {
        return entityData.get(OPEN);
    }

    /** Client: whether a plate or emblem is gone. */
    public boolean gone(String zone) {
        return parts().broken(zone);
    }

    // ---- what the fight (slice 2) calls ----

    /** Plays one of its clips everywhere: on every client by its event, and on its hitboxes here. */
    void act(Act act) {
        level().broadcastEntityEvent(this, act.event);
        parts().play(act.clip);
    }

    /** Plate {@code k} of face {@code f} pops out: its star leaves through the hole (slice 2 spawns it). */
    void popPlate(Force f, int k) {
        level().broadcastEntityEvent(this, HollowStarRig.plateEvent(f, k));
        parts().shatter(f.plate(k), true);
    }

    /** Face {@code f}'s emblem has spilled its three stars: it goes dark for the rest of phase 2. */
    void darken(Force f) {
        level().broadcastEntityEvent(this, (byte) (HollowStarRig.DARK_EVENT + f.ordinal()));
        parts().shatter(f.emblem(), true);
    }

    // ---- its fight ----

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void knockback(double strength, double x, double z) {
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel)) return;
        if (anchor == null) anchor = position();
        if (position().distanceToSqr(anchor) > 1.0E-4) setPos(anchor);
        setDeltaMovement(Vec3.ZERO);
        if (revealing()) return;
        phases();
        if (phase() < 3 && --nextTurn <= 0) quarterTurn();
    }

    private void phases() {
        float share = getHealth() / getMaxHealth();
        if (phase() < 2 && share <= CRACKING) setPhase(2);
        else if (phase() < 3 && share <= OPENING) setPhase(3);
    }

    /** The turn: a 40-tick tell (the seams flare), then the shell turns a quarter (the model eases it) and settles. */
    private void quarterTurn() {
        nextTurn = (phase() >= 2 ? TURN_EVERY_P2 : TURN_EVERY) + HollowStarRig.TURN_TELL_TICKS + turnTicks();
        act(Act.TURN_TELL);
        windup(HollowStarRig.TURN_TELL_TICKS, () -> {
            entityData.set(FACING, facing() + 1);
            entityData.set(TURN_START, tickCount);
            act(Act.TURN);
            if (level() instanceof ServerLevel level) BossSound.play(level, position(), HollowStarRig.S_TURN, 4.0F, 0.5F);
            windup(turnTicks(), () -> {});
        });
    }

    /**
     * Phase 2, the Cracking: two heavy half-turns (the facing comes round to where it was) and every seam splits.
     * Phase 3, the Opening: the faces fall open, front first; at its last frame the petals are the floor and the lid
     * goes up. Slice 1 plays both scenes on the body; slice 2 places the petal blocks.
     */
    @Override
    protected void phaseBeat(int from, int to) {
        if (!(level() instanceof ServerLevel level)) return;
        if (to == 2) {
            act(Act.CRACKING);
            windup(HollowStarRig.CRACKING_TICKS, () -> BossImpact.shake(level, position(), 48.0, 0.6F, 20));
            return;
        }
        entityData.set(OPEN, (byte) 1);
        act(Act.OPENING);
        BossSound.play(level, position(), HollowStarRig.S_OPENING, 6.0F, 0.6F);
        windup(HollowStarRig.OPENING_TICKS, () -> {
            entityData.set(OPEN, (byte) 2);
            act(Act.TOP_LIFT);
            BossImpact.shake(level, position(), 64.0, 0.8F, 30);
        });
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (!(level() instanceof ServerLevel level)) return;
        level.sendParticles(HollowStarRig.fx(HollowStarRig.P_SHARD), at.x, at.y, at.z, 30, 1.0, 1.0, 1.0, 0.15);
        level.sendParticles(HollowStarRig.fx(HollowStarRig.P_GLINT), at.x, at.y, at.z, 12, 0.6, 0.6, 0.6, 0.05);
        BossSound.play(level, at, HollowStarRig.S_STAR_FREE, 3.0F, 1.2F);
        if (source != null) act(Act.STAGGER); // broken by a hit (not by the fight's own pops): it rocks back and rings
    }

    /** The reveal: the heart pulses once through the seams and the dust starts to stream in. */
    @Override
    protected void onReveal(int ticks) {
        act(Act.WAKE); // its faces seat home one by one, then the heart's first beat
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(Act.WAKE.event);
        return true;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel server) {
            BossSound.play(server, position(), HollowStarRig.S_DEATH, 6.0F, 1.0F);
            FoundryData.get(server.getServer()).setFlag(FLAG);
            Resonance.bossFell(server.getServer());
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.hollow_star.defeated"), false);
        }
    }

    @Override
    protected int deathTicks() {
        return HollowStarRig.DEATH_TICKS;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (!HollowStarRig.play(this, id)) super.handleEntityEvent(id);
    }

    /** The cube is 24 blocks; its rays reach 6 past each corner. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(10.0, 8.0, 10.0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (anchor != null) {
            tag.putDouble("AnchorX", anchor.x);
            tag.putDouble("AnchorY", anchor.y);
            tag.putDouble("AnchorZ", anchor.z);
        }
        tag.putInt("Facing", facing());
        tag.putByte("Open", (byte) open());
        tag.putInt("NextTurn", nextTurn);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("AnchorX")) anchor = new Vec3(tag.getDouble("AnchorX"), tag.getDouble("AnchorY"), tag.getDouble("AnchorZ"));
        entityData.set(FACING, tag.getInt("Facing"));
        entityData.set(OPEN, tag.getByte("Open"));
        if (tag.contains("NextTurn")) nextTurn = tag.getInt("NextTurn");
        setNoGravity(true);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        HollowStarRig.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
