package com.cybersicilian.exile_core.ui.client;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.units.PhysicalUnits;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class MeasuredTranslationTest {
    private static String display(String key, String format, Object... arguments) {
        Object[] original = arguments.clone();
        var converted = MeasuredTranslation.convert(key, format, arguments);
        assertNotNull(converted);
        assertArrayEquals(original, arguments);
        return String.format(Locale.ROOT, converted.template(), converted.arguments());
    }

    @Test void nativeRatiosAndIndicesSurviveFormatting() {
        assertEquals("1 / 2 MJ (50%)", display("gui.celestech.energy", "%s / %s FE (%s%%)", "10,000", 20000, 50));
        assertEquals("500 / 800 J", display("des.superbwarfare.charging_station.energy", "%1$s / %2$s FE", 5, 8));
        assertEquals("0.05 / 1 s (base 2 s)", display("tooltip.oritech.progress_indicator", "%d / %d ticks (base %d ticks)", 1, 20, 40));
        assertEquals("250 kJ / 800 kJ", display("gui.complicated_bees.energy_cell", "%skFE / %skFE", "2.5", 8));
        assertEquals("2 MJ", display("gui.celestech.thermo", "%s kFE", 20));
        assertEquals("5 s, 16 kW", display("chat.immersiveengineering.info.energyTransfered", "%1$s ticks, %2$s Flux/t", 100, 8));
        assertEquals("50 J @2 MW", display("module.draconicevolution.undying.energy.value", "%sOP @%s OP/t", .5, "1k"));
        assertEquals("8 kW", display("title.oritech.machine_energy_production", "%s RF/t", 4));
    }

    @Test void exactPrefixesAgreeInEachReadout() {
        String raw = "9999999999999999";
        String expected = "999.9999999999999 PJ";
        assertEquals(expected, display("gui.celestech.energy", "%s FE", raw));
        assertEquals(expected, MeasuredLiterals.display(raw + " FE"));
        assertEquals(expected, JoinedReadout.append(Component.literal(raw), Component.literal(" FE")).getString());
    }

    @Test void steamStressAndTemperatureAreDifferentQuantities() {
        assertEquals("240 mB/s", display("title.oritech.steam_production", "%s su/t", 12));
        assertEquals("240 mB/s", display("title.oritech.steam_consumption", "%s su/t", 240));
        assertEquals("2.4 kW", display("createdieselgenerators.tooltip.fuelStress", "%1$s su", 240));
        assertEquals("26.85 °C", display("wiki.celestech.receta.fundicion", "%s K", 300));
        assertEquals("30 °C", display("gui.celestech.termo.delta", "%s K", 30));
        assertEquals("30 °C/s", display("text.oritech.reactor.generated_heat", "%s K/t", 1.5));
    }

    @Test void unrelatedTextAndOpaqueNumbersStayIntact() {
        assertNull(MeasuredTranslation.convert("chat.type.text", "%s FE", new Object[]{100}));
        assertNull(MeasuredTranslation.convert("tooltip.oritech.energy_stored", "%s RF", new Object[]{"1 kJ"}));
        assertNull(MeasuredTranslation.convert("tooltip.oritech.energy_usage_base", "%s / %s RF", new Object[]{"?", 50}));
        assertNull(MeasuredTranslation.convert("tooltip.oritech.rf_rate", "%s RF/t", new Object[]{Double.NaN}));
        assertNull(MeasuredTranslation.convert("tooltip.oritech.rf_rate", "%s RF/t", new Object[]{}));
        assertEquals("4.2 / 50 kJ (8%)", MeasuredLiterals.display("42 / 500 FE (8%)"));
        assertEquals(" +2 kW", MeasuredLiterals.display(" +1 OP/t"));
        assertEquals("100 / 500 J", MeasuredLiterals.display("1/5 IF"));
        assertEquals("item.mod.iron_FE", MeasuredLiterals.display("item.mod.iron_FE"));
    }

    @Test void routingEditorPreservesEveryNativeDetent() {
        for (int amount : new int[] {0, 1, 9, 10, 500, 10000, 9999999}) {
            String text = PhysicalUnits.KILOJOULES.number(amount);
            assertTrue(RoutingEntry.accepts(text));
            assertEquals(amount, RoutingEntry.nativeAmount(text));
        }
        assertEquals(7, RoutingEntry.nativeAmount("0,7"));
        assertFalse(RoutingEntry.accepts("2.34"));
        assertFalse(RoutingEntry.accepts("-1"));
        assertFalse(RoutingEntry.accepts("1000000"));
    }

    @Test void separateUnitsKeepRatiosAndRates() {
        var input = Component.literal("  ").append("250").append(" / ").append("1000");
        assertEquals("  25 / 100 kJ", JoinedReadout.append(input, Component.literal(" FE")).getString());
        assertEquals("  250 / 1000", input.getString());
        var value = Component.literal("Fuel ").append("2.5");
        assertEquals("Fuel 250 J/mB", JoinedReadout.append(value, Component.literal(" FE/mB")).getString());
        assertEquals("Fuel 5 kW", JoinedReadout.append(value, Component.literal(" FE/t")).getString());
        assertEquals("Fuel 50 mB/s", JoinedReadout.append(value, Component.literal(" mB/t")).getString());
        assertEquals("26.85 °C", MeasuredLiterals.display("300 K"));
        assertEquals("32", MeasuredLiterals.kilowatts(16));
        assertEquals("4294967294", MeasuredLiterals.kilowatts(Integer.MAX_VALUE));
        assertEquals("400 mB/s", MeasuredLiterals.display("20 mB/t"));
    }

    @Test void createKeepsTheSourceAndStyle() {
        var unit = Component.translatable("create.generic.unit.stress");
        var raw = Component.literal("1,024").withStyle(ChatFormatting.GREEN);
        var watts = JoinedReadout.append(raw, unit);
        assertEquals("10.24 kW", watts.getString());
        assertEquals(raw.getStyle(), watts.getStyle());
        assertEquals("1,024", raw.getString());
        assertEquals("80 W/RPM", JoinedReadout.append(Component.literal("8").append("x "),
                Component.translatable("create.generic.unit.rpm")).getString());
        assertNull(JoinedReadout.append(raw, Component.translatable("create.generic.unit.rpm")));
        assertNull(JoinedReadout.append(Component.literal("No reading"), unit));
    }
}
