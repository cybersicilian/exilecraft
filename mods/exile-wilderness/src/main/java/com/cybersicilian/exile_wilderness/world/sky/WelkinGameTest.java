package com.cybersicilian.exile_wilderness.world.sky;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Welkin (docs/welkin.md): it loads with its floor at 272 and the overworld's own router; the two agree on the
 * terrain where they meet; an item rising past 280 in the overworld comes out in the Welkin at the same place, and one
 * falling below the Welkin's floor comes back, keeping its speed.
 */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class WelkinGameTest {
    private WelkinGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theWelkinSharesTheOverworldsTerrain(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel welkin = server.getLevel(Welkin.LEVEL);
        if (welkin == null) {
            helper.fail("The Welkin should load");
            return;
        }
        if (welkin.getMinBuildHeight() != Welkin.FLOOR) {
            helper.fail("The Welkin's floor should be " + Welkin.FLOOR + ", is " + welkin.getMinBuildHeight());
            return;
        }
        ServerLevel overworld = server.overworld();
        if (welkin.getChunkSource().randomState().router() != overworld.getChunkSource().randomState().router()) {
            helper.fail("The Welkin should run on the overworld's router");
            return;
        }
        DensityFunction density = overworld.getChunkSource().randomState().router().finalDensity();
        for (int y = Welkin.FLOOR; y < Welkin.CROSS_UP + 8; y += 4) {
            DensityFunction.SinglePointContext at = new DensityFunction.SinglePointContext(1234, y, -567);
            if (density.compute(at) != welkin.getChunkSource().randomState().router().finalDensity().compute(at)) {
                helper.fail("The two dimensions should agree on the terrain at y " + y);
                return;
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void thingsCrossTheDeckBothWays(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel overworld = server.overworld();
        ServerLevel welkin = server.getLevel(Welkin.LEVEL);
        if (welkin == null) {
            helper.fail("The Welkin should load");
            return;
        }
        ItemEntity rising = new ItemEntity(overworld, 4000.5, Welkin.CROSS_UP + 1, 4000.5, new ItemStack(Items.FEATHER));
        rising.setDeltaMovement(0.1, 0.5, 0);
        overworld.addFreshEntity(rising);
        Entity up = SkyCrossing.cross(rising, overworld, Welkin.LEVEL);
        if (up == null || up.level() != welkin || Math.abs(up.getY() - (Welkin.CROSS_UP + 1)) > 1e-6
                || Math.abs(up.getX() - 4000.5) > 1e-6 || up.getDeltaMovement().y < 0.49) {
            helper.fail("A feather rising past " + Welkin.CROSS_UP + " should come out in the Welkin at the same place, "
                    + "still rising; got " + (up == null ? "nothing" : up.level().dimension().location() + " " + up.position()
                    + " " + up.getDeltaMovement()));
            return;
        }
        Entity down = SkyCrossing.cross(up, welkin, Level.OVERWORLD);
        if (down == null || down.level() != overworld || Math.abs(down.getX() - 4000.5) > 1e-6) {
            helper.fail("Falling back through the Welkin's floor should come out in the overworld at the same place");
            return;
        }
        if (!EntityType.ITEM.equals(down.getType())) {
            helper.fail("The feather should still be a feather");
            return;
        }
        down.discard();
        helper.succeed();
    }
}
