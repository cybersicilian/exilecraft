package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * The Aether's two Tinkers materials (#633): zanite carries Cling (a bite stops a fall) and gravitite carries Uplift
 * (a full hit throws the target up, less by knockback resistance). Needs the Aether loaded for the materials; the
 * rule checks run without it.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class AetherTraitGameTest {
    private static final GameProfile CLIMBER =
            new GameProfile(UUID.fromString("f1e7c400-0000-4000-8000-00000000a633"), "cling_test");

    private AetherTraitGameTest() {
    }

    @GameTest(template = "empty")
    public static void zaniteAndGravititeCarryTheirTraits(GameTestHelper helper) {
        if (!ModList.get().isLoaded("aether")) {
            helper.succeed();
            return;
        }
        helper.assertTrue(ToolStack.from(pickaxe(helper, "exile_tinkers:zanite")).getModifierLevel(TinkersModifiers.CLING) == 1,
                "a zanite head gives Cling");
        helper.assertTrue(ToolStack.from(pickaxe(helper, "exile_tinkers:gravitite")).getModifierLevel(TinkersModifiers.UPLIFT) == 1,
                "a gravitite head gives Uplift");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aBiteStopsTheFall(GameTestHelper helper) {
        ServerPlayer climber = FakePlayerFactory.get(helper.getLevel(), CLIMBER);
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new net.minecraft.core.BlockPos(1, 6, 1)));
        climber.moveTo(at.x, at.y, at.z, 0F, 0F);
        climber.setOnGround(false);
        climber.setDeltaMovement(0.3, -0.9, 0);
        climber.fallDistance = 6F;
        helper.assertTrue(ClingModifier.falling(climber), "six blocks down and dropping is a fall");
        ClingModifier.bite(climber);
        helper.assertTrue(climber.getDeltaMovement().y == 0, "the bite stops the drop");
        helper.assertTrue(climber.fallDistance == 0F, "and forgives the distance");
        helper.assertTrue(Math.abs(climber.getDeltaMovement().x) < 0.1, "and holds you to the wall");
        climber.fallDistance = 0.5F;
        climber.setDeltaMovement(0, -0.2, 0);
        helper.assertFalse(ClingModifier.falling(climber), "a hop is not a fall");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void upliftYieldsToKnockbackResistance(GameTestHelper helper) {
        helper.assertTrue(UpliftModifier.lift(0) == UpliftModifier.LIFT, "an ordinary foe takes the full lift");
        helper.assertTrue(UpliftModifier.lift(0.5) == UpliftModifier.LIFT / 2, "half resistance, half the lift");
        helper.assertTrue(UpliftModifier.lift(1) == 0, "full resistance stays put");
        helper.succeed();
    }

    private static ItemStack pickaxe(GameTestHelper helper, String head) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("tconstruct", "pickaxe");
        helper.assertTrue(BuiltInRegistries.ITEM.get(id) instanceof IModifiable, "Tinkers' pickaxe");
        return ToolBuildHandler.buildItemFromMaterials((IModifiable) BuiltInRegistries.ITEM.get(id),
                new MaterialNBT(List.of(variant(head), variant("tconstruct:wood"), variant("exile_tinkers:cordage"))));
    }

    private static MaterialVariant variant(String id) {
        return MaterialVariant.of(MaterialVariantId.parse(id));
    }
}
