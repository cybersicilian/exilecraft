package com.cybersicilian.exile_frontier.boss.matriarch;

import com.cybersicilian.exile_frontier.boss.SplitPool;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterEntity.Leg;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterMatriarchEntity.Act;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterMatriarchEntity.Mode;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * The Splinter Matriarch's shatter, the turn into phase two at half health (docs/bosses/03-splinter-matriarch.md
 * § The shatter). Blows already shown still land; then she runs to the knot ({@link Stage#GATHER}, 60 ticks at most),
 * every strand standing tightens and the hollow's hum climbs a fifth while cracks race over her
 * ({@link Stage#CRACK}, her 6 s shatter clip, unhurt), and she bursts into {@link #SPLINTERS} splinters that pour
 * down her strands and out over the floor. For {@link #SCATTER} ticks they skitter about, harmless, one hit each;
 * then the knot flares ({@link #FLARE} ticks) and the rest stream home: a splinter near a standing strand's peg runs
 * up its line and home along it at {@link #RAIL} block/tick, one with none near crawls home over floor and walls at
 * {@link #CRAWL}. Any still away after {@link #HOME} ticks breaks. She reforms ({@link #REFORM} ticks) and phase two
 * begins.
 *
 * <p>Every splinter broken, by a blow or by being left away, takes {@link #SHARE} of her max health through a
 * {@link SplitPool}, {@link #CAP} at most. So how they unstrung her decides how much of her comes back: a web cut down
 * leaves the swarm crawling, and more of it breaks on the way home. With no strand standing she gathers and reforms on
 * the floor at the centre instead of at the knot.
 */
final class MatriarchShatter {
    private static final BossParticles.Set FX = BossParticles.of("splinter_matriarch");
    static final int SPLINTERS = 24;
    /** What a splinter broken takes from her, and all of them at most, as shares of her max health. */
    static final float SHARE = 0.005F, CAP = 0.12F;
    /** Stage lengths in ticks (GATHER and HOME at most); the burst comes on her clip's 5.55 s. */
    static final int GATHER = 60, CRACK = 120, BURST = 111, SCATTER = 200, FLARE = 20, HOME = 100, REFORM = 30;
    /** Blocks a tick: her run to the knot at the least, and the splinters' ways home. */
    static final double RUN = 0.4, RAIL = 0.6, CRAWL = 0.15;
    /** A splinter within this of a standing strand's low peg takes the fast way home, up its line. */
    static final double PEG_REACH = 8.0;
    /** The scattered splinters keep this far from the centre at the least when they land. */
    private static final double SPREAD_MIN = 4.0, SPREAD = 6.0;

    enum Stage { GATHER, CRACK, SCATTER, FLARE, HOME, REFORM }

    private final SplinterMatriarchEntity her;
    private final MatriarchWeb web;
    private final SplitPool pool = new SplitPool(SHARE, CAP);
    private final List<SplinterEntity> splinters = new ArrayList<>();
    private Stage stage = Stage.GATHER;
    private int timer;
    /** The strand at whose knot point she gathers and reforms; -1 on the floor (no strand stood when she began). */
    private int strand = -1;

    MatriarchShatter(SplinterMatriarchEntity her, MatriarchWeb web) {
        this.her = her;
        this.web = web;
    }

    Stage stage() {
        return stage;
    }

    SplitPool pool() {
        return pool;
    }

    /** Her pieces still about (the GameTest's count). */
    List<SplinterEntity> splinters() {
        splinters.removeIf(SplinterEntity::isRemoved);
        return splinters;
    }

    /** Whether she gathers and reforms hanging at the knot (a strand stands for it), not on the floor. */
    boolean hangs() {
        return web.whole(strand);
    }

    /** The strand she reforms on, when she {@link #hangs}. */
    int strand() {
        return strand;
    }

    /** Due at half health in phase one, once what she has shown has landed and she is somewhere to start from. */
    boolean due() {
        if (her.phase() != 1 || her.getHealth() > her.getMaxHealth() * 0.5F || her.windingUp()) return false;
        Mode m = her.mode();
        return m == Mode.RIDE || m == Mode.FLOOR || m == Mode.WALL || m == Mode.CLIMB || m == Mode.DROPPED;
    }

    /** She sets out for the knot. */
    void begin(ServerLevel level) {
        stage = Stage.GATHER;
        timer = 0;
        strand = web.pick(her.getRandom(), -1);
        hum(level, 0.67F);
    }

    /** A tick of the shatter. True once she has reformed: phase two is on. */
    boolean tick(ServerLevel level) {
        timer++;
        switch (stage) {
            case GATHER -> gather(level);
            case CRACK -> crack(level);
            case SCATTER -> {
                if (timer >= SCATTER) flare(level);
            }
            case FLARE -> {
                if (timer >= FLARE) sendHome();
            }
            case HOME -> home(level);
            case REFORM -> {
                her.pose(hangs(), false);
                if (timer >= REFORM) {
                    pool.close();
                    clear();
                    return true;
                }
            }
        }
        return false;
    }

    /** A splinter of hers broke while they were out: it takes its share of her. */
    void lost() {
        if (pool.lose(her) > 0.0F && her.level() instanceof ServerLevel level) {
            level.playSound(null, her.getX(), her.getY(), her.getZ(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE,
                    1.5F, 1.4F + her.getRandom().nextFloat() * 0.3F);
        }
    }

    /** Her pieces go with her (her death, her removal). */
    void clear() {
        for (SplinterEntity s : splinters) s.discard();
        splinters.clear();
    }

    private void next(Stage to) {
        stage = to;
        timer = 0;
    }

    /** Where she gathers: her strand's knot point to hang from, or the floor at the centre. */
    private Vec3 spot() {
        if (hangs()) return web.strand(strand).knot;
        Vec3 centre = web.centre();
        return centre != null ? centre : her.position();
    }

    private void gather(ServerLevel level) {
        boolean hang = hangs();
        Vec3 goal = spot(), at = hang ? her.grip() : her.position();
        double d = at.distanceTo(goal), speed = Math.max(RUN, d / Math.max(1, GATHER - timer));
        if (d > speed && timer < GATHER) {
            place(at.add(goal.subtract(at).normalize().scale(speed)), hang);
            her.face(goal);
            her.pose(hang, true);
            return;
        }
        place(goal, hang);
        her.pose(hang, false);
        next(Stage.CRACK);
        her.act(Act.SHATTER);
        tighten(level);
    }

    private void place(Vec3 p, boolean hang) {
        if (hang) her.setGrip(p);
        else her.setPos(p.x, p.y, p.z);
    }

    private void crack(ServerLevel level) {
        her.pose(hangs(), false);
        if (timer == CRACK / 2) hum(level, 1.0F); // a fifth up
        if (timer % 10 == 0) tighten(level);
        if (timer > CRACK / 4 && timer < BURST && timer % 3 == 0) {
            double r = her.getBbWidth() * 0.6;
            level.sendParticles(FX.get("sliver"), her.getX(), her.getY() + her.getBbHeight() * 0.5, her.getZ(), 3, r, 0.4, r, 0.02);
        }
        if (timer == BURST) burst(level);
        if (timer >= CRACK) {
            her.setInvisible(true);
            next(Stage.SCATTER);
        }
    }

    /** Every strand standing sings: a line of glints down its length. */
    private void tighten(ServerLevel level) {
        for (int i = 0; i < web.size(); i++) {
            if (web.whole(i)) MatriarchRider.dust(level, web.strand(i), FX.get("glint"), 1);
        }
    }

    private void hum(ServerLevel level, float pitch) {
        level.playSound(null, her.getX(), her.getY(), her.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE,
                4.0F, pitch);
    }

    /** Two thirds pour down the strands standing to their low pegs, the rest out over the floor; then they scatter. */
    private void burst(ServerLevel level) {
        pool.open();
        List<Integer> standing = new ArrayList<>();
        for (int i = 0; i < web.size(); i++) {
            if (web.whole(i)) standing.add(i);
        }
        Vec3 from = her.position().add(0, her.getBbHeight() * 0.5, 0), centre = centre();
        for (int i = 0; i < SPLINTERS; i++) {
            List<Leg> legs = new ArrayList<>();
            if (!standing.isEmpty() && i % 3 != 2) {
                MatriarchWeb.Strand s = web.strand(standing.get(i % standing.size()));
                legs.add(new Leg(s.knot, RAIL));
                legs.add(new Leg(s.low, RAIL));
            } else {
                double a = Math.PI * 2.0 * i / SPLINTERS + her.getRandom().nextDouble() * 0.3;
                double r = SPREAD_MIN + her.getRandom().nextDouble() * SPREAD;
                Vec3 spot = centre.add(Math.cos(a) * r, 0, Math.sin(a) * r);
                legs.add(new Leg(new Vec3(spot.x, MatriarchWeb.ground(level, spot), spot.z), RAIL));
            }
            SplinterEntity s = SplinterEntity.spawn(level, her, from, true);
            s.route(legs);
            s.wander(centre);
            splinters.add(s);
        }
        level.sendParticles(FX.get("shard"), from.x, from.y, from.z, 40, 0.8, 0.8, 0.8, 0.25);
        level.playSound(null, from.x, from.y, from.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 4.0F, 0.6F);
        level.playSound(null, from.x, from.y, from.z, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 3.0F, 0.8F);
    }

    /** The knot (or the spot on the floor she'll reform on) flares: the swarm is called home. */
    private void flare(ServerLevel level) {
        next(Stage.FLARE);
        Vec3 at = her.position().add(0, her.getBbHeight() * 0.5, 0);
        level.sendParticles(FX.get("glint"), at.x, at.y, at.z, 60, 1.2, 1.2, 1.2, 0.2);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 4.0F, 1.5F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 2.0F, 1.8F);
    }

    /** Each splinter's way home: up the nearest standing strand's line when one is near, else crawling. */
    private void sendHome() {
        next(Stage.HOME);
        Vec3 home = her.position().add(0, her.getBbHeight() * 0.5, 0);
        for (SplinterEntity s : splinters()) {
            int near = -1;
            double best = PEG_REACH;
            for (int i = 0; i < web.size(); i++) {
                double d = web.whole(i) ? web.strand(i).low.distanceTo(s.position()) : Double.MAX_VALUE;
                if (d < best) {
                    best = d;
                    near = i;
                }
            }
            if (near >= 0) {
                MatriarchWeb.Strand st = web.strand(near);
                s.route(List.of(new Leg(st.low, RAIL), new Leg(st.knot, RAIL), new Leg(home, RAIL)));
            } else {
                s.route(List.of(new Leg(home, CRAWL)));
            }
            s.wander(home);
        }
    }

    /** Splinters home join her; at the end any still away break, and count. Then she reforms. */
    private void home(ServerLevel level) {
        Vec3 home = her.position().add(0, her.getBbHeight() * 0.5, 0);
        for (Iterator<SplinterEntity> it = splinters().iterator(); it.hasNext(); ) {
            SplinterEntity s = it.next();
            if (!s.travelling() && s.position().distanceTo(home) < 1.0) {
                level.sendParticles(FX.get("glint"), s.getX(), s.getY() + 0.3, s.getZ(), 4, 0.1, 0.1, 0.1, 0.05);
                s.discard();
                it.remove();
            }
        }
        if (!splinters.isEmpty() && timer < HOME) return;
        for (SplinterEntity s : List.copyOf(splinters)) s.kill(); // left away: they break, and each counts
        splinters.clear();
        next(Stage.REFORM);
        MatriarchBody.LIMBS.regrow(her, her.parts()); // the reform grows her legs back: phase two starts whole
        her.setInvisible(false);
        her.act(Act.REFORM);
        level.playSound(null, her.getX(), her.getY(), her.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE,
                4.0F, 1.33F);
    }

    private Vec3 centre() {
        Vec3 c = web.centre();
        return c != null ? c : her.position();
    }
}
