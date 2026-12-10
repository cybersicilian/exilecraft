package com.cybersicilian.exile_frontier.boss.hollowstar;

import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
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
 * A star knocked loose from the Hollow Star's hoard (docs/bosses/20-hollow-star.md, "The hoard", #3102): it pops out
 * toward the Landing, hangs with a {@code star_free} chime, then drifts back into the Star unless someone touches it.
 * Its carrier is <b>laden</b> (the Draw on them doubled, the star circling their head); holding sneak for
 * {@link #THROW_HOLD} ticks throws it 10 blocks where they look, and anyone it passes within 1.5 blocks of catches it.
 * A knockdown drops it. Carried into a Homeward Ring, it rises into the sky and the hoard is one smaller for good.
 *
 * <p>Never saved: the Star counts its loose stars and sends them out again when it is loaded ({@link HollowHoard}).
 */
public class HoardStarEntity extends Entity implements GeoEntity {
    enum State { POP, HANG, DRIFT, CARRIED, THROWN, RISING }

    static final double TOUCH = 1.2, CATCH = 1.5, THROW_SPEED = 0.5;
    static final int POP_TICKS = 10, THROW_TICKS = 20, RISE_TICKS = 40, THROW_HOLD = 10, DROP_HANG = 40, OWN_CATCH = 10;

    private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(HoardStarEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> LAST = SynchedEntityData.defineId(HoardStarEntity.class, EntityDataSerializers.BOOLEAN);
    private static final RawAnimation SPIN = RawAnimation.begin().thenLoop("animation.hoard_star.star_spin");
    private static final RawAnimation FREE = RawAnimation.begin().thenPlay("animation.hoard_star.star_free");

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private @Nullable HollowStarEntity star;
    private @Nullable UUID carrier, thrower;
    /** Where it came from: plate f*4+k (0-15), emblem 16+f, the heart 20, the Last Star 21. */
    int source;
    private Vec3 from = Vec3.ZERO, to = Vec3.ZERO, velocity = Vec3.ZERO;
    private int timer, hang, sneakHeld, ownCatch;

    public HoardStarEntity(EntityType<? extends HoardStarEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** A star out of {@code star}'s hoard, popping from {@code from} to hang at {@code to} for {@code hang} ticks. */
    static HoardStarEntity pop(HollowStarEntity star, int source, Vec3 from, Vec3 to, int hang, boolean last) {
        HoardStarEntity s = new HoardStarEntity(com.cybersicilian.exile_frontier.registry.FrontierRegistries.HOARD_STAR.get(),
                star.level());
        s.star = star;
        s.source = source;
        s.from = from;
        s.to = to;
        s.hang = hang;
        s.setPos(from);
        s.entityData.set(LAST, last);
        s.state(State.POP);
        star.level().addFreshEntity(s);
        return s;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(STATE, (byte) State.POP.ordinal());
        builder.define(LAST, false);
    }

    State state() {
        return State.values()[entityData.get(STATE)];
    }

    private void state(State s) {
        entityData.set(STATE, (byte) s.ordinal());
        timer = 0;
        if (s == State.HANG) triggerAnim("free", "free");
    }

    /** Client and server: the Last Star, twice the size. */
    public boolean last() {
        return entityData.get(LAST);
    }

    boolean carriedBy(Player p) {
        return state() == State.CARRIED && p.getUUID().equals(carrier);
    }

    @Nullable Player carrier() {
        return carrier == null ? null : level().getPlayerByUUID(carrier);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (star == null || !star.isAlive()) {
            discard();
            return;
        }
        timer++;
        if (ownCatch > 0) ownCatch--;
        switch (state()) {
            case POP -> {
                setPos(from.lerp(to, Math.min(1.0, timer / (double) POP_TICKS)));
                if (timer >= POP_TICKS) {
                    state(State.HANG);
                    BossSound.play(level, position(), HollowStarRig.S_STAR_FREE, 2.0F, last() ? 0.7F : 1.4F);
                }
            }
            case HANG -> {
                if (timer >= hang) state(State.DRIFT);
                touch(level);
            }
            case DRIFT -> {
                double speed = star.phase() >= 2 ? 0.06 : 0.04;
                if (star.hoard().recalling()) speed = 0.3;
                Vec3 at = star.phase() >= 3 ? star.heart() : star.centre();
                Vec3 step = at.subtract(position());
                boolean in = star.phase() >= 3 ? step.length() < 1.5 : star.shellBox().inflate(0.5).contains(position());
                if (step.length() <= speed || in) {
                    star.hoard().takenBack(level, this);
                    discard();
                    return;
                }
                setPos(position().add(step.normalize().scale(speed)));
                touch(level);
            }
            case CARRIED -> carry(level);
            case THROWN -> {
                Vec3 next = position().add(velocity);
                if (timer >= THROW_TICKS || !level.getBlockState(BlockPos.containing(next)).getCollisionShape(level,
                        BlockPos.containing(next)).isEmpty()) {
                    hang = DROP_HANG;
                    state(State.HANG);
                    return;
                }
                setPos(next);
                touch(level);
            }
            case RISING -> {
                setPos(position().add(0.0, 0.4, 0.0));
                level.sendParticles(HollowStarRig.fx(HollowStarRig.P_GLINT), getX(), getY(), getZ(), 3, 0.2, 0.2, 0.2, 0.0);
                if (timer >= RISE_TICKS) discard();
            }
        }
        if (tickCount % 4 == 0 && state() != State.RISING) {
            level.sendParticles(HollowStarRig.fx(HollowStarRig.P_GLINT), getX(), getY(), getZ(), 1, 0.1, 0.1, 0.1, 0.0);
        }
    }

    /** Anyone within reach takes it up (catches it, if thrown): not its thrower for a moment, not someone laden. */
    private void touch(ServerLevel level) {
        double reach = state() == State.THROWN ? CATCH : TOUCH;
        for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(reach),
                p -> p.isAlive() && !p.isSpectator() && !star.hoard().laden(p))) {
            if (ownCatch > 0 && p.getUUID().equals(thrower)) continue;
            carrier = p.getUUID();
            sneakHeld = 0;
            state(State.CARRIED);
            BossSound.play(level, position(), HollowStarRig.S_LATCH, 1.5F, 1.6F);
            return;
        }
    }

    private void carry(ServerLevel level) {
        Player p = carrier();
        if (p == null || !p.isAlive() || p.isSpectator()) {
            drop();
            return;
        }
        double a = tickCount * 0.25;
        setPos(p.getX() + Math.cos(a) * 0.6, p.getEyeY() + 0.5, p.getZ() + Math.sin(a) * 0.6);
        if (last()) p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 15, 1, false, false));
        sneakHeld = p.isShiftKeyDown() ? sneakHeld + 1 : 0;
        if (sneakHeld >= THROW_HOLD) {
            throwFrom(p);
            return;
        }
        if (star.hoard().home(p.position())) {
            state(State.RISING);
            carrier = null;
            star.hoard().delivered(level, this);
        }
    }

    private void throwFrom(Player p) {
        thrower = p.getUUID();
        carrier = null;
        ownCatch = OWN_CATCH;
        velocity = p.getViewVector(1.0F).scale(THROW_SPEED);
        setPos(p.getEyePosition());
        state(State.THROWN);
    }

    /** Its carrier was knocked down (or fell, or left): it hangs where it fell. */
    void drop() {
        carrier = null;
        hang = DROP_HANG;
        state(State.HANG);
    }

    /** Recall and the reseal: back it goes. */
    void recall() {
        if (state() == State.HANG || state() == State.POP || state() == State.THROWN) state(State.DRIFT);
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "spin", 0, state -> state.setAndContinue(SPIN)));
        AnimationController<HoardStarEntity> free = new AnimationController<>(this, "free", 0, state -> PlayState.STOP);
        free.triggerableAnim("free", FREE);
        controllers.add(free);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
