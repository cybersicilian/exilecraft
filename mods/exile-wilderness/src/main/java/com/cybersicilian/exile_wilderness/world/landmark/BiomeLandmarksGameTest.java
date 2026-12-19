package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Builds a representative sample of #3402's 32 Exile Wilderness biome landmarks and checks they register cleanly. */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class BiomeLandmarksGameTest {
    private BiomeLandmarksGameTest() {}

    @GameTest(template = "empty")
    public static void biomeLandmarksBuildWithoutError(GameTestHelper helper) {
        List<LandmarkKind> sample = List.of(
                LandmarkKind.FLINT_KNAPPERS_PIT,
                LandmarkKind.LOESS_DUGOUT,
                LandmarkKind.MAMMOTH_SHELTER,
                LandmarkKind.SALT_BOILER_SHED,
                LandmarkKind.CHARCOAL_HEARTH,
                LandmarkKind.FULGURITE_ROD
        );
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(2, 4, 2));
        for (int i = 0; i < sample.size(); i++) {
            LandmarkKind kind = sample.get(i);
            helper.assertTrue(LandmarkKind.byId(kind.id()) == kind, "LandmarkKind.byId lookup failed for " + kind.id());
            LandmarkCommands.buildAt(level, kind, base.offset(i * 14, 0, 0), Direction.SOUTH, 0x3402L + i);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void diveLandmarksBuildWithoutError(GameTestHelper helper) {
        List<LandmarkKind> dives = List.of(
                LandmarkKind.SARGASSO_DRIFT_WRECK,
                LandmarkKind.TRENCH_WHALE_CACHE
        );
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(2, 4, 2));
        for (int i = 0; i < dives.size(); i++) {
            LandmarkKind kind = dives.get(i);
            helper.assertTrue(LandmarkKind.byId(kind.id()) == kind, "LandmarkKind.byId lookup failed for " + kind.id());
            LandmarkCommands.buildAt(level, kind, base.offset(i * 14, 0, 0), Direction.SOUTH, 0x3394L + i);
        }
        helper.succeed();
    }

    /** The places at sea and on the coast (docs/oceans.md) lay their blocks without error, on dry test ground. */
    @GameTest(template = "empty")
    public static void seaLandmarksBuildWithoutError(GameTestHelper helper) {
        List<LandmarkKind> sea = List.of(
                LandmarkKind.KELP_CUTTERS_RAFT,
                LandmarkKind.FISH_WEIR,
                LandmarkKind.ICE_FISHERS_CAMP,
                LandmarkKind.SUNK_BELL,
                LandmarkKind.CLAM_DIGGERS_STAGE,
                LandmarkKind.GLASSWORT_BURNERS_PIT,
                LandmarkKind.IRON_SAND_SLUICE,
                LandmarkKind.LIGHTHOUSE,
                // The Fathom's floor (FathomLandmarks): built dry here, as the sea's other places are.
                LandmarkKind.TREAD_WAYSTATION,
                LandmarkKind.LAMP_GARDEN,
                LandmarkKind.DEAD_HOLD,
                LandmarkKind.DEEP_ONE_WARREN,
                LandmarkKind.LEVIATHAN_FALL,
                LandmarkKind.LONG_FALL_WRECK
        );
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(2, 4, 2));
        for (int i = 0; i < sea.size(); i++) {
            LandmarkKind kind = sea.get(i);
            helper.assertTrue(LandmarkKind.byId(kind.id()) == kind, "LandmarkKind.byId lookup failed for " + kind.id());
            LandmarkCommands.buildAt(level, kind, base.offset(i * 20, 0, 0), Direction.SOUTH, 0x0CEAL + i);
        }
        helper.succeed();
    }
}
