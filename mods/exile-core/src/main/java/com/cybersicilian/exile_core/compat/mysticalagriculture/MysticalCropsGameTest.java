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
