package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.OritechPanelVeto;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** An incomplete Deep Drill cannot claim a contact. Full formation runs in NativeRegistryTest. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitSignal44GameTest {
    private FitSignal44GameTest() {}

    @GameTest(template = "empty", batch = "drill_signal_refusal")
    public static void drillSignalRefused(GameTestHelper h) {
        var level=h.getLevel();
        var root=h.absolutePos(new BlockPos(7,4,7));
        var id="oritech:deep_drill_block";
        var block=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElseThrow();
        var state=block.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING))
            state=state.setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH);
        else if (state.hasProperty(BlockStateProperties.FACING))
            state=state.setValue(BlockStateProperties.FACING,Direction.NORTH);
        level.setBlock(root,state,2);
        var owner=level.getBlockEntity(root);
        h.assertTrue(owner instanceof FrameTelemetry.SignalConsumer,"Missing adapter "+id);

        FitSignal13GameTest.incomplete(h,root,id);
        h.assertTrue(!OritechPanelVeto.disabled(false,owner),"Unsupported base inhibitor");
        h.assertTrue(OritechPanelVeto.disabled(true,owner),"Native stop overridden");
        h.succeed();
    }
}
