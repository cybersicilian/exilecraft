package com.cybersicilian.exile_core.multiblock.form;

import java.lang.reflect.Method;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Optional CelesTech diagnostic snapshot. The caller authenticates access and rate-limits requests.
 * Reads only the loaded controller at {@code at}; it neither finds parts nor loads chunks. */
public final class EquipmentCE02 {
    private EquipmentCE02() {}

    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (level == null || at == null || !level.hasChunkAt(at)) return null;
        String id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).toString();
        boolean platform = id.equals("celestech:launch_platform");
        if (!platform && !id.equals("celestech:magnetic_rolling_mill")
                && !id.equals("celestech:pem_electrolyzer")
                && !id.equals("celestech:plasma_arc_furnace")) return null;
        BlockEntity be = level.getBlockEntity(at);
        String expected = platform ? "com.crist.celestech.plataforma.PlataformaBE"
                : "com.crist.celestech.procesado.ProcesadoBE";
        if (be == null || !be.getClass().getName().equals(expected)) return null;
        try {
            Object state = get(be, "estado");
            if (!(state instanceof Enum<?> phase)) return null;
            Object formation = get(be, "isFormado");
            if (!(formation instanceof Boolean)) return null;
            String formed = (Boolean) formation ? "formed" : "unformed";
            String status=switch (phase.name()) {
                case "REPOSO" -> "idle";
                case "CUENTA_ATRAS" -> "countdown";
                case "EN_VUELO" -> "in flight";
                case "ARRANQUE" -> "starting";
                case "FUNCIONANDO" -> "running";
                case "APAGADO" -> "off";
                default -> "unknown";
            };
            if (platform) {
                return "Launch platform: " + formed + " · " + status
                        + "; liquid hydrogen " + percent(get(be, "nivelHidrogeno"))
                        + "; liquid oxygen " + percent(get(be, "nivelOxigeno"))
                        + LaunchDiagnostics.read(be);
            }
            String label = switch (id) {
                case "celestech:magnetic_rolling_mill" -> "Rolling mill";
                case "celestech:pem_electrolyzer" -> "Electrolyzer";
                default -> "Plasma arc furnace";
            };
            String result = label + ": " + formed + " · " + status
                    + "; progress " + percent(get(be, "progreso"));
            if (id.equals("celestech:pem_electrolyzer")) {
                // Optional detail must not erase the existing diagnostic on API mismatch.
                try {
                    Object energy = get(be, "energia"), water = get(be, "agua");
                    Object hydrogen = get(be, "hidrogeno"), oxygen = get(be, "oxigeno");
                    if (energy instanceof net.neoforged.neoforge.energy.IEnergyStorage e
                            && water instanceof net.neoforged.neoforge.fluids.capability.templates.FluidTank w
                            && hydrogen instanceof net.neoforged.neoforge.fluids.capability.templates.FluidTank h
                            && oxygen instanceof net.neoforged.neoforge.fluids.capability.templates.FluidTank o) {
                        result += "; energy " + e.getEnergyStored() + " FE"
                                + "; water " + w.getFluidAmount() + " mB"
                                + "; hydrogen " + h.getFluidAmount() + " mB"
                                + "; oxygen " + o.getFluidAmount() + " mB";
                    }
                } catch (ReflectiveOperationException | SecurityException | LinkageError ignored) {
                    // Preserve the phase and progress readout when optional stores are unavailable.
                }
            }
            if (id.equals("celestech:plasma_arc_furnace")) {
                Object heat = get(be, "calor");
                if (heat instanceof Number n && Float.isFinite(n.floatValue()))
                    result += "; heat " + Math.round(n.floatValue()) + " C";
            }
            return result;
        } catch (ReflectiveOperationException | SecurityException | LinkageError e) {
            return null;
        }
    }

    private static Object get(Object owner, String method) throws ReflectiveOperationException {
        Method m = owner.getClass().getMethod(method);
        return m.invoke(owner);
    }

    private static String percent(Object value) {
        if (!(value instanceof Number n) || !Float.isFinite(n.floatValue())) return "unknown";
        return String.format(Locale.ROOT, "%.0f%%", Math.max(0, Math.min(1, n.floatValue())) * 100);
    }
}
