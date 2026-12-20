package com.cybersicilian.exile_tinkers.chem;

import com.cybersicilian.exile.rules.chemistry.Corrosion;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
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
 * Corrosion from makeup (#982): iron reads as rusting and bronze as resisting from their ingots' makeup, with no list
 * of materials; an iron-headed pickaxe used standing in water takes twice the wear through Tinkers' own damage call,
 * the same pickaxe dry or oiled takes the plain wear, and plain bronze's Weatherproof prevents wet wear entirely.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class ToolCorrosionGameTest {
    private static final int USES = 20;
    private static final String BRONZE = "tconstruct:amethyst_bronze";
    private static final GameProfile WORKER =
            new GameProfile(UUID.fromString("f1e7c400-0000-4000-8000-000000000982"), "corrosion_test");

    private ToolCorrosionGameTest() {
    }

    @GameTest(template = "empty")
    public static void ironRustsWetUnlessOiledAndBronzeResists(GameTestHelper helper) {
        helper.assertTrue(ToolCorrosion.kind("tconstruct:iron") == Corrosion.Kind.RUSTS, "iron rusts by its makeup");
        // Tinkers' own bronze, which every run has. Plain bronze's ingot is Alloyed's (#c:ingots/bronze), which this
        // dev run does not carry, and a metal with no ingot here has no makeup to read: it is checked when it is here.
        helper.assertTrue(ToolCorrosion.kind(BRONZE) == Corrosion.Kind.RESISTS, "amethyst bronze resists by its makeup");
        boolean plainBronze = BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM,
                ResourceLocation.parse("c:ingots/bronze"))).filter(tag -> tag.size() > 0).isPresent();
        if (plainBronze) {
            helper.assertTrue(ToolCorrosion.kind("tconstruct:bronze") == Corrosion.Kind.RESISTS, "bronze resists by its makeup");
        }
        helper.assertTrue(ToolCorrosion.kind("tconstruct:wood") == Corrosion.Kind.INERT, "wood is no metal");

        BlockPos dry = new BlockPos(1, 1, 1);
        BlockPos wet = new BlockPos(3, 1, 1);
        helper.setBlock(wet, Blocks.WATER);
        ServerPlayer worker = FakePlayerFactory.get(helper.getLevel(), WORKER);

        stand(helper, worker, dry);
        helper.assertTrue(wear(worker, pickaxe(helper, "tconstruct:iron")) == USES, "dry iron wears as it always did");

        stand(helper, worker, wet);
        helper.assertTrue(worker.isInWaterOrRain(), "the worker stands in water");
        int rusted = wear(worker, pickaxe(helper, "tconstruct:iron"));
        helper.assertTrue(rusted == USES * Corrosion.WET_WEAR, "wet iron wears twice as fast: " + rusted);

        ItemStack oiled = pickaxe(helper, "tconstruct:iron");
        ToolCorrosion.oil(oiled, helper.getLevel().getGameTime());
        helper.assertTrue(wear(worker, oiled) == USES, "oiled iron keeps the wet off");

        helper.assertTrue(wear(worker, pickaxe(helper, BRONZE)) == USES, "wet amethyst bronze wears as dry");
        if (plainBronze) {
            // Plain bronze also has Weatherproof. Amethyst bronze above isolates corrosion resistance.
            helper.assertTrue(wear(worker, pickaxe(helper, "tconstruct:bronze")) == 0, "Weatherproof bronze takes no wet wear");
        }
        helper.succeed();
    }

    /** Puts the worker at a spot and lets it notice the water there (fake players never tick on their own). */
    private static void stand(GameTestHelper helper, ServerPlayer worker, BlockPos at) {
        Vec3 feet = Vec3.atBottomCenterOf(helper.absolutePos(at));
        worker.moveTo(feet.x, feet.y, feet.z, 0F, 0F);
        worker.baseTick();
    }

    /** Wears the tool in the worker's hand the way mining and hitting do ({@code damageAnimated}, not the 4-arg damage). */
    private static int wear(ServerPlayer worker, ItemStack stack) {
        worker.setItemInHand(InteractionHand.MAIN_HAND, stack);
        ToolStack tool = ToolStack.from(stack);
        int before = tool.getDamage();
        for (int i = 0; i < USES; i++) {
            ToolDamageUtil.damageAnimated(tool, 1, worker, InteractionHand.MAIN_HAND);
        }
        worker.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return tool.getDamage() - before;
    }

    /** A pickaxe with this head on a wooden handle and binding, so no part but the head votes or reduces wear. */
    private static ItemStack pickaxe(GameTestHelper helper, String head) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("tconstruct", "pickaxe");
        helper.assertTrue(BuiltInRegistries.ITEM.get(id) instanceof IModifiable, "Tinkers' pickaxe");
        return ToolBuildHandler.buildItemFromMaterials((IModifiable) BuiltInRegistries.ITEM.get(id),
                new MaterialNBT(List.of(variant(head), variant("tconstruct:wood"), variant("tconstruct:wood"))));
    }

    private static MaterialVariant variant(String id) {
        return MaterialVariant.of(MaterialVariantId.parse(id));
    }
}
