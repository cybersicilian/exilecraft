package com.cybersicilian.exile_core.pollution;

import com.cybersicilian.exile.rules.world.AirMix.Compound;
import com.cybersicilian.exile.rules.world.AirMix.Mix;
import com.cybersicilian.exile.rules.world.AirModel;
import com.cybersicilian.exile.rules.world.LandAbsorption;
import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The pollution loop end to end: emitters raise a chunk's air, scrubbers lower it, with steps forced by the test. The
 * campfire stands in for every emitter (the vanilla furnaces are cut; tools/pollution/emitters.csv, #2490 M19).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PollutionGameTest {
    private PollutionGameTest() {}

    /**
     * A lit campfire's smoke enters its chunk's air. The step is read without the land: the GameTest floor is grass,
     * which takes up more than one campfire puts out (0.6 against 0.5 a minute), so through the whole step the air
     * would stay clean and the test would only say something about the floor.
     */
    @GameTest(template = "empty")
    public static void litCampfireRaisesAir(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        long key = ChunkPos.asLong(at.getX() >> 4, at.getZ() >> 4);
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, true));
        double emitted = PollutionService.INSTANCE.emission(level).getOrDefault(key, 0.0);
        double raised = AirModel.step(Map.of(), Map.of(key, emitted), PollutionTable.INSTANCE.model()).getOrDefault(key, 0.0);
        String row = " row " + PollutionTable.INSTANCE.rowFor(level.getBlockState(at)) + " tracked " + PollutionService.INSTANCE.isTracked(level, at);
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.AIR.defaultBlockState());
        if (emitted <= 0 || raised <= 0) {
            helper.fail("A lit campfire did not raise the air: emitted " + emitted + ", raised " + raised + row);
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void coldCampfireDoesNotPollute(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        long chunk = new net.minecraft.world.level.ChunkPos(at).toLong();
        var service = PollutionService.INSTANCE;
        double before = service.emission(level).getOrDefault(chunk, 0.0);
        try {
            level.setBlockAndUpdate(at, Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, false));
            double cold = service.emission(level).getOrDefault(chunk, 0.0);
            helper.assertTrue(cold == before, "cold campfire changed the chunk's emission from " + before + " to " + cold);
            level.setBlockAndUpdate(at, Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, true));
            helper.assertTrue(service.emission(level).getOrDefault(chunk, 0.0) > before, "lighting it should increase emission");
        } finally {
            level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
        }
        helper.assertTrue(service.emission(level).getOrDefault(chunk, 0.0) == before, "emission survived removal");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void scrubberLowersAir(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        PollutionService svc = PollutionService.INSTANCE;
        svc.addAir(level, at, 200);
        helper.setBlock(new BlockPos(1, 1, 1), PollutionRegistry.SCRUBBER.get().defaultBlockState());
        double before = svc.airAt(level, at);
        for (int i = 0; i < 3; i++) svc.step(level);
        double after = svc.airAt(level, at);
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.AIR.defaultBlockState());
        svc.addAir(level, at, -1e9);
        if (!(after < before)) {
            helper.fail("A scrubber did not lower the air: " + before + " -> " + after);
            return;
        }
        helper.succeed();
    }

    /**
     * Smoke follows what is worked (#977): roasting pyrite fills the chunk with sulphur dioxide (and the arsenic pyrite
     * carries), and charcoal smoke is soot and carbon dioxide with no sulphur. The chunk's air and mix are put back.
     */
    /**
     * A grow room's crops take carbon dioxide only (#3120): taking it leaves the chunk's soot where it was, the air is
     * less by what was taken, and no more is taken than the air holds. The chunk's air and mix are put back.
     */
    @GameTest(template = "empty")
    public static void takingCarbonDioxideLeavesTheSoot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        long chunk = ChunkPos.asLong(at.getX() >> 4, at.getZ() >> 4);
        PollutionData data = PollutionData.get(level);
        Map<Long, Double> saved = new HashMap<>(data.air());
        Map<Compound, Map<Long, Double>> savedMix = copy(data.mix());
        data.set(Map.of());
        data.setMix(Map.of());
        data.add(chunk, 100, Mix.of(Map.of(Compound.CARBON_DIOXIDE, 1.0, Compound.SOOT, 1.0)));
        double first = PollutionService.INSTANCE.take(level, at, Compound.CARBON_DIOXIDE, 10);
        double carbon = PollutionService.INSTANCE.compoundAt(level, at, Compound.CARBON_DIOXIDE);
        double soot = PollutionService.INSTANCE.compoundAt(level, at, Compound.SOOT);
        double air = data.at(chunk);
        double rest = PollutionService.INSTANCE.take(level, at, Compound.CARBON_DIOXIDE, 500);
        double after = data.at(chunk);
        data.set(saved);
        data.setMix(savedMix);
        helper.assertTrue(Math.abs(first - 10) < 1e-6, "ten were asked for and ten taken (" + first + ")");
        helper.assertTrue(Math.abs(carbon - 40) < 1e-6 && Math.abs(soot - 50) < 1e-6 && Math.abs(air - 90) < 1e-6,
                "carbon dioxide 40, soot 50, air 90 (was " + carbon + ", " + soot + ", " + air + ")");
        helper.assertTrue(Math.abs(rest - 40) < 1e-6 && Math.abs(after - 50) < 1e-6,
                "only what the air holds is taken, and the soot stays (" + rest + ", " + after + ")");
        helper.succeed();
    }

    /**
     * Crops read the soot in the air, not the whole of it (#2639): heavy air that is all sulphur dioxide leaves crops at
     * full pace, and the same air as soot slows them to the curve's floor. The chunk's air and mix are put back.
     */
    @GameTest(template = "empty")
    public static void sootSlowsCropsSulphurDoesNot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        long chunk = ChunkPos.asLong(at.getX() >> 4, at.getZ() >> 4);
        PollutionData data = PollutionData.get(level);
        Map<Long, Double> saved = new HashMap<>(data.air());
        Map<Compound, Map<Long, Double>> savedMix = copy(data.mix());
        double heavy = PollutionTable.INSTANCE.effects().heavy();
        data.set(Map.of());
        data.setMix(Map.of());
        data.add(chunk, heavy, Mix.of(Map.of(Compound.SULPHUR_DIOXIDE, 1.0)));
        double sulphurous = PollutionService.INSTANCE.cropGrowth(level, at);
        data.set(Map.of());
        data.setMix(Map.of());
        data.add(chunk, heavy, Mix.of(Map.of(Compound.SOOT, 1.0)));
        double sooty = PollutionService.INSTANCE.cropGrowth(level, at);
        data.set(saved);
        data.setMix(savedMix);
        helper.assertTrue(sulphurous >= 1.0, "sulphur dioxide alone does not slow crops (growth " + sulphurous + ")");
        helper.assertTrue(Math.abs(sooty - PollutionTable.INSTANCE.effects().minCropGrowth()) < 1e-6,
                "heavy soot slows them to the floor (growth " + sooty + ")");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void roastingIsSulphurousAndCharcoalSooty(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        long chunk = ChunkPos.asLong(at.getX() >> 4, at.getZ() >> 4);
        PollutionData data = PollutionData.get(level);
        Map<Long, Double> saved = new HashMap<>(data.air());
        Map<Compound, Map<Long, Double>> savedMix = copy(data.mix());
        data.set(Map.of());
        data.setMix(Map.of());
        Item pyrite = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "pyrite_cube"));
        data.add(chunk, 30, AirMixes.INSTANCE.worked(List.of(new ItemStack(pyrite))));
        Map<Compound, Double> roast = data.shares(chunk);
        data.set(Map.of());
        data.setMix(Map.of());
        data.add(chunk, 30, AirMixes.INSTANCE.worked(List.of(new ItemStack(Items.CHARCOAL))));
        Map<Compound, Double> charcoal = data.shares(chunk);
        data.set(saved);
        data.setMix(savedMix);
        helper.assertTrue(roast.getOrDefault(Compound.SULPHUR_DIOXIDE, 0.0) > 0.5, "roasting pyrite is mostly sulphur dioxide: " + roast);
        helper.assertTrue(roast.getOrDefault(Compound.ARSENIC, 0.0) > 0, "and carries pyrite's arsenic: " + roast);
        helper.assertTrue(charcoal.getOrDefault(Compound.SOOT, 0.0) > 0.3 && !charcoal.containsKey(Compound.SULPHUR_DIOXIDE),
                "charcoal smoke is sooty with no sulphur: " + charcoal);
        helper.succeed();
    }

    /**
     * A scrubber turns the sulphur dioxide it takes into sulphuric acid (#977, #266), and a hopper can take it out. The
     * scrubbing keeps the air's mix. Skipped without ChemLib's acid.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void scrubberMakesAcidFromSulphur(GameTestHelper helper) {
        if (ScrubberBlockEntity.acidItem() == null) {
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        BlockPos rel = new BlockPos(1, 1, 1), at = helper.absolutePos(rel);
        long chunk = ChunkPos.asLong(at.getX() >> 4, at.getZ() >> 4);
        PollutionService svc = PollutionService.INSTANCE;
        PollutionData data = PollutionData.get(level);
        Map<Long, Double> saved = new HashMap<>(data.air());
        Map<Compound, Map<Long, Double>> savedMix = copy(data.mix());
        Mix roast = Mix.of(Map.of(Compound.SULPHUR_DIOXIDE, 0.8, Compound.CARBON_DIOXIDE, 0.2));
        svc.addAir(level, at, 300, roast);
        helper.setBlock(rel, PollutionRegistry.SCRUBBER.get().defaultBlockState());
        for (int i = 0; i < 10; i++) svc.step(level);
        double so2 = data.shares(chunk).getOrDefault(Compound.SULPHUR_DIOXIDE, 0.0);
        int acid = level.getBlockEntity(at) instanceof ScrubberBlockEntity s ? s.acid() : -1;
        IItemHandler out = level.getCapability(Capabilities.ItemHandler.BLOCK, at, null);
        ItemStack taken = out == null ? ItemStack.EMPTY : out.extractItem(0, 1, false);
        helper.setBlock(rel, Blocks.AIR.defaultBlockState());
        data.set(saved);
        data.setMix(savedMix);
        helper.assertTrue(acid >= 1, "ten steps of scrubbing sulphurous air made acid (got " + acid + ")");
        helper.assertTrue(taken.is(ScrubberBlockEntity.acidItem()), "a hopper takes the acid out");
        helper.assertTrue(Math.abs(so2 - 0.8) < 0.05, "scrubbing keeps the air's mix (sulphur dioxide " + so2 + ")");
        helper.succeed();
    }

    /**
     * A roast's sulphur dioxide piped into a scrubber becomes acid (#795): a bucket makes four, and nothing drains back
     * out. Skipped without ChemLib's acid or a fluid in {@code #c:sulfur_dioxide}.
     */
    @GameTest(template = "empty")
    public static void scrubberTurnsPipedSulphurDioxideIntoAcid(GameTestHelper helper) {
        var gas = BuiltInRegistries.FLUID.getTag(ScrubberBlockEntity.SULPHUR_DIOXIDE).flatMap(t -> t.stream().findFirst());
        if (ScrubberBlockEntity.acidItem() == null || gas.isEmpty()) {
            helper.succeed();
            return;
        }
        BlockPos rel = new BlockPos(1, 1, 1), at = helper.absolutePos(rel);
        helper.setBlock(rel, PollutionRegistry.SCRUBBER.get().defaultBlockState());
        IFluidHandler in = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, at, null);
        int took = in == null ? 0 : in.fill(new FluidStack(gas.get(), 1000), IFluidHandler.FluidAction.EXECUTE);
        int water = in == null ? 0 : in.fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        int acid = helper.getLevel().getBlockEntity(at) instanceof ScrubberBlockEntity s ? s.acid() : -1;
        helper.setBlock(rel, Blocks.AIR.defaultBlockState());
        helper.assertTrue(took == 1000, "the scrubber takes a bucket of sulphur dioxide (took " + took + ")");
        helper.assertTrue(water == 0, "the scrubber takes no other fluid");
        helper.assertTrue(acid == 1000 / ScrubberBlockEntity.GAS_PER_ACID, "a bucket of gas makes four acid (got " + acid + ")");
        helper.succeed();
    }

    /**
     * Moving air keeps its makeup (#2640, the factory's vent): mercury-heavy air moved to another chunk arrives as the
     * same mix, the source is left clean, and the cumulative total doesn't move.
     */
    @GameTest(template = "empty")
    public static void movedAirKeepsItsMakeup(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos from = helper.absolutePos(new BlockPos(1, 1, 1)), to = from.offset(64, 0, 0);
        long src = ChunkPos.asLong(from.getX() >> 4, from.getZ() >> 4), dst = ChunkPos.asLong(to.getX() >> 4, to.getZ() >> 4);
        PollutionService svc = PollutionService.INSTANCE;
        PollutionData data = PollutionData.get(level);
        Map<Long, Double> saved = new HashMap<>(data.air());
        Map<Compound, Map<Long, Double>> savedMix = copy(data.mix());
        data.add(src, -1e9);
        data.add(dst, -1e9);
        svc.addAir(level, from, 200, Mix.of(Map.of(Compound.MERCURY, 0.6, Compound.SOOT, 0.4)));
        double before = data.cumulative();
        double moved = svc.move(level, from, level, to, 1e9);
        double left = data.at(src), arrived = data.at(dst), hg = data.shares(dst).getOrDefault(Compound.MERCURY, 0.0);
        double after = data.cumulative();
        data.set(saved);
        data.setMix(savedMix);
        helper.assertTrue(Math.abs(moved - 200) < 1e-6 && left == 0, "all the air moved (" + moved + ", " + left + " left)");
        helper.assertTrue(Math.abs(arrived - 200) < 1e-6, "it arrived whole (" + arrived + ")");
        helper.assertTrue(Math.abs(hg - 0.6) < 1e-6, "it kept its mercury share (" + hg + ")");
        helper.assertTrue(after == before, "a move emits nothing new");
        helper.succeed();
    }

    /**
     * Vented gas enters the region's air and a flare burns it milder (#954): a bucket of methane let out raw raises the
     * chunk's air by its vent figure, burning the same bucket in a flare adds less, and hydrogen vents clean. The air
     * is put back after. Skipped without ChemLib's methane.
     */
    @GameTest(template = "empty")
    public static void ventedGasRaisesAirAndFlaringLess(GameTestHelper helper) {
        var methane = BuiltInRegistries.FLUID.getTag(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.FLUID,
                ResourceLocation.parse("c:methane"))).flatMap(t -> t.stream().findFirst()).map(net.minecraft.core.Holder::value);
        if (methane.isEmpty()) {
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        long k = ChunkPos.asLong(at.getX() >> 4, at.getZ() >> 4);
        PollutionService svc = PollutionService.INSTANCE;
        PollutionData data = PollutionData.get(level);
        Map<Long, Double> saved = new HashMap<>(data.air());
        Map<Compound, Map<Long, Double>> savedMix = copy(data.mix());
        data.add(k, -1e9);
        FluidStack bucket = new FluidStack(methane.get(), 1000);
        double added = svc.vent(level, at, bucket);
        double air = data.at(k), co2 = data.shares(k).getOrDefault(Compound.CARBON_DIOXIDE, 0.0);
        double flared = GasAir.INSTANCE.flared(bucket, 1000, AirMixes.INSTANCE.fallback()).air();
        var hydrogen = BuiltInRegistries.FLUID.getOptional(ResourceLocation.parse("chemlib:hydrogen_fluid"));
        double clean = hydrogen.map(h -> svc.vent(level, at, new FluidStack(h, 1000))).orElse(0.0);
        data.set(saved);
        data.setMix(savedMix);
        helper.assertTrue(GasAir.INSTANCE.gas(methane.get()), "methane counts as a gas");
        helper.assertTrue(added > 0 && Math.abs(air - added) < 1e-9, "venting a bucket raised the air by what it added (" + added + ", air " + air + ")");
        helper.assertTrue(co2 > 0.99, "vented methane reads as carbon dioxide (" + co2 + ")");
        helper.assertTrue(flared > 0 && flared < added, "flaring a bucket adds less than venting it (" + flared + " vs " + added + ")");
        helper.assertTrue(clean == 0, "hydrogen vents clean (" + clean + ")");
        helper.succeed();
    }

    private static Map<Compound, Map<Long, Double>> copy(Map<Compound, Map<Long, Double>> mix) {
        Map<Compound, Map<Long, Double>> out = new EnumMap<>(Compound.class);
        mix.forEach((c, m) -> out.put(c, new HashMap<>(m)));
        return out;
    }

    /**
     * Land absorption (#1115): the test's chunk, topped with leaves at every sampled column, clears the same air
     * faster than when topped with stone. The level's air map is saved before and put back after, so neighbouring
     * tests and the two runs don't see each other's air.
     */
    @GameTest(template = "empty")
    public static void forestClearsFasterThanStone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        PollutionData data = PollutionData.get(level);
        Map<Long, Double> saved = new HashMap<>(data.air());
        double forest = clearAfter(level, at, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        data.set(saved);
        double stone = clearAfter(level, at, Blocks.STONE.defaultBlockState());
        data.set(saved);
        if (!(forest + 1 < stone)) {
            helper.fail("A forested chunk did not clear faster than stone: forest " + forest + ", stone " + stone);
            return;
        }
        helper.succeed();
    }

    /** Tops the chunk's sampled columns with {@code surface}, puts 200 air in it, steps ten times, clears up; the air left. */
    private static double clearAfter(ServerLevel level, BlockPos at, BlockState surface) {
        ChunkPos cp = new ChunkPos(at);
        List<BlockPos> placed = new ArrayList<>();
        for (int ox : LandAbsorption.offsets(LandAbsorption.PER_SIDE)) {
            for (int oz : LandAbsorption.offsets(LandAbsorption.PER_SIDE)) {
                int x = cp.getBlockX(ox), z = cp.getBlockZ(oz);
                BlockPos top = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
                level.setBlock(top, surface, 2);
                placed.add(top);
            }
        }
        PollutionService svc = PollutionService.INSTANCE;
        PollutionData data = PollutionData.get(level);
        Map<Long, Double> air = new HashMap<>(data.air());
        air.keySet().removeIf(k -> Math.abs(ChunkPos.getX(k) - cp.x) <= 12 && Math.abs(ChunkPos.getZ(k) - cp.z) <= 12);
        data.set(air);
        svc.addAir(level, at, 200);
        for (int i = 0; i < 10; i++) svc.step(level);
        double left = svc.airAt(level, at);
        for (BlockPos p : placed) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
        return left;
    }
}
