package com.cybersicilian.exile_core.power.quantum;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.power.lumen.LumenLens;
import com.cybersicilian.exile_core.power.lumen.LumenLensBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class IlluminatorGameTest {
    private static IlluminatorEntity build(GameTestHelper h, BlockPos origin, int turn) {
        var pattern = MultiblockTable.INSTANCE.get(IlluminatorEntity.ID).orElseThrow().pattern();
        for (var cell : pattern.cells(turn)) {
            var key = pattern.keys().get(cell.key()).getFirst().value();
            var block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(key));
            h.setBlock(origin.offset(cell.dx(), cell.dy(), cell.dz()), block);
        }
        h.setBlock(origin, QuantumIlluminator.BLOCK.get());
        var end = (IlluminatorEntity) h.getLevel().getBlockEntity(h.absolutePos(origin));
        end.serverTick();
        h.assertTrue(end.online(), "prism did not form");
        return end;
    }

    @GameTest(template = "empty", batch = "quantum")
    public static void prismLosesItsLinkWhenBroken(GameTestHelper h) {
        var origin = new BlockPos(7, 2, 9);
        var end = build(h, origin, 0);
        end.configure("test-" + origin + h.absolutePos(origin), false);
        h.assertTrue(end.receive(100) == 0, "unpaired insertion drew power");
        h.setBlock(origin.above(2), Blocks.AIR);
        end.recheck();
        h.assertTrue(!end.online(), "broken prism still online");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "quantum")
    public static void addressedLightReachesALens(GameTestHelper h) {
        if (!QuantumGrid.available()) {
            ExileCore.LOGGER.info("Skipping optical outlet test without the private Oritech fork");
            h.succeed();
            return;
        }
        var input = build(h, new BlockPos(3, 2, 9), 0);
        var output = build(h, new BlockPos(11, 2, 9), 0);
        String address = "test-" + input.getBlockPos();
        input.configure(address, false);
        output.configure(address + "-other", true);
        h.assertTrue(input.receive(100) == 0, "different addresses linked");
        output.configure(address, true);
        var lensPos = new BlockPos(11, 2, 11);
        h.setBlock(lensPos, LumenLens.BLOCK.get());
        var lens = (LumenLensBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(lensPos));
        h.assertTrue(input.receive(100) == 100, "paired insertion rejected a pulse");
        h.runAfterDelay(2, () -> {
            h.assertTrue(lens.lastLit() >= h.getLevel().getGameTime() - 2, "light missed the lens");
            h.succeed();
        });
    }
}
