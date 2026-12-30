package com.cybersicilian.exile_commons.law.talk;

import com.cybersicilian.exile_commons.law.LawPerks;
import com.cybersicilian.exile_core.cue.Talk;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;

/**
 * Talk buttons that get you out from under a town's law (#2629; the rules are in {@code law/LawPerks}):
 * <ul>
 *   <li><b>Tall Tale</b> (Lying 25): a townsperson who isn't on the watch and doesn't dislike you spreads your story,
 *       and the watch looks the wrong way for two minutes. Once a day in each town where you have heat.</li>
 *   <li><b>Bankruptcy</b> (Tax Evasion 90): a guard takes your word that you can't pay. Your heat and the warrants over
 *       the town are wiped, and you are left a Suspect there. Once a calendar year.</li>
 * </ul>
 */
final class WaysOut {
    static final String TALE = LawTalk.PREFIX + "tall_tale", BANKRUPT = LawTalk.PREFIX + "bankruptcy";

    private WaysOut() {}

    /** The buttons this person offers the player, if any. */
    static void options(Ask a, List<Talk.Option> out) {
        if (talesHere(a)) out.add(new Talk.Option(TALE, Ask.line(TalkLines.TALL_TALE)));
        if (bankruptHere(a)) out.add(new Talk.Option(BANKRUPT, Ask.line(TalkLines.BANKRUPTCY)));
    }

    /** The answer to one of this class's buttons; empty for any other. */
    static Optional<Component> answer(Ask a, String option) {
        return switch (option) {
            case TALE -> Optional.of(tale(a));
            case BANKRUPT -> Optional.of(bankrupt(a));
            default -> Optional.empty();
        };
    }

    private static Component tale(Ask a) {
        if (!talesHere(a)) return Ask.line(TalkLines.ANYTHING);
        if (!LawPerks.tellTale(a.player(),a.town(),a.entity())) return Ask.line(TalkLines.ANYTHING);
        return Ask.line(TalkLines.TALL_TALE_DONE);
    }

    private static Component bankrupt(Ask a) {
        if (!bankruptHere(a)) return Ask.line(TalkLines.ANYTHING);
        LawPerks.goBankrupt(a.player(), a.townId());
        return Ask.line(TalkLines.BANKRUPTCY_DONE);
    }

    private static boolean talesHere(Ask a) {
        return !a.entity().isGuard() && a.regard() >= 0 && a.perk(LawPerks.TALL_TALE)
                && LawPerks.canTellTale(a.level(), a.townId(), a.me());
    }

    private static boolean bankruptHere(Ask a) {
        return a.entity().isGuard() && a.perk(LawPerks.BANKRUPTCY) && LawPerks.canGoBankrupt(a.player(), a.townId());
    }
}
