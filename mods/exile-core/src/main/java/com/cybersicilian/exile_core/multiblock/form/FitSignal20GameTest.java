package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** An incomplete Plasma Arc Furnace cannot claim a contact. Full formation runs in NativeRegistryTest. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitSignal20GameTest {
    private FitSignal20GameTest() {}

    @GameTest(template = "empty", batch = "fit_signal20", timeoutTicks = 100)
    public static void furnaceRefusesUnsupportedSignalFace(GameTestHelper h) {
        var level=h.getLevel();
        var root=h.absolutePos(new BlockPos(7,4,7));
        var id="celestech:plasma_arc_furnace";
        var block=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElseThrow();
        var state=block.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING))
            state=state.setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH);
        else if (state.hasProperty(BlockStateProperties.FACING))
            state=state.setValue(BlockStateProperties.FACING,Direction.NORTH);
        level.setBlock(root,state,2);
        var owner=level.getBlockEntity(root);
        h.assertTrue(owner instanceof FrameTelemetry.SignalConsumer,"Missing adapter "+id);
        h.assertTrue(owner.getClass().getName().equals("com.crist.celestech.procesado.ProcesadoBE"),"Wrong controller");

        FitSignal13GameTest.incomplete(h,root,id);
        h.succeed();
    }
}
