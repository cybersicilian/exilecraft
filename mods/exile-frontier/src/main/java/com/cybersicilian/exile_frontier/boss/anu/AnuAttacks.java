package com.cybersicilian.exile_frontier.boss.anu;

import com.cybersicilian.exile_frontier.boss.GroundArc;
import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.anu.AnuEntity.Blow;
import com.cybersicilian.exile_frontier.boss.anu.AnuRig.Act;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Anu's attacks (docs/bosses/27-anu.md § Attacks), each a fair blow through {@code FrontierBoss.windup} with its tell,
 * asked of the {@code AttackDirector} first. Damage is his attack damage (the Ankh Sweep's 22% of an on-band player)
 * times the blow's weight. The tension of the fight: the verb asks the group to crowd his heart side, and these punish
 * crowding.
 * <ul>
 *   <li>Phase 1, the Weighing: the <b>Sun Bolt</b> (a gold bolt from the disc that chains to the nearest other player
 *   within {@link #CHAIN_REACH}, twice), <b>Gore</b> (a tusk lunge down a two-wide lane; gone on a side whose tusk is
 *   broken, and gone with both), <b>Ash of Ages</b> (rings of soul ash rising outward, one after another: jump or stand
 *   in a gap).</li>
 *   <li>Phase 2, Judgement: the <b>Ankh Sweep</b> (a half circle on one arm's side; an arm lost ends its side) and
 *   <b>Weigh the Living</b> (a feather over one player: their blows count double on the beam, whichever side).</li>
 * </ul>
 * His back is a dead angle: no blow reaches behind the beam. <b>Call the Embalmed</b> (phase 1 on) and <b>Bone
 * Revival</b> (phase 2 on) raise adds through {@link AnuAdds}, each with a {@link AnuRig#RAISE_TELL}-tick tell on its own
 * clips, now made (#3099).
 */
final class AnuAttacks {
    enum Move { BOLT, GORE, ASH, SWEEP, WEIGH, CALL, REVIVE }

    static final int REST = 34, REST_LATE = 24;
    /** Weights of his attack damage: the Ankh Sweep is the unit. */
    static final float BOLT = 0.55F, GORE = 0.82F, ASH = 0.45F, SWEEP = 1.0F;
    static final double CHAIN_REACH = 4.0, GORE_LENGTH = 9.0, GORE_HALF = 1.0, SWEEP_OUTER = 7.5;
    static final int CHAIN_HOPS = 2, WEIGH_TICKS = 120;
    /** Ash of Ages: its rings' bands (inner, outer, blocks), each rising this many ticks after the last. */
    static final double[][] ASH_RINGS = {{1.5, 3.5}, {5.5, 7.5}, {9.5, 11.5}, {13.5, 15.5}};
    static final int ASH_EVERY = 12;

    private final AnuEntity anu;
    private int cooldown = 60;

    AnuAttacks(AnuEntity anu) {
        this.anu = anu;
    }

    void tick(ServerLevel level) {
        if (anu.busy()) return;
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        LivingEntity target = anu.getTarget();
        if (target == null || !target.isAlive()) return;
        Move move = pick(target);
        cooldown = move != null && perform(level, move, target) ? (anu.phase() >= 3 ? REST_LATE : REST) : 10;
    }

    private @Nullable Move pick(LivingEntity target) {
        double d = anu.distanceTo(target);
        int phase = anu.phase();
        List<Move> deck = new ArrayList<>();
        add(deck, Move.BOLT, d >= 5.0 ? 3 : 1);
        add(deck, Move.GORE, d <= GORE_LENGTH && canGore() ? 3 : 0);
        add(deck, Move.ASH, 2);
        add(deck, Move.SWEEP, phase >= 2 && d <= SWEEP_OUTER && sweepSide(target) != null ? 3 : 0);
        add(deck, Move.CALL, anu.adds().canCall((ServerLevel) anu.level()) ? 1 : 0);
        add(deck, Move.REVIVE, phase >= 2 && anu.adds().canRevive((ServerLevel) anu.level()) ? 1 : 0);
        add(deck, Move.WEIGH, phase >= 2 && anu.scales().weighed() == null && anu.players(AnuEntity.PRESENT).size() >= 2 ? 1 : 0);
        return deck.isEmpty() ? null : deck.get(anu.getRandom().nextInt(deck.size()));
    }

    private static void add(List<Move> deck, Move move, int weight) {
        for (int i = 0; i < weight; i++) deck.add(move);
    }

    private boolean perform(ServerLevel level, Move move, LivingEntity target) {
        return switch (move) {
            case BOLT -> sunBolt(level, target);
            case GORE -> gore(level, target);
            case ASH -> ashOfAges(level);
            case SWEEP -> ankhSweep(level, target);
            case WEIGH -> weighTheLiving(level);
            case CALL -> raise(level, Act.CALL, () -> anu.adds().call(level));
            case REVIVE -> raise(level, Act.REVIVE, () -> anu.adds().revive(level));
        };
    }

    /** Call the Embalmed and Bone Revival: he lifts his hands over the floor (each its own clip), and the dead climb out. */
    private boolean raise(ServerLevel level, Act act, Runnable land) {
        anu.act(act);
        anu.windUp(AnuRig.RAISE_TELL, null, land);
        level.playSound(null, anu.getX(), anu.getY(), anu.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE, 2.5F, 0.4F);
        return true;
    }

    private long now() {
        return anu.level().getGameTime();
    }

    private boolean canGore() {
        return !anu.parts().broken(AnuRig.TUSK_L) || !anu.parts().broken(AnuRig.TUSK_R);
    }

    // ---- Sun Bolt ----

    /** The disc brightens, his head tilts back (20 ticks); the bolt strikes and leaps on, twice, to anyone close by. */
    private boolean sunBolt(ServerLevel level, LivingEntity target) {
        if (!anu.director().admit(target.getUUID(), now(), AnuRig.BOLT_TELL)) return false;
        anu.face(target.position());
        anu.act(Act.BOLT_WINDUP);
        anu.windUp(AnuRig.BOLT_TELL, null, () -> {
            Vec3 from = anu.discAt();
            Set<LivingEntity> struck = new HashSet<>();
            LivingEntity next = target;
            for (int hop = 0; next != null && hop <= CHAIN_HOPS; hop++) {
                Vec3 to = next.getEyePosition().add(0.0, -0.3, 0.0);
                bolt(level, from, to);
                anu.strike(next, Blow.SUN_BOLT, BOLT, Vec3.ZERO, 0.0);
                struck.add(next);
                from = to;
                next = nearestOther(next, struck);
            }
            level.playSound(null, anu.getX(), anu.getY() + 6.0, anu.getZ(), SoundEvents.TRIDENT_THUNDER.value(),
                    SoundSource.HOSTILE, 1.2F, 1.6F);
        });
        return true;
    }

    private @Nullable LivingEntity nearestOther(LivingEntity from, Set<LivingEntity> struck) {
        LivingEntity best = null;
        double bestD = CHAIN_REACH * CHAIN_REACH;
        for (Player p : anu.players(AnuEntity.PRESENT)) {
            if (struck.contains(p)) continue;
            double d = p.distanceToSqr(from);
            if (d <= bestD) {
                bestD = d;
                best = p;
            }
        }
        return best;
    }

    /** The bolt drawn as a gold sliver trailing soul light, from one point to the next. */
    private static void bolt(ServerLevel level, Vec3 from, Vec3 to) {
        Vec3 step = to.subtract(from);
        int n = Math.max(2, (int) (step.length() * 3.0));
        for (int i = 0; i <= n; i++) {
            Vec3 at = from.add(step.scale(i / (double) n));
            level.sendParticles(AnuRig.fx(AnuRig.P_BOLT), at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0.0);
        }
    }

    // ---- Gore ----

    /** A low tusk lunge down a two-wide lane before him: 16 ticks of tell, then everyone in it is gored and thrown. */
    private boolean gore(ServerLevel level, LivingEntity target) {
        if (!anu.director().admit(target.getUUID(), now(), AnuRig.GORE_TELL)) return false;
        anu.face(target.position());
        Vec3 ahead = anu.facing();
        Vec3 from = anu.position(), to = from.add(ahead.scale(GORE_LENGTH));
        anu.act(Act.GORE);
        anu.windUp(AnuRig.GORE_TELL, new GroundLane(from, to, GORE_HALF, AnuRig.fx(AnuRig.P_ASH)), () -> {
            for (Player p : anu.players(GORE_LENGTH + 1.0)) {
                if (inLane(p.position(), from, ahead, GORE_LENGTH, GORE_HALF + 0.4)) {
                    anu.strike(p, Blow.GORE, GORE, ahead, 1.6);
                }
            }
            level.playSound(null, to.x, to.y, to.z, SoundEvents.RAVAGER_ATTACK, SoundSource.HOSTILE, 2.0F, 0.6F);
        });
        return true;
    }

    private static boolean inLane(Vec3 at, Vec3 from, Vec3 dir, double length, double half) {
        Vec3 off = at.subtract(from);
        double along = off.x * dir.x + off.z * dir.z;
        double across = Math.abs(off.x * dir.z - off.z * dir.x);
        return along >= 0.0 && along <= length && across <= half;
    }

    // ---- Ash of Ages ----

    /** Rings of soul ash rise from the floor one after another, from him outward: each tells 24 ticks; jump or stand in a gap. */
    private boolean ashOfAges(ServerLevel level) {
        if (!anu.director().admit(null, now(), AnuRig.ASH_TELL)) return false;
        anu.act(Act.ASH);
        Vec3 centre = anu.position();
        for (int i = 0; i < ASH_RINGS.length; i++) {
            double inner = ASH_RINGS[i][0], outer = ASH_RINGS[i][1];
            int tell = AnuRig.ASH_TELL + i * ASH_EVERY;
            anu.windUp(tell, new GroundArc(centre, anu.getYRot(), inner, outer, 180.0, AnuRig.fx(AnuRig.P_ASH)), () -> {
                for (Player p : anu.players(outer + 1.0)) {
                    Vec3 off = p.position().subtract(centre);
                    double d = Math.sqrt(off.x * off.x + off.z * off.z);
                    if (d >= inner && d <= outer && p.onGround()) anu.strike(p, Blow.ASH, ASH, off, 0.4);
                }
                level.sendParticles(AnuRig.fx(AnuRig.P_ASH), centre.x, centre.y + 0.2, centre.z, (int) (outer * 8),
                        outer * 0.7, 0.3, outer * 0.7, 0.02);
            });
        }
        return true;
    }

    // ---- Ankh Sweep ----

    /** The side the target stands on, if the arm on that side is whole: his left (true) or right (false). */
    private @Nullable Boolean sweepSide(LivingEntity target) {
        Vec3 hand = Vec3.directionFromRotation(0.0F, anu.getYRot() - 90.0F);
        Vec3 off = target.position().subtract(anu.position());
        boolean left = off.x * hand.x + off.z * hand.z > 0.0;
        String move = left ? Act.SWEEP_L.clip : Act.SWEEP_R.clip;
        if (AnuRig.LIMBS.can(anu.parts(), move)) return left;
        String other = left ? Act.SWEEP_R.clip : Act.SWEEP_L.clip;
        return AnuRig.LIMBS.can(anu.parts(), other) ? !left : null;
    }

    /** A half circle on one arm's side, 22 ticks of tell: duck behind a rib pillar or step past the arm. */
    private boolean ankhSweep(ServerLevel level, LivingEntity target) {
        Boolean left = sweepSide(target);
        if (left == null || !anu.director().admit(target.getUUID(), now(), AnuRig.SWEEP_TELL)) return false;
        float side = anu.getYRot() + (left ? -90.0F : 90.0F); // the arc centred on that arm's side
        Vec3 centre = anu.position();
        GroundArc arc = new GroundArc(centre, side, 0.5, SWEEP_OUTER, 90.0, AnuRig.fx(AnuRig.P_ASH));
        anu.act(left ? Act.SWEEP_L : Act.SWEEP_R);
        anu.windUp(AnuRig.SWEEP_TELL, arc, () -> {
            for (Player p : anu.players(SWEEP_OUTER + 1.0)) {
                if (arc.contains(p.position()) && clear(level, centre, p)) {
                    anu.strike(p, Blow.SWEEP, SWEEP, p.position().subtract(centre), 1.2);
                }
            }
            level.playSound(null, centre.x, centre.y + 2.0, centre.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE,
                    2.5F, 0.5F);
        });
        return true;
    }

    /** No pillar stands between him and {@code p}: a rib pillar is cover from the sweep. */
    private boolean clear(ServerLevel level, Vec3 from, Player p) {
        Vec3 a = from.add(0.0, 1.5, 0.0), b = p.position().add(0.0, 1.0, 0.0);
        return level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, anu))
                .getType() == HitResult.Type.MISS;
    }

    // ---- Weigh the Living ----

    /** He marks one player with a feather over their head: for six seconds their blows count double on the beam. */
    private boolean weighTheLiving(ServerLevel level) {
        List<Player> players = anu.players(AnuEntity.PRESENT);
        if (players.isEmpty()) return false;
        Player marked = players.get(anu.getRandom().nextInt(players.size()));
        anu.face(marked.position());
        anu.act(Act.WEIGH);
        anu.scales().weigh(marked.getUUID(), WEIGH_TICKS);
        level.playSound(null, marked.getX(), marked.getY(), marked.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.HOSTILE, 2.0F, 0.5F);
        return true;
    }

    /** Server, every tick: the feather drifts over the weighed player's head while the mark lasts. */
    void tickHazards(ServerLevel level) {
        if (anu.scales().weighed() == null || level.getGameTime() % 4 != 0) return;
        Player p = level.getPlayerByUUID(anu.scales().weighed());
        if (p != null) level.sendParticles(AnuRig.fx(AnuRig.P_FEATHER), p.getX(), p.getY() + 2.6, p.getZ(), 1, 0.15, 0.05, 0.15, 0.0);
    }
}
