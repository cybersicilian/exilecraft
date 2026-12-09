package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile.rules.boss.Lee;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Gale Orrery's gusts (#2164, split out of {@link GaleOrreryEntity}): the sweeping gust on its own beat, told a
 * second early by a stream of wind through everyone in reach and the vane settling on its bearing; the shove itself,
 * braced against by crouching and sheltered from by lee ({@link Lee}); and in a Hollow world the gust aimed at whoever
 * stands still. The Orrery ticks it from its AI step.
 */
final class OrreryGusts {
    private static final BossParticles.Set FX = BossParticles.of("gale_orrery");
    /** Hollow: ticks a player may stand still on the ground before a gust is aimed at them. */
    private static final int STILL_TICKS = 60;
    private static final int AIMED_TELEGRAPH_TICKS = 15;

    private final GaleOrreryEntity orrery;
    private int gustTimer;
    /** The horizontal direction the next sweeping gust blows, chosen when its telegraph starts. */
    private Vec3 gustDir = new Vec3(1, 0, 0);
    /** Hollow: how long each player has stood still on the ground, and where. */
    private final Map<UUID, Integer> stillFor = new HashMap<>();
    private final Map<UUID, Vec3> lastSeenAt = new HashMap<>();
    /** Hollow: gusts aimed at one player, ticks until each lands. */
    private final Map<UUID, Integer> aimed = new HashMap<>();

    OrreryGusts(GaleOrreryEntity orrery) {
        this.orrery = orrery;
    }

    /** Ticks between gusts in the Orrery's phase. */
    int period() {
        return switch (orrery.phase()) {
            case 1 -> 80;
            case 2 -> 70;
            default -> 60;
        };
    }

    /** A gust's tell is under way: no string starts over it. */
    boolean told(int period) {
        return gustTimer > period - GaleOrreryEntity.TELEGRAPH_TICKS;
    }

    /**
     * The gust clock: a tell starts on its beat (held back while the vane is on a lance or a string runs, and while the
     * director has two tells in the air), streams through the players, and the gust lands; then the vane lance's tick.
     */
    void tick(ServerLevel level, long now, int period) {
        int tell = period - GaleOrreryEntity.TELEGRAPH_TICKS;
        gustTimer++;
        if (gustTimer == tell && (orrery.lance().aiming(now) || orrery.engaged(now))) {
            gustTimer -= 5; // the vane is on a lance, or a string is under way: gusts blow between strings
        } else if (gustTimer == tell && !orrery.director().admit(null, now, GaleOrreryEntity.TELEGRAPH_TICKS)) {
            gustTimer -= 10; // two tells already in the air: try again half a second later
        } else if (gustTimer == tell) {
            double a = orrery.getRandom().nextDouble() * Math.PI * 2.0;
            gustDir = new Vec3(Math.cos(a), 0, Math.sin(a));
            orrery.pointVane((float) (Mth.atan2(-gustDir.x, gustDir.z) * Mth.RAD_TO_DEG));
            orrery.cue(GaleOrreryEntity.GUST_WINDUP_CUE);
            orrery.playSound(SoundEvents.ELYTRA_FLYING, 3.0F, 1.4F);
        }
        if (gustTimer > tell && gustTimer < period && gustTimer % 4 == 0) {
            telegraph(level, period - gustTimer);
        }
        if (gustTimer >= period) {
            orrery.cue(GaleOrreryEntity.GUST_CUE);
            gust(level);
            gustTimer = 0;
        }
        orrery.lance().tick(level, gustTimer, tell);
    }

    /**
     * A stream of wind through each player along the coming gust's direction, so you can see which way to lean; none
     * through anyone who will stand in a gimbal gap's still air when it lands, {@code ahead} ticks from now.
     */
    private void telegraph(ServerLevel level, int ahead) {
        for (Player p : orrery.playersInReach()) {
            if (OrreryRings.inCalm(orrery, p, ahead)) continue;
            for (int i = -3; i <= 3; i++) {
                double x = p.getX() - gustDir.x * 4.0 + gustDir.z * i * 0.6;
                double z = p.getZ() - gustDir.z * 4.0 - gustDir.x * i * 0.6;
                // Count 0 makes the offsets a velocity, so the particles stream the way the gust will blow.
                level.sendParticles(FX.get("gale"), x, p.getY() + 0.3 + (i & 1) * 0.6, z, 0,
                        gustDir.x, 0.0, gustDir.z, 0.5);
            }
        }
        level.sendParticles(FX.get("gale"), orrery.getX(), orrery.getY() + 1.0, orrery.getZ(), 6, 1.5, 0.5, 1.5, 0.02);
    }

    /** The sweeping gust: shoves everyone in reach along {@link #gustDir}, but for anyone in a gimbal gap's still air. */
    private void gust(ServerLevel level) {
        orrery.playSound(SoundEvents.PHANTOM_SWOOP, 5.0F, 0.5F);
        double strength = (orrery.phase() == 1 ? 1.4 : 1.8) * orrery.gustShare();
        for (Player p : orrery.playersInReach()) {
            if (OrreryRings.inCalm(orrery, p, 0)) continue;
            shove(level, p, gustDir, strength, false);
        }
    }

