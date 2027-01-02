package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Optional read-only diagnostics. The caller must authorize the viewer. */
public final class ChemicalReadout {
    private static final String VAT = "com.drmangotea.tfmg.content.machinery.vat.base.VatBlockEntity";
    private static final String TOWER = "com.drmangotea.tfmg.content.machinery.oil_processing.distillation_tower.controller.DistillationControllerBlockEntity";
    private ChemicalReadout() {}

    /** Reads only the addressed, already loaded block entity; never follows a controller. */
    public static String read(ServerLevel level, BlockPos pos, Direction side) {
        if (level == null || pos == null || side == null || !level.hasChunkAt(pos)) return null;
        String id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString();
        boolean vat = id.equals("tfmg:steel_chemical_vat") || id.equals("tfmg:cast_iron_chemical_vat")
                || id.equals("tfmg:fireproof_chemical_vat");
        boolean tower = id.equals("tfmg:steel_distillation_controller");
        if (!vat && !tower) return null;
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null || be.isRemoved() || be.getLevel()!=level || !pos.equals(be.getBlockPos())
                || be.getBlockState()!=level.getBlockState(pos) || !be.getClass().getName().equals(vat ? VAT : TOWER)) return null;
        try {
            Class<?> type = be.getClass();
            if (vat) {
                Object controller = type.getMethod("isController").invoke(be);
                if (!(controller instanceof Boolean)) return null;
                if (!((Boolean) controller)) return "Inspect the vat controller";
                Object recipe = type.getField("recipe").get(be);
                return (recipe==null ? "No recipe selected" : "Recipe selected (progress unknown)") + " • Goggles show heat and pressure";
            }
            Object value = type.getField("tank").get(be);
            if (!(value instanceof IFluidHandler tank) || tank.getTanks() != 1) return null;
            Object recipe = type.getField("currentRecipe").get(be);
            return describeTower(recipe != null, tank.getFluidInTank(0).getAmount(), tank.getTankCapacity(0));
        } catch (ReflectiveOperationException | SecurityException | LinkageError e) {
            return null;
        }
    }

    static String describeTower(boolean selected, int amount, int capacity) {
        if (amount<0 || capacity<=0 || amount>capacity) return null;
        return (selected ? "Recipe selected (progress unknown)" : "No recipe selected") + " • Tower " + amount + "/" + capacity
                + " mB" + (amount==capacity ? " • Tank full" : "");
    }
}
