package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.sky.LocalSky;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class DuskLampGameTest {
    private DuskLampGameTest() {}

    @GameTest(template = "empty")
    public static void aClockFollowsOnePoweredLamp(GameTestHelper h) {
        String mod = DuskLamps.BULB.getNamespace();
        if (!ModList.get().isLoaded(mod)) {
            h.succeed();
            return;
        }
        var level = h.getLevel();
        BlockPos at = new BlockPos(2, 2, 2);
        h.setBlock(at.above(), Blocks.STONE);
        h.setBlock(at.below(), Blocks.STONE);
        for (String path : new String[]{"industrial_lamp", "room_lamp"}) {
            var block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(mod, path));
            h.setBlock(at, block);
            var lamp = level.getBlockEntity(h.absolutePos(at));
            h.assertTrue(lamp != null && DuskLamps.supports(lamp.getBlockState()), path);
            h.assertTrue(!DuskLamps.waitingForDusk(lamp), "fresh lamps work normally");
            h.assertTrue(DuskLamps.toggle(lamp), "clock enables the schedule");
            var saved = lamp.saveWithoutMetadata(level.registryAccess());
            h.setBlock(at, Blocks.AIR);
            h.setBlock(at, block);
            var next = level.getBlockEntity(h.absolutePos(at));
            h.assertTrue(!DuskLamps.scheduled(next.getPersistentData()), "replacement starts clear");
            next.loadWithComponents(saved, level.registryAccess());
            h.assertTrue(DuskLamps.scheduled(next.getPersistentData()), "saved schedule restored");
            h.assertTrue(DuskLamps.waitingForDusk(next) != LocalSky.isNightAt(level, next.getBlockPos()), "local night");
            h.assertTrue(!DuskLamps.toggle(next) && !DuskLamps.waitingForDusk(next), "clock restores normal operation");
        }
        h.succeed();
    }
}
