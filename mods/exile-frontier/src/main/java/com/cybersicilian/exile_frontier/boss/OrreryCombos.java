package com.cybersicilian.exile_frontier.boss;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Gale Orrery's moves strung together ({@link BossCombo}; Ian, 2026-12-03: fights that don't feel flat): a quick
 * sweep, a heavy downdraft ({@link OrreryBlows}), the low pass ({@link OrreryPass}), and from its second phase the storm
 * walk ({@link OrreryStorm}) and its planets' transit and perihelion ({@link OrreryPlanets}). The Orrery names the
 * opener by where its partner stands: under it, the downdraft; near, the sweep; farther off, the pass, a transit or the
 * storm walk; a perihelion now and then. As each blow lands it reads the dodge: still close after a sweep, it hunkers
 * and slams; backed off, it runs a pass down after them or throws a planet; come in at the end of a pass, it sweeps.
 * Between links it glides to the next move's mark. The downdraft ends a string (it settles after: the lull). Phase one
 * strings two links, the second three, Dissonant four; a string read clean leaves it dazed, sagging low a moment.
 */
final class OrreryCombos implements BossCombo.Dancer<OrreryCombos.Move, OrreryCombos.Read> {
    enum Move { SWEEP, DOWNDRAFT, PASS, WALK, TRANSIT, PERIHELION }

    /** Where its partner stands: how far from under the Orrery, seen from above. */
    record Read(double distance) {
        boolean under() {
            return distance < UNDER;
        }

        boolean near() {
            return distance < OrreryPass.MIN_RANGE;
        }

        boolean far() {
            return !near();
        }
    }

    /** Nearer than this, seen from above, its partner stands under it. */
    static final double UNDER = 2.5;

    private static final List<BossCombo.Link<Move, Read>> LINKS = List.of(
            // Openers: the Orrery names one by where its partner stands (open).
            link(null, r -> true, Move.SWEEP, 0, 1),
            link(null, r -> true, Move.DOWNDRAFT, 0, 1),
            link(null, r -> true, Move.PASS, 0, 1),
            link(null, r -> true, Move.WALK, 0, 1),
            link(null, r -> true, Move.TRANSIT, 0, 1),
            link(null, r -> true, Move.PERIHELION, 0, 1),
            // A sweep read: stayed in close, it slams or sweeps back; backed off, it runs after them or throws a planet.
            link(Move.SWEEP, Read::under, Move.DOWNDRAFT, 4, 3),
            link(Move.SWEEP, Read::near, Move.DOWNDRAFT, 4, 1),
            link(Move.SWEEP, Read::near, Move.SWEEP, 6, 2),
            link(Move.SWEEP, Read::far, Move.PASS, 6, 2),
            link(Move.SWEEP, Read::far, Move.TRANSIT, 4, 1),
            // The end of a pass: whoever came in on it is swept, whoever ran is chased by bolts or a planet.
            link(Move.PASS, Read::near, Move.SWEEP, 2, 2),
            link(Move.PASS, Read::under, Move.DOWNDRAFT, 4, 2),
            link(Move.PASS, Read::far, Move.WALK, 6, 1),
            link(Move.PASS, Read::far, Move.TRANSIT, 6, 1),
            link(Move.PASS, Read::far, Move.PASS, 10, 1),
            // Off the storm walk's line or a planet's lane: near, it sweeps; far, it runs a pass.
            link(Move.WALK, Read::near, Move.SWEEP, 4, 1),
            link(Move.WALK, Read::far, Move.PASS, 4, 2),
            link(Move.WALK, Read::far, Move.TRANSIT, 4, 1),
            link(Move.TRANSIT, Read::near, Move.SWEEP, 4, 1),
            link(Move.TRANSIT, Read::far, Move.PASS, 6, 1),
            link(Move.TRANSIT, Read::far, Move.WALK, 6, 1),
            // Ducked inside the widened orbit: it slams on them; stepped out past it: it runs a pass.
            link(Move.PERIHELION, Read::near, Move.DOWNDRAFT, 4, 1),
            link(Move.PERIHELION, Read::far, Move.PASS, 8, 1));

    private static BossCombo.Link<Move, Read> link(@Nullable Move after, Predicate<Read> when, Move to, int gap,
            int weight) {
        return new BossCombo.Link<>(after, when, to, gap, weight);
    }

    /** Links a string runs in each phase. */
    private static final int[] BUDGET = {2, 2, 3, 4};
    /** Ticks between strings in each phase, and how long a string read clean leaves it sagging. */
    private static final int[] REST = {50, 50, 40, 30};
    private static final int DAZED = 60;
    /** The farthest partner it reads, and how far it looks for a new one. */
    private static final double READ_REACH = 32.0;

    private final GaleOrreryEntity orrery;
    private final BossCombo<Move, Read> combo;
    /** The opener the Orrery named, only while a string opens. */
    private @Nullable Move opening;
    private int rest = 60;

    OrreryCombos(GaleOrreryEntity orrery) {
        this.orrery = orrery;
        this.combo = new BossCombo<>(this, LINKS, orrery.getRandom());
    }

    boolean running() {
        return combo.running();
    }

