package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.ContainerData;

/** Passive public master data only; absence and blockage are not inferred. */
final class IEBlastReadout {
    private IEBlastReadout() {}
    static String read(ServerLevel level, BlockPos pos, Direction side) {
        if (level==null || pos==null || side==null || !level.hasChunkAt(pos)) return null;
        var block=level.getBlockState(pos);
        String id=BuiltInRegistries.BLOCK.getKey(block.getBlock()).toString();
        String expected=switch (id) {
            case "immersiveengineering:blast_furnace" -> "BlastFurnaceLogic$State";
            case "immersiveengineering:advanced_blast_furnace" -> "AdvBlastFurnaceLogic$State";
            default -> null;
        };
        if (expected==null) return null;
        var owner=level.getBlockEntity(pos);
        if (owner==null || owner.isRemoved() || owner.getLevel()!=level || !pos.equals(owner.getBlockPos())
                || owner.getBlockState()!=block || level.getBlockEntity(pos)!=owner) return null;
        try {
            var loader=owner.getClass().getClassLoader();
            var master=Class.forName("blusunrize.immersiveengineering.api.multiblocks.blocks.registry.MultiblockBlockEntityMaster",false,loader);
            if (!master.isInstance(owner)) return null;
            var helper=master.getMethod("getHelper").invoke(owner);
            var helperType=Class.forName("blusunrize.immersiveengineering.api.multiblocks.blocks.env.IMultiblockBEHelperMaster",false,loader);
            if (!helperType.isInstance(helper)) return null;
            var state=helperType.getMethod("getState").invoke(helper);
            var stateType=Class.forName("blusunrize.immersiveengineering.common.blocks.multiblocks.logic."+expected,false,loader);
            if (state==null || state.getClass()!=stateType) return null;
            var view=stateType.getMethod("getStateView").invoke(state);
            if (!(view instanceof ContainerData data) || data.getCount()!=4) return null;
            int last=data.get(0), burn=data.get(1), max=data.get(2), process=data.get(3);
            if (last<0 || burn<0 || max<0 || process<0 || burn>last || process>max) return null;
            return (id.endsWith("advanced_blast_furnace") ? "Advanced blast furnace" : "Blast furnace")
                    +" • burn "+burn+" / "+last+" ticks • process "+process+" / "+max+" ticks"
                    +" • blockage unknown";
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return null;
        }
    }
}
