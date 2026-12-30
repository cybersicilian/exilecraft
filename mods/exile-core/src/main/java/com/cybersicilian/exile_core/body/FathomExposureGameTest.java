package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile.rules.body.Pressure;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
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
        if (!registry.containsKey(id)) {
            helper.assertFalse(ModList.get().isLoaded(id.getNamespace()), "Alex's Caves must register its submarine");
            helper.succeed();
            return;
        }
        var vehicle = registry.get(id).create(helper.getLevel());
        helper.assertTrue(vehicle != null, "submarine entity exists");
        var at = helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2));
        vehicle.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
        // NeoForge's FakePlayer refuses every mount. Use the submarine's normal empty-hand interaction.
        var player = MockPlayers.join(helper, "fathom_test");
        try {
            helper.assertTrue(helper.getLevel().addFreshEntity(vehicle), "submarine spawned");
            player.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            helper.assertTrue(vehicle.interact(player, InteractionHand.MAIN_HAND).consumesAction(), "player boards submarine");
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
        } finally {
            vehicle.discard();
            MockPlayers.leave(player);
        }
        helper.succeed();
    }

}
