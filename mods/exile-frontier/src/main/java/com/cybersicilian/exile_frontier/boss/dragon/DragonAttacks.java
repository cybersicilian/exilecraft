package com.cybersicilian.exile_frontier.boss.dragon;

import com.cybersicilian.exile_frontier.boss.GroundArc;
import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.layer.LayerRegistry;
import com.cybersicilian.exile_frontier.boss.layer.LayerShot;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Seal's dragon's attacks (docs/bosses/11-ender-dragon.md § Attacks; #2295), fired by {@link DragonSeal}. In the
 * air: the breath bolt and its pool, the stoop down its drawn footprint, the wingbeat's cone, and on a chain the
 * thrash that jerks held cranks and, in phase two, the chain whip. On the ground: the plumb, the snap, and in phase
 * two the coil. Phase two adds the trailing stoop, the Starfall call and the Seal Flood from the portal; Dissonant's
 * Unbound adds the blink and the double stoop. Every blow has a tell at least as long as the plan gives it, and the
 * drawn shape is what hits.
 */
final class DragonAttacks {
    private final DragonSeal f;
    private long nextAt, nextThrashAt, nextFloodAt, nextGroundAt;
    /** A stoop's dive, flown by hand: from, the low point, the way out, and when it starts. */
    private Vec3 diveFrom = Vec3.ZERO, diveLow = Vec3.ZERO, diveOut = Vec3.ZERO;
    private long diveAt = Long.MIN_VALUE, diveTellAt = Long.MIN_VALUE;
    /** The Flood: the bearing the tail quarter is centred on, which way the wall turns, and who it last burned. */
    private double tail;
    private int turn = 1;
    private final Map<UUID, Long> flooded = new HashMap<>();

    DragonAttacks(DragonSeal fight) {
        this.f = fight;
    }

    void woke(long now) {
        nextAt = now + 80;
        nextThrashAt = now + 100;
        nextFloodAt = now + 1000;
    }

    void groundedAt(long now) {
        nextGroundAt = now + 40;
    }

    void cancel() {
        diveAt = Long.MIN_VALUE;
        diveTellAt = Long.MIN_VALUE;
        flooded.clear();
    }

    /** Whether a stoop has the dragon: its climb, its dive or its pull-up. */
    boolean diving(long now) {
        return now >= diveTellAt && now <= diveAt + 24;
    }

    private static ServerPlayer any(List<ServerPlayer> in, RandomSource random) {
        return in.get(random.nextInt(in.size()));
    }

    /** One tick in the air. */
    void tick(ServerLevel level, EnderDragon dragon, long now, List<ServerPlayer> in) {
        if (diving(now)) {
            dive(level, dragon, now);
            return;
        }
        if (in.isEmpty()) return;
        int chains = f.chains(now);
        boolean solo = f.solo(in);
        if (chains > 0 && now >= nextThrashAt && f.director.admit(null, now, 20)) {
            nextThrashAt = now + (solo ? 100 : f.phase() >= 2 ? 50 : 120);
            thrash(level, dragon, now);
            return;
        }
        if (f.phase() >= 2 && chains == 0 && now >= nextFloodAt) {
            nextFloodAt = now + 1000;
            f.dropBlows();
            f.go(DragonSeal.State.PERCH);
            return;
        }
        if (now < nextAt) return;
        RandomSource random = level.random;
        ServerPlayer target = any(in, random);
        List<Runnable> picks = new ArrayList<>();
        picks.add(() -> bolt(level, dragon, target, now, in.size() >= 8 ? any(in, random) : null));
        if (chains == 0) {
            picks.add(() -> stoop(level, dragon, target.position(), now, f.phase() >= 2, false));
            if (f.phase() >= 3) {
                picks.add(() -> blink(level, dragon, target, now, in));
                picks.add(() -> {
                    stoop(level, dragon, target.position(), now, true, false);
                    stoop(level, dragon, target.position(), now, true, true);
                });
            }
        }
        boolean close = false;
        for (ServerPlayer p : in) if (p.distanceToSqr(dragon) <= 20.0 * 20.0) close = true;
        if (close || chains > 0) picks.add(() -> wingbeat(level, dragon, now));
        if (f.phase() >= 2) {
            picks.add(() -> starfall(level, dragon, now, in));
            if (chains > 0) picks.add(() -> whip(level, dragon, now, in));
        }
        if (!f.director.admit(target.getUUID(), now, 30)) return;
        nextAt = now + (f.phase() >= 2 ? 70 + random.nextInt(31) : 80 + random.nextInt(41));
        picks.get(random.nextInt(picks.size())).run();
    }

    /** What runs in every state: nothing of the dragon's own, kept for the fight's order of calls. */
    void always(ServerLevel level, EnderDragon dragon, long now, List<ServerPlayer> in) {
        flooded.values().removeIf(at -> now - at > 200);
    }

    /**
     * The breath bolt: 30 ticks of inhale, then a slow bolt at where the target stood when the tell ended; it bursts
     * into a pool. Hollow's dragon spits its next one at the winch it has learned instead.
     */
    void bolt(ServerLevel level, EnderDragon dragon, ServerPlayer target, long now, ServerPlayer second) {
        BossSound.play(level, dragon.head.position(), "boss.dragon.bolt_inhale", 6.0F, 1.0F);
        int learned = f.guarded();
        List<UUID> ids = new ArrayList<>();
        ids.add(target.getUUID());
        if (second != null && second != target) ids.add(second.getUUID());
        f.windup(30, (lvl, progress) -> lvl.sendParticles(DragonSeal.VIOLET, dragon.head.getX(), dragon.head.getY(), dragon.head.getZ(),
                2, 0.4, 0.4, 0.4, 0.0), () -> {
            if (learned >= 0) {
                Vec3 at = f.winches[learned].top();
                fireBolt(level, dragon, at, () -> f.scorch(level, learned, level.getGameTime()));
                return;
            }
            for (UUID id : ids) {
                if (level.getEntity(id) instanceof ServerPlayer p && p.isAlive()) fireBolt(level, dragon, p.position().add(0, 0.5, 0), () -> {});
            }
        });
    }

    private void fireBolt(ServerLevel level, EnderDragon dragon, Vec3 at, Runnable then) {
        Vec3 from = dragon.head.position();
        Vec3 way = at.subtract(from);
        int life = (int) Math.ceil(way.length() / 1.2) + 10;
        LayerShot.fire(level, LayerRegistry.BREATH_BOLT.get(), from, way.normalize().scale(1.2), life).reach(0.6)
                .trail(ParticleTypes.DRAGON_BREATH)
                .strikes(e -> e instanceof Player p && p.isAlive() && !p.isSpectator(),
                        (shot, hit) -> f.strike(dragon, (Player) hit, "breath_bolt", 0.15F, true))
                .lands((shot, where) -> {
                    f.hazard(level, where, 3.0, 100, 0.05F, "breath_pool", true);
                    BossSound.play(level, where, "boss.dragon.bolt_burst", 2.0F, 1.0F);
                    then.run();
                });
    }

    /** The Last Haul: a bolt at someone on a crank (anyone, if no crank is held). */
    void boltAtACranker(ServerLevel level, EnderDragon dragon, long now, List<ServerPlayer> in) {
        ServerPlayer target = any(in, level.random);
        for (ServerPlayer p : in) {
            for (DragonSeal.Winch w : f.winches) if (f.cranking(w, p, now)) target = p;
        }
        bolt(level, dragon, target, now, null);
    }

    /**
     * The stoop: it climbs, its shadow (the 15×6 footprint along the dive line) lies under the target for 40 ticks,
     * and it dives down the shadow and pulls up. Everyone in the footprint is hit and thrown. The trailing stoop of
     * phase two leaves breath down its line; a second stoop lands 30 ticks later along a crossing line.
     */
    void stoop(ServerLevel level, EnderDragon dragon, Vec3 under, long now, boolean trailing, boolean second) {
        Vec3 from = dragon.position();
        Vec3 flat = new Vec3(under.x - from.x, 0, under.z - from.z);
        Vec3 dir = flat.lengthSqr() < 1.0 ? new Vec3(1, 0, 0) : flat.normalize();
        if (second) dir = new Vec3(-dir.z, 0, dir.x);
        double y = f.ground(level, under.x, under.z);
        Vec3 mid = second ? new Vec3(under.x + dir.x * 4.0, y, under.z + dir.z * 4.0) : new Vec3(under.x, y, under.z);
        Vec3 line = dir;
        GroundLane shadow = new GroundLane(mid.subtract(line.scale(7.5)), mid.add(line.scale(7.5)), 3.0, DragonSeal.VIOLET);
        int tell = second ? 70 : 40;
        if (!second) {
            BossSound.play(level, dragon.position(), "boss.dragon.stoop_screech", 6.0F, 1.0F);
            diveTellAt = now;
            diveAt = now + tell - 12;
            diveFrom = from.add(0, 15.0, 0);
            diveLow = mid.add(0, 3.0, 0);
            diveOut = mid.add(line.scale(30.0)).add(0, 28.0, 0);
        }
        f.windup(tell, shadow, () -> {
            for (ServerPlayer p : f.fighters(level)) {
                if (!DragonSeal.inLane(shadow, p.position()) || Math.abs(p.getY() - mid.y) > 6.0) continue;
                if (f.strike(dragon, p, "dragon_stoop", 0.3F, true)) f.shove(p, mid.subtract(line.scale(2.0)), 1.8, level.getGameTime());
            }
            if (trailing) {
                for (int k = -6; k <= 6; k += 3) f.hazard(level, mid.add(line.scale(k)), 1.6, 100, 0.05F, "breath_pool", true);
            }
        });
    }

    /** Flies a stoop by hand: up for the tell, down the shadow in twelve ticks, out in twelve more. */
    private void dive(ServerLevel level, EnderDragon dragon, long now) {
        if (now < diveAt) {
            f.glide(dragon, diveFrom, 0.5);
            return;
        }
        int t = (int) (now - diveAt);
        Vec3 a = t <= 12 ? diveFrom : diveLow, b = t <= 12 ? diveLow : diveOut;
        double left = Math.max(1, (t <= 12 ? 13 : 25) - t);
        Vec3 to = t <= 12 ? diveLow : diveOut;
        f.glide(dragon, to, dragon.position().distanceTo(to) / left);
        DragonSeal.face(dragon, b.subtract(a));
        if (t >= 24) diveAt = Long.MIN_VALUE;
    }

    /** The wingbeat: a 90° cone 16 deep ahead of its chest shoves everyone in it and knocks gliders down. */
    private void wingbeat(ServerLevel level, EnderDragon dragon, long now) {
        Vec3 at = new Vec3(dragon.getX(), f.ground(level, dragon.getX(), dragon.getZ()), dragon.getZ());
        GroundArc cone = new GroundArc(at, dragon.getYRot() + 180.0F, 0.0, 16.0, 45.0, DragonSeal.LIGHT);
        BossSound.play(level, dragon.position(), "boss.dragon.wingbeat_windup", 4.0F, 1.0F);
        f.windup(20, cone, () -> {
            for (ServerPlayer p : f.fighters(level)) {
                if (!cone.contains(p.position())) continue;
                if (f.strike(dragon, p, "dragon_wingbeat", 0.06F, true)) {
                    f.shove(p, at, 2.2, level.getGameTime());
                    if (p.isFallFlying()) p.stopFallFlying();
                }
            }
        });
    }

    /**
     * The thrash: every latched winch whose crank is held loses 25 haul and jerks its hands; one let go loses 8, and
     * so does one only a shaft was turning.
     */
    private void thrash(ServerLevel level, EnderDragon dragon, long now) {
        BossSound.play(level, dragon.position(), "boss.dragon.thrash_roar", 8.0F, 1.0F);
        f.windup(20, (lvl, progress) -> {
            for (DragonSeal.Winch w : f.winches) {
                if (w.latched(lvl.getGameTime())) lvl.sendParticles(DragonSeal.VIOLET, w.top().x, w.top().y, w.top().z, 3, 0.3, 0.3, 0.3, 0.0);
            }
        }, () -> {
            long at = level.getGameTime();
            for (DragonSeal.Winch w : f.winches) {
                if (!w.latched(at)) continue;
                boolean held = false;
                for (ServerPlayer p : f.fighters(level)) {
                    if (!f.cranking(w, p, at)) continue;
                    held = true;
                    f.strike(dragon, p, "dragon_thrash", 0.04F, false);
                    Vec3 pull = dragon.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(0.9);
                    p.push(pull.x, 0.2, pull.z);
                    p.hurtMarked = true;
                }
                f.haul.thrash(held);
                w.hands.clear();
                w.clutchUntil = at + DragonSeal.CLUTCH; // a Thrash throws a drive's clutch: the shaft counts as let go
            }
        });
    }

    /**
     * The chain whip: it banks, and the taut chain sweeps 45° along the ground the way it banks, pivoting at the
     * winch. The winch end is safe, so hands on the crank are never struck.
     */
    private void whip(ServerLevel level, EnderDragon dragon, long now, List<ServerPlayer> in) {
        DragonSeal.Winch winch = null;
        for (DragonSeal.Winch w : f.winches) if (w.latched(now)) winch = w;
        if (winch == null) return;
        Vec3 pivot = new Vec3(winch.pos.getX() + 0.5, winch.pos.getY(), winch.pos.getZ() + 0.5);
        Vec3 chain = dragon.position().subtract(pivot).multiply(1, 0, 1);
        double len = Math.max(8.0, chain.length());
        float along = (float) Math.toDegrees(Math.atan2(-chain.x, chain.z));
        float bank = level.random.nextBoolean() ? 22.5F : -22.5F;
        GroundArc sweep = new GroundArc(pivot, along + bank, 4.0, len, 22.5, DragonSeal.VIOLET);
        BossSound.play(level, dragon.position(), "boss.dragon.chain_rattle", 4.0F, 1.0F);
        f.windup(30, sweep, () -> {
            for (ServerPlayer p : f.fighters(level)) {
                if (!sweep.contains(p.position()) || Math.abs(p.getY() - pivot.y) > 4.0) continue;
                if (f.strike(dragon, p, "dragon_chain_whip", 0.2F, true)) f.shove(p, pivot, 1.3, level.getGameTime());
            }
        });
    }

    /**
     * The Starfall call: it hangs 40 ticks with its head to the crack, then a ring lies at the feet of two players
     * (one alone, three for eight) for 50 ticks and a star lands in each, leaving a hot crater. A star whose ring
     * holds the grounded dragon hits it for 4% and holds it down 40 ticks longer.
     */
    void starfall(ServerLevel level, EnderDragon dragon, long now, List<ServerPlayer> in) {
        BossSound.play(level, dragon.position(), "boss.dragon.star_call", 8.0F, 1.0F);
        int stars = in.size() <= 1 ? 1 : in.size() >= 8 ? 3 : 2;
        f.windup(40, null, () -> {
            List<ServerPlayer> order = new ArrayList<>(f.fighters(level));
            for (int i = 0; i < stars && !order.isEmpty(); i++) {
                ServerPlayer p = order.remove(level.random.nextInt(order.size()));
                Vec3 at = new Vec3(p.getX(), f.ground(level, p.getX(), p.getZ()), p.getZ());
                f.windup(30, new GroundMark(at, 3.0, DragonSeal.LIGHT), () -> LayerShot.fire(level, LayerRegistry.FALLING_STAR.get(),
                        at.add(0, 60.0, 0), new Vec3(0, -3.0, 0), 20).trail(ParticleTypes.END_ROD));
                f.windup(50, null, () -> {
                    for (ServerPlayer q : f.fighters(level)) {
                        if (DragonSeal.flatBetween(q.position(), at) <= 9.0 && Math.abs(q.getY() - at.y) <= 4.0) {
                            f.strike(dragon, q, "falling_star", 0.3F, false);
                        }
                    }
                    if (f.grounded() && DragonSeal.flatBetween(f.crashAt(), at) <= 7.0 * 7.0) {
                        dragon.setHealth(Math.max(1.0F, dragon.getHealth() - dragon.getMaxHealth() * 0.04F));
                        f.addGround(40);
                    }
                    f.hazard(level, at, 3.0, 200, 0.04F, "star_crater", false);
                    level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.5, at.z, 4, 1.0, 0.3, 1.0, 0.0);
                    BossSound.play(level, at, "boss.dragon.star_land", 4.0F, 1.0F);
                });
            }
        });
    }

    /** Unbound's blink: it bursts into motes, forms again elsewhere in the cylinder, and stoops at once. */
    private void blink(ServerLevel level, EnderDragon dragon, ServerPlayer target, long now, List<ServerPlayer> in) {
        Vec3 c = f.centreVec();
        Vec3 to = c.add(0, 30.0, 0);
        for (int tries = 0; tries < 12; tries++) {
            double a = level.random.nextDouble() * Math.PI * 2, r = 20.0 + level.random.nextDouble() * 30.0;
            Vec3 at = new Vec3(c.x + Math.cos(a) * r, c.y + 28.0, c.z + Math.sin(a) * r);
            boolean clear = true;
            for (ServerPlayer p : in) if (p.distanceToSqr(at) < 64.0) clear = false;
            if (clear) {
                to = at;
                break;
            }
        }
        Vec3 dest = to;
        BossSound.play(level, dragon.position(), "boss.dragon.blink", 6.0F, 1.0F);
        f.windup(25, (lvl, progress) -> lvl.sendParticles(DragonSeal.VIOLET, dest.x, dest.y, dest.z, 8, 3.0, 1.5, 3.0, 0.0), () -> {
            level.sendParticles(ParticleTypes.PORTAL, dragon.getX(), dragon.getY(), dragon.getZ(), 80, 3.0, 1.5, 3.0, 0.3);
            dragon.setPos(dest);
            if (target.isAlive()) stoop(level, dragon, target.position(), level.getGameTime(), true, false);
        });
    }

    /** On the ground: the plumb's circle behind it, the snap ahead of its head, and in phase two the coil and stars. */
    void grounded(ServerLevel level, EnderDragon dragon, long now, List<ServerPlayer> in) {
        if (in.isEmpty() || now < nextGroundAt) return;
        Vec3 heading = DragonSeal.heading(dragon);
        Vec3 body = new Vec3(dragon.getX(), f.crashAt().y - 1.0, dragon.getZ());
        int pick = level.random.nextInt(f.phase() >= 2 ? 4 : 2);
        if (pick == 0 && f.director.admit(null, now, 30)) {
            nextGroundAt = now + 70;
            Vec3 at = body.subtract(heading.scale(7.0));
            BossSound.play(level, at, "boss.dragon.plumb_lift", 4.0F, 1.0F);
            f.windup(30, new GroundMark(at, 4.0, DragonSeal.LIGHT), () -> {
                for (ServerPlayer p : f.fighters(level)) {
                    if (DragonSeal.flatBetween(p.position(), at) <= 16.0 && Math.abs(p.getY() - at.y) <= 5.0) f.strike(dragon, p, "dragon_plumb", 0.25F, true);
                }
            });
        } else if (pick == 1 && f.director.admit(null, now, 12)) {
            nextGroundAt = now + 50;
            Vec3 at = dragon.head.position().add(heading.scale(4.0));
            Vec3 on = new Vec3(at.x, body.y, at.z);
            BossSound.play(level, at, "boss.dragon.snap", 3.0F, 1.0F);
            f.windup(12, new GroundMark(on, 1.5, DragonSeal.VIOLET), () -> {
                for (ServerPlayer p : f.fighters(level)) {
                    if (Math.abs(p.getX() - at.x) <= 1.5 && Math.abs(p.getZ() - at.z) <= 1.5 && Math.abs(p.getY() - on.y) <= 4.0) {
                        f.strike(dragon, p, "dragon_snap", 0.18F, true);
                    }
                }
            });
        } else if (pick == 2 && f.director.admit(null, now, 30)) {
            nextGroundAt = now + 80;
            GroundArc ring = new GroundArc(body, 0.0F, 4.0, 12.0, 180.0, DragonSeal.LIGHT);
            BossSound.play(level, body, "boss.dragon.coil_rumble", 4.0F, 1.0F);
            f.windup(30, ring, () -> {
                for (ServerPlayer p : f.fighters(level)) {
                    double d = DragonSeal.flatBetween(p.position(), body);
                    if (d >= 16.0 && d <= 144.0 && Math.abs(p.getY() - body.y) <= 4.0 && f.strike(dragon, p, "dragon_coil", 0.22F, true)) {
                        f.shove(p, body, 1.6, level.getGameTime());
                    }
                }
            });
        } else if (pick == 3 && f.director.admit(null, now, 40)) {
            nextGroundAt = now + 120;
            starfall(level, dragon, now, in);
        }
    }

    /**
     * The Seal Flood: it lands on the portal and rears for 60 ticks while wisps show where the sweep starts and which
     * way it turns; then a breath wall sweeps 270° at 60° a second out to 40 blocks. The quarter behind its tail is
     * never swept and its pools go as the tell starts. A ridge, a winch or any wall between you and the portal stops
     * the breath.
     */
    void flood(ServerLevel level, EnderDragon dragon, long now, List<ServerPlayer> in) {
        Vec3 perch = f.centreVec().add(0, 1.0, 0);
        if (f.state == DragonSeal.State.PERCH) {
            if (f.glide(dragon, perch, 1.5) || f.stateTicks > 120) {
                tail = level.random.nextDouble() * Math.PI * 2;
                turn = level.random.nextBoolean() ? 1 : -1;
                f.hazards.removeIf(h -> h.breath() && Math.abs(wrap(bearing(perch, h.at()) - tail)) <= Math.PI / 4);
                BossSound.play(level, perch, "boss.dragon.flood_inhale", 8.0F, 1.0F);
                f.go(DragonSeal.State.FLOOD);
            }
            return;
        }
        f.glide(dragon, perch, 1.0);
        double start = tail + turn * Math.PI / 4;
        int t = f.stateTicks;
        if (t <= 60) { // the tell: wisps at the sweep's start, stepping the way it will turn
            double a = start + turn * Math.toRadians(8.0) * (t % 10) / 10.0;
            DragonSeal.face(dragon, new Vec3(Math.cos(start), 0, Math.sin(start)));
            for (int r = 4; r <= 40; r += 3) {
                level.sendParticles(DragonSeal.VIOLET, perch.x + Math.cos(a) * r, perch.y + 0.5, perch.z + Math.sin(a) * r, 1, 0.1, 0.3, 0.1, 0.0);
            }
            return;
        }
        double swept = Math.toRadians(3.0) * (t - 60);
        double at = start + turn * swept;
        DragonSeal.face(dragon, new Vec3(Math.cos(at), 0, Math.sin(at)));
        for (int r = 3; r <= 40; r += 2) {
            level.sendParticles(ParticleTypes.DRAGON_BREATH, perch.x + Math.cos(at) * r, perch.y + 1.0, perch.z + Math.sin(at) * r, 2, 0.3, 1.0, 0.3, 0.0);
        }
        for (ServerPlayer p : in) {
            if (DragonSeal.flatBetween(p.position(), perch) > 40.0 * 40.0 || p.getY() > perch.y + 8.0) continue;
            if (Math.abs(wrap(bearing(perch, p.position()) - at)) > Math.toRadians(5.0)) continue;
            if (now - flooded.getOrDefault(p.getUUID(), Long.MIN_VALUE / 2) < 10) continue;
            Vec3 eye = perch.add(0, 1.5, 0);
            HitResult wall = level.clip(new ClipContext(eye, p.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (wall.getType() != HitResult.Type.MISS) continue;
            flooded.put(p.getUUID(), now);
            f.strike(dragon, p, "seal_flood", 0.08F, false);
        }
        if (swept >= Math.toRadians(270.0)) {
            nextAt = now + 60;
            f.go(DragonSeal.State.FLY);
        }
    }

    private static double bearing(Vec3 from, Vec3 to) {
        return Math.atan2(to.z - from.z, to.x - from.x);
    }

    private static double wrap(double angle) {
        double a = angle % (Math.PI * 2);
        if (a > Math.PI) a -= Math.PI * 2;
        if (a < -Math.PI) a += Math.PI * 2;
        return a;
    }
}
