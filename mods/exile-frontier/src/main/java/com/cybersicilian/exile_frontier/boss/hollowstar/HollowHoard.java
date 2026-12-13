package com.cybersicilian.exile_frontier.boss.hollowstar;

import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.hollowstar.HollowStarRig.Force;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Hollow Star's hoard (docs/bosses/20-hollow-star.md, "The hoard", #3102): the bar is the stars still in the
 * Star, not its health. Damage fills a spill; each spill knocks a star loose (a phase 1 plate, a phase 2 emblem's
 * three, the phase 3 heart's eleven, then the Last Star). A star delivered to the Homeward Ring is gone for good; a star
 * taken back regrows the spill it came from. The Star's health stands for the stars not yet home, so its phases (24
 * and 12 of 40) and its death follow deliveries.
 *
 * <p>A plate or emblem the players' own blows break through gives up what it still held ({@link #brokeByHits}). In
 * Hollow it learns the way home: it keeps the last two deliveries' paths, draws them as ribbons of dark motes, and a
 * carrier within {@link #WAY_REACH} blocks of one is the Lance's first target ({@link #hunted}).
 */
final class HollowHoard {
    static final int STARS = 40, EMBLEM_STARS = 3, HEART_STARS = 11, PLATE_SOURCES = 16, EMBLEM_SOURCE = 16,
            HEART_SOURCE = 20, LAST_SOURCE = 21;
    static final int RECALL_TELL = 40, RECALL_EVERY = 600, RECALL_MIN = 2, LAST_REFORM = 40;
    static final double RING = 5.0, RING_P3 = 4.0, WAY_REACH = 3.0;
    static final int WAYS = 2;

    private final HollowStarEntity star;
    private final List<HoardStarEntity> loose = new ArrayList<>();
    private int delivered, heartOut, takenBack, respawn, recallTell, recallIn = RECALL_EVERY, recalling, lastIn = -1;
    private final int[] emblemOut = new int[4];
    private float spill;
    /** Hollow: the last two deliveries' paths, a point every 10 ticks. */
    private final Deque<List<Vec3>> ways = new ArrayDeque<>();

    HollowHoard(HollowStarEntity star) {
        this.star = star;
    }

    int delivered() {
        return delivered;
    }

    /** Stars still out of the Star and not home. */
    int loose() {
        return loose.size();
    }

    int takenBack() {
        return takenBack;
    }

    boolean recalling() {
        return recalling > 0;
    }

    boolean laden(Player p) {
        return loose.stream().anyMatch(s -> s.carriedBy(p));
    }

    boolean ladenLast(Player p) {
        return loose.stream().anyMatch(s -> s.last() && s.carriedBy(p));
    }

    boolean lastOut() {
        return loose.stream().anyMatch(HoardStarEntity::last) || lastIn >= 0;
    }

    /** The share of its health the bar shows: the stars not yet home. */
    float share() {
        return (STARS - delivered) / (float) STARS;
    }

    /** Whether {@code at} stands in the Homeward Ring of this phase. */
    boolean home(Vec3 at) {
        Vec3 ring = star.ring();
        double r = star.phase() >= 3 ? RING_P3 : RING;
        double dx = at.x - ring.x, dz = at.z - ring.z;
        return dx * dx + dz * dz <= r * r && Math.abs(at.y - ring.y) < 4.0;
    }

    /** {@code amount} of damage landed: whole spills knock stars loose. */
    void absorb(ServerLevel level, float amount) {
        float size = star.getMaxHealth() / STARS;
        spill = Math.min(spill + amount, size * 2.0F); // a bank of at most two: no burst of ten from one crit
        while (spill >= size && popOne(level)) spill -= size;
    }

    /** Knocks one star loose from where this phase keeps them. False when nothing is left to give here. */
    private boolean popOne(ServerLevel level) {
        if (star.phase() == 1) {
            Force awake = star.awake();
            for (int pass = 0; pass < 2; pass++) {
                for (Force f : pass == 0 ? new Force[]{awake} : Force.values()) {
                    int k = mostCracked(f); // the plate the blows have worn most gives first
                    if (k < 0) continue;
                    star.popPlate(f, k);
                    spawn(level, f.ordinal() * HollowStarRig.PLATES + k, false);
                    return true;
                }
            }
            spawn(level, awake.ordinal() * HollowStarRig.PLATES, false); // every plate already off: through a hole
            return true;
        }
        if (star.phase() == 2) {
            Force awake = star.awake();
            Force pick = emblemOut[awake.ordinal()] < EMBLEM_STARS ? awake : null;
            for (Force f : Force.values()) if (pick == null && emblemOut[f.ordinal()] < EMBLEM_STARS) pick = f;
            if (pick == null) return false;
            if (++emblemOut[pick.ordinal()] >= EMBLEM_STARS) star.darken(pick);
            spawn(level, EMBLEM_SOURCE + pick.ordinal(), false);
            return true;
        }
        if (star.open() < 2 || heartOut >= HEART_STARS || lastIn >= 0) return false;
        heartOut++;
        star.act(HollowStarRig.Act.HEART_PULSE);
        star.heartPulse(level);
        spawn(level, HEART_SOURCE, false);
        if (heartOut == HEART_STARS) lastStar(level);
        return true;
    }

    /** Face {@code f}'s plate the blows have cracked most, of those still on; -1 when none is left. */
    private int mostCracked(Force f) {
        int best = -1;
        for (int k = 0; k < HollowStarRig.PLATES; k++) {
            if (star.gone(f.plate(k))) continue;
            if (best < 0 || star.parts().level(f.plate(k)) > star.parts().level(f.plate(best))) best = k;
        }
        return best;
    }

    /**
     * The players' blows broke {@code zone} through before its spills were counted out (a zone takes the whole blow,
     * the spill only what its armour let by): it gives up what it still held, a plate its star and an emblem the rest
     * of its three, and the spill starts again.
     */
    void brokeByHits(ServerLevel level, String zone) {
        for (Force f : Force.values()) {
            for (int k = 0; k < HollowStarRig.PLATES; k++) {
                if (!zone.equals(f.plate(k))) continue;
                spawn(level, f.ordinal() * HollowStarRig.PLATES + k, false);
                spill = 0;
                return;
            }
            if (!zone.equals(f.emblem())) continue;
            for (; emblemOut[f.ordinal()] < EMBLEM_STARS; emblemOut[f.ordinal()]++) spawn(level, EMBLEM_SOURCE + f.ordinal(), false);
            level.broadcastEntityEvent(star, (byte) (HollowStarRig.DARK_EVENT + f.ordinal()));
            spill = 0;
            return;
        }
    }

    /** The heart's eleventh is out: it collapses into the Last Star. */
    private void lastStar(ServerLevel level) {
        star.act(HollowStarRig.Act.LAST_STAR);
        BossSound.play(level, star.centre(), HollowStarRig.S_OPENING, 6.0F, 1.6F);
        lastIn = HollowStarRig.LAST_STAR_TICKS;
    }

    /** For tests: knocks the awake face's first plate off and frees its star. */
    HoardStarEntity freeForTest(ServerLevel level) {
        Force awake = star.awake();
        star.popPlate(awake, 0);
        return spawn(level, awake.ordinal() * HollowStarRig.PLATES, false);
    }

    private HoardStarEntity spawn(ServerLevel level, int source, boolean last) {
        RandomSource r = star.getRandom();
        Vec3 from, to;
        int hang;
        if (star.phase() >= 3) {
            from = star.heart();
            double a = r.nextDouble() * Math.PI * 2.0, d = 6.0 + r.nextDouble() * 4.0;
            to = new Vec3(from.x + Math.cos(a) * d, star.floorY() + 1.5, from.z + Math.sin(a) * d);
            hang = 60;
        } else {
            from = star.awakeFace();
            Vec3 toward = star.toLanding(), side = new Vec3(-toward.z, 0.0, toward.x);
            Vec3 out = from.add(toward.scale(8.0)).add(side.scale(r.nextInt(7) - 3));
            to = new Vec3(out.x, star.floorY() + 1.5, out.z);
            hang = 40;
        }
        if (last) {
            to = new Vec3(from.x, star.floorY() + 1.5, from.z); // it drops onto the centre square under the heart
            hang = 100;
        }
        HoardStarEntity out = HoardStarEntity.pop(star, source, from, to, hang, last);
        loose.add(out);
        return out;
    }

    /** {@code star} rose from the ring: the hoard is one smaller for good. */
    void delivered(ServerLevel level, HoardStarEntity s) {
        loose.remove(s);
        delivered += s.last() ? STARS - delivered : 1; // the Last Star is the hoard's end
        BossSound.play(level, s.position(), HollowStarRig.S_STAR_HOME, 4.0F, 1.0F);
        if (s.path().size() > 1) { // Hollow learns this way home
            ways.addLast(List.copyOf(s.path()));
            while (ways.size() > WAYS) ways.removeFirst();
        }
        star.finisher().free(); // a star carried home breaks its hold on whoever it was drawing in
        star.hoardChanged();
    }

    /** Whether {@code at} is within reach of a way home it remembers. */
    private boolean onWay(Vec3 at) {
        for (List<Vec3> way : ways) {
            for (Vec3 p : way) if (p.distanceToSqr(at) <= (WAY_REACH + 0.5) * (WAY_REACH + 0.5)) return true;
        }
        return false;
    }

    /**
     * Whom the Lance takes: the {@code n} players farthest from {@code from}; in Hollow, a carrier on a way home it
     * remembers comes first.
     */
    List<Player> hunted(ServerLevel level, List<Player> players, Vec3 from, int n) {
        if (ways.isEmpty() || !Resonance.hollow(level.getServer())) return HollowForces.farthest(players, from, n);
        return players.stream().sorted(Comparator.comparing((Player p) -> !(laden(p) && onWay(p.position())))
                .thenComparingDouble(p -> -p.distanceToSqr(from))).limit(n).toList();
    }

    /** Hollow: the ways it remembers, each a ribbon of dark motes, so the group can see them. */
    private void ribbons(ServerLevel level) {
        if (ways.isEmpty() || !Resonance.hollow(level.getServer())) return;
        for (List<Vec3> way : ways) {
            for (Vec3 p : way) level.sendParticles(HollowStarRig.DUST, p.x, p.y + 0.4, p.z, 1, 0.3, 0.1, 0.3, 0.0);
        }
    }

    /** The players carrying a star now. */
    List<Player> carriers() {
        List<Player> out = new ArrayList<>();
        for (HoardStarEntity s : loose) {
            Player p = s.state() == HoardStarEntity.State.CARRIED ? s.carrier() : null;
            if (p != null) out.add(p);
        }
        return out;
    }

    /** A loose star touched the Star: its spill grows back. */
    void takenBack(ServerLevel level, HoardStarEntity s) {
        loose.remove(s);
        takenBack++;
        int src = s.source;
        if (src < PLATE_SOURCES) {
            star.mend(Force.values()[src / HollowStarRig.PLATES].plate(src % HollowStarRig.PLATES));
        } else if (src < HEART_SOURCE) {
            Force f = Force.values()[src - EMBLEM_SOURCE];
            if (emblemOut[f.ordinal()]-- >= EMBLEM_STARS) star.mend(f.emblem()); // a dark emblem relights
        } else if (src == HEART_SOURCE) {
            heartOut = Math.max(0, heartOut - 1);
        } else {
            lastIn = LAST_REFORM; // the Last Star re-forms over the heart
        }
        BossSound.play(level, s.position(), HollowStarRig.S_LATCH, 3.0F, 0.6F);
    }

    /** {@code p} was knocked down: the star they carry hangs where they fell. */
    void dropFrom(Player p) {
        for (HoardStarEntity s : loose) if (s.carriedBy(p)) s.drop();
    }

    /** Every tick: the Recall and the Last Star's forming. */
    void tick(ServerLevel level) {
        loose.removeIf(HoardStarEntity::isRemoved);
        if (star.tickCount % 10 == 0) ribbons(level);
        if (respawn > 0 && star.tickCount > 20) {
            for (; respawn > 0; respawn--) spawn(level, sourceNow(), false);
        }
        if (lastIn >= 0 && --lastIn < 0) spawn(level, LAST_SOURCE, true);
        if (recalling > 0) recalling--;
        if (star.phase() < 2) return;
        if (recallTell > 0) {
            if (--recallTell == 0) {
                recalling = 60;
                for (HoardStarEntity s : loose) s.recall();
            }
            return;
        }
        if (--recallIn <= 0 && free() >= RECALL_MIN && !star.windingUp()) {
            recallIn = RECALL_EVERY;
            recallTell = RECALL_TELL;
            BossSound.play(level, star.centre(), HollowStarRig.S_RECALL, 5.0F, 1.0F);
            for (HoardStarEntity s : loose) {
                level.sendParticles(HollowStarRig.fx(HollowStarRig.P_SPARK), s.getX(), s.getY(), s.getZ(), 8, 0.3, 0.3, 0.3, 0.0);
            }
        }
    }

    private int free() {
        return (int) loose.stream().filter(s -> s.state() != HoardStarEntity.State.CARRIED).count();
    }

    private int sourceNow() {
        return star.phase() >= 3 ? HEART_SOURCE : star.phase() == 2 ? EMBLEM_SOURCE + star.awake().ordinal() : 0;
    }

    /** Its death, or a discard: the loose stars go, and what was counted stays. */
    void dismiss() {
        for (HoardStarEntity s : loose) s.discard();
        loose.clear();
    }

    /** The reseal: every loose star goes back, every spill regrows, nothing delivered stays. */
    void reseal() {
        dismiss();
        ways.clear();
        delivered = heartOut = takenBack = 0;
        java.util.Arrays.fill(emblemOut, 0);
        spill = 0;
        lastIn = -1;
    }

    void save(CompoundTag tag) {
        tag.putInt("Delivered", delivered);
        tag.putInt("HeartOut", heartOut);
        tag.putInt("TakenBack", takenBack);
        tag.putIntArray("EmblemOut", emblemOut);
        tag.putInt("Loose", loose.size());
        tag.putFloat("Spill", spill);
    }

    void load(CompoundTag tag) {
        delivered = tag.getInt("Delivered");
        heartOut = tag.getInt("HeartOut");
        takenBack = tag.getInt("TakenBack");
        int[] e = tag.getIntArray("EmblemOut");
        System.arraycopy(e, 0, emblemOut, 0, Math.min(e.length, 4));
        respawn = tag.getInt("Loose"); // stars aren't saved: those out go out again, fresh
        spill = tag.getFloat("Spill");
    }
}
