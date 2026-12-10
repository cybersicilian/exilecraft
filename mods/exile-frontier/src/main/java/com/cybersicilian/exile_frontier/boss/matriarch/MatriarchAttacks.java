package com.cybersicilian.exile_frontier.boss.matriarch;

import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterMatriarchEntity.Mode;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Splinter Matriarch's phase-one attacks (docs/bosses/03-splinter-matriarch.md § Attacks), each a fair blow through
 * {@code FrontierBoss.windup}: its tell is its clip, and it lands on the clip's impact frame. One starts at most every
 * {@link #PERIOD} ticks, and every one asks the shared {@code AttackDirector} first.
 *
 * <ul>
 *   <li><b>Shard volley</b> (hanging; a web move, Ian 2026-12-03 "split by stance"): she rears and her spires light for 20 ticks, then each spire still
 *   standing throws one shard, in a 10° fan at one player. A spire broken off is a shard fewer.</li>
 *   <li><b>Drop-bite</b> (hanging, her target under her): a ring 2.5 blocks across marks the floor under the target for
 *   25 ticks while she tucks her legs; then she lets go, lands in it and bites everyone in it, and stays down on the
 *   floor {@link SplinterMatriarchEntity#FLOOR_AFTER_BITE} ticks: the melee window.</li>
 *   <li><b>Bite</b> (on the floor): a ring before her fangs for 20 ticks, then she lunges into it.</li>
 *   <li><b>Pluck</b> and <b>restring</b> (hanging): her strands themselves, {@link MatriarchStrands}.</li>
 * </ul>
 */
final class MatriarchAttacks {
    /** Her own particles (boss_particles/splinter_matriarch.json). */
    private static final BossParticles.Set FX = BossParticles.of("splinter_matriarch");
    /** Ticks from one attack's start to the next's at the soonest. */
    static final int PERIOD = 50;
    static final int VOLLEY_TELL = 20, DROP_TELL = 25, BITE_TELL = 20;
    /** The drop-bite: ticks from letting go to landing, and to the bite (the clip lands at 1.68 s and bites at 1.78 s). */
    static final int DROP_FALL = 9, DROP_BITE = 11;
    /** The floor bite's clip strikes 0.32 s in: it starts this long before the bite lands. */
    private static final int BITE_CLIP = 6;
    /** The drop-bite's ring and the floor bite's reach, in blocks. */
    static final double DROP_RING = 1.25, BITE_RING = 1.5, BITE_REACH = 2.0;
    /** Damage: shares of an on-band player's health (rung 2: about 28 health in Act 1 gear). */
    static final float DROP_DAMAGE = 8.5F, BITE_DAMAGE = 6.0F;
    /** A volley's fan, in degrees between neighbouring shards, and the shards' speed in blocks a tick. */
    private static final float FAN = 2.5F, SPEED = 1.0F;
    /** She drops on a target this near under her, flat. */
    private static final double DROP_REACH = 6.0;

    /** Of all her moves on the web, this share try a pluck before a volley. */
    private static final float PLUCK_CHANCE = 0.4F;

    private final SplinterMatriarchEntity her;
    private final MatriarchStrands strands;
    private int cooldown = 40;
    /** The drop-bite's fall: from where she let go, onto the ring, and ticks into it. */
    private Vec3 dropFrom = Vec3.ZERO, dropTo = Vec3.ZERO;
    private int falling;

    MatriarchAttacks(SplinterMatriarchEntity her) {
        this.her = her;
        this.strands = new MatriarchStrands(her);
    }

    /** Her pluck and restring. */
    MatriarchStrands strands() {
        return strands;
    }

    /** Server, every tick she is free to act: starts an attack when one is due and the director lets it. */
    void tick(ServerLevel level) {
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        LivingEntity target = her.getTarget();
        if (target == null || !target.isAlive() || her.windingUp()) return;
        long now = level.getGameTime();
        if (her.phase() >= 2) { // the swarm (MatriarchSwarm): she moves by shattering now
            cooldown = her.swarm().start(target, now) ? MatriarchSwarm.PERIOD : 10;
            return;
        }
        boolean started = switch (her.mode()) {
            case RIDE -> !her.crawling() && (fromWeb(target, now) || her.strikes().fromWeb(target, now));
            case FLOOR -> her.floorReady() && (fromFloor(target, now) || her.strikes().fromFloor(target, now));
            case WALL -> her.strikes().fromWall(target, now);
            default -> false;
        };
        cooldown = started ? PERIOD : 10;
    }

    private boolean fromWeb(LivingEntity target, long now) {
        Vec3 grip = her.grip();
        double flat = Math.sqrt(Mth.square(target.getX() - grip.x) + Mth.square(target.getZ() - grip.z));
        if (flat < DROP_REACH && target.getY() < her.getY() && target.onGround() && her.getRandom().nextBoolean()
                && admit(target, now, DROP_TELL)) {
            dropBite(target);
            return true;
        }
        if (her.getRandom().nextBoolean() && strands.restring(now)) return true; // a thinned web: she mends it
        if (her.getRandom().nextFloat() < PLUCK_CHANCE && strands.pluck(target, now)) return true;
        if (admit(target, now, VOLLEY_TELL)) {
            volley(target);
            return true;
        }
        return false;
    }

    private boolean fromFloor(LivingEntity target, long now) {
        double d = her.distanceTo(target);
        if (d < BITE_REACH + 1.5 && admit(target, now, BITE_TELL)) {
            bite(target);
            return true;
        }
        return false; // off the web her ranged moves are the strikes' pounce, spit and web
    }

    private boolean admit(LivingEntity target, long now, int tell) {
        return her.director().admit(target.getUUID(), now, tell);
    }

    private void volley(LivingEntity target) {
        her.face(target.position());
        her.act(SplinterMatriarchEntity.Act.VOLLEY);
        Mode from = her.mode();
        her.windUp(VOLLEY_TELL, null, () -> {
            if (her.mode() == from && her.level() instanceof ServerLevel level) fire(level, target, 0);
        });
    }

    /**
     * Each standing spire throws a shard along its place in the fan, at the target's chest, and {@code extra} more
     * come from them in turn (phase two's volley throws two more).
     */
    void fire(ServerLevel level, LivingEntity target, int extra) {
        List<Vec3> spires = new ArrayList<>();
        for (BossPartEntity part : her.parts().hitboxes()) {
            if (part.bone().startsWith("spire_")) spires.add(part.getBoundingBox().getCenter());
        }
        if (spires.isEmpty()) return;
        Vec3 aim = target.position().add(0, target.getBbHeight() * 0.6, 0);
        int shards = spires.size() + extra;
        for (int i = 0; i < shards; i++) {
            Vec3 from = spires.get(i % spires.size());
            Vec3 dir = aim.subtract(from).normalize().yRot((float) Math.toRadians((i - (shards - 1) / 2.0) * FAN));
            MatriarchShard shard = new MatriarchShard(level, her);
            shard.setPos(from.x, from.y, from.z);
            shard.shoot(dir.x, dir.y, dir.z, SPEED, 0.0F);
            level.addFreshEntity(shard);
        }
        level.playSound(null, her.getX(), her.getY(), her.getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE,
                3.0F, 1.6F);
    }

    /** Marks the floor under the target, then lets go and drops into the mark. */
    private void dropBite(LivingEntity target) {
        Vec3 ring = target.position();
        her.face(ring);
        her.act(SplinterMatriarchEntity.Act.DROP_BITE);
        her.windUp(DROP_TELL, new GroundMark(ring, DROP_RING, FX.get("glitter")), () -> {
            if (her.mode() != Mode.RIDE) return; // her strand went out from under her first: she's Dropped instead
            dropFrom = her.position();
            dropTo = ring;
            falling = 0;
            her.loose(Mode.DROP);
            her.windUp(DROP_BITE, null, () -> {
                if (her.level() instanceof ServerLevel level && her.mode() == Mode.FLOOR) {
                    // fangless, the drop only bruises: the landing without the bite (#2059)
                    strike(level, ring, DROP_RING, MatriarchBody.fangless(her) ? DROP_DAMAGE * 0.5F : DROP_DAMAGE, 1.5);
                }
            });
        });
    }

    /** A tick of the drop-bite's fall onto its ring; landed, she is on the floor for the melee window. */
    void fall() {
        her.onWeb(true);
        her.pose(false, false);
        double t = Math.min(1.0, (double) ++falling / DROP_FALL);
        Vec3 at = dropFrom.lerp(dropTo, t * t);
        her.setPos(at.x, at.y, at.z);
        if (falling < DROP_FALL) return;
        her.enter(Mode.FLOOR);
        her.stayDown(SplinterMatriarchEntity.FLOOR_AFTER_BITE);
        her.onWeb(false);
    }

    /** A lunge at what stands before her fangs. */
    void bite(LivingEntity target) {
        her.face(target.position());
        Vec3 ahead = her.position().add(Vec3.directionFromRotation(0.0F, her.getYRot()).scale(BITE_REACH));
        her.windUp(BITE_TELL - BITE_CLIP, new GroundMark(ahead, BITE_RING, FX.get("glitter")), () -> {
            her.act(SplinterMatriarchEntity.Act.BITE);
            her.windUp(BITE_CLIP, null, () -> {
                if (her.level() instanceof ServerLevel level && her.mode() == Mode.FLOOR) {
                    strike(level, ahead, BITE_RING, MatriarchBody.fangless(her) ? BITE_DAMAGE * 0.5F : BITE_DAMAGE, 0.8);
                }
            });
        });
    }

    /** Everyone standing in the ring is bitten and shoved out of it. */
    private void strike(ServerLevel level, Vec3 ring, double radius, float damage, double shove) {
        for (Player p : level.getEntitiesOfClass(Player.class, her.getBoundingBox().inflate(radius + 4.0),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative())) {
            Vec3 off = p.position().subtract(ring);
            double flat = Math.sqrt(off.x * off.x + off.z * off.z);
            if (flat > radius + p.getBbWidth() / 2 || Math.abs(off.y) > 2.0) continue;
            if (p.hurt(BossDamage.blow(her, "splinter_matriarch_bite"), damage)) {
                Vec3 out = flat < 1.0E-3 ? Vec3.directionFromRotation(0.0F, her.getYRot()) : new Vec3(off.x / flat, 0, off.z / flat);
                p.push(out.x * shove * 0.5, 0.3, out.z * shove * 0.5);
                p.hurtMarked = true;
            }
        }
        level.sendParticles(FX.get("sliver"), ring.x, ring.y + 0.3, ring.z, 12, radius * 0.5, 0.1, radius * 0.5, 0.1);
    }
}
