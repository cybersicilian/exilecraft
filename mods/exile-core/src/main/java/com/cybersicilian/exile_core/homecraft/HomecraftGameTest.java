package com.cybersicilian.exile_core.homecraft;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.loot.find.Fixtures;
import com.cybersicilian.exile_core.storage.StorageBoxBlockEntity;
import com.cybersicilian.exile_core.world.capture.CaptureBlockEntity;
import com.cybersicilian.exile_core.world.capture.CaptureKind;
import com.cybersicilian.exile_core.world.capture.WaterCaptureBlocks;
import com.cybersicilian.exile_core.world.rewrite.LootHolds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HomecraftGameTest {
    private HomecraftGameTest() {}

    private static Block piece(String path) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path)).orElseThrow();
    }

    @GameTest(template = "empty")
    public static void fittedBasinTakesOneMeasure(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(1, 1, 1));
        var tankPos = pos.east();
        level.setBlockAndUpdate(tankPos, WaterCaptureBlocks.BLOCK.get(CaptureKind.CISTERN).get().defaultBlockState());
        var tank = (CaptureBlockEntity)level.getBlockEntity(tankPos);
        tank.handler().fill(new FluidStack(Fluids.WATER, 499), FluidAction.EXECUTE);
        var plain = (WashBlock)piece("washstand");
        var fitted = (WashBlock)piece("plumbed_basin");
        h.assertTrue(!plain.draw(level, pos) && tank.stored() == 499, "hand fill only");
        h.assertTrue(fitted.draw(level, pos) && tank.stored() == 249, "one wash");
        h.assertTrue(!fitted.draw(level, pos) && tank.stored() == 249, "no partial drain");
        level.removeBlock(tankPos, false);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void servingPlacesAndFixturePolicy(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(1, 1, 1));
        level.setBlockAndUpdate(pos.south(), Blocks.STONE.defaultBlockState());
        var slots = java.util.Map.of("low_table", 1, "refectory_table", 8, "pantry_basket", 2,
                "pantry_cupboard", 9, "fodder_net", 1);
        for (var pair : slots.entrySet()) {
            var block = (ServingBlock)piece(pair.getKey());
            LootHolds.place(level, pos, block.defaultBlockState(), 2);
            var box = (StorageBoxBlockEntity)level.getBlockEntity(pos);
            h.assertTrue(Fixtures.is(box) && box.openSlots() == pair.getValue(), "fixture " + pair.getKey());
            h.assertTrue(box.canPlaceItem(0, new ItemStack(Items.WHEAT)), "wheat accepted");
            h.assertTrue(!box.canPlaceItem(pair.getValue(), new ItemStack(Items.WHEAT)), "extra slot");
            h.assertTrue(box.canPlaceItem(0, new ItemStack(Items.STICK)) == pair.getKey().endsWith("table"), "tool filter");
            level.removeBlock(pos, false);
        }
        level.removeBlock(pos.south(), false);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void shutterAndGlassTransmitDifferentLight(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(1, 1, 1));
        for (Direction side : Direction.Plane.HORIZONTAL) {
            var closed = piece("wattle_window").defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, side);
            var glazed = piece("casement_window").defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, side);
            h.assertTrue(closed.getLightBlock(level, pos) == 15, "wattle blocks light");
            h.assertTrue(glazed.getLightBlock(level, pos) == 0, "casement admits light");
            h.assertTrue(closed.cycle(BlockStateProperties.OPEN).getLightBlock(level, pos) == 0, "shutter opens");
        }
        h.succeed();
    }
}
