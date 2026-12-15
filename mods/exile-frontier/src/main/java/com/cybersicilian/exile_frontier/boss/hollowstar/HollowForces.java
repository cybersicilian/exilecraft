package com.cybersicilian.exile_frontier.boss.hollowstar;

import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Hollow Star's casts, one class each (docs/bosses/20-hollow-star.md, the phase tables, #3102): the Hollow Lance,
 * and each force's phase 1 cast (Inhale, Glassfall, Arc Chain, Glare) and phase 2 cast (Flywheel, Slag Reef, Spire
 * Fall, Lens Burn). Each is a tell of a fixed length that always looks and sounds the same, then its effect; the
 * scheduler ({@link HollowCasts}) runs them and phase 3's Quartering ({@link HollowHeart}) runs them from the heart.
 */
final class HollowForces {
    private HollowForces() {
    }

    /** A cast: a tell of {@code tell} ticks, then {@code run} ticks of its effect. Done when both have passed. */
    abstract static class Cast {
        final HollowStarEntity star;
        final Vec3 origin;
        final int tell, run;
        int age;

        Cast(HollowStarEntity star, Vec3 origin, int tell, int run) {
            this.star = star;
            this.origin = origin;
            this.tell = tell;
            this.run = run;
        }

        /** One tick; true once done. */
        boolean tick(ServerLevel level, List<Player> players) {
            age++;
            if (age <= tell) told(level, players, age);
            else fired(level, players, age - tell);
            return age >= tell + run;
        }

        abstract void told(ServerLevel level, List<Player> players, int t);

        abstract void fired(ServerLevel level, List<Player> players, int t);

        void line(ServerLevel level, Vec3 a, Vec3 b, String fx, double every) {
            int n = (int) Math.ceil(a.distanceTo(b) / every);
            for (int i = 0; i <= n; i++) {
                Vec3 p = a.lerp(b, n == 0 ? 0 : i / (double) n);
                level.sendParticles(HollowStarRig.fx(fx), p.x, p.y, p.z, 1, 0, 0, 0, 0);
            }
        }

        void ring(ServerLevel level, Vec3 c, double r, String fx) {
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI / 8;
                level.sendParticles(HollowStarRig.fx(fx), c.x + Math.cos(a) * r, c.y + 0.1, c.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
            }
        }

        /** Its tell's sound, from where it is cast: a given tell always sounds the same. */
        void sound(String event, float pitch) {
            BossSound.play(star.level(), origin, event, 5.0F, pitch);
        }

