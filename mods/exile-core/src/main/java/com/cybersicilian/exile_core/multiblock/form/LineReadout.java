package com.cybersicilian.exile_core.multiblock.form;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;

/** Read only the installed addon's public observations on the targeted, loaded entity.
 * The caller is responsible for read authorization. No network or machine commands are issued. */
public final class LineReadout {
    private static final String NS = "light_bulb_addon_create_crafts_and__addions:";
    private static final String PACKAGE = "de.nightstudio.light_bulb_addon_create_crafts_and__addions.blockentity.";
    private record Spec(String type, String[] getters) {}
    private static final Map<String, Spec> SPECS = Map.of(
        NS + "power_meter", new Spec("PowerMeterBlockEntity", new String[]{"getNow", "getAverage", "isFeedIn"}),
        NS + "flow_meter", new Spec("FluidInlineBlockEntity", new String[]{"getPerSecond"}),
        NS + "fence_energizer", new Spec("FenceEnergizerBlockEntity", new String[]{"isEnabled", "isLive", "getFenceLength"}),
        NS + "fuse_box", new Spec("FuseBoxBlockEntity", new String[]{"isSupplying", "getComparatorOutput"})
    );
    private static final ClassValue<Optional<Map<String, Method>>> METHODS = new ClassValue<>() {
        @Override protected Optional<Map<String, Method>> computeValue(Class<?> type) {
            for (Spec spec : SPECS.values()) {
                if (!type.getName().equals(PACKAGE + spec.type())) continue;
                try {
                    var methods = new java.util.HashMap<String, Method>();
                    for (String getter : spec.getters()) methods.put(getter, type.getMethod(getter));
                    return Optional.of(Map.copyOf(methods));
                } catch (NoSuchMethodException | SecurityException | LinkageError unavailable) {
                    return Optional.empty();
                }
            }
            return Optional.empty();
        }
    };
    private LineReadout() {}

    public static String read(ServerLevel level, BlockPos pos, Direction side) {
        if (level == null || pos == null || side == null || !level.hasChunkAt(pos)) return null;
        var state = level.getBlockState(pos);
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        Spec spec = SPECS.get(id);
        if (spec == null) return null;
        var entity = level.getBlockEntity(pos);
        if (entity == null || entity.isRemoved() || entity.getLevel() != level
                || !pos.equals(entity.getBlockPos()) || state != entity.getBlockState()
                || !entity.getClass().getName().equals(PACKAGE + spec.type())) return null;
        var methods = METHODS.get(entity.getClass());
        if (methods.isEmpty()) return null;
        try {
            var m = methods.get();
            return switch (id.substring(NS.length())) {
                case "power_meter" -> {
                    Object now = m.get("getNow").invoke(entity), avg = m.get("getAverage").invoke(entity);
                    Object feed = m.get("isFeedIn").invoke(entity);
                    if (!(now instanceof Integer n) || !(avg instanceof Integer a) || !(feed instanceof Boolean f)) yield null;
                    yield "Meter reading " + n + " • Meter average " + a + " • " + (f ? "Feed-in mode on" : "Feed-in mode off");
                }
                case "flow_meter" -> {
                    Object value = m.get("getPerSecond").invoke(entity);
                    yield value instanceof Integer n ? "Meter flow • " + n + " per second" : null;
                }
                case "fence_energizer" -> {
                    Object enabled = m.get("isEnabled").invoke(entity), live = m.get("isLive").invoke(entity);
                    Object length = m.get("getFenceLength").invoke(entity);
                    if (!(enabled instanceof Boolean e) || !(live instanceof Boolean l) || !(length instanceof Integer n) || n < 0) yield null;
                    yield "Fence energizer • " + (e ? "Enabled" : "Disabled") + " • " + (l ? "Live" : "Not live") + " • Fence length " + n;
                }
                case "fuse_box" -> {
                    Object supply = m.get("isSupplying").invoke(entity), output = m.get("getComparatorOutput").invoke(entity);
                    if (!(supply instanceof Boolean s) || !(output instanceof Integer n) || n < 0 || n > 15) yield null;
                    yield "Fuse box • " + (s ? "Supplying" : "Not supplying") + " • Comparator " + n;
                }
                default -> null;
            };
        } catch (IllegalAccessException | InvocationTargetException | RuntimeException | LinkageError unavailable) {
            return null;
        }
    }
}
