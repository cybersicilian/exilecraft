package com.cybersicilian.exile_core.ui.client;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.cybersicilian.exile.rules.units.PhysicalUnits.Scale;
import java.math.BigDecimal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Complete, non-translatable strings from the pinned machine and vehicle readouts only. */
public final class MeasuredLiterals {
    private static final String NUMBER = "([+-]?(?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)(?:\\.[0-9]+)?[kKMGTPE]?)";
    private static final Pattern READING = Pattern.compile("(?<![\\w.,])" + NUMBER
            + "(?: *\\/ *" + NUMBER + ")? +(k?FE(?:/[ts])?|IF|OP(?:/t)?|su|K|mB/t)\\b");

    private MeasuredLiterals() {}

    /** Fixed adjacent kW caption. The int and long entry points match the original formatters. */
    public static String kilowatts(int rate) { return kilowatts((long) rate); }
    public static String kilowatts(long rate) { return PhysicalUnits.KILOWATTS.number(rate); }

    public static String display(String text) {
        return READING.matcher(text).replaceAll(match -> {
            BigDecimal a = MeasuredTranslation.decimal(match.group(1));
            BigDecimal b = match.group(2) == null ? a : MeasuredTranslation.decimal(match.group(2));
            if (a == null || b == null) return Matcher.quoteReplacement(match.group());
            String unit = match.group(3);
            if (unit.startsWith("k")) {
                a = a.movePointRight(3);
                b = b.movePointRight(3);
            }
            if (unit.equals("K")) {
                a = a.subtract(MeasuredTranslation.FREEZING);
                b = b.subtract(MeasuredTranslation.FREEZING);
            }
            BigDecimal extent = a.abs().max(b.abs());
            Scale scale = unit.equals("K") ? PhysicalUnits.CELSIUS
                    : unit.equals("mB/t") ? PhysicalUnits.FLUID_RATE
                    : unit.endsWith("/t") ? PhysicalUnits.power(extent)
                    : unit.endsWith("/s") ? new Scale("W", BigDecimal.valueOf(EnergyUnits.JOULES_PER_FE))
                    : unit.equals("su") ? PhysicalUnits.shaft(extent) : PhysicalUnits.energy(extent);
            String sign = match.group(1).startsWith("+") ? "+" : "";
            String value = sign + scale.number(a);
            if (match.group(2) != null) value += " / " + scale.number(b);
            return value + " " + scale.symbol();
        });
    }
}
