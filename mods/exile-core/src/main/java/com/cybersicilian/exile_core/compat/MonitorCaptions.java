package com.cybersicilian.exile_core.compat;

import java.util.ArrayList;
import java.util.Map;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

/**
 * These CelesTech monitors draw the number and its caption at independent coordinates.
 * Require both halves before adapting power. Preserve the descriptor, stack and layout
 * calls. A percentage bar has only a caption and no numeric stock to rescale.
 */
final class MonitorCaptions {
    private record Rate(String formatter, String source, int labels) {}

    private static final Map<String, Rate> POWER = Map.of(
            "PantallasAnexo.energiaAstillero", new Rate("valueOf", "energia", 1),
            "AppPanelSolarProd.columna", new Rate("valueOf", "", 1),
            "MonitorGenerador.dibujar", new Rate("formatoFE", "", 1),
            "TransductorCineticoRenderer.pantalla", new Rate("valueOf", "gastoActual", 2),
            "TransductorCineticoScreen.lambda$dibujarFondo$5", new Rate("miles", "gasto", 1));

    private static final Map<String, Map<String, String>> CAPTIONS = Map.of(
            "PantallasAnexo.suministros", Map.of("FE", "J"),
            "MonitorPlataforma.dibujar", Map.of("FE", "J"),
            "AstilleroScreen.columnaDerecha", Map.of("FE", "J"),
            "TransductorCineticoScreen.lambda$dibujarFondo$5", Map.of("FE", "J"),
            "TransductorCineticoRenderer.pantalla", Map.of("FE", "J", "su", "W"),
            "MejorasScreen.filas", Map.of(" K", " °C")); // Stability margin is a difference.

    private MonitorCaptions() {}

    static int apply(ClassNode type) {
        if (!type.name.startsWith("com/crist/celestech/")) return 0;
        String screen = type.name.substring(type.name.lastIndexOf('/') + 1);
        int changes = 0;
        for (var method : type.methods) {
            String key = screen + "." + method.name;
            var rate = POWER.get(key);
            var captions = CAPTIONS.get(key);
            if (rate == null && captions == null) continue;
            var numbers = new ArrayList<MethodInsnNode>();
            var labels = new ArrayList<LdcInsnNode>();
            for (var instruction : method.instructions) {
                if (instruction instanceof LdcInsnNode label && label.cst instanceof String text) {
                    if (captions != null && captions.containsKey(text)) {
                        label.cst = captions.get(text);
                        changes++;
                    }
                    if ("FE/t".equals(text)) labels.add(label);
                }
                if (rate != null && instruction instanceof MethodInsnNode call && matches(call, rate))
                    numbers.add(call);
            }
            if (rate == null || numbers.size() != 1 || labels.size() != rate.labels()) continue;
            var number = numbers.getFirst();
            number.owner = "com/cybersicilian/exile_core/ui/client/MeasuredLiterals";
            number.name = "kilowatts";
            for (var label : labels) label.cst = "kW";
            changes++;
        }
        return changes;
    }

    private static boolean matches(MethodInsnNode call, Rate rate) {
        if (call.getOpcode() != Opcodes.INVOKESTATIC || !call.name.equals(rate.formatter())) return false;
        if (!call.desc.equals("(I)Ljava/lang/String;") && !call.desc.equals("(J)Ljava/lang/String;")) return false;
        if (rate.source().isEmpty()) return true;
        var op = call.getPrevious();
        while (op != null && (op.getOpcode() < 0 || op.getOpcode() == Opcodes.I2L)) op = op.getPrevious();
        return op instanceof MethodInsnNode source && source.name.equals(rate.source()) && source.desc.equals("()I");
    }
}