        /** Whether nothing solid stands between {@code a} and {@code b}. */
        boolean clear(ServerLevel level, Vec3 a, Vec3 b) {
            return level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, star))
                    .getType() == HitResult.Type.MISS;
        }
    }

    /** The Hollow Lance: a pale line to where its target stood when it began, then a 1.5-wide beam out to 64. */
    static final class Lance extends Cast {
        final Vec3 end;

        Lance(HollowStarEntity star, Vec3 origin, Player target) {
            super(star, origin, HollowStarRig.LANCE_TELL, 10);
            Vec3 dir = target.position().add(0, 1.0, 0).subtract(origin).normalize();
            Vec3 far = origin.add(dir.scale(64.0));
            var hit = target.level().clip(new ClipContext(origin, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, star));
            end = hit.getType() == HitResult.Type.MISS ? far : hit.getLocation();
            star.act(HollowStarRig.Act.LANCE);
            BossSound.play(target.level(), origin, HollowStarRig.S_LANCE, 4.0F, 1.0F);
        }

        @Override
        void told(ServerLevel level, List<Player> players, int t) {
            if (t % 3 == 0) line(level, origin, end, HollowStarRig.P_SPARK, 1.5);
        }

        @Override
        void fired(ServerLevel level, List<Player> players, int t) {
            line(level, origin, end, HollowStarRig.P_GLINT, 0.5);
            Vec3 seg = end.subtract(origin);
            for (Player p : players) {
                Vec3 c = p.position().add(0, p.getBbHeight() / 2, 0);
                double k = Math.max(0, Math.min(1, c.subtract(origin).dot(seg) / seg.lengthSqr()));
                if (origin.add(seg.scale(k)).distanceTo(c) <= 0.75 + p.getBbWidth() / 2) {
                    star.strikes().hit(level, p, 0.30F, "lance");
                }
            }
        }
    }

    /** Motion: the Inhale. For 80 ticks the Draw is 0.16; touching the face is 25% and 8 out. */
    static final class Inhale extends Cast {
        Inhale(HollowStarEntity star, Vec3 origin) {
            super(star, origin, 60, 80);
            sound(HollowStarRig.S_INHALE, 1.0F);
        }

        @Override
        void told(ServerLevel level, List<Player> players, int t) {
            if (t % 4 == 0) level.sendParticles(HollowStarRig.fx(HollowStarRig.P_SPARK), origin.x, origin.y, origin.z, 6, 4, 4, 4, 0);
        }

        @Override
        void fired(ServerLevel level, List<Player> players, int t) {
            if (t == 1) star.draw().inhale(run);
        }
    }

    /** Heat: Glassfall. Every y 0 surface within 28 of {@code origin} runs with molten glass for 160 ticks. */
    static final class Glassfall extends Cast {
        static final double REACH = 28.0;

        Glassfall(HollowStarEntity star, Vec3 origin) {
            super(star, origin, 60, 160);
            sound(HollowStarRig.S_KILN_ROAR, 1.0F);
        }

        @Override
        void told(ServerLevel level, List<Player> players, int t) {
            if (t % 3 == 0) {
                level.sendParticles(HollowStarRig.fx(HollowStarRig.P_MOLTEN), origin.x, star.floorY() + 4, origin.z, 8, 8, 2, 8, 0);
            }
        }

        @Override
        void fired(ServerLevel level, List<Player> players, int t) {
            for (Player p : players) {
                boolean low = p.onGround() && p.getY() < star.floorY() + 1.5;
                double dx = p.getX() - origin.x, dz = p.getZ() - origin.z;
                if (t % 4 == 0 && low) {
                    level.sendParticles(HollowStarRig.fx(HollowStarRig.P_MOLTEN), p.getX(), p.getY() + 0.1, p.getZ(), 3, 1.5, 0, 1.5, 0);
                }
                if (t % 10 != 0 || !low || dx * dx + dz * dz > REACH * REACH) continue;
                // A Pyrrhium lining halves it.
                float share = 0.08F * (float) (HollowGear.lined(p) ? HollowGear.HALF : 1.0);
                if (star.strikes().hit(level, p, share, "glassfall")) p.igniteForSeconds(3.0F);
            }
        }
    }

    /** Current: Arc Chain. A tether between every two players within 6; an arc along each still drawn at the end. */
    static final class ArcChain extends Cast {
        static final double TETHER = 6.0;

        ArcChain(HollowStarEntity star, Vec3 origin) {
            super(star, origin, 40, 1);
            sound(HollowStarRig.S_ARC_CHARGE, 1.0F);
        }

        private List<Vec3[]> tethers(List<Player> players) {
            List<Vec3> nodes = new ArrayList<>();
            for (Player p : players) nodes.add(p.position().add(0, 1.0, 0));
            nodes.addAll(star.casts().spires());
            List<Vec3[]> out = new ArrayList<>();
            for (int i = 0; i < nodes.size(); i++) {
                for (int j = i + 1; j < nodes.size(); j++) {
                    if (nodes.get(i).distanceTo(nodes.get(j)) <= TETHER) out.add(new Vec3[]{nodes.get(i), nodes.get(j)});
                }
            }
            return out;
        }

        @Override
        void told(ServerLevel level, List<Player> players, int t) {
            if (t % 2 == 0) for (Vec3[] e : tethers(players)) line(level, e[0], e[1], HollowStarRig.P_ARC, 0.6);
        }

        @Override
        void fired(ServerLevel level, List<Player> players, int t) {
            Map<UUID, Integer> arcs = new HashMap<>();
            for (Player a : players) {
                for (Player b : players) {
                    if (a == b || a.distanceTo(b) > TETHER) continue;
                    arcs.merge(a.getUUID(), 1, Integer::sum);
                }
                for (Vec3 s : star.casts().spires()) {
                    if (s.distanceTo(a.position().add(0, 1, 0)) <= TETHER) arcs.merge(a.getUUID(), 1, Integer::sum);
                }
            }
            for (Player p : players) {
                int n = Math.min(2, arcs.getOrDefault(p.getUUID(), 0));
                // 20% a tether, 40% at most; a Grounding band halves it.
                float share = 0.20F * n * (float) (HollowGear.grounded(p) ? HollowGear.HALF : 1.0);
                if (n > 0) p.hurt(star.strikes().damage("arc"), p.getMaxHealth() * share);
            }
            for (Vec3[] e : tethers(players)) line(level, e[0], e[1], HollowStarRig.P_ARC, 0.25);
        }
    }

    /** Light: Glare. Anyone looking within 50° of {@code origin} with a clear line is dazzled for 60 ticks. */
    static final class Glare extends Cast {
        static final double CONE = Math.cos(Math.toRadians(50.0));

        Glare(HollowStarEntity star, Vec3 origin) {
            super(star, origin, 40, 1);
            sound(HollowStarRig.S_GLARE_SWELL, 1.0F);
        }

        private boolean faces(ServerLevel level, Player p) {
            Vec3 to = origin.subtract(p.getEyePosition()).normalize();
            return p.getViewVector(1.0F).dot(to) >= CONE && clear(level, p.getEyePosition(), origin);
        }

        @Override
        void told(ServerLevel level, List<Player> players, int t) {
            if (t % 4 == 0) level.sendParticles(HollowStarRig.fx(HollowStarRig.P_GLINT), origin.x, origin.y, origin.z, 10, 3, 3, 3, 0);
            // The screen's edge whitens for whoever faces the Star, for as long as they do.
            if (t % 10 == 1) for (Player p : players) if (faces(level, p)) HollowNet.dazzle(p, Math.min(12, tell - t + 1), true);
        }

        @Override
        void fired(ServerLevel level, List<Player> players, int t) {
            for (Player p : players) {
                if (!faces(level, p)) continue;
                // Dazzled: the screen washes 85% white and fades, over 60 ticks, or 20 behind a Prismium lens.
                HollowNet.dazzle(p, HollowGear.lens(p) ? HollowGear.DAZZLE_LENS : HollowGear.DAZZLE, false);
            }
            star.casts().quiet(60); // no new tell for 60 ticks after a Glare's flash
        }
    }

    /** Motion, phase 2: the Flywheel. A 3-wide lane from {@code origin} to {@code to}; the drum rolls down and back. */
    static final class Flywheel extends Cast {
        static final double SPEED = 0.8, HALF = 1.5;
        final Vec3 to, dir;
        final double length;

        Flywheel(HollowStarEntity star, Vec3 origin, Vec3 to) {
            super(star, origin, 40, 0);
            Vec3 flat = new Vec3(to.x - origin.x, 0, to.z - origin.z);
            this.length = flat.length();
            this.dir = flat.normalize();
            this.to = to;
            sound(HollowStarRig.S_FLYWHEEL, 1.0F);
        }

        private int rollTicks() {
            return (int) Math.ceil(length / SPEED);
        }

        @Override
        boolean tick(ServerLevel level, List<Player> players) {
            age++;
            if (age <= tell) told(level, players, age);
            else fired(level, players, age - tell);
            return age >= tell + rollTicks() * 2 + 40;
        }

        @Override
        void told(ServerLevel level, List<Player> players, int t) {
            if (t % 4 == 0) lane(level);
        }

        private void lane(ServerLevel level) {
            Vec3 side = new Vec3(-dir.z, 0, dir.x).scale(HALF);
            Vec3 a = new Vec3(origin.x, star.floorY() + 0.1, origin.z), b = a.add(dir.scale(length));
            line(level, a.add(side), b.add(side), HollowStarRig.P_SPARK, 1.0);
            line(level, a.subtract(side), b.subtract(side), HollowStarRig.P_SPARK, 1.0);
        }

        @Override
        void fired(ServerLevel level, List<Player> players, int t) {
            int roll = rollTicks();
            double along = t <= roll ? t * SPEED : t <= roll + 40 ? length : Math.max(0, length - (t - roll - 40) * SPEED);
            Vec3 drum = new Vec3(origin.x, star.floorY() + 1.5, origin.z).add(dir.scale(along));
            level.sendParticles(HollowStarRig.fx(HollowStarRig.P_SPARK), drum.x, drum.y, drum.z, 6, 1.2, 1.2, 1.2, 0);
            if (t % 8 == 0) lane(level);
            for (Player p : players) {
                Vec3 off = p.position().subtract(drum);
                double ahead = off.x * dir.x + off.z * dir.z, aside = off.x * -dir.z + off.z * dir.x;
                if (Math.abs(ahead) <= 1.5 && Math.abs(aside) <= HALF + 0.3 && p.getY() < drum.y + 1.5) {
                    star.strikes().knock(level, p, 0.35F, "flywheel", drum.subtract(dir), 4.0);
                }
            }
        }
    }

    /** Heat, phase 2: Slag Reef. Globs onto marked spots that harden into 3×3×2 reefs of kiln glass. */
    static final class SlagReef extends Cast {
        final List<Vec3> spots;

        SlagReef(HollowStarEntity star, Vec3 origin, List<Vec3> spots) {
            super(star, origin, 30, 1);
            this.spots = spots;
            sound(HollowStarRig.S_GLOB_SPIT, 1.0F);
        }

        @Override
        void told(ServerLevel level, List<Player> players, int t) {
            if (t % 3 == 0) for (Vec3 s : spots) ring(level, s, 1.5, HollowStarRig.P_MOLTEN);
        }

        @Override
        void fired(ServerLevel level, List<Player> players, int t) {
            for (Vec3 s : spots) {
                for (Player p : players) {
                    if (p.position().distanceTo(s) <= 1.5 + p.getBbWidth() / 2) star.strikes().hit(level, p, 0.25F, "reef");
                }
                BlockPos base = BlockPos.containing(s.x, star.floorY() + 1, s.z);
                for (BlockPos q : BlockPos.betweenClosed(base.offset(-1, 0, -1), base.offset(1, 1, 1))) {
                    if (level.getBlockState(q).isAir()) {
                        star.casts().reefs().place(level, q.immutable(), Blocks.ORANGE_STAINED_GLASS.defaultBlockState(), Long.MAX_VALUE);
                    }
                }
                level.sendParticles(HollowStarRig.fx(HollowStarRig.P_MOLTEN), s.x, s.y + 1, s.z, 20, 1, 0.5, 1, 0.05);
            }
        }
    }

    /** Current, phase 2: Spire Fall. A column of light onto each mark, then a charged spire that stands till the turn. */
    static final class SpireFall extends Cast {
        final List<Vec3> spots;

        SpireFall(HollowStarEntity star, Vec3 origin, List<Vec3> spots) {
            super(star, origin, 40, 1);
            this.spots = spots;
            sound(HollowStarRig.S_SPIRE_WHISTLE, 1.0F);
        }

        @Override
        void told(ServerLevel level, List<Player> players, int t) {
            if (t % 3 != 0) return;
            for (Vec3 s : spots) {
                ring(level, s, 2.0, HollowStarRig.P_ARC);
                level.sendParticles(HollowStarRig.fx(HollowStarRig.P_ARC), s.x, s.y + 6, s.z, 3, 0.2, 5, 0.2, 0);
            }
        }

        @Override
        void fired(ServerLevel level, List<Player> players, int t) {
            for (Vec3 s : spots) {
                for (Player p : players) {
                    if (p.position().distanceTo(s) <= 2.0 + p.getBbWidth() / 2) star.strikes().hit(level, p, 0.30F, "spire");
                }
                star.casts().spire(s.add(0, 2.5, 0));
            }
        }
    }

    /** Light, phase 2: Lens Burn. A spot that follows its target at 0.15 a tick for 120 ticks, out in shade. */
    static final class LensBurn extends Cast {
        final Player target;
        Vec3 spot;

        LensBurn(HollowStarEntity star, Vec3 origin, Player target) {
            super(star, origin, 30, 120);
            this.target = target;
            this.spot = target.position();
            sound(HollowStarRig.S_LENS_FOCUS, 1.0F);
        }

        @Override
        void told(ServerLevel level, List<Player> players, int t) {
            spot = target.position();
            if (t % 3 == 0) level.sendParticles(HollowStarRig.fx(HollowStarRig.P_GLINT), spot.x, spot.y + 0.1, spot.z, 2, 0.1, 0, 0.1, 0);
        }

        @Override
        void fired(ServerLevel level, List<Player> players, int t) {
            Vec3 want = target.isAlive() ? target.position() : spot;
            Vec3 d = want.subtract(spot);
            spot = d.length() <= 0.15 ? want : spot.add(d.normalize().scale(0.15));
            boolean lit = clear(level, origin, spot.add(0, 0.2, 0));
            if (lit) ring(level, spot, 1.5, HollowStarRig.P_GLINT);
            if (t % 10 != 0 || !lit) return;
            for (Player p : players) {
                if (p.position().distanceTo(spot) <= 1.5 + p.getBbWidth() / 2) star.strikes().hit(level, p, 0.06F, "lens");
            }
        }
    }

    /** The {@code n} players farthest from {@code from}. */
    static List<Player> farthest(List<Player> players, Vec3 from, int n) {
        return players.stream().sorted(Comparator.comparingDouble((Player p) -> -p.distanceToSqr(from))).limit(n).toList();
    }
}
