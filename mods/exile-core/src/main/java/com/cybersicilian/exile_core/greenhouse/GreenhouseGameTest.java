package com.cybersicilian.exile_core.greenhouse;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import com.cybersicilian.exile.rules.multiblock.form.FormSearch;
import com.cybersicilian.exile.rules.multiblock.form.FormSpec;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.multiblock.MultiblockService;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormTable;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.world.FieldWater;
import com.cybersicilian.exile_core.world.RoomClimates;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The greenhouse's done criteria (#2381): the 5x5 frame built from its own file matches when a pane is struck; with the
 * stove stoked, wheat inside grows in a frost where the same wheat outside stops, and not while the stove is cold;
 * unforming takes the climate away and leaves the crops standing. The machine is a stand-in for the master block
 * entity, so the test needs only the behaviour; a strike with the hammer and breaking a pane are the form step's own
 * test (#2298).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GreenhouseGameTest {
    private static final ResourceLocation SMALL = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "greenhouse_5x5");
    /** The stove's cell in the test, front wall (south), one up from the base ring at y 1. */
    private static final BlockPos STOVE = new BlockPos(2, 2, 5);
    private static final int TRIES = 400;

    private GreenhouseGameTest() {}

    /** The master block entity as a behaviour sees it, without the form step's blocks. */
    private record StandIn(ResourceLocation definition, FormSpec spec, int rotation, FormLayout layout, Level level,
                           BlockPos controllerPos, CompoundTag data) implements FormedMachine {
        @Override
        public void changed() {}
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "greenhouse", timeoutTicks = 100)
    public static void aStokedGreenhouseGrowsThroughFrost(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MultiblockPattern pattern = MultiblockTable.INSTANCE.get(SMALL).orElseThrow(() -> new AssertionError("no " + SMALL)).pattern();
        FormSpec spec = FormTable.INSTANCE.get(SMALL).orElseThrow(() -> new AssertionError(SMALL + " has no form block"));
        FormedBehaviour behaviour = FormBehaviours.of(SMALL).orElseThrow(() -> new AssertionError(SMALL + " has no behaviour"));
        BlockPos stove = h.absolutePos(STOVE);
        BlockPos from = h.absolutePos(new BlockPos(-6, -4, -6)), to = h.absolutePos(new BlockPos(16, 10, 16));
        Holder<Biome> before = level.getBiome(stove);
        var player = MockPlayers.join(h, "glass_frost");
        try {
            // The fill is all-or-nothing across chunk edges, even when the house itself fits.
            for (var chunk : net.minecraft.world.level.ChunkPos.rangeClosed(new net.minecraft.world.level.ChunkPos(from),
                    new net.minecraft.world.level.ChunkPos(to)).toList()) level.getChunk(chunk.x, chunk.z);
            FillBiomeCommand.fill(level, from, to, level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.FROZEN_PEAKS));
            build(level, pattern, stove);
            BlockPos inside = stove.offset(1, 0, -2), outside = stove.offset(9, 0, -2);
            BlockState wheat = plant(level, inside);
            plant(level, outside);

            BlockPos pane = stove.offset(-1, 0, -2);
            var struck = FormSearch.strike(pattern, MultiblockService.lookup(level, pane));
            if (!(struck.orElse(null) instanceof FormSearch.Found found)) throw new AssertionError("the 5x5 frame doesn't match: " + struck);
            h.assertTrue(pane.offset(found.placement().cx(), found.placement().cy(), found.placement().cz()).equals(stove),
                    "a struck pane finds the stove as the controller");

            StandIn machine = new StandIn(SMALL, spec, 0, new FormLayout(pattern, 0, spec), level, stove, new CompoundTag());
            behaviour.formed(machine);
            h.assertTrue(Greenhouses.climate(level, inside).isPresent(), "the beds read the greenhouse's climate");
            h.assertTrue(Greenhouses.climate(level, outside).isEmpty(), "outside reads the open air");
            h.assertTrue(level.getBiome(inside).is(Biomes.FROZEN_PEAKS) && level.getBiome(outside).is(Biomes.FROZEN_PEAKS),
                    "frost fixture missed a bed");
            h.assertTrue(FieldWater.frostHolds(level, inside, wheat) && FieldWater.frostHolds(level, outside, wheat),
                    "no starting frost in " + Greenhouses.climate(level, inside) + ", outdoors " + RoomClimates.outdoor(level, outside)
                            + ", hardy " + wheat.is(FieldWater.FROST_HARDY));
            h.assertTrue(grows(level, inside, wheat) == 0, "a cold stove lets the frost stop the wheat inside");

            ItemStack coal = new ItemStack(Items.COAL, 4);
            var feed = GreenhouseBehaviour.fuel(machine, level);
            h.assertTrue(feed.insertItem(0, coal, true).getCount() == 3 && coal.getCount() == 4
                    && machine.data().getLong(GreenhouseBehaviour.BURNS_UNTIL) == 0, "fuel preview warmed a cold stove");
            MachineSettings.set(machine, MachineSettings.RUN, 1);
            h.assertTrue(feed.insertItem(0, coal, false).getCount() == 4, "held stove consumed fuel");
            MachineSettings.set(machine, MachineSettings.RUN, 0);
            behaviour.use(machine, GreenhouseBehaviour.STOVE, player, InteractionHand.MAIN_HAND, coal,
                    new BlockHitResult(Vec3.atCenterOf(stove), Direction.SOUTH, stove, false));
            h.assertTrue(coal.getCount() == 3, "the stove takes one coal");
            h.assertTrue(Greenhouses.outOfSeason(level, inside), "a stoked greenhouse holds Warm");
            h.assertTrue(grows(level, inside, wheat) > 0, "wheat in a stoked greenhouse grows through frost");
            h.assertTrue(grows(level, outside, wheat) == 0, "the same wheat outside stops");

            behaviour.unforming(machine);
            h.assertTrue(Greenhouses.climate(level, inside).isEmpty(), "unformed, the beds read the open air again");
            h.assertTrue(level.getBlockState(inside).is(Blocks.WHEAT), "the crops stay when it unforms");
            h.succeed();
        } finally {
            MockPlayers.leave(player);
            for (BlockPos p : BlockPos.betweenClosed(stove.offset(-2, -1, -5), stove.offset(10, 3, 1))) level.removeBlock(p, false);
            FillBiomeCommand.fill(level, from, to, before);
        }
    }

    /** The frame from the file: each key's first exact block, air where the key takes anything, a whole door in the doorway. */
    private static void build(ServerLevel level, MultiblockPattern pattern, BlockPos controller) {
        com.cybersicilian.exile_core.gametest.TestMultiblocks.build(level, pattern, controller);
    }

    /** Wet farmland with young wheat on it. */
    private static BlockState plant(ServerLevel level, BlockPos crop) {
        level.setBlockAndUpdate(crop.below(), Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7));
        BlockState wheat = Blocks.WHEAT.defaultBlockState();
        level.setBlockAndUpdate(crop, wheat);
        // Unrecorded wheat gets a local landrace on first inspection. This comparison needs
        // two frost-sensitive plants. A hardy plant can grow in either bed without a stove.
        var traits = ExileServices.cropTraits();
        for (int i = 0; i < 32; i++) {
            if (!traits.frostHardy(level, crop, wheat)) return wheat;
            traits.planted(level, crop, wheat, new ItemStack(Items.WHEAT_SEEDS));
        }
        throw new AssertionError("could not plant frost-sensitive wheat at " + crop);
    }

    /** How often of {@link #TRIES} the crop's growth hooks say it grows (as vanilla's crops ask them). */
    private static int grows(ServerLevel level, BlockPos crop, BlockState state) {
        int grew = 0;
        for (int i = 0; i < TRIES; i++) if (CommonHooks.canCropGrow(level, crop, state, true)) grew++;
        return grew;
    }
}
