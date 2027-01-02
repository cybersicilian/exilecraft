package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Passive observation only: native placement, menu and survival are separate tests. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ChippedReadoutGameTest {
    private ChippedReadoutGameTest() {}

    @GameTest(template="empty",batch="equipment_readout")
    public static void eachCellAndFacing(GameTestHelper h) {
        var level=h.getLevel();
        var pos=h.absolutePos(new BlockPos(3,2,3));
        for (String name:new String[]{"alchemy_bench","botanist_workbench","carpenters_table",
                "loom_table","mason_table","tinkering_table"}) {
            var id=ResourceLocation.fromNamespaceAndPath("chipped",name);
            BlockState base=BuiltInRegistries.BLOCK.get(id).defaultBlockState();
            h.assertTrue(!base.isAir() && base.hasProperty(HorizontalDirectionalBlock.FACING),"Missing "+id);
            Property<?> model=base.getProperties().stream().filter(p -> p.getName().equals("model"))
                    .findFirst().orElseThrow();
            for (String cell:new String[]{"main","side"}) {
                for (Direction facing:Direction.Plane.HORIZONTAL) {
                    BlockState state=withValue(base,model,cell).setValue(HorizontalDirectionalBlock.FACING,facing);
                    level.setBlock(pos,state,2);
                    String text=EquipmentInstruments.read(level,pos,Direction.UP,id,null);
                    h.assertTrue(text!=null && text.contains(cell.equals("main") ? "Main cell" : "Side cell")
                            && text.contains("Facing "+facing.getSerializedName()),"Wrong observation "+id+" "+cell+" "+facing);
                    h.assertTrue(level.getBlockState(pos).equals(state),"Read changed state "+id);
                    h.assertTrue(EquipmentInstruments.read(level,pos,Direction.UP,ResourceLocation.parse("minecraft:stone"),null)==null,
                            "Accepted wrong identity "+id);
                }
            }
            level.setBlock(pos,Blocks.STONE.defaultBlockState(),2);
            h.assertTrue(EquipmentInstruments.read(level,pos,Direction.UP,id,null)==null,"Accepted replacement "+id);
        }
        h.succeed();
    }

    private static <T extends Comparable<T>> BlockState withValue(BlockState state, Property<T> property, String name) {
        return state.setValue(property,property.getValue(name).orElseThrow());
    }
}
