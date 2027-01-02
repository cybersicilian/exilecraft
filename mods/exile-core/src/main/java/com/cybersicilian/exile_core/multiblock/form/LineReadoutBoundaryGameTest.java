package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercises installed device identity and snapshot boundaries; does not form a power network. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LineReadoutBoundaryGameTest {
    private LineReadoutBoundaryGameTest() {}

    @GameTest(template="empty",batch="equipment_readout")
    public static void installedLineDevices(GameTestHelper h) {
        var level=h.getLevel();
        var pos=h.absolutePos(new BlockPos(3,2,3));
        for (String name:new String[]{"power_meter","flow_meter","fence_energizer","fuse_box"}) {
            var id=ResourceLocation.parse("light_bulb_addon_create_crafts_and__addions:"+name);
            var state=BuiltInRegistries.BLOCK.get(id).defaultBlockState();
            h.assertTrue(!state.isAir(),"Missing installed "+name);
            level.setBlock(pos,state,2);
            var owner=level.getBlockEntity(pos);
            h.assertTrue(owner!=null,"Missing owner "+name);
            var before=owner.saveWithoutMetadata(level.registryAccess());
            String first=EquipmentInstruments.read(level,pos,Direction.UP,id,owner);
            String second=EquipmentInstruments.read(level,pos,Direction.DOWN,id,owner);
            h.assertTrue(first!=null && first.equals(second),"Unstable reading "+name);
            h.assertTrue(before.equals(owner.saveWithoutMetadata(level.registryAccess())),"Read changed "+name);
            h.assertTrue(EquipmentInstruments.read(level,pos,Direction.UP,ResourceLocation.parse("minecraft:air"),owner)==null,
                    "Accepted wrong ID "+name);
            level.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
            level.setBlock(pos,state,2);
            h.assertTrue(EquipmentInstruments.read(level,pos,Direction.UP,id,owner)==null,"Accepted stale owner "+name);
            level.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="equipment_readout")
    public static void pantographIsNotALineInstrument(GameTestHelper h) {
        var level=h.getLevel();
        var pos=h.absolutePos(new BlockPos(3,2,3));
        var id=ResourceLocation.parse("pantographsandwires:pantograph");
        var state=BuiltInRegistries.BLOCK.get(id).defaultBlockState();
        h.assertTrue(!state.isAir(),"Missing pantograph");
        level.setBlock(pos,state,2);
        var owner=level.getBlockEntity(pos);
        h.assertTrue(owner!=null,"Missing pantograph owner");
        var before=owner.saveWithoutMetadata(level.registryAccess());
        h.assertTrue(EquipmentInstruments.read(level,pos,Direction.UP,id,owner)==null,"Invented line reading");
        h.assertTrue(before.equals(owner.saveWithoutMetadata(level.registryAccess())),"Changed collector");
        h.succeed();
    }
}
