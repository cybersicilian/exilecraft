package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile.rules.body.Pressure;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Runtime boundary checks; actual submarine boarding and seam travel also need the pack installed. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FathomExposureGameTest {
    private FathomExposureGameTest() {}

    @GameTest(template = "empty")
    public static void hullDamageAndRatingBoundaries(GameTestHelper helper) {
        helper.assertTrue(FathomHull.leakingLevel(-1), "invalid damage fails closed");
        for (int damage = 0; damage < 4; damage++) {
            helper.assertFalse(FathomHull.leakingLevel(damage), "repairable submarine remains sealed");
            helper.assertTrue(Pressure.sealed(800, 800, FathomHull.leakingLevel(damage)), "rating is inclusive");
            helper.assertFalse(Pressure.sealed(801, 800, FathomHull.leakingLevel(damage)), "past rating exposes");
        }
        helper.assertTrue(FathomHull.leakingLevel(4), "failed submarine leaks");
        helper.assertFalse(Pressure.sealed(80, 800, FathomHull.leakingLevel(4)), "failure removes protection");
        helper.succeed();
    }
    /** Runs with Alex's Caves installed; the ordinary Core-only suite has no submarine to instantiate. */
    @GameTest(template = "empty")
    public static void submarineBoardingAndDamage(GameTestHelper helper) {
        var id = net.minecraft.resources.ResourceLocation.parse("alexscaves:submarine");
        var registry = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE;
        if (!registry.containsKey(id)) { helper.succeed(); return; }
        var vehicle = registry.get(id).create(helper.getLevel());
        helper.assertTrue(vehicle != null, "submarine entity exists");
        var at = helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2));
        vehicle.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
        helper.getLevel().addFreshEntity(vehicle);
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.get(helper.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.fromString("f1e7c400-0000-4000-8000-000000003689"), "fathom_test"));
        player.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
        helper.assertTrue(player.startRiding(vehicle, true), "player boards submarine");
        helper.assertTrue(player.getVehicle() == vehicle && !FathomHull.leaking(vehicle), "boarded intact hull seals");
        var state = vehicle.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        state.putInt("DamageLevel", 4);
        vehicle.load(state);
        helper.assertTrue(FathomHull.leaking(vehicle), "failed hull exposes its rider");
        state.putInt("DamageLevel", 0);
        vehicle.load(state);
        helper.assertFalse(FathomHull.leaking(vehicle), "repair restores sealing");
        player.stopRiding();
        helper.assertTrue(player.getVehicle() == null, "dismount ends vehicle protection");
        vehicle.discard();
        helper.succeed();
    }

}