    /**
     * Pushes one player along {@code dir}. Crouching on the ground braces against most of it, unless the gust ignores
     * bracing; lee shelters from nearly all of it; weight (knockback resistance) takes off its share.
     */
    private void shove(ServerLevel level, Player p, Vec3 dir, double strength, boolean ignoresBrace) {
        double share = shoveShare(p, dir, ignoresBrace);
        if (share <= 0.0) {
            return;
        }
        double s = strength * share;
        p.setDeltaMovement(p.getDeltaMovement().add(dir.x * s, 0.35 * share, dir.z * s)); // the lift falls with the shove
        if (p instanceof ServerPlayer) {
            p.hurtMarked = true; // makes the server send the new motion to the player's client
        }
        level.sendParticles(FX.get("gale"), p.getX(), p.getY() + 1.0, p.getZ(), 1, 0, 0, 0, 0);
        level.sendParticles(FX.get("gale"), p.getX(), p.getY() + 0.5, p.getZ(), 0, dir.x, 0.1, dir.z, 0.8);
    }

    /** The share of a gust along {@code dir} that reaches {@code p}: bracing, lee and weight, by the {@link Lee} rule. */
    double shoveShare(Player p, Vec3 dir, boolean ignoresBrace) {
        double weight = p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        return Lee.shove(p.onGround() && p.isShiftKeyDown(), inLee(p, dir), ignoresBrace, weight);
    }

    /**
     * Whether {@code p} is in lee of a wind blowing along {@code dir}: a ray from their chest, {@link Lee#RAY} blocks
     * upwind, meets a solid block or a body big enough to stand behind (a planet, the Orrery, a contraption, a servant,
     * another player). Items, orbs and projectiles don't count.
     */
    boolean inLee(Player p, Vec3 dir) {
        Vec3 from = p.position().add(0, p.getBbHeight() * 0.6, 0);
        Vec3 to = from.subtract(dir.normalize().scale(Lee.RAY));
        if (orrery.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p))
                .getType() == HitResult.Type.BLOCK) {
            return true;
        }
        for (Entity e : orrery.level().getEntities(p, new AABB(from, to).inflate(1.0), OrreryGusts::shelters)) {
            if (e.getBoundingBox().clip(from, to).isPresent()) {
                return true;
            }
        }
        return false;
    }

    private static boolean shelters(Entity e) {
        return !(e instanceof ItemEntity || e instanceof ExperienceOrb || e instanceof Projectile) && !e.isSpectator()
                && e.getBbWidth() >= 0.5F;
    }

    /** Hollow: a player who braces still on the ground for three seconds gets a gust aimed straight at them. */
    void punishStillness(ServerLevel level) {
        List<Player> players = orrery.playersInReach();
        for (Player p : players) {
            UUID id = p.getUUID();
            Vec3 last = lastSeenAt.put(id, p.position());
            boolean still = p.onGround() && last != null && last.distanceToSqr(p.position()) < 0.0025;
            int ticks = still ? stillFor.getOrDefault(id, 0) + 1 : 0;
            if (ticks >= STILL_TICKS && !aimed.containsKey(id)) {
                aimed.put(id, AIMED_TELEGRAPH_TICKS);
                orrery.playSound(SoundEvents.PHANTOM_FLAP, 3.0F, 0.6F);
                ticks = 0;
            }
            stillFor.put(id, ticks);
        }
        Vec3 from = orrery.position();
        for (Iterator<Map.Entry<UUID, Integer>> it = aimed.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Integer> e = it.next();
            Player p = players.stream().filter(q -> q.getUUID().equals(e.getKey())).findFirst().orElse(null);
            if (p == null) {
                it.remove();
                continue;
            }
            Vec3 at = p.position().subtract(from);
            Vec3 dir = new Vec3(at.x, 0, at.z);
            dir = dir.lengthSqr() < 1.0E-4 ? gustDir : dir.normalize();
            int left = e.getValue() - 1;
            if (left <= 0) {
                it.remove();
                // Aimed gusts ignore the brace, that is the point of them; lee still shelters.
                shove(level, p, dir, 2.0 * orrery.gustShare(), true);
                orrery.playSound(SoundEvents.PHANTOM_SWOOP, 5.0F, 0.7F);
            } else {
                e.setValue(left);
                // A line of wind from the Orrery down to the player it has picked out.
                for (int i = 0; i < 8; i++) {
                    Vec3 point = from.add(p.position().subtract(from).scale(i / 8.0));
                    level.sendParticles(FX.get("gale"), point.x, point.y + 1.0, point.z, 1, 0.1, 0.1, 0.1, 0.0);
                }
            }
        }
        if (orrery.tickCount % 200 == 0) {
            // Forget players who have left the fight.
            stillFor.keySet().removeIf(id -> players.stream().noneMatch(p -> p.getUUID().equals(id)));
            lastSeenAt.keySet().retainAll(stillFor.keySet());
        }
    }
}