    /**
     * Server, each tick it is free (no move playing, nothing winding up): once it has rested, opens a string on
     * {@code target} with the opener its distance calls for.
     */
    void pressure(ServerLevel level, LivingEntity target) {
        if (combo.running() || --rest > 0) return;
        Read read = read(target);
        if (read == null) return;
        Move first = opener(read);
        opening = first;
        try {
            if (combo.open(target, BUDGET[Math.min(orrery.phase(), BUDGET.length - 1)])) return;
        } finally {
            opening = null;
        }
        rest = 10; // refused (the director is full, no planet free): look again in half a second
    }

    /** The opener for where its partner stands; its second phase adds the storm walk and the planets. */
    private Move opener(Read read) {
        boolean later = orrery.phase() >= 2;
        if (read.under()) return Move.DOWNDRAFT;
        int roll = orrery.getRandom().nextInt(10);
        if (read.near()) return later && roll < 2 && available(Move.PERIHELION) ? Move.PERIHELION : Move.SWEEP;
        if (!later) return Move.PASS;
        if (read.distance() >= OrreryStorm.WALK_RANGE && roll < 3 && available(Move.WALK)) return Move.WALK;
        if (roll < 6 && available(Move.TRANSIT)) return Move.TRANSIT;
        if (roll < 7 && available(Move.PERIHELION)) return Move.PERIHELION;
        return Move.PASS;
    }

    /** Server, each tick of the fight, after its blows have landed: reads the dodge on each beat. */
    void tick() {
        combo.tick();
    }

    void drewBlood(LivingEntity victim) {
        combo.drewBlood(victim);
    }

    /** Cut off (a phase, death): the string ends where it is. */
    void stop() {
        combo.stop();
        rest = Math.max(rest, 40);
    }

    @Override
    public @Nullable Read read(LivingEntity partner) {
        if (!partner.isAlive() || partner.distanceToSqr(orrery) > READ_REACH * READ_REACH) return null;
        Vec3 ground = orrery.course().ground();
        return new Read(Math.hypot(partner.getX() - ground.x, partner.getZ() - ground.z));
    }

    @Override
    public boolean can(Move move) {
        return (opening == null || move == opening) && available(move);
    }

    /** Whether {@code move} can be danced now: the storm walk needs its glass, the planets' moves a planet free. */
    private boolean available(Move move) {
        return switch (move) {
            case WALK -> orrery.phase() >= 2 && !orrery.parts().broken(GaleOrreryEntity.GLASS);
            case TRANSIT, PERIHELION -> orrery.phase() >= 2 && orrery.planets().free(orrery.position()) != null;
            default -> true;
        };
    }

    @Override
    public boolean perform(Move move, LivingEntity partner) {
        if (!(orrery.level() instanceof ServerLevel level)) return false;
        orrery.stopMoves(); // the next link cuts the last one's hang short
        return switch (move) {
            case SWEEP -> orrery.blows().sweep(level, partner);
            case DOWNDRAFT -> orrery.blows().downdraft(level, partner);
            case PASS -> orrery.pass().start(level, partner);
            case WALK -> orrery.storm().walk(level, partner);
            case TRANSIT -> orrery.planets().transit(level, partner);
            case PERIHELION -> orrery.planets().perihelion(level, partner);
        };
    }

    @Override
    public int beat(Move move) {
        return switch (move) {
            case SWEEP -> OrreryBlows.SWEEP_LANDS;
            case DOWNDRAFT -> OrreryBlows.DOWN_LANDS;
            case PASS -> OrreryPass.END;
            case WALK -> OrreryStorm.WALK_LAST;
            case TRANSIT -> OrreryPlanets.TRANSIT_BEAT;
            case PERIHELION -> OrreryPlanets.PERI_TELL + OrreryPlanets.PERI_LAP;
        };
    }

    /**
     * Between links it glides to the next move's mark, cutting the last move's recovery short: over its partner for a
     * downdraft, just short of them for a sweep. For the rest it holds where the last move left it (a pass's flare).
     */
    @Override
    public void between(Move next, LivingEntity partner, int ticks) {
        Vec3 ground = orrery.course().ground();
        Vec3 to = new Vec3(partner.getX() - ground.x, 0.0, partner.getZ() - ground.z);
        double d = to.length();
        if (next == Move.DOWNDRAFT) {
            orrery.stopMoves();
            orrery.course().glideTo(partner.position(), ticks);
        } else if (next == Move.SWEEP && d > OrreryBlows.SWEEP_OUTER - 2.0) {
            orrery.stopMoves();
            orrery.course().glideTo(ground.add(to.scale((d - 3.5) / d)), ticks);
        }
    }

    @Override
    public @Nullable LivingEntity nextPartner(Set<UUID> bled) {
        LivingEntity best = null;
        double nearest = READ_REACH * READ_REACH;
        for (Player p : orrery.playersInReach()) {
            double d = p.distanceToSqr(orrery);
            if (p.isAlive() && !bled.contains(p.getUUID()) && d < nearest) {
                nearest = d;
                best = p;
            }
        }
        return best;
    }

    @Override
    public void ended(boolean clean, int links) {
        rest = REST[Math.min(orrery.phase(), REST.length - 1)];
        if (clean && links >= 2 && !orrery.course().settling()) { // read clean: it sags, dazed, for a moment
            orrery.course().settle(DAZED);
            orrery.cue(GaleOrreryEntity.SETTLE_CUE);
            rest += DAZED;
        }
    }
}
