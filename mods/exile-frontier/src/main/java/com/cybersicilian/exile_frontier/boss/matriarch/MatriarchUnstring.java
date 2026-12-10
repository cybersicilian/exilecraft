package com.cybersicilian.exile_frontier.boss.matriarch;

import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterMatriarchEntity.Act;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterMatriarchEntity.Mode;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * Unstringing the Splinter Matriarch, the players' verb (docs/bosses/03-splinter-matriarch.md § Snapping): each strand
 * hangs between two {@link StrandPegEntity pegs}, and a peg snapped (or gone: killed, its chunk lost) drops its strand,
 * which lies on the floor under it as a {@link ShardRidgeBlock shardglass ridge}.
 * Snap the strand she rides and she is <b>Dropped</b>: she falls on her back and takes {@link #DROP_COST} of her
 * health, and until she rolls over ({@link #ROLL_AT}) takes half again from every blow. She can't be dropped again for
 * {@link #DROP_LOCK} ticks; a strand cut under her meanwhile, she clings and crawls on to another. Her grip broken on a
 * wall drops her the same way, and so does losing four legs ({@link #gripLost}), on a strand or a wall.
 *
 * <p><b>Hollow: she straddles</b> (§ Resonance modes, #2049). After her first Dropped she rides two strands at once:
 * the one under her and the standing strand nearest her. Snap the one she rides and her other legs catch the second
 * (silk flies, it twangs) and she crawls onto it; snap that one too within {@link #STRADDLE_WINDOW} ticks and she is
 * Dropped as ever. Snapping her second line while she rides opens the same window on the strand under her.
 */
final class MatriarchUnstring {
    private static final BossParticles.Set FX = BossParticles.of("splinter_matriarch");
    /** Dropped: how long she lies, when she rolls back over (no longer bared), and how long until she can drop again. */
    static final int DROPPED_TICKS = 80, ROLL_AT = 63, DROP_LOCK = 300;
    /** What a drop costs her, and what every blow takes from her on her back. */
    static final float DROP_COST = 0.05F, DROPPED_HURT = 1.5F;

    private final SplinterMatriarchEntity her;
    private final MatriarchWeb web;
    private final MatriarchRider rider;
    /** Hollow's straddle: ticks in which a second snap drops her. */
    static final int STRADDLE_WINDOW = 40;
    private int dropLock;
    /** She has been Dropped once this fight (so, in Hollow, she straddles from now on). */
    private boolean droppedOnce;
    /** Her tick count until which a strand snapped under her drops her though she straddles. */
    private int straddleUntil = -1;

    MatriarchUnstring(SplinterMatriarchEntity her, MatriarchWeb web, MatriarchRider rider) {
        this.her = her;
        this.web = web;
        this.rider = rider;
    }

    /** Whether she was dropped too lately to drop again (a strand gone under her, she clings instead). */
    boolean locked() {
        return dropLock > 0;
    }

    void tick(ServerLevel level) {
        if (dropLock > 0) dropLock--;
        if (her.tickCount % 40 == 0) checkPegs(level);
    }

    /** A peg of strand {@code i} snapped: the strand falls, and her with it if she is on it. */
    void strandSnapped(ServerLevel level, int i) {
        boolean second = her.mode() == Mode.RIDE && straddles(level) && i != rider.strand()
                && i == web.nearestOther(her.grip(), rider.strand());
        if (!web.snap(level, i)) return;
        if (second) straddleUntil = her.tickCount + STRADDLE_WINDOW; // her second line cut: the one under her drops her now
        MatriarchRider.dust(level, web.strand(i), FX.get("shard"), 3);
        ShardRidgeBlock.lay(level, web.strand(i), FrontierRegistries.SHARD_RIDGE.get().defaultBlockState()); // it lies as a ridge
        her.finisher().free(); // Spun Up lets go when any strand of hers snaps (docs/bosses/finishers.md)
        boolean onIt = rider.strand() == i;
        if (her.mode() == Mode.CLIMB && onIt) {
            her.climb(level, her.position());
        } else if (her.mode() == Mode.RIDE && onIt) {
            strandGone(level);
        } else if (her.mode() == Mode.RIDE) {
            rider.cut(i); // a strand ahead of her on her crawl: she stops short of it and thinks again
        }
    }

    /**
     * Her strand is gone from under her (or her grip on a wall broke). Within the lock she clings, and crawls by the
     * knot to another strand; otherwise (or with nothing to cling to) she is Dropped.
     */
    void strandGone(ServerLevel level) {
        if (dropLock > 0 && rider.cling()) return;
        if (her.mode() == Mode.RIDE && straddles(level) && her.tickCount > straddleUntil && catchSecond(level)) return;
        fall(level);
    }

    /** Hollow, once she has been Dropped: she rides two strands. */
    private boolean straddles(ServerLevel level) {
        return droppedOnce && Resonance.hollow(level.getServer());
    }

    /** Her other legs catch her second line: she crawls onto it, and a snap of it within the window drops her. */
    private boolean catchSecond(ServerLevel level) {
        int other = web.nearestOther(her.grip(), rider.strand());
        if (other < 0 || !rider.cling(other)) return false;
        straddleUntil = her.tickCount + STRADDLE_WINDOW;
        Vec3 at = web.strand(other).at(web.strand(other).nearest(her.grip()));
        MatriarchRider.dust(level, web.strand(other), FX.get("silk"), 1);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.HOSTILE, 3.0F, 0.6F);
        return true;
    }

    /**
     * Her legs are too few to hold on ({@link MatriarchBody#GRIP_LEGS}): she comes down with nothing to cling by, Dropped
     * as from a snapped strand, or (within the lock) only to the floor.
     */
    void gripLost(ServerLevel level) {
        fall(level);
    }

    private void fall(ServerLevel level) {
        rider.off();
        boolean fair = dropLock <= 0;
        if (fair) her.hurt(her.damageSources().fall(), her.getMaxHealth() * DROP_COST);
        her.enter(fair ? Mode.DROPPED : Mode.FLOOR);
        her.stayDown(SplinterMatriarchEntity.FLOOR_AFTER_DROP);
        dropLock = DROP_LOCK;
        her.onWeb(false);
        her.pose(false, false);
        if (fair) {
            droppedOnce = true;
            her.act(Act.DROPPED);
            level.playSound(null, her.getX(), her.getY(), her.getZ(), SoundEvents.RAVAGER_STUNNED, SoundSource.HOSTILE, 3.0F, 1.3F);
        }
    }

    /** A peg gone without snapping (killed, its chunk lost): its strand is down. */
    private void checkPegs(ServerLevel level) {
        for (int i = 0; i < web.size(); i++) {
            MatriarchWeb.Strand s = web.strand(i);
            if (s.whole && (MatriarchRider.missing(level, s.lowPeg, s.low) || MatriarchRider.missing(level, s.highPeg, s.high))) {
                strandSnapped(level, i);
            }
        }
    }

    void save(CompoundTag tag) {
        tag.putInt("DropLock", dropLock);
        tag.putBoolean("DroppedOnce", droppedOnce);
    }

    void load(CompoundTag tag) {
        dropLock = tag.getInt("DropLock");
        droppedOnce = tag.getBoolean("DroppedOnce");
    }
}
