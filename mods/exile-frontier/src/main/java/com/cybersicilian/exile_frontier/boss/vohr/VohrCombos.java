package com.cybersicilian.exile_frontier.boss.vohr;

import com.cybersicilian.exile_frontier.boss.BossCombo;
import com.cybersicilian.exile_frontier.boss.BossCombo.Link;
import com.cybersicilian.exile_frontier.boss.vohr.VohrYmTeratEntity.Act;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Vohr Ym Terat's combos (docs/bosses/24-vohr-ym-terat.md § Combos): her moves chained into strings that branch on
 * where her partner dodged ({@link BossCombo}). She is a lethal ballerina (Ian, 2026-12-03), so a string is a dance:
 * each blow lands, she reads her partner, and the next blow is the one that answers where they went. Went behind her:
 * the Turning. Stayed in front: the backhand. Stood in her shadow, or hugged her on its dark side: the reap. Backed off:
 * the grand jeté (her long step), or in the second act the spike. Phase one dances three links, phase two five, with
 * the pirouette, the fouettés, the arabesque (the held sweep) and the port de bras (the feint). The reap is always last:
 * it takes its fare, or leaves her Unpaid.
 *
 * <p>She keeps a count ({@link #COUNT}, two to each beat of her 90 bpm waltz), so every blow after a string's first
 * lands on it; and between links she glides on pointe (a pas de bourrée) to the next move's mark, her mask spotting her
 * partner, so the string never stops moving ({@link #between}).
 *
 * <p>Fair by the runner's rules: every link is a whole move with its own tell, admitted by the director; no string
 * strikes one partner twice (a hit turns the dance to the next nearest player, or ends it); the feint is the only link
 * with no floor mark, and it lands nothing. A string the group reads clean ends in her <b>bow</b>: she folds over until
 * her mask, her weak spot, hangs at sword height ({@link VohrAttacks#bow}).
 */
final class VohrCombos implements BossCombo.Dancer<VohrCombos.Move, VohrCombos.Read> {
    /** The links a string may run: three in the first act, five in the second. */
    static final int FIRST_ACT = 3, SECOND_ACT = 5;
    /** How far she looks for a new partner, and the farthest partner she reads at all. */
    private static final double PARTNERS = 12.0, READ_REACH = 32.0;
    /** Her sweep's reach, the Turning's and the arc between them, as the reads judge them. */
    private static final double INNER = 2.0, REACH = 5.5, BACK_REACH = 5.0, FRONT_HALF = 100.0, BACK_HALF = 110.0;
    /** Her count: half a beat of her 90 bpm waltz (her summon's clock), in ticks. */
    static final double COUNT = 20.0 * 60.0 / 180.0;
    /**
     * Her glide between links, in blocks a tick; a cut wants its partner nearer than {@link #CUT_FAR} and glides to
     * {@link #CUT_MARK} from them; the spike wants {@link #THROW_MIN} of room, and she backs away on pointe to make it.
     */
    private static final double GLIDE = 0.4, CUT_FAR = 4.5, CUT_MARK = 3.5, THROW_MIN = 7.0;

    /** A link: one of her moves, and the clip it plays. */
    enum Move {
        SWEEP(Act.SWEEP), SWEEP_BACK(Act.SWEEP_BACK), SWEEP_HELD(Act.SWEEP_HELD), TURNING(Act.TURNING),
        LONG_STEP(Act.LONG_STEP), PIERCE(Act.PIERCE), PIROUETTE(Act.PIROUETTE), FOUETTE(Act.FOUETTE), FEINT(Act.FEINT),
        REAP(Act.REAP);

        final Act act;

        Move(Act act) {
            this.act = act;
        }
    }

    /**
     * Her partner as she reads them on a beat: how far, the angle off her facing (0 ahead, 180 behind), whether they
     * stand in her shadow, and whether this is the second act.
     */
    record Read(double dist, double bearing, boolean shadowed, boolean second) {
        boolean front() {
            return bearing <= FRONT_HALF && dist >= INNER && dist <= REACH;
        }

        boolean behind() {
            return bearing >= BACK_HALF && dist <= BACK_REACH;
        }

        boolean close() {
            return dist < INNER;
        }

        boolean off() {
            return dist > REACH && dist <= PARTNERS;
        }

        boolean far() {
            return dist > PARTNERS;
        }
    }

    private static Predicate<Read> second(Predicate<Read> when) {
        return r -> r.second() && when.test(r);
    }

    private static Link<Move, Read> link(@Nullable Move after, Predicate<Read> when, Move to, int gap, int weight) {
        return new Link<>(after, when, to, gap, weight);
    }

    /**
     * Her choreography. Gaps are ticks from a blow to the next clip's start: short where one swing flows into the next
     * (the backhand rides the sweep's follow-through), a beat longer where she must turn or gather.
     */
    static final List<Link<Move, Read>> LINKS = List.of(
            // Openers: what starts a dance, by where her partner stands.
            link(null, Read::behind, Move.TURNING, 0, 10),
            link(null, Read::front, Move.SWEEP, 0, 6),
            link(null, second(Read::front), Move.FEINT, 0, 3),
            link(null, second(Read::front), Move.SWEEP_HELD, 0, 3),
            link(null, second(Read::front), Move.FOUETTE, 0, 2),
            link(null, Read::shadowed, Move.REAP, 0, 3),
            link(null, Read::close, Move.REAP, 0, 4),
            link(null, r -> r.off() || r.far(), Move.LONG_STEP, 0, 6),
            link(null, second(r -> r.off() || r.far()), Move.PIERCE, 0, 4),
            link(null, r -> true, Move.REAP, 0, 1),
            // The sweep: round her went the Turning, in front the backhand, under the blade the reap, away the step.
            link(Move.SWEEP, Read::behind, Move.TURNING, 3, 10),
            link(Move.SWEEP, Read::front, Move.SWEEP_BACK, 4, 8),
            link(Move.SWEEP, Read::shadowed, Move.REAP, 4, 5),
            link(Move.SWEEP, Read::close, Move.REAP, 4, 3),
            link(Move.SWEEP, Read::off, Move.LONG_STEP, 4, 5),
            link(Move.SWEEP, second(Read::off), Move.PIERCE, 4, 4),
            // The backhand: in the second act it spins on into the pirouette or holds for the delayed cut.
            link(Move.SWEEP_BACK, Read::behind, Move.TURNING, 2, 10),
            link(Move.SWEEP_BACK, second(Read::front), Move.PIROUETTE, 4, 6),
            link(Move.SWEEP_BACK, second(Read::front), Move.SWEEP_HELD, 6, 3),
            link(Move.SWEEP_BACK, second(Read::front), Move.FOUETTE, 4, 3),
            link(Move.SWEEP_BACK, Read::shadowed, Move.REAP, 4, 5),
            link(Move.SWEEP_BACK, Read::close, Move.REAP, 4, 3),
            link(Move.SWEEP_BACK, second(Read::off), Move.LONG_STEP, 4, 5),
            // The Turning: the head is round already, so the reap or the sweep follows; still behind, the pirouette.
            link(Move.TURNING, Read::shadowed, Move.REAP, 3, 8),
            link(Move.TURNING, Read::front, Move.SWEEP, 4, 6),
            link(Move.TURNING, Read::off, Move.LONG_STEP, 4, 5),
            link(Move.TURNING, second(Read::behind), Move.PIROUETTE, 3, 6),
            // The long step lands and cuts at once; a partner still running is stepped after again, or speared.
            link(Move.LONG_STEP, Read::front, Move.SWEEP, 3, 6),
            link(Move.LONG_STEP, second(Read::front), Move.SWEEP_HELD, 3, 4),
            link(Move.LONG_STEP, Read::behind, Move.TURNING, 3, 8),
            link(Move.LONG_STEP, Read::shadowed, Move.REAP, 4, 5),
            link(Move.LONG_STEP, r -> r.far(), Move.LONG_STEP, 6, 3),
            link(Move.LONG_STEP, second(r -> r.off() || r.far()), Move.PIERCE, 4, 6),
            // The pirouette clears the ring round her: whoever backed out of it meets the spike; whoever stayed, the
            // fouettés.
            link(Move.PIROUETTE, second(Read::off), Move.PIERCE, 5, 6),
            link(Move.PIROUETTE, second(Read::front), Move.FOUETTE, 3, 4),
            link(Move.PIROUETTE, Read::shadowed, Move.REAP, 4, 6),
            link(Move.PIROUETTE, Read::front, Move.SWEEP_HELD, 4, 4),
            link(Move.PIROUETTE, Read::behind, Move.TURNING, 3, 6),
            // The fouettés: three turns, a ring on each; whoever backed out meets the spike, the shadow the reap.
            link(Move.FOUETTE, second(Read::off), Move.PIERCE, 4, 6),
            link(Move.FOUETTE, Read::shadowed, Move.REAP, 4, 6),
            link(Move.FOUETTE, Read::behind, Move.TURNING, 3, 4),
            link(Move.FOUETTE, Read::off, Move.LONG_STEP, 4, 3),
            // The held sweep, the spike's return: the reap or the Turning closes them.
            link(Move.SWEEP_HELD, Read::behind, Move.TURNING, 3, 8),
            link(Move.SWEEP_HELD, Read::shadowed, Move.REAP, 4, 6),
            link(Move.SWEEP_HELD, Read::off, Move.LONG_STEP, 4, 4),
            link(Move.PIERCE, Read::shadowed, Move.REAP, 4, 6),
            link(Move.PIERCE, Read::front, Move.SWEEP, 4, 3),
            // The feint: whoever dodged the cut that never came meets the real one at once.
            link(Move.FEINT, Read::behind, Move.TURNING, 1, 10),
            link(Move.FEINT, Read::front, Move.SWEEP, 1, 6),
            link(Move.FEINT, r -> r.close() || r.shadowed(), Move.REAP, 2, 5),
            link(Move.FEINT, Read::off, Move.LONG_STEP, 2, 5));

    private final VohrYmTeratEntity her;
    private final VohrAttacks attacks;
    private final BossCombo<Move, Read> combo;
    /** The new link clips found baked into her model (checked until they are). */
    private final Set<Act> baked = EnumSet.of(Act.SWEEP, Act.TURNING, Act.LONG_STEP, Act.PIERCE, Act.REAP);
    /** GameTests: the only moves she may dance, so one branch of her choreography is run alone; null for all. */
    private @Nullable Set<Move> rehearsed;

    VohrCombos(VohrYmTeratEntity her, VohrAttacks attacks) {
        this.her = her;
        this.attacks = attacks;
        this.combo = new BossCombo<>(this, LINKS, her.getRandom(), COUNT);
    }

    /** Opens a dance on her target. False when nothing opens (the plain reap is hers to try). */
    boolean open(LivingEntity target) {
        return combo.open(target, her.phase() >= 2 ? SECOND_ACT : FIRST_ACT);
    }

    boolean running() {
        return combo.running();
    }

    void tick() {
        combo.tick();
    }

    /** The link dancing now, or null between strings. */
    @Nullable Move move() {
        return combo.move();
    }

    /** GameTests: she dances only {@code moves} from now on (null: all of them again). */
    void rehearseForTest(@Nullable Set<Move> moves) {
        rehearsed = moves == null ? null : EnumSet.copyOf(moves);
    }

    void drewBlood(LivingEntity victim) {
        combo.drewBlood(victim);
    }

    /** Cut off: Unpaid, lights out or death. No bow. */
    void stop() {
        combo.stop();
    }

    /** Whether her model has {@code act}'s clip: a link whose clip is missing is never danced, so no blow is unseen. */
    boolean baked(Act act) {
        if (baked.contains(act)) return true;
        if (her.parts().boneAt(act.clip, 0.0F, "mask") == null) return false;
        baked.add(act);
        return true;
    }

    // ---- what the runner asks ----

    @Override
    public @Nullable Read read(LivingEntity partner) {
        if (!partner.isAlive() || !(her.level() instanceof ServerLevel level)) return null;
        Vec3 to = partner.position().subtract(her.position());
        double flat = to.horizontalDistance();
        if (flat > READ_REACH) return null;
        Vec3 ahead = Vec3.directionFromRotation(0.0F, her.getYRot());
        double bearing = flat < 1.0E-3 ? 0.0
                : Math.toDegrees(Math.acos(Mth.clamp((ahead.x * to.x + ahead.z * to.z) / flat, -1.0, 1.0)));
        boolean second = her.phase() >= 2;
        boolean shadowed = her.shadow().lanes(level, second ? 2 : 1, partner).stream()
                .anyMatch(lane -> lane.contains(partner.position()));
        return new Read(flat, bearing, shadowed, second);
    }

    @Override
    public boolean can(Move move) {
        if (rehearsed != null && !rehearsed.contains(move)) return false;
        if (move == Move.PIERCE && !VohrBody.canPierce(her)) return false;
        if (!VohrBody.LIMBS.can(her.parts(), move.act.clip)) return false; // on her knees, nothing danced on pointe
        return baked(move.act);
    }

    @Override
    public boolean perform(Move move, LivingEntity partner) {
        return attacks.perform(move, partner);
    }

    @Override
    public int beat(Move move) {
        return attacks.beat(move);
    }

    /**
     * Between links she starts nothing for {@code ticks}, and glides on pointe to the next move's mark: in to a cut's
     * reach, or back to give the spike room. Her mask spots her partner as she goes.
     */
    @Override
    public void between(Move next, LivingEntity partner, int ticks) {
        @Nullable Vec3 mark = mark(next, partner, ticks);
        if (mark != null) her.face(partner.position());
        her.windUp(ticks, null, () -> {});
        if (mark != null) her.stride(mark, ticks);
    }

    /** Where she glides before {@code next}, at most {@link #GLIDE} a tick, or null to hold where she stands. */
    private @Nullable Vec3 mark(Move next, LivingEntity partner, int ticks) {
        Vec3 at = her.position();
        Vec3 flat = new Vec3(partner.getX() - at.x, 0.0, partner.getZ() - at.z);
        double d = flat.length();
        if (d < 1.0E-3) return null;
        double go = switch (next) {
            case SWEEP, SWEEP_BACK, SWEEP_HELD, PIROUETTE, FOUETTE, FEINT -> d > CUT_FAR ? d - CUT_MARK : 0.0;
            case PIERCE -> d < THROW_MIN ? d - THROW_MIN : 0.0;
            default -> 0.0;
        };
        go = Mth.clamp(go, -GLIDE * ticks, GLIDE * ticks);
        if (Math.abs(go) < 0.5) return null;
        Vec3 shift = flat.scale(go / d);
        AABB box = her.getBoundingBox().move(shift);
        boolean fits = her.level().noCollision(her, box) && !her.level().noCollision(her, box.move(0.0, -0.5, 0.0));
        return fits ? at.add(shift) : null;
    }

    @Override
    public @Nullable LivingEntity nextPartner(Set<UUID> bled) {
        if (!(her.level() instanceof ServerLevel level)) return null;
        long now = level.getGameTime();
        return level.getEntitiesOfClass(Player.class, her.getBoundingBox().inflate(PARTNERS, 4.0, PARTNERS),
                        p -> p.isAlive() && !p.isSpectator() && !p.isCreative() && !bled.contains(p.getUUID())
                                && !her.director().inGrace(p.getUUID(), now))
                .stream().min(Comparator.comparingDouble(her::distanceToSqr)).orElse(null);
    }

    @Override
    public void ended(boolean clean, int links) {
        attacks.danced(clean && links >= 2 && baked(Act.BOW));
    }
}
