package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Strangler (docs/plans/mob-rosters.md, wave 3; {@code Laqueovitis suspensa}, common, Acts 3-4): a vine that is
 * not one. Its verb is <b>hoist</b>. It hangs from leaves or a ceiling (its pose) and never walks, so its verb runs
 * from {@link #aiStep} and not from a goal (a posed beast's goals do not tick). Every {@link #LOOK} ticks it looks
 * for a player within {@link #GRASP} blocks of the line under it and no more than {@link #REACH} blocks down. It
 * reaches for {@link #TELL} ticks, then takes them: for {@link #HOLD} ticks they are drawn up under it by plain
 * motion, at most {@link #LIFT} blocks off where they stood and {@link #PULL} blocks a tick, and squeezed every
 * {@link #SQUEEZE} ticks. Then it lets go and rests {@link #REST} ticks.
 * <p>Answers: cut the vine ({@link CanopyParts#VINE}), within reach of whoever it holds, and it drops them and can
 * hoist no one; or look up, since it sways with no wind (its idle clip) and can be shot or walked round. Break the
 * block it hangs from and it falls, harmless until it finds another.
 */
public class StranglerEntity extends RingBeast {
    static final int LOOK = 5, TELL = 15, HOLD = 80, SQUEEZE = 20, REST = 100, RETRY = 100, GAP = 4, ROOF = 12;
    static final double GRASP = 1.25, REACH = 5.0, LIFT = 3.0, PULL = 0.35, LOST = 9.0;
    private @Nullable Player held;
    private int wait, grip, rest;
    private double from;
    private boolean roosted;

    public StranglerEntity(EntityType<? extends StranglerEntity> type, Level level) {
        super(type, level, "strangler", "reach", "hoist");
    }

    public static AttributeSupplier.Builder strangler() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 8.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return CanopyParts.STRANGLER;
    }

    /** Whether it holds someone now (server). */
    public boolean holding() {
        return held != null;
    }

    /**
     * The block a Strangler standing at {@code feet} would hang from: the first solid thing overhead, when it is
     * leaves or has a sturdy underside and lies {@link #GAP} to {@link #ROOF} blocks up. Null when there is none.
     */
    static @Nullable BlockPos bough(BlockGetter level, BlockPos feet) {
        BlockPos.MutableBlockPos at = feet.mutable();
        for (int up = 1; up <= ROOF; up++) {
            at.move(Direction.UP);
            BlockState state = level.getBlockState(at);
            if (state.getCollisionShape(level, at).isEmpty()) continue;
            return up >= GAP && (state.is(BlockTags.LEAVES) || state.isFaceSturdy(level, at, Direction.DOWN)) ? at.immutable() : null;
        }
        return null;
    }

    /** Goes up to the bough over it and hangs there. False where there is none. */
    boolean roost() {
        BlockPos bough = bough(level(), blockPosition());
        if (bough == null) return false;
        setPos(bough.getX() + 0.5, bough.getY() - getBbHeight(), bough.getZ() + 0.5);
        setDeltaMovement(Vec3.ZERO);
        setNoGravity(true);
        setPosed(true);
        return true;
    }

    /** Whether what it hangs from is still there. */
    private boolean hangs() {
        BlockPos over = BlockPos.containing(getX(), getY() + getBbHeight() + 0.1, getZ());
        return !level().getBlockState(over).getCollisionShape(level(), over).isEmpty();
    }

    /** Lets go of whoever it holds; they fall the few blocks it lifted them. */
    void release() {
        if (held == null) return;
        held = null;
        rest = REST;
        playSound(SoundEvents.LEASH_KNOT_BREAK, 1.0F, 0.8F);
    }

    /** Takes {@code player} up (the act). Tests call it too. */
    void seize(Player player) {
        held = player;
        grip = HOLD;
        from = player.getY();
        act();
        playSound(SoundEvents.LEASH_KNOT_PLACE, 1.0F, 0.7F);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) return;
        if (!roosted) {
            roosted = true;
            if (!posed()) roost();
        }
        if (!posed()) {
            if (tickCount % RETRY == 0 && !broken(CanopyParts.VINE)) roost();
            return;
        }
        setDeltaMovement(Vec3.ZERO);
        if (tickCount % LOOK == 0 && !hangs()) {
            release();
            setPosed(false);
            setNoGravity(false);
            return;
        }
        if (broken(CanopyParts.VINE)) {
            release();
        } else if (held != null) {
            hold(held);
        } else if (rest > 0) {
            rest--;
        } else if (wait > 0) {
            Player under = --wait == 0 ? under() : null;
            if (under != null) seize(under);
            else if (wait == 0) rest = REST / 4;
        } else if (tickCount % LOOK == 0 && under() != null) {
            wait = TELL;
            tell();
            playSound(SoundEvents.VINE_STEP, 1.5F, 0.6F);
        }
    }

    /** A player it could take: under it, in reach, in plain sight. */
    private @Nullable Player under() {
        for (Player player : playersNear(position().add(0.0, -REACH * 0.5, 0.0), GRASP, REACH * 0.5)) {
            if (player.getY() < getY() && hasLineOfSight(player)) return player;
        }
        return null;
    }

    /** One tick of the hold: draws {@code player} up under it and pins them there. */
    private void hold(Player player) {
        if (!player.isAlive() || player.isRemoved() || player.isSpectator() || --grip <= 0
                || player.distanceToSqr(this) > LOST * LOST) {
            release();
            return;
        }
        double top = Math.min(getY() - player.getBbHeight(), from + LIFT);
        Vec3 pull = new Vec3(getX() - player.getX(), top - player.getY(), getZ() - player.getZ());
        if (pull.length() > PULL) pull = pull.normalize().scale(PULL);
        player.setDeltaMovement(pull);
        player.fallDistance = 0.0F;
        player.hurtMarked = true;
        if (grip % SQUEEZE == 0) strike(player, 0.5F);
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        super.onPartBroken(zone, at, source);
        if (CanopyParts.VINE.equals(zone)) release();
    }

    @Override
    public void remove(RemovalReason reason) {
        held = null;
        super.remove(reason);
    }

    @Override
    public boolean isPushable() {
        return !posed();
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.VINE_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.VINE_BREAK;
    }
}
