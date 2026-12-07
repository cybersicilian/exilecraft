package com.cybersicilian.exile_frontier.boss;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * The Tolling Ring's big moves strung together ({@link BossCombo}): the crown drop ({@link TollingRingDrop}) and the
 * swoop ({@link TollingRingSwoop}). The Ring names the opener (it takes turns, and has its punishes: the drop for whoever
 * hides under it, the swoop for whoever hangs back). Each lands, it reads where its partner went, and the next answers
 * the dodge: ran from the drop, it swoops after them; came in from the swoop's lane,
 * it drops on them; still far, it swoops back down a new lane; still near, it lifts and drops again. Phase one plays one
 * move at a time (the first boss teaches each verb alone), the Breaking's phase two strings two, the Dissonant third
 * three. A string read clean leaves it hanging dazed a second longer: the opening to punish.
 */
final class TollingRingCombos implements BossCombo.Dancer<TollingRingCombos.Move, TollingRingCombos.Read> {
    enum Move { DROP, SWOOP }

    /** Where its partner stands: how far from under the Ring, seen from above. */
    record Read(double distance) {
        boolean far() {
            return distance >= TollingRingSwoop.MIN_RANGE;
        }

        boolean near() {
            return !far();
        }
    }

    private static final List<BossCombo.Link<Move, Read>> LINKS = List.of(
            link(null, r -> true, Move.DROP, 0, 1), // the opener is the Ring's to name (open)
            link(null, r -> true, Move.SWOOP, 0, 1),
            link(Move.DROP, Read::far, Move.SWOOP, 8, 1),
            link(Move.DROP, Read::near, Move.DROP, 10, 1),
            link(Move.SWOOP, Read::far, Move.SWOOP, 10, 1),
            link(Move.SWOOP, Read::near, Move.DROP, 8, 1));

    private static BossCombo.Link<Move, Read> link(@Nullable Move after, Predicate<Read> when, Move to, int gap,
            int weight) {
        return new BossCombo.Link<>(after, when, to, gap, weight);
    }

    /** Links a string runs in each phase. */
    private static final int[] BUDGET = {1, 1, 2, 3};
    /** How long a string read clean leaves it hanging. */
    private static final int DAZED = 20;
    /** The farthest partner it reads, and how far it looks for a new one. */
    private static final double READ_REACH = 32.0;

    private final TollingRingEntity ring;
    private final TollingRingDrop drop;
    private final TollingRingSwoop swoop;
    private final BossCombo<Move, Read> combo;
    /** The opener the Ring named, only while a string opens. */
    private @Nullable Move opening;

    TollingRingCombos(TollingRingEntity ring, TollingRingDrop drop, TollingRingSwoop swoop) {
        this.ring = ring;
        this.drop = drop;
        this.swoop = swoop;
        this.combo = new BossCombo<>(this, LINKS, ring.getRandom());
    }

    /** True while a string runs or its last move still carries the Ring. */
    boolean busy() {
        return combo.running() || drop.busy() || swoop.busy();
    }

    /** True while a drop's circle or a swoop's lane is being drawn. */
    boolean telling() {
        return drop.telling() || swoop.telling();
    }

    /** Opens a string on {@code target} with {@code first}; false when it can't start now. */
    boolean open(LivingEntity target, Move first) {
        if (busy() || ring.windingUp()) return false;
        opening = first;
        try {
            return combo.open(target, BUDGET[Math.min(ring.phase(), BUDGET.length - 1)]);
        } finally {
            opening = null;
        }
    }

    /** Server, each tick of the fight, after its blows have landed: carries the Ring if a move does. */
    boolean tick(ServerLevel level) {
        combo.tick();
        boolean dropping = drop.fly();
        return swoop.fly(level) || dropping;
    }

    void drewBlood(LivingEntity victim) {
        combo.drewBlood(victim);
    }

    /** Cut off (the Breaking, death): the string ends and the Ring's own flight takes it from where it is. */
    void stop() {
        combo.stop();
        drop.stop();
        swoop.stop();
    }

    @Override
    public @Nullable Read read(LivingEntity partner) {
        if (!partner.isAlive() || partner.distanceToSqr(ring) > READ_REACH * READ_REACH) return null;
        return new Read(Math.hypot(partner.getX() - ring.getX(), partner.getZ() - ring.getZ()));
    }

    @Override
    public boolean can(Move move) {
        return opening == null || move == opening;
    }

    @Override
    public boolean perform(Move move, LivingEntity partner) {
        if (!(ring.level() instanceof ServerLevel level)) return false;
        drop.stop(); // the next link cuts the last one's hang short
        swoop.stop();
        return move == Move.DROP ? drop.start(level, partner) : swoop.start(level, partner);
    }

    @Override
    public int beat(Move move) {
        return move == Move.DROP ? TollingRingDrop.IMPACT : TollingRingSwoop.END;
    }

    @Override
    public void between(Move next, LivingEntity partner, int ticks) {
        // It hangs where its last blow left it: the read is the moment between.
    }

    @Override
    public @Nullable LivingEntity nextPartner(Set<UUID> bled) {
        LivingEntity best = null;
        double nearest = READ_REACH * READ_REACH;
        for (Player p : ring.level().getEntitiesOfClass(Player.class, ring.getBoundingBox().inflate(READ_REACH),
                p -> p.isAlive() && !p.isCreative() && !p.isSpectator() && !bled.contains(p.getUUID()))) {
            double d = p.distanceToSqr(ring);
            if (d < nearest) {
                nearest = d;
                best = p;
            }
        }
        return best;
    }

    @Override
    public void ended(boolean clean, int links) {
        if (clean && links >= 2) { // read clean: it hangs dazed a little longer
            drop.linger(DAZED);
            swoop.linger(DAZED);
        }
    }
}
