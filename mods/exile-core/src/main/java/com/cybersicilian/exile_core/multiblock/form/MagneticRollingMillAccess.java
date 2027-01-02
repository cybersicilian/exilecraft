package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;

/** The fitting extends the mill's configured native controller face; it does not
 * create a port or alter the machine's automation configuration. */
final class MagneticRollingMillAccess {
    private static final String CONTROLLER = "com.crist.celestech.procesado.ProcesadoBE";
    private static final String BLOCK = "celestech:magnetic_rolling_mill";

    private MagneticRollingMillAccess() {}

    private static boolean mill(BlockEntity owner, Direction face) {
        return owner != null && face != null && !owner.isRemoved() && owner.getLevel() != null
                && owner.getClass().getName().equals(CONTROLLER)
                && BLOCK.equals(BuiltInRegistries.BLOCK.getKey(owner.getBlockState().getBlock()).toString());
    }

    static boolean permits(BlockEntity owner, Direction face, FrameSocket.Role role) {
        if (!mill(owner, face) || role == null) return false;
        var level = owner.getLevel();
        var pos = owner.getBlockPos();
        return switch (role) {
            case INPUT, OUTPUT -> level.getCapability(Capabilities.ItemHandler.BLOCK, pos, face) != null;
            case RECEIVER -> level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, face) != null;
            default -> false;
        };
    }

    static String inspect(BlockEntity owner, Direction face) {
        if (!mill(owner, face)) return null;
        return "Configure this controller face in the mill's native automation controls: "
                + "choose an item feed or discharge port, or an energy input. "
                + "A fitting only extends an available native face; its native direction and slot filters still apply.";
    }
}
