package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.boss.matriarch.StrandPegEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * The silk of the Splinter Matriarch's web, drawn so it reads as an orb web and not six crossed lines. Her six strands
 * are the web's twelve spokes (each strand is two, low arm and high arm, out from its point on the knot). Around them:
 * the hub (spokes in to the middle, the knot ring, two tight rings inside it), a free gap, then the capture spiral,
 * one sagging thread from each spoke to the next one round, stepping out a turn at a time to near the pegs. A snapped
 * strand takes its two spokes and the spiral across them with it, so the web shows its tears.
 *
 * <p>Each peg that draws a strand draws its own spokes, its hub spoke, the knot ring to the next knot, and the spiral
 * in the gap after each of its arms; the peg with the lowest id also draws the inner rings. So every thread is drawn
 * once, all of a peg's silk in one leash strip (ribbons joined by degenerate triangles: one draw call a peg).
 */
final class WebSilk {
    /** Half widths: a spoke 2 px, the spiral and hub threads 1 px. */
    private static final float SPOKE = 1.0F / 16.0F, THREAD = 1.0F / 32.0F;
    /** Silk: pale lilac; the spiral a shade whiter, as fresh sticky thread. */
    private static final float[] SPOKE_RGB = {0.86F, 0.82F, 0.98F}, THREAD_RGB = {0.93F, 0.91F, 1.0F};
    /** The least block light the silk shows at, so it reads in a dark hollow. */
    private static final int SHEEN = 6;
    /** How far round a web's pegs are looked for from its hub. */
    private static final double FIND = 20.0;
    /** The spiral: its first turn this far out along a spoke from the knot, then a turn every {@link #PITCH} blocks. */
    private static final double FREE = 2.2, PITCH = 0.75;
    /** It stops this far short of a spoke's peg, and after this many turns at most. */
    private static final double MARGIN = 1.2;
    private static final int TURNS = 20;
    /** A spiral thread sags by this share of its length at its middle, drawn in this many pieces. */
    private static final double SAG = 0.06;
    private static final int SAG_STEPS = 3;
    /** The spokes are 30 degrees apart; a wider gap is a tear (a snapped strand), and the spiral doesn't cross it. */
    private static final double TEAR = Math.toRadians(45.0);
    /** Knot points are 60 degrees apart; the knot ring doesn't cross a wider gap. */
    private static final double RING_GAP = Math.toRadians(75.0);
    /** The rings inside the knot, their radii and how many sides each is drawn with. */
    private static final double[] HUB_RINGS = {0.45, 0.9};
    private static final int RING_SIDES = 12;
    private static final double TAU = Math.PI * 2.0;

    private WebSilk() {}

    /** A spoke: out from {@code from} (its strand's knot point) to {@code to} (a peg), at {@code angle} round the hub. */
    private record Arm(StrandPegEntity peg, Vec3 from, Vec3 to, double angle) {
        static Arm of(StrandPegEntity peg, Vec3 hub, Vec3 to) {
            double a = Math.atan2(to.z - hub.z, to.x - hub.x);
            return new Arm(peg, peg.knot(), to, a < 0 ? a + TAU : a);
        }

        double length() {
            return from.distanceTo(to);
        }

        Vec3 at(double r) {
            double len = length();
            return len <= 0 ? from : from.lerp(to, Math.min(1.0, r / len));
        }
    }

    /** Draws {@code peg}'s share of its web (see the class note). Only a strand's low peg draws. */
    static void draw(StrandPegEntity peg, PoseStack pose, MultiBufferSource buffers) {
        Level level = peg.level();
        Vec3 hub = peg.hub();
        List<StrandPegEntity> web = level.getEntitiesOfClass(StrandPegEntity.class, new AABB(hub, hub).inflate(FIND),
                p -> p.isAlive() && p.draws() && p.hub().distanceToSqr(hub) < 0.25);
        if (!web.contains(peg)) web.add(peg);
        Strip strip = new Strip(buffers.getBuffer(RenderType.leash()), pose.last().pose(), peg.position(), level);

        strip.segment(peg.eye(), peg.knot(), SPOKE, SPOKE_RGB);
        strip.segment(peg.knot(), peg.far(), SPOKE, SPOKE_RGB);
        strip.segment(hub, peg.knot(), THREAD, SPOKE_RGB);
        knotRing(strip, peg, web, hub);

        List<Arm> arms = new ArrayList<>(web.size() * 2);
        for (StrandPegEntity p : web) {
            arms.add(Arm.of(p, hub, p.eye()));
            arms.add(Arm.of(p, hub, p.far()));
        }
        arms.sort(Comparator.comparingDouble(Arm::angle));
        int n = arms.size();
        for (int i = 0; i < n && n > 1; i++) {
            Arm arm = arms.get(i);
            if (arm.peg() != peg) continue;
            Arm next = arms.get((i + 1) % n);
            double gap = wrap(next.angle() - arm.angle());
            if (gap > 0 && gap <= TEAR) spiral(strip, arm, next, gap);
        }

        if (web.stream().mapToInt(StrandPegEntity::getId).min().orElse(peg.getId()) == peg.getId()) {
            for (double r : HUB_RINGS) ring(strip, hub, r);
        }
    }

