package com.cybersicilian.exile_tinkers.assembly;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_core.compat.GoggleSight;
import com.cybersicilian.exile_tinkers.modifier.GoggleLens;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.item.armortrim.TrimMaterial;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.recipe.TinkerRecipeTypes;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tools.TinkerModifiers;
import slimeknights.tconstruct.tools.modules.cosmetic.TrimModule;
import slimeknights.tconstruct.tools.recipe.ArmorTrimRecipe;

/**
 * Trims inlaid by hand ({@link TrimPlans}): Tinkers armor, a trim template and a trim material laid on a bench make
 * one plan; its finish carries the trim, and a fit short of Superior leaves an inlay look in the trim's own metal. The
 * Tinker Station no longer trims. Striking itself is {@link AssemblyGameTest}'s; here the plan is finished directly
 * with each fit.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class TrimGameTest {
    private TrimGameTest() {
    }

    @GameTest(template = "empty")
    public static void superiorFitInlaysClean(GameTestHelper helper) {
        ItemStack out = trim(helper, "tconstruct:plate_chestplate", "coast", "minecraft:iron_ingot", ForgeQuality.SUPERIOR);
        if (out == null || !trimmed(helper, out, "minecraft:coast", "minecraft:iron")) {
            return;
        }
        ToolStack tool = ToolStack.from(out);
        if (tool.getModifierLevel(TrimPlans.INLAY_LOOSE) != 0 || tool.getModifierLevel(TrimPlans.INLAY_ASKEW) != 0) {
            helper.fail("a Superior inlay should show no gaps, got " + tool.getModifiers());
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void plainFitLeavesALooseInlay(GameTestHelper helper) {
        ItemStack out = trim(helper, "tconstruct:plate_helmet", "eye", "minecraft:gold_ingot", ForgeQuality.PLAIN);
        if (out != null && trimmed(helper, out, "minecraft:eye", "minecraft:gold")
                && inlaid(helper, out, TrimPlans.INLAY_LOOSE, "exile_tinkers:inlay_loose/eye", "minecraft:gold")) {
            helper.succeed();
        }
    }

    @GameTest(template = "empty")
    public static void roughFitLeavesAnAskewInlayInTheTrimsMetal(GameTestHelper helper) {
        ItemStack out = trim(helper, "tconstruct:travelers_boots", "sentry", "tconstruct:steel_ingot", ForgeQuality.ROUGH);
        if (out != null && trimmed(helper, out, "minecraft:sentry", "tconstruct:steel")
                && inlaid(helper, out, TrimPlans.INLAY_ASKEW, "exile_tinkers:inlay_askew/sentry", "tconstruct:steel")) {
            helper.succeed();
        }
    }

    @GameTest(template = "empty")
    public static void armorStartsTheBenchAndTheRestGoesBesideIt(GameTestHelper helper) {
        ItemStack armor = armor(helper, "tconstruct:slime_boots");
        ItemStack template = new ItemStack(item("minecraft:wild_armor_trim_smithing_template"));
        ItemStack ingot = new ItemStack(item("minecraft:copper_ingot"));
        if (!ToolPlans.canStart(armor) || ToolPlans.canStart(template) || ToolPlans.canStart(ingot)
                || ToolPlans.canLay(ingot, List.of()) || !ToolPlans.canLay(template, List.of(armor))
                || !ToolPlans.canLay(ingot, List.of(armor, template))) {
            helper.fail("armor starts a trim; the template and ingot only go beside armor");
            return;
        }
        ItemStack retired = new ItemStack(item("creategoggles:goggle_armor_trim_smithing_template"));
        if (!retired.isEmpty() && com.cybersicilian.exile_core.progress.CutItems.cut(retired)) {
            helper.assertFalse(TrimPlans.INSTANCE.lays(retired, List.of(armor)), "bench accepts a retired template");
        }
        boolean stationTrims = helper.getLevel().getRecipeManager()
                .getAllRecipesFor(TinkerRecipeTypes.TINKER_STATION.get()).stream()
                .map(RecipeHolder::value).anyMatch(r -> r instanceof ArmorTrimRecipe);
        if (stationTrims) {
            helper.fail("the Tinker Station still has its armor trim recipe; trims are inlaid by hand");
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void gogglesLeaveTheGoldInlayWorking(GameTestHelper helper) {
        if (!ModList.get().isLoaded("distractingtrims")) {
            helper.succeed();
            return;
        }
        TagKey<TrimMaterial> distraction = TagKey.create(Registries.TRIM_MATERIAL,
                ResourceLocation.parse("distractingtrims:distracts_piglins"));
        ItemStack iron = trim(helper, "tconstruct:plate_helmet", "eye", "minecraft:iron_ingot", ForgeQuality.PLAIN);
        ItemStack gold = trim(helper, "tconstruct:plate_helmet", "eye", "minecraft:gold_ingot", ForgeQuality.PLAIN);
        if (iron == null || gold == null) return;
        var level = helper.getLevel();
        helper.assertFalse(TrimPlans.hasMaterial(iron, level.registryAccess(), distraction), "iron counts as gold");
        ToolStack tool = ToolStack.from(gold);
        tool.addModifier(GoggleLens.GOGGLES, 1);
        ItemStack helmet = tool.createStack();
        helper.assertFalse(helmet.has(DataComponents.TRIM), "duplicate vanilla trim");
        helper.assertTrue(TrimPlans.hasMaterial(helmet, level.registryAccess(), distraction), "lost gold inlay");
        var wearer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "inlay_test"));
        wearer.setItemSlot(EquipmentSlot.HEAD, helmet);
        helper.assertTrue(GoggleSight.sees(wearer), "fitted goggles lost machine sight");
        helper.assertTrue(PiglinAi.isWearingGold(wearer), "piglins missed the worn inlay");
        wearer.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        helper.assertFalse(PiglinAi.isWearingGold(wearer), "removed inlay still counts");
        helper.assertFalse(GoggleSight.sees(wearer), "removed goggles still count");
        helper.succeed();
    }

    /** Lays armor, a template for this pattern and the material (out of order), and finishes the one plan with a fit. */
    private static ItemStack trim(GameTestHelper helper, String armorId, String pattern, String materialItem,
            ForgeQuality fit) {
        List<ItemStack> laid = List.of(new ItemStack(item(materialItem)), armor(helper, armorId),
                new ItemStack(item("minecraft:" + pattern + "_armor_trim_smithing_template")));
        List<Plan> plans = TrimPlans.INSTANCE.plans(helper.getLevel(), laid);
        if (plans.size() != 1) {
            helper.fail(armorId + " with " + pattern + " and " + materialItem + " made " + plans.size() + " plans");
            return null;
        }
        return plans.getFirst().finish(fit);
    }

    private static boolean trimmed(GameTestHelper helper, ItemStack out, String pattern, String material) {
        ToolStack tool = ToolStack.from(out);
        ModifierId trim = TinkerModifiers.trim.getId();
        ModDataNBT data = tool.getPersistentData();
        String gotPattern = data.getString(TrimModule.patternKey(trim));
        String gotMaterial = data.getString(TrimModule.materialKey(trim));
        if (tool.getModifierLevel(trim) != 1 || !pattern.equals(gotPattern) || !material.equals(gotMaterial)) {
            helper.fail("expected " + pattern + " in " + material + ", got " + gotPattern + " in " + gotMaterial);
            return false;
        }
        return true;
    }

    private static boolean inlaid(GameTestHelper helper, ItemStack out, ModifierId inlay, String wornPattern,
            String material) {
        ToolStack tool = ToolStack.from(out);
        ModDataNBT data = tool.getPersistentData();
        String gotPattern = data.getString(TrimModule.patternKey(inlay));
        String gotMaterial = data.getString(TrimModule.materialKey(inlay));
        if (tool.getModifierLevel(inlay) != 1 || !wornPattern.equals(gotPattern) || !material.equals(gotMaterial)) {
            helper.fail("expected " + inlay + " drawn as " + wornPattern + " in " + material + ", got level "
                    + tool.getModifierLevel(inlay) + ", " + gotPattern + " in " + gotMaterial);
            return false;
        }
        return true;
    }

    private static ItemStack armor(GameTestHelper helper, String id) {
        return ToolBuildHandler.buildItemRandomMaterials((IModifiable) item(id), helper.getLevel().random);
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }
}
