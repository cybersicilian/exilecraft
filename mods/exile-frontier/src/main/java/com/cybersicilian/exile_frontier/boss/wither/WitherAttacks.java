package com.cybersicilian.exile_frontier.boss.wither;

import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.layer.LayerRegistry;
import com.cybersicilian.exile_frontier.boss.layer.LayerShot;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Wither's attacks that are ours (docs/bosses/10-wither.md § Attacks; #2293), fired by {@link WitherTithe}: the
 * soul skull that hunts the farthest player, the grave sweep that answers crowding, and in phase two the leading ash
 * volley, the reckoning gaze down a diagonal and the grave dive at the closest pair. Phase one's plain ash volley is
 * left to the Wither's own skulls (vanilla's, as Wither: Reincarnated tunes them); the layer fires ash skulls itself
 * only in the Collection and the leading volley. In Dissonant's last quarter the two side heads fly on their own.
 * Nothing here aims at whoever holds a brand: the ash head takes the nearest player, the soul head the farthest, the
 * tail and the dive answer crowding.
 */
final class WitherAttacks {
    private final WitherTithe f;
    private long nextSoul, nextVolley, nextGaze, nextDive, nextHeadVolley, nextHeadSoul;
    private int crowd;
    private boolean sweeping;
    /** A gaze's beam while it burns: its lanes' directions, when it ends, and who it has burned. */
    private final List<Vec3> beam = new ArrayList<>();
    private long beamUntil;
    private final Set<UUID> burned = new HashSet<>();
    /** The dive under way: where from, where to, how far along, how many more follow, and who it has struck. */
    private Vec3 diveFrom = Vec3.ZERO, diveTo = Vec3.ZERO;
    private int divesLeft;
    private final Set<UUID> struck = new HashSet<>();
    private @Nullable LayerShot ashHead, soulHead;

    WitherAttacks(WitherTithe fight) {
        this.f = fight;
    }

    void phaseTwo(long now) {
        nextVolley = now + 100;
        nextGaze = now + 160;
        nextDive = now + 240;
        nextSoul = now + 60;
    }

    void cancel(ServerLevel level) {
        beam.clear();
        if (ashHead != null) ashHead.discard();
        if (soulHead != null) soulHead.discard();
        ashHead = null;
        soulHead = null;
    }

    static ServerPlayer nearest(List<ServerPlayer> in, Vec3 to) {
        ServerPlayer best = in.get(0);
        for (ServerPlayer p : in) if (p.distanceToSqr(to) < best.distanceToSqr(to)) best = p;
        return best;
    }

    private static List<ServerPlayer> farthestFirst(List<ServerPlayer> in, Vec3 from) {
        List<ServerPlayer> order = new ArrayList<>(in);
        order.sort((a, b) -> Double.compare(b.distanceToSqr(from), a.distanceToSqr(from)));
        return order;
    }

    /** A side head's place on the yoke: -1 the ash head (its left), 1 the soul head. */
    static Vec3 head(WitherBoss wither, int side) {
        double yaw = Math.toRadians(wither.yBodyRot);
        return wither.position().add(Math.cos(yaw) * 1.3 * side, 2.2, Math.sin(yaw) * 1.3 * side);
    }

    /** The fight's own attacks, one tick, while the Wither is free. */
    void tick(ServerLevel level, WitherBoss wither, long now, List<ServerPlayer> in) {
        if (in.isEmpty()) return;
        int close = 0;
        for (ServerPlayer p : in) if (near(p, wither.position(), 6.0)) close++;
        crowd = close >= 2 ? crowd + 1 : 0;
        if (crowd >= 40 && !sweeping && f.director.admit(null, now, 25)) {
            crowd = 0;
            sweep(level, wither, now);
        }
        if (now >= nextSoul) {
            List<ServerPlayer> far = farthestFirst(in, wither.position());
            if (f.director.admit(far.get(0).getUUID(), now, 20)) {
                nextSoul = now + (f.phase() == 1 ? 200 : 170);
                soulSkull(level, wither, far.get(0), null);
                if (f.phase() >= 2 && far.size() >= 2) soulSkull(level, wither, far.get(1), null);
            }
        }
        if (f.phase() < 2) return;
        if (now >= nextVolley) {
            ServerPlayer target = nearest(in, wither.position());
            if (f.director.admit(target.getUUID(), now, 20)) {
                nextVolley = now + 150;
                ashVolley(level, wither, target, 5, 5, true, null);
            }
        }
        if (now >= nextGaze && beam.isEmpty() && f.director.admit(null, now, 40)) {
            nextGaze = now + 260;
            nextDive = Math.max(nextDive, now + 80); // the gaze and the dive never land together
            gaze(level, wither, now, in);
        }
        if (now >= nextDive && beam.isEmpty() && f.director.admit(null, now, 30)) {
            nextDive = now + 300;
            nextGaze = Math.max(nextGaze, now + 110);
            divesLeft = f.phase() >= 3 ? 2 : 1;
            startDive(level, wither, in);
        }
    }