    /** The knot ring's piece from this peg's knot point to the next one round, unless a snapped strand left a gap. */
    private static void knotRing(Strip strip, StrandPegEntity peg, List<StrandPegEntity> web, Vec3 hub) {
        double own = angle(hub, peg.knot()), best = Double.MAX_VALUE;
        StrandPegEntity next = null;
        for (StrandPegEntity p : web) {
            if (p == peg) continue;
            double gap = wrap(angle(hub, p.knot()) - own);
            if (gap > 0 && gap < best) {
                best = gap;
                next = p;
            }
        }
        if (next != null && best <= RING_GAP) strip.segment(peg.knot(), next.knot(), THREAD, SPOKE_RGB);
    }

    /** The capture spiral across the gap from {@code a} to {@code b}: a thread a turn, stepping out round the web. */
    private static void spiral(Strip strip, Arm a, Arm b, double gap) {
        double lenA = a.length() - MARGIN, lenB = b.length() - MARGIN, step = PITCH * gap / TAU;
        for (int k = 0; k < TURNS; k++) {
            double ra = FREE + PITCH * (k + a.angle() / TAU), rb = ra + step;
            if (ra > lenA || rb > lenB) break;
            strip.thread(a.at(ra), b.at(rb));
        }
    }

    /** A flat ring of thread round the hub, {@code r} blocks out. */
    private static void ring(Strip strip, Vec3 hub, double r) {
        Vec3 last = hub.add(r, 0, 0);
        for (int i = 1; i <= RING_SIDES; i++) {
            double a = TAU * i / RING_SIDES;
            Vec3 at = hub.add(Math.cos(a) * r, 0, Math.sin(a) * r);
            strip.segment(last, at, THREAD, SPOKE_RGB);
            last = at;
        }
    }

    private static double angle(Vec3 hub, Vec3 p) {
        return Math.atan2(p.z - hub.z, p.x - hub.x);
    }

    /** An angle brought into [0, TAU). */
    private static double wrap(double a) {
        a %= TAU;
        return a < 0 ? a + TAU : a;
    }

    /** One peg's silk as a single triangle strip: world points in, drawn relative to the peg. */
    private static final class Strip {
        private final VertexConsumer vc;
        private final Matrix4f m;
        private final Vec3 base;
        private final Level level;
        private boolean started;
        private Vec3 last = Vec3.ZERO;
        private int lastLight;
        private float[] lastRgb = SPOKE_RGB;

        Strip(VertexConsumer vc, Matrix4f m, Vec3 base, Level level) {
            this.vc = vc;
            this.m = m;
            this.base = base;
            this.level = level;
        }

        /** A sagging spiral thread from {@code a} to {@code b}. */
        void thread(Vec3 a, Vec3 b) {
            double drop = SAG * a.distanceTo(b);
            int light = light(a.lerp(b, 0.5));
            Vec3 prev = a;
            for (int i = 1; i <= SAG_STEPS; i++) {
                double t = (double) i / SAG_STEPS;
                Vec3 at = a.lerp(b, t).subtract(0, 4.0 * drop * t * (1.0 - t), 0);
                crossed(prev, at, THREAD, THREAD_RGB, light, light);
                prev = at;
            }
        }

        /** A straight thread from {@code a} to {@code b}, {@code half} either side of its line. */
        void segment(Vec3 a, Vec3 b, float half, float[] rgb) {
            crossed(a, b, half, rgb, light(a), light(b));
        }

        /** A crossed pair of ribbons, so the thread shows from any side. */
        private void crossed(Vec3 a, Vec3 b, float half, float[] rgb, int la, int lb) {
            Vec3 along = b.subtract(a);
            Vec3 side = along.cross(new Vec3(0, 1, 0));
            side = side.lengthSqr() < 1.0E-6 ? new Vec3(half, 0, 0) : side.normalize().scale(half);
            Vec3 up = side.cross(along);
            up = up.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, half) : up.normalize().scale(half);
            ribbon(a, b, side, rgb, la, lb);
            ribbon(a, b, up, rgb, la, lb);
        }

        /** One flat ribbon, joined to the strip's last by two repeated vertices (zero-area triangles). */
        private void ribbon(Vec3 a, Vec3 b, Vec3 off, float[] rgb, int la, int lb) {
            Vec3 first = a.subtract(off);
            if (started) {
                put(last, lastRgb, lastLight);
                put(first, rgb, la);
            }
            put(first, rgb, la);
            put(a.add(off), rgb, la);
            put(b.subtract(off), rgb, lb);
            put(b.add(off), rgb, lb);
            last = b.add(off);
            lastRgb = rgb;
            lastLight = lb;
            started = true;
        }

        private void put(Vec3 world, float[] rgb, int light) {
            vc.addVertex(m, (float) (world.x - base.x), (float) (world.y - base.y), (float) (world.z - base.z))
                    .setColor(rgb[0], rgb[1], rgb[2], 1.0F).setLight(light);
        }

        private int light(Vec3 at) {
            BlockPos pos = BlockPos.containing(at);
            return LightTexture.pack(Math.max(SHEEN, level.getBrightness(LightLayer.BLOCK, pos)),
                    level.getBrightness(LightLayer.SKY, pos));
        }
    }
}
