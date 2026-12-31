package com.cybersicilian.exile_commons.law.talk;

import com.cybersicilian.exile.rules.crime.CrimeUnlocks;
import com.cybersicilian.exile.rules.crime.LawEnds;
import com.cybersicilian.exile.rules.crime.Persuasion;
import com.cybersicilian.exile.rules.crime.Persuasion.Approach;
import com.cybersicilian.exile_commons.law.CrimePerks;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Bribery's and Intimidation's everyday talk buttons (#1501; the rules are in {@code law/CrimePerks}):
 * <ul>
 *   <li><b>Settle the IOU</b> (Bribery 30): anyone of the town you owe takes the beads for a bribe made on credit.</li>
 *   <li><b>Send the patrols elsewhere</b> (Bribery 90, Bought): a guard on your payroll, once a day; the town's
 *       watch looks away from you for a day.</li>
 *   <li><b>Shakedown</b> (Intimidation, level 45), <b>Protection</b> (level 99): at someone who keeps a shop, a
 *       third off for the day, or a week's coin from the till each week ({@link CrimePerks}).</li>
 *   <li><b>Good Cop</b> (Intimidation 30): after a holder's threat fails on a witness, another player may talk that
 *       witness round for them within {@link #SOFT_TICKS}, once, at twice their own chance of a lie believed. It
 *       trains the talker's Lying and the holder's Intimidation.</li>
 * </ul>
 */
final class Leverage {
    static final String SETTLE = LawTalk.PREFIX + "iou", PATROLS = LawTalk.PREFIX + "patrols",
            GOOD_COP = LawTalk.PREFIX + "good_cop", SHAKEDOWN = LawTalk.PREFIX + "shakedown",
            PROTECTION = LawTalk.PREFIX + "protection", COLLECT = LawTalk.PREFIX + "collect";
    /** How long a shaken witness will hear a friend out (a minute), and the most a doubled chance comes to. */
    static final long SOFT_TICKS = 1200;
    static final double GOOD_COP_MOST = 0.95;

    /** A witness shaken by a threat that failed: whose case it is, who threatened, how sure and how grave, until when. */
    private record Soft(UUID offender, UUID threatener, double noticed, int severity, long until) {}

    private static final Map<UUID, Soft> SOFTENED = new ConcurrentHashMap<>();

    private Leverage() {}

    /** A Good Cop holder's threat failed on {@code a}'s witness: a friend may now talk them round. */
    static void softened(Ask a, Witness.Case c) {
        SOFTENED.put(a.entity().getUUID(), new Soft(a.me(), a.player().getUUID(), c.noticed(), c.severity(),
                a.level().getGameTime() + SOFT_TICKS));
    }

    /** The buttons this person offers the player, if any. */
    static void options(Ask a, List<Talk.Option> out) {
        CrimePerks.iou(a.player()).filter(owed -> owed.town().equals(a.townId())).ifPresent(owed ->
                out.add(new Talk.Option(SETTLE, Ask.line(TalkLines.IOU_SETTLE), Ask.coins(owed.copper()))));
        if (CrimePerks.canSendPatrols(a.player(), a.entity())) out.add(new Talk.Option(PATROLS, Ask.line(TalkLines.PATROLS)));
        soft(a).ifPresent(s -> out.add(new Talk.Option(GOOD_COP,
                Ask.line(TalkLines.GOOD_COP, Component.literal(Persuasion.percent(chance(a, s)) + "%")))));
        // Intimidation's unlocks at a shop: Shakedown (45), Protection (99) and the week's coin.
        if (CrimePerks.canShake(a.player(), a.person())) out.add(new Talk.Option(SHAKEDOWN, Ask.line(TalkLines.SHAKEDOWN)));
        if (CrimePerks.protectionDue(a.player(), a.person())) {
            out.add(new Talk.Option(COLLECT, Ask.line(TalkLines.COLLECT), Ask.coins(CrimeUnlocks.PROTECTION_COPPER)));
        } else if (CrimePerks.canProtect(a.player(), a.person())) {
            out.add(new Talk.Option(PROTECTION, Ask.line(TalkLines.PROTECTION), Ask.coins(CrimeUnlocks.PROTECTION_COPPER)));
        }
    }

    /** The answer to one of this class's buttons; empty for any other. */
    static Optional<Component> answer(Ask a, String option) {
        return switch (option) {
            case SETTLE -> Optional.of(settle(a));
            case PATROLS -> Optional.of(patrols(a));
            case GOOD_COP -> Optional.of(goodCop(a));
            case SHAKEDOWN -> Optional.of(shakedown(a));
            case PROTECTION -> Optional.of(protection(a));
            case COLLECT -> Optional.of(collect(a));
            default -> Optional.empty();
        };
    }

    private static Component settle(Ask a) {
        if (CrimePerks.iou(a.player()).filter(owed -> owed.town().equals(a.townId())).isEmpty()) return Ask.line(TalkLines.ANYTHING);
        if (!CrimePerks.settle(a.player())) {
            Cue.no(a.player(), a.entity(), Why.EMPTY);
            return Ask.line(TalkLines.SHORT);
        }
        Cue.took(a.level(), a.entity().blockPosition());
        return Ask.line(TalkLines.IOU_DONE);
    }

    private static Component patrols(Ask a) {
        if (!CrimePerks.canSendPatrols(a.player(), a.entity())) return Ask.line(TalkLines.ANYTHING);
        CrimePerks.sendPatrols(a.player(), a.town());
        return Ask.line(TalkLines.PATROLS_DONE);
    }

    /** Shakedown: a third off at this counter until the day turns, and they think the worse of you. */
    private static Component shakedown(Ask a) {
        if (!CrimePerks.shake(a.player(), a.person())) return Ask.line(TalkLines.ANYTHING);
        a.regard(-Persuasion.threatRegard(a.bonus("intimidation.standing_lost_threats")));
        return Ask.line(TalkLines.SHAKEDOWN_DONE);
    }

    /** Protection: the deal is struck, with its grudge, and the first week's coin comes with it when the till has it. */
    private static Component protection(Ask a) {
        if (!CrimePerks.protect(a.player(), a.person())) return Ask.line(TalkLines.ANYTHING);
        a.regard(-Persuasion.threatRegard(a.bonus("intimidation.standing_lost_threats")));
        return collect(a);
    }

    private static Component collect(Ask a) {
        if (!CrimePerks.protectionDue(a.player(), a.person())) return Ask.line(TalkLines.ANYTHING);
        if (CrimePerks.collect(a.player(), a.town(), a.person()) <= 0) {
            Cue.no(a.player(), a.entity(), Why.EMPTY);
            return Ask.line(TalkLines.COLLECT_SHORT);
        }
        Cue.took(a.level(), a.entity().blockPosition());
        return Ask.line(TalkLines.COLLECT_DONE);
    }

    /** The shaken witness this player may talk round: someone else's case, still warm, and still being carried. */
    private static Optional<Soft> soft(Ask a) {
        Soft s = SOFTENED.get(a.entity().getUUID());
        if (s == null) return Optional.empty();
        if (a.level().getGameTime() >= s.until() || Law.pending(a.level(), a.entity().getUUID(), s.offender()).isEmpty()) {
            SOFTENED.remove(a.entity().getUUID());
            return Optional.empty();
        }
        ServerPlayer threatener = a.level().getServer().getPlayerList().getPlayer(s.threatener());
        if (threatener == null || !Characters.is(threatener,s.offender()) || s.offender().equals(a.me())
                || !com.cybersicilian.exile_core.company.Fellows.sameParty(a.player(),threatener)) return Optional.empty();
        return Optional.of(s);
    }

    /** Twice the talker's own chance of a lie believed about this case. */
    static double chance(Ask a, Soft s) {
        return Math.min(GOOD_COP_MOST, 2 * Persuasion.chance(Approach.LIE, a.level("lying"), a.bonus("lying.chance_lie_believed"),
                s.noticed(), a.regard(), s.severity(), a.entity().isGuard()));
    }

    private static Component goodCop(Ask a) {
        Optional<Soft> found = soft(a);
        if (found.isEmpty()) return Ask.line(TalkLines.ANYTHING);
        Soft s = found.get();
        SOFTENED.remove(a.entity().getUUID());
        if (a.entity().getRandom().nextDouble() >= chance(a, s)) return Ask.line(TalkLines.GOOD_COP_FAILED);
        if (Law.silence(a.level(), a.entity().getUUID(), s.offender(), LawEnds.Silence.TALKED_ROUND) == 0) {
            return Ask.line(TalkLines.WITNESS_LATE);
        }
        NicheActs.credit(a.player(), Witness.ACT_LIE, null, s.severity());
        ServerPlayer threatener = a.level().getServer().getPlayerList().getPlayer(s.threatener());
        if (threatener != null && Characters.id(threatener).equals(s.offender())) {
            NicheActs.credit(threatener, Witness.ACT_THREATEN, null, s.severity());
        }
        return Ask.line(TalkLines.GOOD_COP_DONE);
    }
}
