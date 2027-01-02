package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Additional passive readings; the caller must authenticate the existing diagnostic request. */
final class DwarfDiagnostics {
    private DwarfDiagnostics() {}

    static String read(BlockEntity root) {
        if (root == null || root.isRemoved() || root.getLevel() == null
                || !root.getClass().getName().equals("com.crist.celestech.generador.GeneradorBE")
                || !BuiltInRegistries.BLOCK.getKey(root.getBlockState().getBlock()).toString().equals("celestech:dwarf_reactor")
                || !root.getLevel().hasChunkAt(root.getBlockPos())
                || root.getLevel().getBlockEntity(root.getBlockPos()) != root) return "";
        return snapshot(root);
    }

    static String snapshot(Object root) {
        try {
            Object seconds = root.getClass().getMethod("segundosDeVida").invoke(root);
            Object full = root.getClass().getMethod("salidaLlena").invoke(root);
            if (!(seconds instanceof Integer s) || s < 0 || !(full instanceof Boolean b)) return "";
            return "; native cell life " + s + " s; output " + (b ? "full" : "not full");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return "";
        }
    }
}
