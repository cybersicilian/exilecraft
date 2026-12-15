package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * The Act 0 bindings' own traits (#212): a bark-bound tool burns as kindling once it breaks, and a rawhide-bound tool
 * used wet wears about half as fast.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class BindingTraitGameTest {
    private static final int WEAR = 40;
    private static final GameProfile WORKER =
            new GameProfile(UUID.fromString("f1e7c400-0000-4000-8000-00000000a212"), "binding_test");

    private BindingTraitGameTest() {
    }

    @GameTest(template = "empty")
    public static void aBrokenBarkToolBurnsAsKindling(GameTestHelper helper) {
        ItemStack stack = pickaxe(helper, "exile_tinkers:bark");
        helper.assertTrue(ToolStack.from(stack).getModifierLevel(Kindling.KINDLING) == 1, "bark gives kindling");
        helper.assertTrue(stack.getBurnTime(RecipeType.SMELTING) == 0, "a whole tool is not fuel");
        ToolDamageUtil.breakTool(stack);
        helper.assertTrue(ToolStack.from(stack).isBroken(), "the tool is broken");
        helper.assertTrue(stack.getBurnTime(RecipeType.SMELTING) == Kindling.BURN_TICKS, "a broken one burns");
        ItemStack cordage = pickaxe(helper, "exile_tinkers:cordage");
        ToolDamageUtil.breakTool(cordage);
        helper.assertTrue(cordage.getBurnTime(RecipeType.SMELTING) == 0, "other bindings don't");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void wetRawhideWearsSlower(GameTestHelper helper) {
        ItemStack dryStack = pickaxe(helper, "exile_tinkers:rawhide");
        helper.assertTrue(ToolStack.from(dryStack).getModifierLevel(TinkersModifiers.SHRINK_TIGHT) == 1,
                "rawhide gives shrink-tight");
        BlockPos dry = new BlockPos(1, 1, 1);
        BlockPos wet = new BlockPos(3, 1, 1);
        helper.setBlock(wet, Blocks.WATER);
        ServerPlayer worker = FakePlayerFactory.get(helper.getLevel(), WORKER);

        stand(helper, worker, dry);
        int dryWear = wear(worker, dryStack);
        helper.assertTrue(dryWear == WEAR, "dry, every use wears it: " + dryWear);

        stand(helper, worker, wet);
        helper.assertTrue(worker.isInWater(), "the worker stands in water");
        int wetWear = wear(worker, pickaxe(helper, "exile_tinkers:rawhide"));
        helper.assertTrue(wetWear > 0 && wetWear <= WEAR * 0.8, "wet, about half the wear: " + wetWear);
        helper.succeed();
    }

    /** Puts the worker at a spot and lets it notice the water there (fake players never tick on their own). */
    private static void stand(GameTestHelper helper, ServerPlayer worker, BlockPos at) {
        Vec3 feet = Vec3.atBottomCenterOf(helper.absolutePos(at));
        worker.moveTo(feet.x, feet.y, feet.z, 0F, 0F);
        worker.baseTick();
    }

    private static int wear(ServerPlayer worker, ItemStack stack) {
        ToolStack tool = ToolStack.from(stack);
        int before = tool.getDamage();
        for (int i = 0; i < WEAR; i++) {
            ToolDamageUtil.damage(tool, 1, worker, stack);
        }
        return tool.getDamage() - before;
    }

    private static ItemStack pickaxe(GameTestHelper helper, String binding) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("tconstruct", "pickaxe");
        helper.assertTrue(BuiltInRegistries.ITEM.get(id) instanceof IModifiable, "Tinkers' pickaxe");
        return ToolBuildHandler.buildItemFromMaterials((IModifiable) BuiltInRegistries.ITEM.get(id),
                // a flint head: an iron one rusts in the water the wet test stands in and wears twice as fast
                // (chem/ToolCorrosion, #982), which would hide what the binding does
                new MaterialNBT(List.of(variant("tconstruct:flint"), variant("tconstruct:wood"), variant(binding))));
    }

    private static MaterialVariant variant(String id) {
        return MaterialVariant.of(MaterialVariantId.parse(id));
    }
}
