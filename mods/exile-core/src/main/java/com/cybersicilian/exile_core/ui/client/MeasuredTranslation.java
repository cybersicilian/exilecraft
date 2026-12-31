package com.cybersicilian.exile_core.ui.client;

import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.cybersicilian.exile.rules.units.PhysicalUnits.Scale;
import java.math.BigDecimal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;

/**
 * Adapt the numeric slots of known machine readouts before Minecraft lays out the translation.
 * Keep the original component, argument order, unrelated styled arguments and network data intact.
 * A missing or unrecognised value leaves the whole measurement alone, including its native suffix.
 * Never run this on a rendered line, player name, chat message or arbitrary item NBT.
 */
public record MeasuredTranslation(String template, Object[] arguments) {
    private static final String SLOT = "%(?:([1-9][0-9]{0,2})\\$)?[sdf]";
    private static final Pattern FIELDS = Pattern.compile("%%|" + SLOT
            + "(?:(\\s*/\\s*| to |, Max: | - )" + SLOT + ")?"
            + "(?:[ \\u00a0]*(?:([kKMG]) ?)?(FE|RF|OP|Flux|IF|AE|su|mB|K|ticks?)"
            + "(\\s*/\\s*(?:tick|t)| per tick)?(?![a-zA-Z0-9_]))?");
    private static final Pattern NUMBER = Pattern.compile(
            "([+-]?(?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)(?:\\.[0-9]+)?)(?: ?([kKMBGTPE]))?");
    static final BigDecimal FREEZING = new BigDecimal("273.15");
    private static final Scale HEAT_RATE = new Scale("°C/s", BigDecimal.valueOf(PhysicalUnits.TICKS_PER_SECOND));

    private static boolean supported(String key) {
        return key.contains(".oritech.") || key.startsWith("oritech.text.") || key.contains(".celestech.")
                || key.contains(".immersiveengineering.") || key.contains(".draconicevolution.")
                || key.startsWith("create_submarine.") || key.contains(".neovitae.")
                || key.contains(".framedblocks.") || key.contains(".sophisticatedcore.")
                || key.equals("tfmg.fe") || key.equals("upgrade.complicated_bees.rf_label") || key.equals("gui.complicated_bees.energy_cell")
                || key.startsWith("createpropulsion.") || key.startsWith("ae2.rei_jei_integration.")
                || key.equals("tool_stat.tconstruct.energy") || key.equals("createdieselgenerators.tooltip.fuelStress")
                || key.equals("des.superbwarfare.charging_station.energy") || key.equals("aeronautics.potato_cannon.reload_ticks");
    }

    /** Null means pass the original call through, without allocating anything on the ordinary path. */
    public static MeasuredTranslation convert(String key, String template, Object[] args) {
        if (args.length == 0 || !supported(key) || template.indexOf('%') < 0) return null;
        Matcher fields = FIELDS.matcher(template);
        int next = 0;
        StringBuilder out = null;
        Object[] result = null;
        while (fields.find()) {
            if (fields.group().equals("%%")) continue;
            int a = fields.group(1) == null ? next++ : Integer.parseInt(fields.group(1)) - 1;
            String separator = fields.group(2);
            int b = separator == null ? a : fields.group(3) == null ? next++ : Integer.parseInt(fields.group(3)) - 1;
            String unit = fields.group(5);
            if (unit == null || a >= args.length || b >= args.length) continue;
            BigDecimal low = decimal(args[a]), high = a == b ? low : decimal(args[b]);
            if (low == null || high == null) continue;
            boolean rate = fields.group(6) != null;
            BigDecimal multiplier = prefix(fields.group(4));
            if (unit.equals("AE")) multiplier = multiplier.multiply(BigDecimal.valueOf(
                    com.cybersicilian.exile_core.compat.ae2.NetworkEnergy.fePerUnit()));
            low = low.multiply(multiplier);
            high = high.multiply(multiplier);
            BigDecimal extent = low.abs().max(high.abs());
            Scale scale = switch (unit) {
                case "FE", "RF", "OP", "Flux", "IF", "AE" -> rate ? PhysicalUnits.power(extent) : PhysicalUnits.energy(extent);
                case "ticks", "tick" -> PhysicalUnits.SECONDS;
                case "mB" -> rate ? PhysicalUnits.FLUID_RATE : null;
                case "K" -> rate ? HEAT_RATE : PhysicalUnits.CELSIUS;
                case "su" -> rate ? steam(key) : PhysicalUnits.shaft(extent);
                default -> null;
            };
            if (scale == null) continue;
            if (key.equals("gui.neovitae.routing.rate_max")) scale = PhysicalUnits.KILOJOULES;
            if (unit.equals("K") && !rate && !key.endsWith(".delta") && !key.endsWith(".estabilidad")) {
                low = low.subtract(FREEZING);
                high = high.subtract(FREEZING);
            }
            if (out == null) {
                out = new StringBuilder();
                result = args.clone();
            }
            result[a] = styled(args[a], scale.number(low));
            if (a != b) result[b] = styled(args[b], scale.number(high));
            String slots = slot(fields.group(1)) + (separator == null ? "" : separator + slot(fields.group(3)));
            fields.appendReplacement(out, Matcher.quoteReplacement(slots + " " + scale.symbol()));
        }
        return out == null ? null : new MeasuredTranslation(fields.appendTail(out).toString(), result);
    }

    private static String slot(String index) {
        return index == null ? "%s" : "%" + index + "$s";
    }

    private static Object styled(Object source, String number) {
        return source instanceof Component c ? Component.literal(number).withStyle(c.getStyle()) : number;
    }

    private static BigDecimal prefix(String prefix) {
        if (prefix == null) return BigDecimal.ONE;
        // Oritech abbreviates a billion as B in the numeric argument of an energy reading.
        int exponent = prefix.equals("B") ? 9 : 3 * ("KMGTPE".indexOf(prefix.toUpperCase(java.util.Locale.ROOT)) + 1);
        return BigDecimal.ONE.scaleByPowerOfTen(exponent);
    }

    static BigDecimal decimal(Object arg) {
        if (arg instanceof Number value) {
            if (!Double.isFinite(value.doubleValue())) return null;
            return new BigDecimal(value.toString());
        }
        String raw = arg instanceof Component c ? c.getString() : arg instanceof String s ? s : "";
        if (raw.isEmpty() || raw.length() > 64) return null;
        Matcher number = NUMBER.matcher(raw.trim());
        if (!number.matches()) return null;
        return new BigDecimal(number.group(1).replace(",", "")).multiply(prefix(number.group(2)));
    }

    private static Scale steam(String key) {
        // On NeoForge a tank counts mB. The engine sync packet divides consumption by
        // the 0.05 steam multiplier, so its nominal units/tick already equal mB/second.
        // Boiler production is clamped in actual mB by BoilerRateMixin before formatting.
        return switch (key) {
            case "title.oritech.steam_consumption" -> new Scale("mB/s", BigDecimal.ONE);
            case "title.oritech.steam_production" -> PhysicalUnits.FLUID_RATE;
            default -> null;
        };
    }
}
