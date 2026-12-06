package com.cybersicilian.exile_frontier.boss;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Combos: a boss's moves chained into strings that branch on the dodge (Ian, 2026-12-03, of Vohr Ym Terat: "should
 * really feel like she's executing detailed, dynamic, combos"). The choreography is data, a graph of {@link Link}s:
 * an opener ({@code after} null) starts a string, and as each link's blow lands the boss reads where its partner went
 * ({@link Dancer#read}) and picks the next link whose condition holds, by weight. The next clip starts {@link Link#gap}
 * ticks after the blow, cutting the last one's recovery (smoothed by {@code parts/CutBlend}), so the string runs as one
 * dance with its own rhythm; given a count, every blow after the opener's lands on it. In the gap the boss holds, or
 * travels to the next move's mark ({@link Dancer#between}).
 *
 * <p>Fair by construction: every link is a whole move with its own tell, marked and admitted by the
 * {@link AttackDirector} like any other; a link the director refuses ends the string. A string never strikes the
 * same partner twice: once a link draws blood ({@link #drewBlood}) the dance turns to a new partner
 * ({@link Dancer#nextPartner}) or ends. {@link Dancer#ended} hears whether the string ran clean, so a boss can open
 * itself up for the group that read every link (Vohr's bow).
 *
 * @param <M> the boss's moves
 * @param <R> what the boss reads of its partner between links (distance, bearing, its own lever)
 */
public final class BossCombo<M extends Enum<M>, R> {
    /**
     * One way a string goes on: after {@code after} (null: as an opener), when {@code when} holds of the read,
     * {@code to} starts {@code gap} ticks after {@code after}'s blow. Among the links that hold, one is picked by
     * {@code weight}.
     */
    public record Link<M extends Enum<M>, R>(@Nullable M after, Predicate<R> when, M to, int gap, int weight) {
    }

    /** What a boss gives its combos. */
    public interface Dancer<M extends Enum<M>, R> {
        /** Where {@code partner} stands against the boss now, or null when it can't be read (gone, out of reach). */
        @Nullable R read(LivingEntity partner);

        /** Whether {@code move} can be danced at all now (its part whole, its clip baked). */
        boolean can(M move);

        /** Starts {@code move} aimed at {@code partner}: its clip, tell and blow. False when refused. */
        boolean perform(M move, LivingEntity partner);

        /** Ticks from {@code move}'s start to the moment the dodge is read: its blow, or its last. */
        int beat(M move);

        /**
         * The gap before {@code next}, aimed at {@code partner}: {@code ticks} in which the boss starts nothing. It holds
         * where it stands, or travels to the next move's mark.
         */
        void between(M next, LivingEntity partner, int ticks);

        /** A partner for the next link once {@code bled} may not be picked, or null when there is none. */
        @Nullable LivingEntity nextPartner(Set<UUID> bled);

        /** The string is over: {@code clean} when no link drew blood, after {@code links} links. */
        void ended(boolean clean, int links);
    }

    private final Dancer<M, R> dancer;
    private final List<Link<M, R>> links;
    private final RandomSource random;
    /** Ticks a count, or 0 to dance free: with a count every blow after the opener's lands on one. */
    private final double count;
    private @Nullable M move;
    private @Nullable LivingEntity partner;
    private @Nullable Link<M, R> next;
    private int toRead, toNext, danced, budget, age, downbeat;
    private final Set<UUID> bled = new HashSet<>();

    public BossCombo(Dancer<M, R> dancer, List<Link<M, R>> links, RandomSource random) {
        this(dancer, links, random, 0.0);
    }

    /**
     * A combo danced to a count of {@code count} ticks: each link's gap is stretched (never shortened) until its blow
     * lands on the count, starting from the opener's blow, so a string keeps time the way a dancer does.
     */
    public BossCombo(Dancer<M, R> dancer, List<Link<M, R>> links, RandomSource random, double count) {
        this.dancer = dancer;
        this.links = List.copyOf(links);
        this.random = random;
        this.count = Math.max(0.0, count);
    }

    /** True while a string runs: a link winding, landing, or the gap before the next. */
    public boolean running() {
        return move != null;
    }

    /** The move dancing now, or null between strings. */
    public @Nullable M move() {
        return move;
    }

    /** Opens a string on {@code partner} of at most {@code budget} links. False when no opener holds or it was refused. */
    public boolean open(LivingEntity partner, int budget) {
        R read = dancer.read(partner);
        Link<M, R> opener = read == null ? null : pick(null, read);
        if (opener == null || !dancer.perform(opener.to(), partner)) return false;
        bled.clear();
        this.partner = partner;
        this.budget = Math.max(1, budget);
        danced = 1;
        age = 0;
        downbeat = dancer.beat(opener.to());
        start(opener.to());
        return true;
    }

    /** A link's blow landed on {@code victim}: the string will not strike them again. */
    public void drewBlood(LivingEntity victim) {
        if (running()) bled.add(victim.getUUID());
    }

    /** Server, every tick after the boss's blows have landed: reads the dodge on each beat and starts the next link. */
    public void tick() {
        if (move == null) return;
        age++;
        if (next == null) {
            if (--toRead > 0) return;
            choose();
        } else if (--toNext <= 0) {
            M to = next.to();
            next = null;
            if (partner == null || !dancer.perform(to, partner)) {
                end();
                return;
            }
            danced++;
            start(to);
        }
    }

    /** Ends the string at once with no word to the boss: it was cut off (a stagger, a phase, death). */
    public void stop() {
        move = null;
        next = null;
        partner = null;
        bled.clear();
    }

    private void start(M to) {
        move = to;
        toRead = Math.max(1, dancer.beat(to));
    }

    /** The beat: where did the partner go? Picks the next link, or ends the string. */
    private void choose() {
        if (danced >= budget || partner == null) {
            end();
            return;
        }
        if (!partner.isAlive() || bled.contains(partner.getUUID())) partner = dancer.nextPartner(bled);
        R read = partner == null ? null : dancer.read(partner);
        next = read == null ? null : pick(move, read);
        if (next == null || partner == null) {
            end();
            return;
        }
        toNext = onCount(Math.max(1, next.gap()), dancer.beat(next.to()));
        dancer.between(next.to(), partner, toNext);
    }

    /** The gap stretched until the next blow, {@code beat} ticks after its start, lands on the count. */
    private int onCount(int gap, int beat) {
        if (count <= 0.0) return gap;
        double lands = age + gap + beat;
        double on = downbeat + Math.ceil((lands - downbeat) / count - 1.0E-6) * count;
        return Math.max(gap, (int) Math.round(on - age - beat));
    }

    private void end() {
        boolean clean = bled.isEmpty();
        int ran = danced;
        stop();
        dancer.ended(clean, ran);
    }

    private @Nullable Link<M, R> pick(@Nullable M after, R read) {
        List<Link<M, R>> open = new ArrayList<>();
        int total = 0;
        for (Link<M, R> l : links) {
            if (l.after() == after && l.weight() > 0 && l.when().test(read) && dancer.can(l.to())) {
                open.add(l);
                total += l.weight();
            }
        }
        if (total <= 0) return null;
        int roll = random.nextInt(total);
        for (Link<M, R> l : open) {
            roll -= l.weight();
            if (roll < 0) return l;
        }
        return null;
    }
}
