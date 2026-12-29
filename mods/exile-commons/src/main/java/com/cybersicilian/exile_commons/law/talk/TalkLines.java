package com.cybersicilian.exile_commons.law.talk;

import com.cybersicilian.exile.rules.crime.Charter;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile.rules.crime.Heat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Every lang key the law's talk says or labels (docs/crime/talk.md), so a unit test finds each one. The code builds keys
 * only through here. No Minecraft types.
 */
public final class TalkLines {
    public static final String ROOT = "exile_commons.law_talk.";
    private static final List<String> FIXED = new ArrayList<>();

    // Buttons.
    public static final String BRIBE = k("bribe"), THREATEN = k("threaten"), LIE = k("lie"), LIE_SURE = k("lie_sure"),
            FAVOUR = k("favour"), LAW = k("law"), TRADES = k("trades"), RETURN = k("return"), AMENDS = k("amends"),
            BLAME = k("blame"), KNOW_A_GUY = k("know_a_guy"), BACK_ROOM = k("back_room"), TALL_TALE = k("tall_tale"),
            BANKRUPTCY = k("bankruptcy");
    // Said when a button is stale (the moment it was for has passed).
    public static final String ANYTHING = k("anything");
    // A witness.
    public static final String ACCUSE_UNSURE = k("accuse.unsure"), WITNESS_DONE = k("witness.done"),
            WITNESS_LATE = k("witness.late"), SHORT = k("short"), BRIBE_DONE = k("bribe.done"),
            BRIBE_REFUSED = k("bribe.refused"), THREATEN_DONE = k("threaten.done"), THREATEN_FAILED = k("threaten.failed"),
            LIE_DONE = k("lie.done"), LIE_FAILED = k("lie.failed"), FAVOUR_DONE = k("favour.done"),
            BLAME_DONE = k("blame.done");
    // Bribery's and Intimidation's perks (CrimePerks, Leverage).
    public static final String BRIBE_CREDIT = k("bribe.credit"), THREATEN_LEAVES = k("threaten.leaves"),
            IOU_SETTLE = k("iou"), IOU_DONE = k("iou.done"), PATROLS = k("patrols"), PATROLS_DONE = k("patrols.done"),
            GOOD_COP = k("good_cop"), GOOD_COP_DONE = k("good_cop.done"), GOOD_COP_FAILED = k("good_cop.failed"),
            SHAKEDOWN = k("shakedown"), SHAKEDOWN_DONE = k("shakedown.done"), PROTECTION = k("protection"),
            COLLECT = k("collect"), COLLECT_DONE = k("collect.done"), COLLECT_SHORT = k("collect.short");
    // Fencing's asks.
    public static final String GUY_DONE = k("know_a_guy.done"), GUY_NONE = k("know_a_guy.none"),
            BACK_ROOM_DONE = k("back_room.done");
    // Ways out: Tall Tale and Bankruptcy.
    public static final String TALL_TALE_DONE = k("tall_tale.done"), BANKRUPTCY_DONE = k("bankruptcy.done");
    // The law here, as a posted page.
    public static final String LAW_TITLE = k("law.title"), LAW_KIND = k("law.kind"), LAW_FREE = k("law.free"),
            LAW_COST = k("law.cost"), LAW_YOU = k("law.you"), LAW_YOU_CLEAN = k("law.you_clean"),
            LAW_COMING = k("law.coming");
    // Who trades in this.
    public static final String FIND = k("trades.find");
    public static final String HERE = k("trades.here");
    public static final String SHUT = k("trades.shut");
    public static final String COUNTER = k("trades.counter");
    public static final String BID = k("trades.bid");
    public static final String SALE = k("trades.sale");
    public static final String NEEDS = k("trades.needs");
    public static final String ENOUGH = k("trades.enough");
    public static final String MISSING = k("trades.missing");
    public static final String TRADES_NONE = k("trades.none"), TRADES_SELF = k("trades.self"),
            TRADES_BUYS = k("trades.buys"), TRADES_SELLS = k("trades.sells"), TRADES_BOTH = k("trades.both"),
            STOLEN_HONEST = k("stolen.honest"), STOLEN_FENCE = k("stolen.fence"), STOLEN_AWAY = k("stolen.away"),
            STOLEN_NONE = k("stolen.none"), STOLEN_SELF = k("stolen.self"), STOLEN_GUARD = k("stolen.guard");
    // Giving back and making amends.
    public static final String RETURN_DONE = k("return.done"), RETURN_THANKS = k("return.thanks"),
            AMENDS_DONE = k("amends.done");

    private TalkLines() {}

    /** A witness's accusation, sure of what they saw. */
    public static String accuse(CrimeKind kind) {
        return ROOT + "accuse." + name(kind);
    }

    /** A crime's icon and name. */
    public static String kind(CrimeKind kind) {
        return ROOT + "kind." + name(kind);
    }

    /** A heat band's icon and name. */
    public static String band(Heat.Band band) {
        return ROOT + "band." + name(band);
    }

    /** A holding's temper in a few words. */
    public static String temper(Charter.Temper temper) {
        return ROOT + "temper." + name(temper);
    }

    /** Every key above, the per-crime, per-band and per-temper ones included. */
    public static List<String> all() {
        List<String> out = new ArrayList<>(FIXED);
        for (CrimeKind kind : CrimeKind.values()) {
            out.add(accuse(kind));
            out.add(kind(kind));
        }
        for (Heat.Band band : Heat.Band.values()) out.add(band(band));
        for (Charter.Temper temper : Charter.Temper.values()) out.add(temper(temper));
        return out;
    }

    private static String name(Enum<?> e) {
        return e.name().toLowerCase(Locale.ROOT);
    }

    private static String k(String path) {
        String key = ROOT + path;
        FIXED.add(key);
        return key;
    }
}
