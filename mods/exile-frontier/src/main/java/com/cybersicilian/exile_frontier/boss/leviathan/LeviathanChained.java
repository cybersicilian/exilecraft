package com.cybersicilian.exile_frontier.boss.leviathan;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundArc;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.Leap;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.leviathan.LeviathanRig.Act;
import com.cybersicilian.exile_frontier.boss.leviathan.SapperLeviathanEntity.Blow;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Phase one, the chain (docs/bosses/13-sapper-leviathan.md § Phase one, #2999), every blow a tell first:
 * <ul>
 *   <li><b>Lunge</b> (the verb): it rears, the goad lamp locks on and a 2-wide lane draws from its maw to where the
 *   strike will stop ({@link LeviathanRig#REAR_TICKS}); the head drives down it. At the end of its reach the chain
 *   snaps taut and it <b>overreaches</b>: stretched, every seam open, for 50 ticks (60 alone), then it recoils and a
 *   link pops, its spark line drawn at the new reach 20 ticks before it may lunge again. 35%.</li>
 *   <li><b>Bait</b>: eight raw meat or more on the floor within its reach draw the next lunge there, nobody near.</li>
 *   <li><b>Yard Sweep</b>: a curved band shows the 120° its body will cut round the anchor (30); within 4 of the
 *   anchor's wall or past the reach is safe. 30%, thrown outward.</li>
 *   <li><b>Retch</b>: a lump creeps tail to maw (40); clods ({@link GorgeClod}) on players <b>outside</b> the reach,
 *   each with its dust circle, each leaving a bile slick. 15% each.</li>
 *   <li><b>Undermine</b>: a 3 × 3 of floor cracks under a player inside the reach (30); it bursts up through it. 30%,
 *   launched 3 blocks.</li>
 *   <li><b>Goad Thrash</b>: the coils crackle white (20); three beats within 6 blocks of the head. 25%. Never again once
 *   the goad-seat is broken, but then it lunges a third more often.</li>
 * </ul>
 * Hollow: two overreaches drawn within 2 blocks of one spot, and the next lunge there stops 3 short, shut, and it
 * retches there instead.
 */
final class LeviathanChained {
    /** Weights against the Lunge's damage (35%): the sweep's and undermine's 30%, retch 15%, thrash 25%. */
    static final float LUNGE = 1.0F, SWEEP = 0.86F, RETCH = 0.43F, UNDERMINE = 0.86F, THRASH = 0.71F;
    static final double LANE_HALF = 1.0, UNDER_WALL = 4.0, THRASH_REACH = 6.0, CRACK = 1.5, SWEEP_HALF = 60.0;
    /** Ticks between its blows (fewer between lunges once the goad is gone), the pop's tell, and its draw back. */
    static final int MINOR = 50, FREED = 35, POP_TELL = 20, DRAW_BACK = 20, FLIGHT = 30;
    /** Raw meat on the floor that draws a lunge, and how near one spot it must lie. */
    static final int BAIT = 8;
    static final double BAIT_SPREAD = 2.0, HOLLOW_SPOT = 2.0, HOLLOW_SHORT = 3.0;
    static final TagKey<Item> RAW_MEAT = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "foods/raw_meat"));

    private final SapperLeviathanEntity worm;
    private int minor = 60, which;
    private @Nullable Leap leap;
    private int leapTick;
    private final Set<UUID> struck = new HashSet<>();
    private Vec3 laneFrom = Vec3.ZERO, laneFwd = Vec3.ZERO;
    private double laneLong;
    /** Where the last two overreaches stopped (Hollow's counter). */
    private final List<Vec3> overreaches = new ArrayList<>();
    /** The game time the last link popped: no lunge until its spark line has shown {@link #POP_TELL} ticks. */
    private long popped = Long.MIN_VALUE / 2;

    LeviathanChained(SapperLeviathanEntity worm) {
        this.worm = worm;
    }

    private long now() {
        return worm.level().getGameTime();
    }

    /** Server: picks its next blow when nothing else is under way. */
    void tick(ServerLevel level) {
        if (worm.windingUp() || leap != null || worm.openSeams() != 0) return;
        if (--minor > 0) return;
        boolean goad = !worm.parts().broken(LeviathanRig.GOAD);
        // Yoked into the Concord with the perch locked, it goes for the lamp's mark: bait and servants don't draw it.
        Vec3 bait = worm.muster().seen() ? null : bait(level);
        LivingEntity target = worm.muster().quarry(worm.getTarget());
        boolean fired;
        Player high = worm.pillared();
        if (bait != null) {
            fired = lunge(level, bait, null);
        } else if (high != null) {
            fired = lunge(level, high.position(), high); // a pillar is just a taller target
        } else if (target == null || !target.isAlive()) {
            return;
        } else {
            int pick = which++ % 8;
            fired = switch (pick) {
                case 1 -> sweep(level, target);
                case 3 -> retch(level);
                case 5 -> undermine(level, target);
                case 7 -> goad && thrash(level);
                default -> lunge(level, target.position(), target);
            };
            // a blow with nobody to take it (no one past the reach to retch at, no goad left): a lunge in its place
            if (!fired && pick % 2 == 1) fired = lunge(level, target.position(), target);
        }
        minor = fired ? (goad ? MINOR : FREED) : 10;
    }

    /** Server, every tick: the lunge's drive and its draw back. */
    void tickHazards(ServerLevel level) {
        Leap l = leap;
        if (l == null) return;
        l.carry(worm, ++leapTick);
        if (laneLong > 0.0) {
            for (Player p : worm.players()) {
                if (SapperLeviathanEntity.inStrip(p.position(), laneFrom, laneFwd, laneLong, LANE_HALF) && struck.add(p.getUUID())) {
                    worm.strike(p, Blow.LUNGE, LUNGE, 0.4, null);
                }
            }
        }
        if (leapTick < l.ticks()) return;
        Leap.release(worm);
        worm.setNoGravity(true);
        leap = null;
    }

    void cancel() {
        if (leap != null) Leap.release(worm);
        worm.setNoGravity(true);
        leap = null;
        laneLong = 0.0;
        minor = Math.max(minor, 40);
    }

    void clear() {
        cancel();
        overreaches.clear();
    }

    /** True from a link's pop until its spark line has shown long enough to read. */
    boolean popShowing() {
        return now() - popped < POP_TELL;
    }

    // ---- the Lunge, the overreach and the link pop ----

    /** A lunge at {@code at} ({@code target} the one it locked on, null for bait). False if refused for now. */
    boolean lunge(ServerLevel level, Vec3 at, @Nullable LivingEntity target) {
        LeviathanChain chain = worm.chain();
        if (popShowing()) return false;
        int whole = LeviathanRig.REAR_TICKS + LeviathanRig.LUNGE_TICKS;
        if (!worm.director().admit(target != null ? target.getUUID() : null, now(), whole)) return false;
        Vec3 reached = chain.stop(at);
        boolean shy = chain.overreaches(at) && hollowShy(level, reached);
        boolean overreach = chain.overreaches(at) && !shy;
        Vec3 stop = shy ? reached.subtract(chain.toward(reached).scale(HOLLOW_SHORT)) : reached;
        Vec3 dir = chain.toward(stop);
        Vec3 maw = worm.maw();
        Vec3 collarTo = new Vec3(stop.x, worm.getY(), stop.z).subtract(dir.scale(LeviathanChain.HEAD));
        worm.face(stop);
        worm.act(Act.REAR);
        LeviathanRig.sound(level, maw, LeviathanRig.S_REAR, 4.0F, 0.8F);
        boolean retchAfter = shy;
        worm.windUp(LeviathanRig.REAR_TICKS, SapperLeviathanEntity.lane(maw, stop, LANE_HALF), () -> {
            worm.act(Act.LUNGE);
            LeviathanRig.sound(level, worm.maw(), LeviathanRig.S_LUNGE, 4.0F, 1.0F);
            laneFrom = worm.maw();
            Vec3 run = LeviathanChain.flat(stop.subtract(laneFrom));
            laneLong = run.length();
            laneFwd = laneLong < 1.0E-4 ? dir : run.normalize();
            struck.clear();
            leap = new Leap(worm.position(), collarTo, LeviathanRig.LUNGE_TICKS, 0.0);
            leapTick = 0;
            worm.windUp(LeviathanRig.LUNGE_TICKS, null, () -> landed(level, stop, overreach, retchAfter));
        });
        return true;
    }

    /** The jaws snap at {@code stop}: an overreach hangs it stretched, anything else draws it back. Bait is eaten. */
    private void landed(ServerLevel level, Vec3 stop, boolean overreach, boolean retchAfter) {
        laneLong = 0.0;
        eat(level, stop);
        level.sendParticles(LeviathanRig.fx(LeviathanRig.P_SPOIL), stop.x, stop.y + 0.3, stop.z, 30, 1.0, 0.3, 1.0, 0.2);
        BossImpact.shake(level, stop, 20.0, 0.4F, 10);
        if (!overreach) {
            worm.windUp(10, null, () -> {
                drawBack();
                if (retchAfter) retch(level);
            });
            return;
        }
        LeviathanRig.sound(level, worm.chain().anchor(), LeviathanRig.S_TAUT, 5.0F, 0.7F);
        worm.muster().lever(com.cybersicilian.exile.rules.boss.ConcordRules.Lever.OVERREACH, stop);
        overreaches.add(stop);
        if (overreaches.size() > 2) overreaches.remove(0);
        int hold = worm.crowd() <= 1 ? LeviathanRig.STRETCH_SOLO : LeviathanRig.STRETCH_TICKS;
        worm.open(LeviathanRig.ALL_SEAMS, hold);
        // closes itself after hold ticks (SapperLeviathanEntity.close: the recoil); then the link pops
        worm.windUp(hold + LeviathanRig.RECOIL_TICKS, null, () -> {
            popLink(level);
            drawBack();
        });
    }

    /** A link bursts: a line of sparks scrapes across the floor at the new reach before it may lunge again. */
    private void popLink(ServerLevel level) {
        LeviathanChain chain = worm.chain();
        if (!chain.pop()) return;
        popped = now();
        Vec3 a = chain.anchor();
        float yaw = (float) (Mth.atan2(chain.out().z, chain.out().x) * Mth.RAD_TO_DEG) - 90.0F;
        GroundArc line = new GroundArc(a, yaw, chain.reach() - 0.3, chain.reach() + 0.3, 90.0, LeviathanRig.SPARK_LINE);
        line.draw(level, 1.0);
        worm.windUp(POP_TELL, line, () -> {});
        LeviathanRig.sound(level, a, LeviathanRig.S_LINK_POP, 4.0F, 0.9F);
        Vec3 at = a.add(chain.toward(worm.position()).scale(LeviathanChain.CHAIN / 2.0));
        level.sendParticles(LeviathanRig.fx(LeviathanRig.P_CHAIN), at.x, at.y + 0.5, at.z, 30, 0.5, 0.3, 0.5, 0.3);
    }

    /** Back to where it lies coiled, over {@link #DRAW_BACK} ticks. */
    private void drawBack() {
        Vec3 rest = worm.chain().rest();
        leap = new Leap(worm.position(), new Vec3(rest.x, worm.getY(), rest.z), DRAW_BACK, 0.0);
        leapTick = 0;
    }

    /** Hollow: the last two overreaches stopped within {@link #HOLLOW_SPOT} of each other and of {@code stop}. */
    private boolean hollowShy(ServerLevel level, Vec3 stop) {
        if (!Resonance.hollow(level.getServer()) || overreaches.size() < 2) return false;
        Vec3 a = overreaches.get(0), b = overreaches.get(1);
        return LeviathanChain.distance(a, b) <= HOLLOW_SPOT && LeviathanChain.distance(b, stop) <= HOLLOW_SPOT;
    }

    /** Eight raw meat or more lying within {@link #BAIT_SPREAD} of one spot in its reach: that spot. */
    private @Nullable Vec3 bait(ServerLevel level) {
        LeviathanChain chain = worm.chain();
        double r = chain.reach() + 1.0;
        Vec3 a = chain.anchor();
        List<ItemEntity> meat = level.getEntitiesOfClass(ItemEntity.class, new AABB(a, a).inflate(r, 6.0, r),
                e -> e.getItem().is(RAW_MEAT));
        for (ItemEntity e : meat) {
            int count = 0;
            for (ItemEntity o : meat) {
                if (o.distanceToSqr(e) <= BAIT_SPREAD * BAIT_SPREAD) count += o.getItem().getCount();
            }
            if (count >= BAIT) return e.position();
        }
        return null;
    }

    /** It gulps the bait its jaws close on. */
    private void eat(ServerLevel level, Vec3 at) {
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(at, at).inflate(BAIT_SPREAD + 0.5, 2.0, BAIT_SPREAD + 0.5),
                e -> e.getItem().is(RAW_MEAT))) {
            e.discard();
        }
    }

    // ---- the Yard Sweep ----

    private boolean sweep(ServerLevel level, LivingEntity target) {
        if (!worm.director().admit(target.getUUID(), now(), LeviathanRig.SWEEP_TELL)) return false;
        LeviathanChain chain = worm.chain();
        Vec3 a = chain.anchor();
        Vec3 to = chain.toward(target.position());
        float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0F;
        GroundArc band = new GroundArc(a, yaw, UNDER_WALL, chain.reach(), SWEEP_HALF, LeviathanRig.TELL);
        worm.act(Act.SWEEP);
        LeviathanRig.sound(level, worm.position(), LeviathanRig.S_SWEEP, 4.0F, 0.7F);
        worm.windUp(LeviathanRig.SWEEP_TELL, band, () -> {
            for (Player p : worm.players()) {
                if (band.contains(p.position()) && Math.abs(p.getY() - a.y) < 4.0) worm.strike(p, Blow.SWEEP, SWEEP, 0.5, a);
            }
            BossImpact.shake(level, worm.position(), 24.0, 0.45F, 12);
        });
        return true;
    }

    // ---- the Retch ----

    /** Its clods on players outside its reach (never one inside it); none outside, no retch. */
    boolean retch(ServerLevel level) {
        List<Player> far = new ArrayList<>();
        for (Player p : worm.players()) if (!worm.chain().inside(p.position())) far.add(p);
        if (far.isEmpty() || !worm.director().admit(null, now(), LeviathanRig.RETCH_TELL + FLIGHT)) return false;
        worm.act(Act.RETCH);
        LeviathanRig.sound(level, worm.position(), LeviathanRig.S_RETCH, 4.0F, 0.8F);
        int clods = volley(worm.crowd(), 3, 5, 8);
        worm.windUp(LeviathanRig.RETCH_TELL, null, () -> {
            UUID volley = UUID.randomUUID();
            Vec3 mouth = worm.maw().add(0.0, 3.0, 0.0);
            for (int i = 0; i < clods; i++) {
                Player p = far.get(i % far.size());
                if (!p.isAlive()) continue;
                Vec3 at = p.position().add(i >= far.size() ? scatter(i) : Vec3.ZERO);
                GorgeClod.lob(level, worm, mouth, at, volley, RETCH, FLIGHT);
                worm.windUp(FLIGHT, new GroundMark(at, GorgeClod.CIRCLE, LeviathanRig.TELL), () -> {});
            }
        });
        return true;
    }

    /** The plan's volley for {@code crowd} players: {@code solo} alone, {@code many} at eight, {@code usual} between. */
    static int volley(int crowd, int solo, int usual, int many) {
        return crowd <= 1 ? solo : crowd >= 8 ? many : usual;
    }

    /** A second clod at one player lands two blocks off the first. */
    private static Vec3 scatter(int i) {
        double a = i * 2.4;
        return new Vec3(Math.cos(a) * 2.0, 0.0, Math.sin(a) * 2.0);
    }

    // ---- the Undermine ----

    private boolean undermine(ServerLevel level, LivingEntity target) {
        if (!worm.chain().inside(target.position())) return false;
        if (!worm.director().admit(target.getUUID(), now(), 30)) return false;
        Vec3 at = target.position();
        worm.act(Act.DIVE);
        LeviathanRig.sound(level, worm.position(), LeviathanRig.S_BURROW, 4.0F, 0.8F);
        worm.windUp(30, new GroundMark(at, CRACK, LeviathanRig.TELL), () -> {
            worm.face(at);
            worm.place(new Vec3(at.x, worm.getY(), at.z).subtract(worm.forward().scale(LeviathanChain.HEAD)));
            worm.act(Act.SURFACE);
            LeviathanRig.sound(level, at, LeviathanRig.S_BURST, 4.0F, 0.8F);
            for (Player p : worm.players()) {
                if (LeviathanChain.distance(p.position(), at) <= CRACK + 0.3) worm.strike(p, Blow.UNDERMINE, UNDERMINE, 3.0, null);
            }
            level.sendParticles(LeviathanRig.fx(LeviathanRig.P_SPOIL), at.x, at.y + 0.5, at.z, 40, 1.2, 0.6, 1.2, 0.3);
            BossImpact.shake(level, at, 20.0, 0.5F, 12);
            worm.churn(at, CRACK); // the square is churned to a hole one deep, 300 ticks
            worm.windUp(LeviathanRig.SURFACE_TICKS + 14, null, this::drawBack);
        });
        return true;
    }

    // ---- the Goad Thrash ----

    private boolean thrash(ServerLevel level) {
        if (!worm.director().admit(null, now(), LeviathanRig.THRASH_TELL + 40)) return false;
        worm.act(Act.THRASH);
        LeviathanRig.sound(level, worm.position(), LeviathanRig.S_GOAD, 4.0F, 1.0F);
        Vec3 head = worm.maw();
        level.sendParticles(LeviathanRig.fx(LeviathanRig.P_GOAD), worm.getX(), worm.getY() + 5.5, worm.getZ(), 30, 0.6, 0.4, 0.6, 0.2);
        Set<UUID> hit = new HashSet<>();
        Runnable beat = () -> {
            for (Player p : worm.players()) {
                if (p.distanceToSqr(head) <= THRASH_REACH * THRASH_REACH && hit.add(p.getUUID())) {
                    worm.strike(p, Blow.THRASH, THRASH, 0.5, head);
                }
            }
            BossImpact.shake(level, head, 14.0, 0.3F, 6);
        };
        GroundMark ring = new GroundMark(head, THRASH_REACH, LeviathanRig.TELL);
        worm.windUp(LeviathanRig.THRASH_TELL, ring, beat);
        worm.windUp(LeviathanRig.THRASH_TELL + 20, ring, beat);
        worm.windUp(LeviathanRig.THRASH_TELL + 40, ring, beat);
        return true;
    }
}
