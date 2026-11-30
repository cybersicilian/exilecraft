package com.cybersicilian.exile_tinkers.assembly;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.List;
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
        boolean stationTrims = helper.getLevel().getRecipeManager()
                .getAllRecipesFor(TinkerRecipeTypes.TINKER_STATION.get()).stream()
                .map(RecipeHolder::value).anyMatch(r -> r instanceof ArmorTrimRecipe);
        if (stationTrims) {
            helper.fail("the Tinker Station still has its armor trim recipe; trims are inlaid by hand");
            return;
        }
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
