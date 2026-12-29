package com.cybersicilian.exile_core.compat.mysticalagriculture;

import com.blakebr0.mysticalagriculture.api.MysticalAgricultureAPI;
import com.blakebr0.mysticalagriculture.api.crafting.IInfusionRecipe;
import com.blakebr0.mysticalagriculture.api.crop.Crop;
import com.cybersicilian.exile_core.ExileCore;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The pack's own resource crops reach Mystical Agriculture: each table crop whose mod is loaded is registered on its
 * grade with MA's seeds, grist and crop, and has a seed infusion; a crop whose mod is absent registers nothing. Run in
 * dev with {@code -PwithMysticalAgriculture}. Registered only by {@code ExileCompat} when MA is loaded: no
 * {@code @GameTestHolder}, since this class can't load without MA (as Weather2GameTest, #508).
 */
@PrefixGameTestTemplate(false)
public final class MysticalCropsGameTest {
    private MysticalCropsGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void bossSeedsUseLiveTrophies(GameTestHelper helper) {
        if (ModList.get().isLoaded("mysticalagradditions")) {
            checkBoss(helper, "nether_star", "minecraft:nether_star");
            if (ModList.get().isLoaded("botania")) checkBoss(helper, "gaia_spirit", "botania:gaia_spirit");
            if (ModList.get().isLoaded("tconstruct")) checkBoss(helper, "dragon_egg", "tconstruct:dragon_scale");
        }
        helper.succeed();
    }

    private static void checkBoss(GameTestHelper helper, String name, String material) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("mysticalagradditions", name);
        Crop crop = MysticalAgricultureAPI.getCropRegistry().getCropById(id);
        Item sample = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(material)).orElseThrow();
        helper.assertTrue(crop != null && crop.isEnabled() && crop.getTier().getValue() == 6, name + " needs Insanium");
        helper.assertTrue(crop.getCraftingMaterial().test(sample.getDefaultInstance()), name + " needs " + material);
        ResourceLocation crux = id.withSuffix("_crux");
        helper.assertTrue(BuiltInRegistries.BLOCK.getOptional(crux).orElseThrow() == crop.getCruxBlock(),
                name + " needs its own crux");
        var level = helper.getLevel();
        var recipes = level.getRecipeManager().getRecipes().stream().map(RecipeHolder::value)
                .filter(r -> r instanceof IInfusionRecipe && r.getResultItem(level.registryAccess()).is(crop.getSeedsItem()))
                .toList();
        helper.assertTrue(recipes.size() == 1, name + " must have exactly one seed infusion");
        var ingredients = recipes.getFirst().getIngredients();
        helper.assertTrue(ingredients.stream().filter(i -> i.test(sample.getDefaultInstance())).count() == 4,
                name + " needs four samples");
        Item grist = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("mysticalagradditions:insanium_essence")).orElseThrow();
        helper.assertTrue(ingredients.stream().filter(i -> i.test(grist.getDefaultInstance())).count() == 4,
                name + " needs four Insanium grist");
    }

    private static Item item(String path) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath(MysticalAgricultureAPI.MOD_ID, path)).orElse(null);
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void everyLoadedTableCropIsRegisteredOnItsGrade(GameTestHelper helper) {
        int seen = 0;
        for (MysticalCrops.Spec spec : MysticalCrops.load()) {
            Crop crop = MysticalAgricultureAPI.getCropRegistry().getCropById(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, spec.name()));
            boolean loaded = ModList.get().isLoaded(spec.requires());
            helper.assertTrue(loaded == (crop != null), spec.name() + ": registered only when " + spec.requires() + " is loaded");
            for (String part : new String[] {"_seeds", "_essence"}) {
                helper.assertTrue(loaded == (item(spec.name() + part) != null), spec.name() + part + " exists only when its mod does");
            }
            if (crop == null) continue;
            seen++;
            int grade = crop.getTier().getValue();
            boolean insanium = spec.tier() == 6;
            boolean agradditions = ModList.get().isLoaded("mysticalagradditions");
            helper.assertTrue(insanium ? (agradditions ? grade == 6 : !crop.isEnabled()) : grade == spec.tier(),
                    spec.name() + ": grade " + spec.tier() + ", got " + grade + (crop.isEnabled() ? "" : " (off)"));
        }
        helper.assertTrue(seen >= 2, "salt and echo shard need no other mod, got " + seen);
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void eachEnabledCropHasASeedInfusion(GameTestHelper helper) {
        Set<Item> infused = new HashSet<>();
        for (RecipeHolder<?> holder : helper.getLevel().getRecipeManager().getRecipes()) {
            Recipe<?> recipe = holder.value();
            if (recipe instanceof IInfusionRecipe) infused.add(recipe.getResultItem(helper.getLevel().registryAccess()).getItem());
        }
        for (MysticalCrops.Spec spec : MysticalCrops.load()) {
            Crop crop = MysticalAgricultureAPI.getCropRegistry().getCropById(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, spec.name()));
            if (crop == null || !crop.isEnabled() || crop.getCraftingMaterial().isEmpty()) continue;
            helper.assertTrue(infused.contains(crop.getSeedsItem()), spec.name() + " seeds have no infusion recipe");
        }
        helper.succeed();
    }
}
