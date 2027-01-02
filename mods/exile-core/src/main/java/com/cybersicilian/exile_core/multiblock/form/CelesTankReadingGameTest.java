package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CelesTankReadingGameTest {
    private CelesTankReadingGameTest() {}

    @GameTest(template = "empty", batch = "equipment_readout")
    public static void eachNativeTank(GameTestHelper h) {
        var world = h.getLevel();
        var pos = h.absolutePos(new BlockPos(3, 2, 3));
        for (String family : new String[] {"fluid", "gas"}) {
            for (int tier = 1; tier <= 5; tier++) {
                String id = "celestech:" + family + "_tank_" + tier;
                var state = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)).defaultBlockState();
                h.assertTrue(!state.isAir(), "missing " + id);
                world.setBlock(pos, state, 2);
                var owner = world.getBlockEntity(pos);
                h.assertTrue(owner != null && owner.getClass().getName().equals("com.crist.celestech.tanque.TanqueBE"), "wrong owner " + id);
                var before = owner.saveWithoutMetadata(world.registryAccess());
                for (Direction face : Direction.values()) {
                    var port = world.getCapability(Capabilities.FluidHandler.BLOCK, pos, face);
                    String expected = null;
                    if (port != null && port.getTanks() == 1 && port.getTankCapacity(0) > 0) {
                        var fluid = port.getFluidInTank(0);
                        int capacity = port.getTankCapacity(0);
                        if (fluid != null && fluid.getAmount() >= 0 && fluid.getAmount() <= capacity) {
                            String name = fluid.isEmpty() ? "empty" : BuiltInRegistries.FLUID.getKey(fluid.getFluid()).toString();
                            expected = (family.equals("gas") ? "Gas" : "Fluid") + ": " + name + " "
                                    + fluid.getAmount() + " / " + capacity + " mB";
                        }
                    }
                    h.assertTrue(java.util.Objects.equals(expected, NativeRoutes.instrument(world, pos, face, id)), "route mismatch " + id + " " + face);
                }
                h.assertTrue(before.equals(owner.saveWithoutMetadata(world.registryAccess())), "read changed " + id);
                world.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                h.assertTrue(NativeRoutes.instrument(world, pos, Direction.UP, id) == null, "stale route " + id);
            }
        }
        h.assertTrue(CelesTankReading.format("Gas", null) == null, "missing capability must remain unknown");
        h.succeed();
    }
}
