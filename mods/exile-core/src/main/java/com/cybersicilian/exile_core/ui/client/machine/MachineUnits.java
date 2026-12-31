package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.cybersicilian.exile.rules.units.PhysicalUnits.Scale;
import com.cybersicilian.exile_core.multiblock.panel.PanelResource;
import com.cybersicilian.exile_core.multiblock.panel.PanelSignals.Point;
import net.minecraft.network.chat.Component;

/** The panel protocol carries native quantities. Only the lettering, including the
 * legends and knob previews, changes scale. Never read quantities back from a label. */
final class MachineUnits {
    private MachineUnits() {}

    static Scale scale(String key, double extent) {
        return switch (key.substring(key.lastIndexOf('.') + 1)) {
            case "fe", "op" -> PhysicalUnits.energy(extent);
            case "kfe" -> new Scale("kJ", java.math.BigDecimal.valueOf(100)); // Legacy gauge, 1,000 FE.
            case "fe_tick" -> PhysicalUnits.power(extent);
            case "mb_tick" -> PhysicalUnits.FLUID_RATE;
            case "items_tick" -> PhysicalUnits.ITEM_RATE;
            case "ticks" -> PhysicalUnits.SECONDS;
            default -> null;
        };
    }

    private static Scale scale(Point point) {
        return scale(point.unit(), Math.max(Math.abs(point.value()), Math.max(point.capacity(), Math.abs(point.threshold()))));
    }

    static Component unit(Point point) {
        Scale scale = scale(point);
        if (scale != null) return Component.literal(scale.symbol());
        return point.unit().isEmpty() ? Component.empty() : Component.translatable(point.unit());
    }

    static String number(Point point, double value, int places) {
        Scale scale = scale(point);
        return scale == null ? MeterSample.figure(value, places) : scale.number(value, places);
    }

    static Component value(Point point, double raw, int places) {
        String text = number(point, raw, places);
        return point.unit().isEmpty() ? Component.literal(text) : MachineRows.tr("dial.value", text, unit(point));
    }

    /** An adjustment and its step size use the same native detents as the server. */
    static Component setting(Point point, int value) {
        Scale scale = scale(point);
        if (scale != null) return Component.literal(scale.show(value));
        return MachineRows.tr("dial.value", CabinetInk.number(value), unit(point));
    }

    static Component energyName(PanelResource sample) {
        return sample.energy().toString().equals("neoforge:energy") ? MachineRows.tr("reading.power")
                : Component.literal(sample.energy().toString());
    }

    static String contents(PanelResource sample) {
        int n = sample.amount(), capacity = sample.capacity();
        if (sample.kind() == PanelResource.Kind.ENERGY && sample.energy().toString().equals("neoforge:energy"))
            return capacity > 0 ? PhysicalUnits.stored(n, capacity) : PhysicalUnits.stored(n);
        String amount = CabinetInk.number(n) + (capacity > 0 ? " / " + CabinetInk.number(capacity) : "");
        return sample.kind() == PanelResource.Kind.FLUID ? amount + " " + MachineRows.tr("unit.mb").getString() : amount;
    }
}
