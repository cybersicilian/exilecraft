package com.cybersicilian.exile_core.ui.client;

import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.cybersicilian.exile.rules.units.PhysicalUnits.Scale;
import java.math.BigDecimal;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;

/**
 * Create and its add-ons append a separate component after a number or a pair of numbers.
 * Return a new line only for an identified unit and a complete numeric value. Keep the
 * style of each part, including the prefix and separator, without changing the source.
 */
public final class JoinedReadout {
    private JoinedReadout() {}

    public static MutableComponent append(MutableComponent line, Component suffix) {
        if (line == null || suffix == null) return null;
        boolean coefficient = false;
        String unit;
        if (suffix.getContents() instanceof TranslatableContents key) {
            coefficient = key.getKey().equals("create.generic.unit.rpm");
            if (!coefficient && !key.getKey().equals("create.generic.unit.stress")) return null;
            unit = "su";
        } else {
            unit = literal(suffix);
            if (!unit.equals(" FE") && !unit.equals(" FE/t") && !unit.equals(" FE/mB")
                    && !unit.equals(" mB/t") && !unit.equals(" pN")) return null;
        }
        var parts = line.getSiblings();
        int last = parts.size() - 1;
        if (coefficient) {
            // A stress coefficient is shown as '8x RPM'. An ordinary speed keeps its RPM.
            if (last < 0 || !literal(parts.get(last)).strip().equals("x")) return null;
            last--;
        } else if (last >= 0 && literal(parts.get(last)).isBlank()) {
            last--;
        }
        int first = last >= 1 && literal(parts.get(last - 1)).strip().equals("/") ? last - 2 : last;
        var a = first < 0 ? line : parts.get(first);
        var b = last < 0 ? line : parts.get(last);
        var low = MeasuredTranslation.decimal(literal(a));
        var high = first == last ? low : MeasuredTranslation.decimal(literal(b));
        if (low == null || high == null) return null;
        BigDecimal extent = low.abs().max(high.abs());
        Scale scale = switch (unit) {
            case "su" -> PhysicalUnits.shaft(extent);
            case " FE/t" -> PhysicalUnits.power(extent);
            case " mB/t" -> PhysicalUnits.FLUID_RATE;
            case " pN" -> new Scale("N", BigDecimal.ONE); // Sable thrust already uses the simulated force.
            default -> PhysicalUnits.energy(extent);
        };
        var value = Component.literal(scale.number(low)).withStyle(a.getStyle());
        var result = value;
        if (first >= 0) {
            result = line.plainCopy().withStyle(line.getStyle());
            for (int i = 0; i < first; i++) result.append(parts.get(i));
            result.append(value);
        }
        if (last != first) {
            result.append(parts.get(last - 1));
            result.append(Component.literal(scale.number(high)).withStyle(b.getStyle()));
        }
        String per = coefficient ? "/RPM" : unit.equals(" FE/mB") ? "/mB" : "";
        return result.append(Component.literal(" " + scale.symbol() + per).withStyle(suffix.getStyle()));
    }

    private static String literal(Component part) {
        return part.getContents() instanceof PlainTextContents text ? text.text() : "?";
    }
}
