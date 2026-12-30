package com.cybersicilian.exile_commons.finance;

import com.cybersicilian.exile_core.purse.BeadText;

/** Presentation boundary. Ledger entries and orders continue to use whole garnets.
 * The purse owns denomination splitting, glyphs and accessible speech. */
public final class DeskMoney {
    private DeskMoney() {}

    public static String amount(long garnets) {
        return garnets<0?"−"+BeadText.format(Math.negateExact(garnets)):BeadText.format(garnets);
    }
}
