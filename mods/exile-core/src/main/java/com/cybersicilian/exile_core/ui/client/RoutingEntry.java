package com.cybersicilian.exile_core.ui.client;

import com.cybersicilian.exile.rules.units.PhysicalUnits;
import java.math.BigDecimal;

/** The routing node edits an energy amount per pulse. Its server clamp remains in FE. */
public final class RoutingEntry {
    private RoutingEntry() {}

    /** The original seven-digit transfer field has one decimal place in kJ. */
    public static boolean accepts(String input) {
        return input.isEmpty() || input.matches("[0-9]{1,6}(?:[.,][0-9]?)?");
    }

    public static int nativeAmount(String input) {
        return new BigDecimal(input.replace(',', '.')).divide(PhysicalUnits.KILOJOULES.factor()).intValueExact();
    }
}
