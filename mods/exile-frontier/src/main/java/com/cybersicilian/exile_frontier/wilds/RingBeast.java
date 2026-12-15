package com.cybersicilian.exile_frontier.wilds;

import java.util.EnumSet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * What the Tolling Ring and Shards fauna share (docs/plans/mob-rosters.md, wave 2; {@link RingFauna}): a
 * {@link WildBeast} with one synced <b>pose</b> flag, which each form reads its own way (a Barrow Thrall lying
 * fallen, a Cairn Warden asleep, a Flitterfang hanging from the roof, a Reedmare carrying its rider off, a Sump
 * Matron with her belly full), and the wing kit the flying forms use. A posed beast stands still unless its class
 * says otherwise ({@link #stillWhilePosed}).
 */
public abstract class RingBeast extends WildBeast {
    private static final EntityDataAccessor<Boolean> POSED =
            SynchedEntityData.defineId(RingBeast.class, EntityDataSerializers.BOOLEAN);

    protected RingBeast(EntityType<? extends RingBeast> type, Level level, String family, String tellClip, String actClip) {
        super(type, level, family, tellClip, actClip);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(POSED, false);
    }

    /** Its pose: fallen, asleep, hanging, carrying or full, by form. The renderer reads it too. */
    public boolean posed() {
        return entityData.get(POSED);
    }

    void setPosed(boolean posed) {
        entityData.set(POSED, posed);
    }

    /** Whether the pose pins it where it is. */
    boolean stillWhilePosed() {
        return true;
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || posed() && stillWhilePosed();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Posed", posed());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setPosed(tag.getBoolean("Posed"));
    }

    /** Puts it on the wing: call from the constructor of a form that flies. */
    void takeWing() {
        moveControl = new FlyingMoveControl(this, 20, true);
        setNoGravity(true);
    }

    /** The navigation of a form that flies ({@code createNavigation} runs before the subclass's own fields exist). */
    static PathNavigation wingNavigation(Mob mob, Level level) {
        FlyingPathNavigation nav = new FlyingPathNavigation(mob, level);
        nav.setCanOpenDoors(false);
        nav.setCanFloat(true);
        nav.setCanPassDoors(true);
        return nav;
    }

    /** Flies toward {@code at} at {@code speed} times its flying speed. */
    void flyTo(Vec3 at, double speed) {
        getMoveControl().setWantedPosition(at.x, at.y, at.z, speed);
    }

    /**
     * How the flying forms fight: come down on the target, strike once in reach, then climb {@link #CLIMB} blocks over
     * it for {@link #AWAY} ticks before the next pass. One rigid move each way, as a vanilla phantom's.
     */
    static final class Swoop extends Goal {
        static final int AWAY = 40;
        static final double CLIMB = 6.0, REACH = 1.6;
        private final RingBeast beast;
        private int away;

        Swoop(RingBeast beast) {
            this.beast = beast;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = beast.getTarget();
            return target != null && target.isAlive() && !beast.posed();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity target = beast.getTarget();
            if (target == null) return;
            beast.getLookControl().setLookAt(target);
            if (away > 0) {
                away--;
                beast.flyTo(target.position().add(0.0, CLIMB, 0.0), 1.0);
                return;
            }
            beast.flyTo(target.getEyePosition(), 1.4);
            if (beast.distanceTo(target) <= REACH + target.getBbWidth() * 0.5) {
                beast.act();
                beast.strike(target, 1.0F);
                away = AWAY;
            }
        }
    }
}
