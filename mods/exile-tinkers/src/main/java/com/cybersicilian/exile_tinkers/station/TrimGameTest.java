package com.cybersicilian.exile_tinkers.station;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.recipe.RecipeResult;
import slimeknights.tconstruct.library.recipe.TinkerRecipeTypes;
import slimeknights.tconstruct.library.recipe.material.MaterialRecipe;
import slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationContainer;
import slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationRecipe;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.LazyToolStack;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tools.TinkerModifiers;
import slimeknights.tconstruct.tools.modules.cosmetic.TrimModule;
import slimeknights.tconstruct.tools.recipe.ArmorTrimRecipe;

/**
 * Armor trims on Tinkers armor: a vanilla trim template and a trim material laid on the Tinker Station with a piece of
 * Tinkers armor give it the trim modifier with that pattern and material. Neo Tinkers' does this itself
 * ({@link ArmorTrimRecipe}); the test guards it against the pack's recipe cuts and our station changes. Trims go on at
 * the Tinker Station, not the smithing table: Tinkers armor is not in {@code #minecraft:trimmable_armor}.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class TrimGameTest {
    private TrimGameTest() {
    }

    @GameTest(template = "empty")
    public static void plateChestplateTakesAVanillaTrim(GameTestHelper helper) {
        check(helper, "tconstruct:plate_chestplate", "minecraft:coast_armor_trim_smithing_template",
                "minecraft:iron_ingot", "minecraft:coast", "minecraft:iron");
    }

    @GameTest(template = "empty")
    public static void travelersBootsTakeATinkersMetalTrim(GameTestHelper helper) {
        check(helper, "tconstruct:travelers_boots", "minecraft:sentry_armor_trim_smithing_template",
                "tconstruct:steel_ingot", "minecraft:sentry", "tconstruct:steel");
    }

    private static void check(GameTestHelper helper, String armorId, String templateId, String materialItemId,
            String pattern, String material) {
        ServerLevel level = helper.getLevel();
        ItemStack armor = ToolBuildHandler.buildItemRandomMaterials((IModifiable) item(armorId), level.random);
        Station station = new Station(armor, List.of(new ItemStack(item(templateId)), new ItemStack(item(materialItemId))));
        Optional<ArmorTrimRecipe> recipe = level.getRecipeManager()
                .getAllRecipesFor(TinkerRecipeTypes.TINKER_STATION.get()).stream()
                .map(RecipeHolder::value)
                .filter(r -> r instanceof ArmorTrimRecipe && r.matches(station, level))
                .map(ArmorTrimRecipe.class::cast)
                .findFirst();
        if (recipe.isEmpty()) {
            helper.fail("no armor trim recipe on the Tinker Station takes " + armorId + " with " + templateId);
            return;
        }
        RecipeResult<LazyToolStack> result = recipe.get().getValidatedResult(station, level.registryAccess());
        if (!result.isSuccess()) {
            helper.fail("trimming " + armorId + " failed: "
                    + (result.hasError() ? result.getMessage().getString() : "the recipe passed"));
            return;
        }
        ToolStack trimmed = ToolStack.from(result.getResult().getStack());
        ModifierId trim = TinkerModifiers.trim.getId();
        String gotPattern = trimmed.getPersistentData().getString(TrimModule.patternKey(trim));
        String gotMaterial = trimmed.getPersistentData().getString(TrimModule.materialKey(trim));
        if (trimmed.getModifierLevel(trim) != 1 || !pattern.equals(gotPattern) || !material.equals(gotMaterial)) {
            helper.fail("expected " + armorId + " trimmed " + pattern + " in " + material + ", got level "
                    + trimmed.getModifierLevel(trim) + ", " + gotPattern + " in " + gotMaterial);
            return;
        }
        helper.succeed();
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    /** A Tinker Station's slots as the recipe sees them: the armor in the middle, the rest as inputs. */
    private record Station(ItemStack armor, List<ItemStack> inputs) implements ITinkerStationContainer {
        @Override
        public ItemStack getTinkerableStack() {
            return armor;
        }

        @Override
        public ItemStack getInput(int index) {
            return index < inputs.size() ? inputs.get(index) : ItemStack.EMPTY;
        }

        @Override
        public int getInputCount() {
            return inputs.size();
        }

        @Override
        public MaterialRecipe getInputMaterial(int index) {
            return null;
        }
    }
}
