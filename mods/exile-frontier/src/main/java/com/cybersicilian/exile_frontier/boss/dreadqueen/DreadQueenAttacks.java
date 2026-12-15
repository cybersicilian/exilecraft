package com.cybersicilian.exile_frontier.boss.dreadqueen;

import com.cybersicilian.exile_frontier.boss.GroundArc;
import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.dreadqueen.DreadQueenEntity.Blow;
import com.cybersicilian.exile_frontier.boss.dreadqueen.DreadQueenRig.Act;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Dread Queen's attacks (docs/bosses/29-dread-queen.md § Attacks), each a share of an on-band player's health,
 * weighed against Throne's Reach (20%, her largest and her attack damage's unit):
 *
 * <ul>
 *   <li><b>Sweep</b> (16%): a 160° arc from the dais (22 ticks); her reach is short, so stay off the dais. Her sword arm
 *   gone, she sweeps on the left with the staff.</li>
 *   <li><b>Crown Bolt</b> (12%): the skull on her staff lights (20 ticks) and a dark bolt flies straight at a player;
 *   any blow strikes it out of the air ({@link CrownBolt}). A player on a tower of set blocks is its mark before anyone
 *   else, and the block under them crumbles as it is loosed, bolt after bolt, until the tower is down.</li>
 *   <li><b>The Charge</b> (18%): she sends a rider, which wheels into a 4-wide lane across the hall through a player
 *   (26 ticks, a count of three hoofbeats) and gallops it ({@link DreadRiderEntity#charge}). Cross the lane, stand behind
 *   a pillar (the horse pulls up short of it), or set a block in it: a horse cannot cross one, and falls. From the Levy
 *   on, and from the start for eight, a second rider rides a second lane on the same count.</li>
 *   <li><b>Throne's Reach</b> (phase two on, 20%): a line of black light along the floor from her (28 ticks); step across
 *   it sideways.</li>
 * </ul>
 * <b>Command</b> (no blow of its own): she points (24 ticks) and two dread thralls climb from the floor at the walls
 * ({@link DreadThralls}, cap six).
 */
final class DreadQueenAttacks {
    enum Move { SWEEP, BOLT, CHARGE, REACH, COMMAND }

    static final int REST = 34, REST_LATE = 26;
    static final float SWEEP = 0.8F, BOLT = 0.6F, CHARGE = 0.9F, REACH = 1.0F;
    static final double SWEEP_REACH = 7.0, SWEEP_HALF = 80.0, REACH_LENGTH = 24.0, REACH_HALF = 1.0;
    static final int REACH_TELL = 28, CHARGE_TELL = 26;
    /** How far apart two Charge lanes run, at the least. */
    static final double SECOND_LANE = 7.0;

    private final DreadQueenEntity queen;
    private int cooldown = 60;
    /** A Charge's hoofbeats while it is called: ticks into its tell, or -1. */
    private int hoofbeats = -1;

    DreadQueenAttacks(DreadQueenEntity queen) {
        this.queen = queen;
    }

    void tick(ServerLevel level) {
        if (queen.busy()) return;
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        LivingEntity target = queen.getTarget();
        Player tower = queen.towered();
        if (tower != null) { // height: the Crown Bolt, until the tower falls
            cooldown = crownBolt(level, tower) ? REST_LATE : 10;
            return;
        }
        if (target == null || !target.isAlive()) return;
        Move move = pick(target);
        cooldown = move != null && perform(level, move, target) ? (queen.phase() >= 3 ? REST_LATE : REST) : 10;
    }

    private @Nullable Move pick(LivingEntity target) {
        double d = queen.distanceTo(target);
        List<Move> deck = new ArrayList<>();
        add(deck, Move.SWEEP, d <= SWEEP_REACH ? 4 : 0);
        add(deck, Move.BOLT, d > 4.0 ? 2 : 1);
        add(deck, Move.CHARGE, !queen.courts().free().isEmpty() && hoofbeats < 0 ? 3 : 0);
        add(deck, Move.REACH, queen.phase() >= 2 ? 2 : 0);
        add(deck, Move.COMMAND, queen.level() instanceof ServerLevel s && queen.thralls().can(s) ? 2 : 0);
        return deck.isEmpty() ? null : deck.get(queen.getRandom().nextInt(deck.size()));
    }

    private static void add(List<Move> deck, Move move, int weight) {
        for (int i = 0; i < weight; i++) deck.add(move);
    }

    private boolean perform(ServerLevel level, Move move, LivingEntity target) {
        return switch (move) {
            case SWEEP -> sweep(target);
            case BOLT -> crownBolt(level, target);
            case CHARGE -> charge(level, target);
            case REACH -> thronesReach(target);
            case COMMAND -> command(level);
        };
    }

    private long now() {
        return queen.level().getGameTime();
    }

    // ---- Sweep ----

    private boolean sweep(LivingEntity target) {
        if (!queen.director().admit(null, now(), DreadQueenRig.SWEEP_TELL)) return false;
        queen.face(target.position());
        Vec3 centre = queen.position();
        GroundArc arc = new GroundArc(centre, queen.getYRot(), 0.5, SWEEP_REACH, SWEEP_HALF,
                DreadQueenRig.fx(DreadQueenRig.P_ASH));
        boolean left = !DreadQueenRig.LIMBS.can(queen.parts(), Act.SWEEP.clip);
        queen.act(left ? Act.SWEEP_LEFT : Act.SWEEP);
        BossSound.play(queen, "entity.dread_queen.sweep", 2.0F, 1.0F);
        queen.windUp(DreadQueenRig.SWEEP_TELL, arc, () -> {
            for (Player p : queen.players(SWEEP_REACH + 1.0)) {
                if (arc.contains(p.position())) queen.strike(p, Blow.SWEEP, SWEEP, p.position().subtract(centre), 0.6);
            }
        });
        return true;
    }

    // ---- Crown Bolt ----

    private boolean crownBolt(ServerLevel level, LivingEntity target) {
        if (!queen.director().admit(target.getUUID(), now(), DreadQueenRig.BOLT_TELL)) return false;
        queen.face(target.position());
        queen.act(Act.BOLT);
        queen.windUp(DreadQueenRig.BOLT_TELL, null, () -> {
            if (target.isAlive()) CrownBolt.loose(level, queen, queen.skullAt(), target);
            if (target instanceof Player p && queen.towered() == p) queen.topple(p);
            BossSound.play(level, queen.skullAt(), "entity.dread_queen.bolt", 1.5F, 1.0F);
        });
        return true;
    }

    // ---- The Charge ----

    /**
     * She sends the free rider nearest each lane's start: a lane runs from its side of the track through a player and
     * on to the far side. The three hoofbeats are the count; the riders wheel onto their lanes during it. With two
     * lanes ({@link DreadQueenEntity#lanes}) the second runs through another player, or beside the first if there is
     * only the one to ride down.
     */
    private boolean charge(ServerLevel level, LivingEntity target) {
        List<DreadRiderEntity> free = queen.courts().free();
        if (free.isEmpty() || !queen.director().admit(null, now(), CHARGE_TELL)) return false;
        Vec3 c = queen.centre();
        Vec3 through = new Vec3(target.getX() - c.x, 0.0, target.getZ() - c.z);
        double a = through.lengthSqr() < 1.0 ? queen.getRandom().nextDouble() * Math.PI * 2.0
                : Math.atan2(through.z, through.x) + (queen.getRandom().nextBoolean() ? 0.5 : -0.5) * Math.PI;
        Vec3 dir = new Vec3(Math.cos(a), 0.0, Math.sin(a));
        send(free, target.position(), dir);
        if (queen.lanes() >= 2 && !free.isEmpty()) {
            Vec3 second = null;
            for (Player p : queen.players(DreadQueenEntity.PRESENT)) {
                if (p != target && p.distanceToSqr(target) > SECOND_LANE * SECOND_LANE) second = p.position();
            }
            if (second == null) second = target.position().add(new Vec3(-dir.z, 0.0, dir.x).scale(SECOND_LANE));
            send(free, second, dir);
        }
        hoofbeats = 0;
        BossSound.play(level, queen.position(), "entity.dread_queen.horn", 2.0F, 1.2F);
        return true;
    }

    /** One rider of {@code free} (the nearest to the lane's start, taken out of the list) down a lane through {@code at}. */
    private void send(List<DreadRiderEntity> free, Vec3 at, Vec3 dir) {
        Vec3 from = at.subtract(dir.scale(DreadQueenEntity.TRACK));
        Vec3 to = at.add(dir.scale(DreadQueenEntity.TRACK));
        DreadRiderEntity rider = free.get(0);
        for (DreadRiderEntity r : free) {
            if (r.distanceToSqr(from) < rider.distanceToSqr(from)) rider = r;
        }
        free.remove(rider);
        rider.charge(new GroundLane(from, to, DreadRiderEntity.LANE_HALF, DreadQueenRig.fx(DreadQueenRig.P_DUST)), CHARGE_TELL);
    }

    /** Command: she points, and two thralls climb from the floor at the walls. */
    private boolean command(ServerLevel level) {
        if (!queen.director().admit(null, now(), DreadQueenRig.COMMAND_TELL)) return false;
        queen.act(Act.COMMAND);
        BossSound.play(level, queen.position().add(0.0, 3.0, 0.0), "entity.dread_queen.command", 2.0F, 1.0F);
        queen.windUp(DreadQueenRig.COMMAND_TELL, null, () -> queen.thralls().command(level));
        return true;
    }

    /** Throne's Reach: a line of black light from her through the player, along the floor. */
    private boolean thronesReach(LivingEntity target) {
        if (!queen.director().admit(null, now(), REACH_TELL)) return false;
        queen.face(target.position());
        Vec3 from = queen.position();
        Vec3 dir = new Vec3(target.getX() - from.x, 0.0, target.getZ() - from.z);
        if (dir.lengthSqr() < 1.0E-3) dir = Vec3.directionFromRotation(0.0F, queen.getYRot());
        Vec3 to = from.add(dir.normalize().scale(REACH_LENGTH));
        GroundLane lane = new GroundLane(from, to, REACH_HALF, DreadQueenRig.fx(DreadQueenRig.P_ASH));
        queen.act(Act.COMMAND);
        queen.windUp(REACH_TELL, lane, () -> {
            Vec3 along = to.subtract(from).normalize();
            for (Player p : queen.players(REACH_LENGTH + 1.0)) {
                Vec3 off = p.position().subtract(from);
                double s = off.x * along.x + off.z * along.z;
                double side = Math.abs(off.x * along.z - off.z * along.x);
                if (s >= 0.0 && s <= REACH_LENGTH && side <= REACH_HALF + 0.3) {
                    queen.strike(p, Blow.THRONE_REACH, REACH, new Vec3(-along.z, 0.0, along.x), 0.3);
                }
            }
        });
        return true;
    }

    /** The Charge's three hoofbeats, the count everyone hears (8 ticks apart, the last as the rider breaks). */
    void tickHazards(ServerLevel level) {
        if (hoofbeats < 0) return;
        if (hoofbeats % 9 == 0 && hoofbeats <= CHARGE_TELL) {
            BossSound.play(queen, "entity.dread_queen.charge", 3.0F, 1.0F);
        }
        if (++hoofbeats > CHARGE_TELL) hoofbeats = -1;
    }

    void reset() {
        hoofbeats = -1;
        cooldown = 60;
    }
}