    /** What runs in every state: a gaze that is burning, and the severed heads. */
    void always(ServerLevel level, WitherBoss wither, long now, List<ServerPlayer> in) {
        if (!beam.isEmpty()) {
            if (now >= beamUntil) {
                beam.clear();
            } else {
                Vec3 c = f.centreVec();
                for (Vec3 d : beam) {
                    for (int k = -18; k <= 18; k += 2) {
                        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, c.x + d.x * k, c.y + 0.3, c.z + d.z * k, 2, 0.4, 0.4, 0.4, 0.01);
                    }
                    for (ServerPlayer p : in) {
                        Vec3 rel = p.position().subtract(c);
                        if (Math.abs(rel.x * d.z - rel.z * d.x) <= 1.0 && burned.add(p.getUUID())) {
                            f.strike(wither, p, "wither_gaze", 0.35F, false);
                        }
                    }
                }
            }
        }
        heads(level, wither, now, in);
    }

    private static boolean near(Entity e, Vec3 to, double reach) {
        double dx = e.getX() - to.x, dz = e.getZ() - to.z;
        return dx * dx + dz * dz <= reach * reach && Math.abs(e.getY() - to.y) <= 8.0;
    }

    /** One slow soul skull that homes on {@code target}; two hits knock it out of the air. */
    void soulSkull(ServerLevel level, WitherBoss wither, ServerPlayer target, @Nullable Supplier<Vec3> from) {
        UUID id = target.getUUID();
        BossSound.play(level, wither.position(), "boss.wither.soul_wail", 3.0F, 1.0F);
        f.windup(20, null, () -> {
            Vec3 at = from == null ? head(wither, 1) : from.get();
            if (!(level.getEntity(id) instanceof ServerPlayer quarry) || !quarry.isAlive()) return;
            Vec3 way = quarry.getEyePosition().subtract(at).normalize().scale(0.35);
            LayerShot.fire(level, LayerRegistry.SOUL_SKULL.get(), at, way, 120).homing(id, 3.0).shootable(2).reach(0.4)
                    .trail(ParticleTypes.SOUL_FIRE_FLAME)
                    .strikes(e -> e instanceof Player p && p.isAlive() && !p.isSpectator(),
                            (shot, hit) -> f.strike(wither, (Player) hit, "soul_skull", 0.2F, true))
                    .lands((shot, where) -> {
                        level.sendParticles(ParticleTypes.SOUL, where.x, where.y, where.z, 12, 0.4, 0.4, 0.4, 0.03);
                        f.skullTouched(level, BlockPos.containing(where));
                    });
        });
    }

    /**
     * Ash skulls at {@code target}: {@code count} of them, {@code gap} ticks apart, each aimed where the player is when
     * it fires, or with {@code leading} where they will be if they hold their course. Each bursts 1.5 blocks wide.
     */
    void ashVolley(ServerLevel level, WitherBoss wither, ServerPlayer target, int count, int gap, boolean leading,
            @Nullable Supplier<Vec3> from) {
        UUID id = target.getUUID();
        float share = leading ? 0.1F : 0.12F;
        BossSound.play(level, wither.position(), "boss.wither.ash_charge", 2.0F, leading ? 0.8F : 1.0F);
        for (int i = 0; i < count; i++) {
            f.windup(20 + i * gap, null, () -> {
                if (!(level.getEntity(id) instanceof ServerPlayer quarry) || !quarry.isAlive()) return;
                Vec3 at = from == null ? head(wither, -1) : from.get();
                Vec3 aim = quarry.position().add(0, 0.9, 0);
                if (leading) {
                    Vec3 step = f.step.getOrDefault(id, Vec3.ZERO);
                    aim = aim.add(step.x * aim.distanceTo(at) / 0.9, 0, step.z * aim.distanceTo(at) / 0.9);
                }
                Vec3 way = aim.subtract(at).normalize().scale(0.9);
                LayerShot.fire(level, LayerRegistry.ASH_SKULL.get(), at, way, 60).reach(0.3).trail(ParticleTypes.LARGE_SMOKE)
                        .strikes(e -> e instanceof Player p && p.isAlive() && !p.isSpectator(), (shot, hit) -> {})
                        .lands((shot, where) -> {
                            level.sendParticles(ParticleTypes.EXPLOSION, where.x, where.y, where.z, 1, 0.0, 0.0, 0.0, 0.0);
                            for (ServerPlayer p : f.fighters(level)) {
                                if (p.getBoundingBox().distanceToSqr(where) <= 1.5 * 1.5 && f.strike(wither, p, "ash_skull", share, true)) {
                                    f.deny(p, 60);
                                }
                            }
                            f.skullTouched(level, BlockPos.containing(where));
                        });
            });
        }
    }

    /** The grave sweep: everything within six blocks but the 60° wedge under its face. */
    private void sweep(ServerLevel level, WitherBoss wither, long now) {
        sweeping = true;
        Vec3 at = new Vec3(wither.getX(), f.floor(), wither.getZ());
        float yaw = wither.yBodyRot;
        BossSound.play(level, wither.position(), "boss.wither.tail_coil", 2.0F, 1.0F);
        f.windup(25, new GroundMark(at, 6.0, WitherTithe.ASH), () -> {
            sweeping = false;
            Vec3 face = Vec3.directionFromRotation(0.0F, yaw);
            for (ServerPlayer p : f.fighters(level)) {
                if (!near(p, at, 6.0)) continue;
                Vec3 to = new Vec3(p.getX() - at.x, 0, p.getZ() - at.z);
                if (to.lengthSqr() > 0.01 && to.normalize().dot(face) >= Math.cos(Math.toRadians(30.0))) continue;
                if (f.strike(wither, p, "wither_sweep", 0.18F, true) && !f.director.inGrace(p.getUUID(), level.getGameTime())) {
                    p.knockback(1.8, at.x - p.getX(), at.z - p.getZ());
                    p.hurtMarked = true;
                    f.director.grace(p.getUUID(), level.getGameTime());
                }
            }
        });
    }

    void sweepIfCrowded(ServerLevel level, WitherBoss wither, long now, List<ServerPlayer> in) {
        int close = 0;
        for (ServerPlayer p : in) if (near(p, wither.position(), 6.0)) close++;
        if (close >= 2 && !sweeping) sweep(level, wither, now);
    }

    /**
     * The reckoning gaze: a strip two blocks wide across the whole court through the dais, on the diagonal through the
     * quadrant that holds the most players, never along a furrow. In the Last Count both diagonals burn.
     */
    private void gaze(ServerLevel level, WitherBoss wither, long now, List<ServerPlayer> in) {
        int[] count = new int[4];
        Vec3 c = f.centreVec();
        for (ServerPlayer p : in) count[(p.getX() >= c.x ? 1 : 0) + (p.getZ() >= c.z ? 2 : 0)]++;
        int best = 0;
        for (int q = 1; q < 4; q++) if (count[q] > count[best]) best = q;
        double s = Math.sqrt(0.5);
        Vec3 through = new Vec3((best & 1) != 0 ? s : -s, 0, (best & 2) != 0 ? s : -s);
        List<Vec3> lanes = new ArrayList<>();
        lanes.add(through);
        if (f.phase() >= 3) lanes.add(new Vec3(through.x, 0, -through.z));
        BossSound.play(level, wither.position(), "boss.wither.gaze_hum", 4.0F, 1.0F);
        for (int i = 0; i < lanes.size(); i++) {
            Vec3 d = lanes.get(i);
            Runnable land = i > 0 ? () -> {} : () -> {
                beam.clear();
                beam.addAll(lanes);
                burned.clear();
                beamUntil = level.getGameTime() + 20;
            };
            f.windup(40, new GroundLane(c.subtract(d.scale(18)), c.add(d.scale(18)), 1.0, WitherTithe.GOLD), land);
        }
    }

    /** The grave dive's tell: it rises two blocks and marks a line through the midpoint of the closest pair. */
    private void startDive(ServerLevel level, WitherBoss wither, List<ServerPlayer> in) {
        Vec3 mid = in.get(0).position();
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < in.size(); i++) {
            for (int j = i + 1; j < in.size(); j++) {
                double d = in.get(i).distanceToSqr(in.get(j));
                if (d < bestD) {
                    bestD = d;
                    mid = in.get(i).position().add(in.get(j).position()).scale(0.5);
                }
            }
        }
        f.go(WitherTithe.State.DIVE, wither);
        diveFrom = wither.position().add(0, 2.0, 0);
        Vec3 flat = new Vec3(mid.x - diveFrom.x, 0, mid.z - diveFrom.z);
        Vec3 way = flat.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : flat.normalize();
        diveTo = new Vec3(mid.x + way.x * 3.0, f.floor() + 0.3, mid.z + way.z * 3.0);
        struck.clear();
        BossSound.play(level, wither.position(), "boss.wither.dive_draw", 3.0F, 1.0F);
        Vec3 from = new Vec3(diveFrom.x, f.floor(), diveFrom.z), to = new Vec3(diveTo.x, f.floor(), diveTo.z);
        f.windup(30, new GroundLane(from, to, 1.5, WitherTithe.ASH), () -> {});
    }

    /** The dive itself, driven by the fight while it is in the DIVE state. */
    void dive(ServerLevel level, WitherBoss wither, long now, List<ServerPlayer> in) {
        if (f.stateTicks <= 30) {
            WitherTithe.fly(wither, diveFrom, 0.15);
            return;
        }
        boolean there = WitherTithe.fly(wither, diveTo, 1.2);
        Vec3 way = diveTo.subtract(diveFrom);
        for (ServerPlayer p : in) {
            if (!near(p, wither.position(), 2.2) || !struck.add(p.getUUID())) continue;
            if (f.strike(wither, p, "wither_dive", 0.25F, true) && !f.director.inGrace(p.getUUID(), now)) {
                // knocked sideways, off its line
                double side = (p.getX() - wither.getX()) * way.z - (p.getZ() - wither.getZ()) * way.x >= 0 ? 1.0 : -1.0;
                p.knockback(1.2, -way.z * side, way.x * side);
                p.hurtMarked = true;
                f.director.grace(p.getUUID(), now);
            }
        }
        if (!there) return;
        if (--divesLeft > 0 && !in.isEmpty()) {
            startDive(level, wither, in);
        } else {
            f.go(WitherTithe.State.GROUNDED, wither);
        }
    }

    /** Dissonant's Last Count: the ash head and the soul head tear off the yoke and fly on their own. */
    void tearHeads(ServerLevel level, WitherBoss wither) {
        ashHead = LayerShot.fire(level, LayerRegistry.SEVERED_ASH_HEAD.get(), head(wither, -1), Vec3.ZERO, 20 * 60 * 20)
                .shootable(8).trail(ParticleTypes.SMOKE);
        soulHead = LayerShot.fire(level, LayerRegistry.SEVERED_SOUL_HEAD.get(), head(wither, 1), Vec3.ZERO, 20 * 60 * 20)
                .shootable(8).trail(ParticleTypes.SOUL_FIRE_FLAME);
        long now = level.getGameTime();
        nextHeadVolley = now + 60;
        nextHeadSoul = now + 100;
    }

    private void heads(ServerLevel level, WitherBoss wither, long now, List<ServerPlayer> in) {
        if (ashHead != null && !ashHead.isAlive()) ashHead = null;
        if (soulHead != null && !soulHead.isAlive()) soulHead = null;
        if (in.isEmpty()) return;
        if (ashHead != null) {
            LayerShot head = ashHead;
            ServerPlayer quarry = nearest(in, head.position());
            hover(head, quarry.position().add(0, 4.0, 0), 5.0);
            if (now >= nextHeadVolley) {
                nextHeadVolley = now + 110;
                ashVolley(level, wither, quarry, 3, 8, false, () -> head.isAlive() ? head.position() : WitherAttacks.head(wither, -1));
            }
        }
        if (soulHead != null) {
            LayerShot head = soulHead;
            ServerPlayer quarry = farthestFirst(in, head.position()).get(0);
            hover(head, quarry.position().add(0, 5.0, 0), 9.0);
            if (now >= nextHeadSoul) {
                nextHeadSoul = now + 170;
                soulSkull(level, wither, quarry, () -> head.isAlive() ? head.position() : WitherAttacks.head(wither, 1));
            }
        }
    }

    private static void hover(LayerShot head, Vec3 over, double keep) {
        Vec3 to = over.subtract(head.position());
        head.steer(to.lengthSqr() > keep * keep ? to.normalize().scale(0.25) : Vec3.ZERO);
    }
}
