package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.Irrigation;
import com.cybersicilian.exile.rules.SoilNutrients;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.soil.SoilTable;
import com.cybersicilian.exile_core.world.capture.CaptureBlockEntity;
import com.cybersicilian.exile_core.world.capture.CaptureKind;
import com.cybersicilian.exile_core.world.capture.WaterCaptureBlocks;
import com.cybersicilian.exile_core.world.irrigation.ClayLining;
import com.cybersicilian.exile_core.world.irrigation.DitchBlock;
import com.cybersicilian.exile_core.world.irrigation.Ditches;
import com.cybersicilian.exile_core.world.irrigation.Irrigators;
import com.cybersicilian.exile_core.world.irrigation.WatererBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Headless checks for the ditch, olla and drip line (#475 steps 3 and 4): each paints a desert, grows one stage
 * through {@link FieldWater#drawStage} and reads where the water came from. Written 2026-12-13, not yet run.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class IrrigatorsGameTest {
    private static final BlockPos SOIL = new BlockPos(0, 1, 0), CROP = new BlockPos(0, 2, 0);

    private IrrigatorsGameTest() {}

    private static void plot(GameTestHelper h) {
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        h.setBlock(SOIL, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7));
        h.setBlock(CROP, Blocks.WHEAT);
    }

    private static int stageDraw(GameTestHelper h) {
        return Irrigation.stageDraw(RoomClimates.outdoor(h.getLevel(), h.absolutePos(CROP)), FiniteWorldTable.INSTANCE.irrigation());
    }

    private static int owed(GameTestHelper h) {
        return FieldWaterData.get(h.getLevel()).owed(new ChunkPos(h.absolutePos(CROP)));
    }

    private static WatererBlockEntity waterer(GameTestHelper h, BlockPos at, BlockState block) {
        h.setBlock(at, block);
        WatererBlockEntity be = (WatererBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(at));
        be.handler().fill(new FluidStack(Fluids.WATER, WatererBlockEntity.TANK_MB), IFluidHandler.FluidAction.EXECUTE);
        return be;
    }

    /** An olla beside the crop pays 40% of the stage's draw, and nothing goes on the chunk's ledger. */
    @GameTest(template = "empty", batch = "field_water")
    public static void anOllaSipsForTheCropBesideIt(GameTestHelper h) {
        plot(h);
        WatererBlockEntity olla = waterer(h, new BlockPos(1, 1, 0), Irrigators.OLLA.get().defaultBlockState());
        FieldWaterGameTest.inBiome(h, Biomes.DESERT, () -> {
            int draw = stageDraw(h), before = owed(h);
            FieldWater.drawStage(h.getLevel(), h.absolutePos(CROP));
            int want = WatererBlockEntity.TANK_MB - Irrigation.ollaDraw(draw);
            if (olla.stored() != want) h.fail("The olla holds " + olla.stored() + " mB, not " + want);
            else if (owed(h) != before) h.fail("A stage the olla paid still ran up a debt: " + before + " -> " + owed(h));
        });
        h.succeed();
    }

    /** A wet ditch beside the field draws the stage from the cistern at its head. */
    @GameTest(template = "empty", batch = "field_water")
    public static void aDitchDrawsFromTheCisternAtItsHead(GameTestHelper h) {
        plot(h);
        BlockState ditch = Irrigators.DITCH.get().defaultBlockState().setValue(DitchBlock.WET, true);
        h.setBlock(new BlockPos(1, 1, 0), ditch);
        h.setBlock(new BlockPos(2, 1, 0), ditch);
        BlockPos at = new BlockPos(3, 1, 0);
        h.setBlock(at, WaterCaptureBlocks.BLOCK.get(CaptureKind.CISTERN).get());
        CaptureBlockEntity cistern = (CaptureBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(at));
        cistern.handler().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        FieldWaterGameTest.inBiome(h, Biomes.DESERT, () -> {
            int draw = stageDraw(h), before = owed(h), held = cistern.stored();
            FieldWater.drawStage(h.getLevel(), h.absolutePos(CROP));
            if (cistern.stored() != held - draw) h.fail("The cistern holds " + cistern.stored() + " mB, not " + (held - draw));
            else if (owed(h) != before) h.fail("A stage the ditch paid still ran up a debt: " + before + " -> " + owed(h));
        });
        h.succeed();
    }

    /** A drip line pays the whole draw, and one of its sixteen doses goes into the crop's soil. */
    @GameTest(template = "empty", batch = "field_water")
    public static void aDripLineFeedsTheSoilItWaters(GameTestHelper h) {
        plot(h);
        WatererBlockEntity line = waterer(h, new BlockPos(0, 1, 1), Irrigators.DRIP_LINE.get().defaultBlockState());
        if (!line.dissolve(new SoilTable.Amendment(new SoilNutrients(0.32, 0, 0), 0, 0, false))) {
            h.fail("A drip line holding water took no amendment");
            return;
        }
        FieldWaterGameTest.inBiome(h, Biomes.DESERT, () -> {
            ServerLevel level = h.getLevel();
            int draw = stageDraw(h);
            FieldWater.drawStage(level, h.absolutePos(CROP));
            if (line.stored() != WatererBlockEntity.TANK_MB - draw) h.fail("The drip line holds " + line.stored() + " mB");
            else if (line.doses() != Irrigation.FERTIGATION_DOSES - 1) h.fail("The drip line has " + line.doses() + " doses left");
        });
        h.succeed();
    }

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void aClayBankStopsSeepageButKeepsTheOtherBankWet(GameTestHelper h) {
        var level = h.getLevel();
        var at = h.absolutePos(new BlockPos(2, 1, 2));
        var side = net.minecraft.core.Direction.NORTH;
        var bank = at.relative(side);
        var dry = bank.relative(side);
        var other = at.south();
        var ditch = Irrigators.DITCH.get().defaultBlockState().setValue(DitchBlock.WET, true);
        level.setBlockAndUpdate(at.west(), WaterCaptureBlocks.BLOCK.get(CaptureKind.CISTERN).get().defaultBlockState());
        var tank = (CaptureBlockEntity) level.getBlockEntity(at.west());
        tank.handler().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        level.setBlockAndUpdate(bank, Blocks.DIRT.defaultBlockState());
        for (var pos : java.util.List.of(dry, other)) {
            level.setBlockAndUpdate(pos, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 0));
            level.setBlockAndUpdate(pos.above(), Blocks.WHEAT.defaultBlockState());
        }
        level.setBlockAndUpdate(at, ClayLining.seal(ditch, side));
        h.assertTrue(Ditches.waterBanks(level, at)
                && level.getBlockState(dry).getValue(FarmBlock.MOISTURE) == 0
                && level.getBlockState(other).getValue(FarmBlock.MOISTURE) == 7, "water crossed the clay or stopped on both sides");
        int before = tank.stored();
        h.assertTrue(Ditches.draw(level, dry, 11) == 0 && tank.stored() == before
                && Ditches.draw(level, other, 11) == 11 && tank.stored() == before - 11,
                "moisture and the finite debit disagreed");
        level.removeBlock(bank, false);
        h.assertTrue(ClayLining.open(level.getBlockState(at), side) && Ditches.waterBanks(level, at)
                && level.getBlockState(dry).getValue(FarmBlock.MOISTURE) == 7, "the missing bank still blocked water");
        h.succeed();
    }

}
