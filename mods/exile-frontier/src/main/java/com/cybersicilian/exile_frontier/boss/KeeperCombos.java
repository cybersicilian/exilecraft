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
 * The Foundry Keeper's strings of blows ({@link BossCombo}), so its melee answers where you went instead of swinging
 * one clap at a time (Ian, 2026-12-03: fights that don't feel flat; the Slag Regent the model). Three moves, one for
 * each range: the Tong Clap for the band 2 to 3.5 blocks off, the Crucible Slop ({@link KeeperSlop}) for whoever
 * hugs it, the Tong Vault ({@link KeeperVault}) for whoever keeps off. Each blow lands, it reads its partner, and the
 * next is the one that answers the dodge:
 * <ul>
 *   <li>stepped in against it out of the clap: the slop, quick on its heels;</li>
 *   <li>backed out past the clap's reach to mid range: it steps in and claps again;</li>
 *   <li>ran: it vaults after them;</li>
 *   <li>after the slop, stepped back into the clap's band: the clap; after the vault, wherever it landed by them.</li>
 * </ul>
 * Phase one runs two links, phase two three, the Dissonant third four. A string never strikes one partner twice; a
 * string the group reads clean leaves it spent, slopping and panting for a second: the opening to punish.
 */
final class KeeperCombos implements BossCombo.Dancer<KeeperCombos.Move, KeeperCombos.Read> {
    enum Move { CLAP, SLOP, VAULT }

    /** Where its partner stands: how far off, seen from above. */
    record Read(double distance) {
        boolean hugging() {
            return distance < KeeperSlop.RADIUS - 0.2;
        }

        boolean inClap() {
            return distance >= FoundryKeeperEntity.CLAP_INNER - 0.2 && distance <= FoundryKeeperEntity.CLAP_OUTER + 0.3;
        }

        boolean midRange() {
            return distance > FoundryKeeperEntity.CLAP_OUTER + 0.3 && distance < KeeperVault.MIN_RANGE;
        }

        boolean far() {
            return distance >= KeeperVault.MIN_RANGE && distance <= KeeperVault.MAX_RANGE;
        }
    }

    /** The gap after a vault: past the hold at its clip's end, when it may move again. */
    private static final int AFTER_VAULT = KeeperVault.LENGTH - KeeperVault.LANDS + 2;
    /** The strings it may run (weights in the last field): openers first, then each move's answers. */
    private static final List<BossCombo.Link<Move, Read>> LINKS = List.of(
            link(null, Read::hugging, Move.SLOP, 0, 3),
            link(null, Read::inClap, Move.CLAP, 0, 3),
            link(null, Read::far, Move.VAULT, 0, 2),
            link(Move.CLAP, Read::hugging, Move.SLOP, 3, 4),
            link(Move.CLAP, r -> r.inClap() || r.midRange(), Move.CLAP, 8, 2),
            link(Move.CLAP, Read::far, Move.VAULT, 6, 3),
            link(Move.SLOP, r -> r.inClap() || r.midRange(), Move.CLAP, 4, 4),
            link(Move.SLOP, Read::far, Move.VAULT, 8, 2),
            // after the vault it stays bent over its tongs to the clip's end (its punish window), then answers
            link(Move.VAULT, Read::hugging, Move.SLOP, AFTER_VAULT, 3),
            link(Move.VAULT, r -> r.inClap() || r.midRange(), Move.CLAP, AFTER_VAULT, 3));
    private static BossCombo.Link<Move, Read> link(@Nullable Move after, Predicate<Read> when, Move to, int gap,
            int weight) {
        return new BossCombo.Link<>(after, when, to, gap, weight);
    }

    /** Links a string runs in each phase. */
    private static final int[] BUDGET = {2, 2, 3, 4};
    /** Ticks it rests between strings, and how long a string read clean leaves it spent. */
    private static final int REST = 24;
    private static final int SPENT = 24;
    /** How far it looks for a new partner, and the farthest one it reads at all. */
    private static final double PARTNERS = 14.0;
    private static final double READ_REACH = 24.0;
    /** Its stride between links when the next is a clap and its partner stands past the jaws. */
    private static final double STRIDE = 1.2;

    private final FoundryKeeperEntity keeper;
    private final BossCombo<Move, Read> combo;
    private int rest;

    KeeperCombos(FoundryKeeperEntity keeper) {
        this.keeper = keeper;
        this.combo = new BossCombo<>(this, LINKS, keeper.getRandom());
    }

    boolean running() {
        return combo.running();
    }

    /** Opens a string on {@code target}, if it is rested and an opener holds for where they stand. */
    boolean open(LivingEntity target) {
        if (combo.running() || rest > 0 || keeper.windingUp()) return false;
        int phase = Math.min(keeper.phase(), BUDGET.length - 1);
        return combo.open(target, BUDGET[phase]);
    }

    /** Server, every tick after its blows have landed. */
    void tick() {
        if (rest > 0) rest--;
        combo.tick();
    }

    /** A link's blow landed on {@code victim}. */
    void drewBlood(LivingEntity victim) {
        combo.drewBlood(victim);
    }

    /** Cut off (quenched, a phase, death): the string ends at once. */
    void stop() {
        combo.stop();
        rest = REST;
    }

    @Override
    public @Nullable Read read(LivingEntity partner) {
        if (!partner.isAlive() || partner.distanceToSqr(keeper) > READ_REACH * READ_REACH) return null;
        return new Read(Math.hypot(partner.getX() - keeper.getX(), partner.getZ() - keeper.getZ()));
    }

    @Override
    public boolean can(Move move) {
        return switch (move) {
            case CLAP -> FoundryKeeperEntity.LIMBS.can(keeper.parts(), "tong_clap");
            case SLOP -> keeper.slop().can();
            case VAULT -> FoundryKeeperEntity.LIMBS.can(keeper.parts(), KeeperVault.CLIP) && keeper.vault().ready();
        };
    }

    @Override
    public boolean perform(Move move, LivingEntity partner) {
        if (!(keeper.level() instanceof ServerLevel level)) return false;
        return switch (move) {
            case CLAP -> keeper.clap(partner);
            case SLOP -> keeper.slop().start(level, partner);
            case VAULT -> keeper.vault().start(level, partner);
        };
    }

    @Override
    public int beat(Move move) {
        return switch (move) {
            case CLAP -> FoundryKeeperEntity.CLAP_IMPACT;
            case SLOP -> KeeperSlop.IMPACT;
            case VAULT -> KeeperVault.LANDS;
        };
    }

    @Override
    public void between(Move next, LivingEntity partner, int ticks) {
        // A clap wants its partner in the jaws' band: past it, the Keeper strides in; otherwise it holds and turns.
        if (next == Move.CLAP && partner.distanceTo(keeper) > FoundryKeeperEntity.CLAP_OUTER) {
            keeper.getNavigation().moveTo(partner, STRIDE);
        } else {
            keeper.getNavigation().stop();
        }
        keeper.getLookControl().setLookAt(partner, 30.0F, 30.0F);
    }

    @Override
    public @Nullable LivingEntity nextPartner(Set<UUID> bled) {
        LivingEntity best = null;
        double nearest = PARTNERS * PARTNERS;
        for (Player p : keeper.level().getEntitiesOfClass(Player.class, keeper.getBoundingBox().inflate(PARTNERS),
                p -> p.isAlive() && !p.isCreative() && !p.isSpectator() && !bled.contains(p.getUUID()))) {
            double d = p.distanceToSqr(keeper);
            if (d < nearest) {
                nearest = d;
                best = p;
            }
        }
        return best;
    }

    @Override
    public void ended(boolean clean, int links) {
        rest = REST;
        if (clean && links >= 2) keeper.spent(SPENT); // read clean: it stands spent, the opening to punish
    }
}
