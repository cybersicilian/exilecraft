package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Additional passive readings; the caller must authenticate the existing diagnostic request. */
final class LaunchDiagnostics {
    private LaunchDiagnostics() {}

    static String read(BlockEntity root) {
        if (root == null || root.isRemoved() || root.getLevel() == null
                || !root.getClass().getName().equals("com.crist.celestech.plataforma.PlataformaBE")
                || !BuiltInRegistries.BLOCK.getKey(root.getBlockState().getBlock()).toString().equals("celestech:launch_platform")
                || !root.getLevel().hasChunkAt(root.getBlockPos())
                || root.getLevel().getBlockEntity(root.getBlockPos()) != root) return "";
        return snapshot(root);
    }

    static String snapshot(Object root) {
        try {
            Object parts = root.getClass().getMethod("partesGuardadas").invoke(root);
            Object cargo = root.getClass().getMethod("unidadesEnDescarga").invoke(root);
            if (!(parts instanceof Integer p) || !(cargo instanceof Integer c) || p < 0 || c < 0) return "";
            return "; stored rocket parts " + p + "; unloading hold " + c + " items"
                    + tank(root, "hidrogeno", "platform hydrogen tank")
                    + tank(root, "oxigeno", "platform oxygen tank");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return "";
        }
    }
    /** Read the native tank, not the separate external guard reserves. */
    private static String tank(Object root, String method, String label) {
        try {
            Object value = root.getClass().getMethod(method).invoke(root);
            if (!(value instanceof IFluidHandler handler) || handler.getTanks() != 1) return "";
            var fluid = handler.getFluidInTank(0);
            int amount = fluid.getAmount();
            if (amount < 0) return "";
            String contents = fluid.isEmpty() ? "empty" : BuiltInRegistries.FLUID.getKey(fluid.getFluid()).toString();
            return "; " + label + " " + amount + " mB (" + contents + ")";
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return "";
        }
    }
}
