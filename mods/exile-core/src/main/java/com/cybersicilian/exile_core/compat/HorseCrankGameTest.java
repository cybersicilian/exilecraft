package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.Husbandry;
import com.cybersicilian.exile_core.food.husbandry.Livestock;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class HorseCrankGameTest {
    private HorseCrankGameTest() {}

    @GameTest(template = "room7", templateNamespace = "exile_core", timeoutTicks = 100)
    public static void aDraftAnimalMustEatWalkAndStayLeashed(GameTestHelper h) {
        var id = ResourceLocation.parse("createhorsepower:horse_crank");
        if (!BuiltInRegistries.BLOCK.containsKey(id)) {
            h.succeed(); // Create can load without Horse Power.
            return;
        }
        var at = new BlockPos(3, 2, 3);
        for (int x = 0; x < 7; x++) for (int z = 0; z < 7; z++) {
            h.setBlock(new BlockPos(x, 1, z), Blocks.DIRT);
        }
        var state = BuiltInRegistries.BLOCK.get(id).defaultBlockState();
        for (var prop : state.getProperties()) {
            if (prop instanceof BooleanProperty flag && (flag.getName().equals("has_worker") || flag.getName().equals("medium_worker")))
                state = state.setValue(flag, true);
        }
        h.setBlock(at, state);
        if (!(h.getBlockEntity(at) instanceof GeneratingKineticBlockEntity crank)) {
            h.fail("missing horse crank");
            return;
        }
        var cow = h.spawnWithNoFreeWill(EntityType.COW, at.east(2));
        var knot = LeashFenceKnotEntity.getOrCreateKnot(h.getLevel(), h.absolutePos(at));
        cow.setLeashedTo(knot, false);
        h.runAfterDelay(3, () -> {
            stopped(h, crank, "unfed");
            cow.setInLove(null);
            h.assertTrue(Livestock.fed(cow), "meal missed");
        });
        h.runAfterDelay(6, () -> {
            h.assertTrue(crank.getGeneratedSpeed() > 0 && crank.calculateAddedStressCapacity() > 0, "fed cow at rest");
            h.setBlock(at.west(2).above(), Blocks.STONE);
        });
        h.runAfterDelay(29, () -> {
            stopped(h, crank, "blocked headroom");
            h.setBlock(at.west(2).above(), Blocks.AIR);
        });
        h.runAfterDelay(52, () -> {
            h.assertTrue(crank.getGeneratedSpeed() > 0, "did not recover on a clear path");
            cow.setData(Livestock.LAST_FED, Husbandry.NEVER);
        });
        h.runAfterDelay(55, () -> {
            stopped(h, crank, "meal expired");
            Livestock.ate(cow);
        });
        h.runAfterDelay(58, () -> {
            h.assertTrue(crank.getGeneratedSpeed() > 0, "refeeding did not restart the crank");
            cow.dropLeash(false, false);
        });
        h.runAfterDelay(61, () -> {
            stopped(h, crank, "lead removed");
            h.assertTrue(cow.isAlive() && !cow.isLeashed(), "freed animal lost or recaptured");
            h.succeed();
        });
    }

    private static void stopped(GameTestHelper h, GeneratingKineticBlockEntity crank, String why) {
        h.assertTrue(crank.getGeneratedSpeed() == 0 && crank.getTheoreticalSpeed() == 0
                && crank.calculateAddedStressCapacity() == 0, "idle crank supplied power when " + why);
    }
}
