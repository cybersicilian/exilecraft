package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Public telemetry only, never invokes an operation, retrieves a held stack or infers hazard clearance. */
final class ControllerReadings {
    private ControllerReadings() {}

    static String measure(ServerLevel level, BlockPos pos, String id) {
        var root=level.getBlockEntity(pos);
        if (root==null || root.isRemoved() || root.getLevel()!=level) return null;
        var type=root.getClass();
        try {
            if (id.equals("oritech:unstable_container")) {
                if (!type.getName().equals("rearth.oritech.block.entity.storage.UnstableContainerBlockEntity")) return null;
                Object load=type.getField("capturedBlock").get(root);
                if (load==null) return "No captured block • Check native containment controls";
                if (!(load instanceof net.minecraft.world.level.block.state.BlockState state)) return null;
                return (state.isAir()?"Containment empty":"Load present")+" • Check native containment controls";
            }
            if (!Boolean.TRUE.equals(type.getMethod("isFormado").invoke(root))) return "Incomplete structure";
            return switch (id) {
                case "celestech:foundry_core" -> type.getName().equals("com.crist.celestech.fundicion.FundicionBE")
                        ? "Foundry • "+number(root,"crisolesUsables")+" usable crucibles • "
                          +(flag(root,"trabajando")?"working":"idle")+" • "+(flag(root,"automatico")?"automatic":"manual"):null;
                case "celestech:security_console" -> type.getName().equals("com.crist.celestech.seguridad.TerminalSeguridadBE")
                        ? "Security console • "+(flag(root,"bloqueada")?"locked":"unlocked"):null;
                case "celestech:gravitational_collapser" -> type.getName().equals("com.crist.celestech.colapsador.ColapsadorBE")
                        ? "Collapse field • "+(flag(root,"sinEnergia")?"no power":flag(root,"trabajando")?"working":"idle")
                           +" • "+number(root,"progreso")+" / "+number(root,"ticksTotales")+" ticks":null;
                case "celestech:giant_crucible","celestech:neutron_stabilizer","celestech:penrose_engine" ->
                        type.getName().equals("com.crist.celestech.generador.GeneradorBE")
                          ? "Output "+EnergyUnits.watts(number(root,"produccion"))+" • "
                             +(flag(root,"salidaLlena")?"output full":flag(root,"encendido")?"online":"off")
                             +" • "+number(root,"segundosDeVida")+" s remaining":null;
                default -> null;
            };
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return null;
        }
    }

    static String boost(ServerLevel level,BlockPos pos,net.minecraft.core.Direction face) {
        var be=level.getBlockEntity(pos);
        if (be==null || be.isRemoved() || !be.getClass().getName().equals(
                "rearth.oritech.block.entity.interaction.PipeBoosterBlockEntity")) return null;
        try {
            // canUseBoost is a public cost predicate on the native store, never a debit.
            boolean funded=flag(be,"canUseBoost");
            var storage=be.getClass().getMethod("getEnergyStorage",net.minecraft.core.Direction.class).invoke(be,face);
            String line=funded ? "Boost cost covered" : "Charge needed";
            if (storage==null) return line;
            var api=Class.forName("rearth.oritech.api.energy.EnergyApi$EnergyStorage");
            return line+" • "+GaugeScale.energy(api.getMethod("getAmount").invoke(storage),
                    api.getMethod("getCapacity").invoke(storage));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return null;
        }
    }

    private static boolean flag(BlockEntity root,String name) throws ReflectiveOperationException {
        return (Boolean)root.getClass().getMethod(name).invoke(root);
    }

    private static int number(BlockEntity root,String name) throws ReflectiveOperationException {
        return (Integer)root.getClass().getMethod(name).invoke(root);
    }
}
