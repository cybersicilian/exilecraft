package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.alchemy.AlchemyFinish;
import com.cybersicilian.exile.rules.alchemy.AlchemyIngredient;
import com.cybersicilian.exile.rules.alchemy.AlchemyProperty;
import com.cybersicilian.exile.rules.alchemy.Vec2;
import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #1127: the cauldron's chemical reagents are the Chemist's lab's ChemLib products, and each element's salt heads toward
 * its property (docs/progression/chemistry-early.md section 4). The data checks need no ChemLib; with {@code -PwithChemLib}
 * the lab's own items also count as their ingredient and quicksilver adds the Quick finish.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ChemistryReagentsGameTest {
    private ChemistryReagentsGameTest() {}

    /** Reagent ingredient -> the lab product that counts as it. */
    private static final Map<String, String> REAGENTS = Map.of(
            "bone_ash", "chemlib:hydroxylapatite", "quicklime", "chemlib:calcium_oxide_dust", "mercury", "chemlib:mercury",
            "magnetite_dust", "chemlib:iron_oxide_dust", "sulfur", "chemlib:sulfur_dust",
            "potash", "chemlib:potassium_carbonate_dust", "green_vitriol", "chemlib:iron_ii_sulfate_dust",
            "litharge", "chemlib:lead_oxide_dust", "phosphorus", "chemlib:phosphorus_dust",
            "verdigris", "chemlib:copper_carbonate_dust");

    /** Element salt -> the property its path heads toward (fully ground, net). */
    private static final Map<String, AlchemyProperty> HEADINGS = Map.of(
            "bone_ash", AlchemyProperty.RESTORATIVE, "green_vitriol", AlchemyProperty.RESTORATIVE,
            "potash", AlchemyProperty.STIMULANT, "litharge", AlchemyProperty.TOXIC,
            "sulfur", AlchemyProperty.VOLATILE, "charcoal", AlchemyProperty.VOLATILE);

    @GameTest(template = "empty")
    public static void reagentsAreTheLabsProducts(GameTestHelper h) {
        REAGENTS.forEach((id, item) -> {
            AlchemyTables.Ingredient ing = AlchemyTables.ingredientEntry(id);
            h.assertTrue(ing != null, "the roster has " + id);
            h.assertTrue(ing.items().equals(List.of(item)), id + " is " + item + " alone, got " + ing.items());
        });
        h.assertTrue(AlchemyTables.finishes().get(AlchemyFinish.QUICK).equals(List.of("chemlib:mercury")),
                "the Quick finish is quicksilver, got " + AlchemyTables.finishes().get(AlchemyFinish.QUICK));
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void elementSaltsHeadTowardTheirProperty(GameTestHelper h) {
        HEADINGS.forEach((id, prop) -> {
            AlchemyIngredient ing = AlchemyTables.ingredient(id);
            h.assertTrue(ing != null, "the roster has " + id);
            Vec2 end = ing.end(), dir = prop.heading();
            double along = end.x() * dir.x() + end.y() * dir.y(), across = Math.abs(end.x() * dir.y() - end.y() * dir.x());
            h.assertTrue(along > 0 && along > across, id + " should end mostly " + prop.id() + ", ends at " + end);
        });
        h.succeed();
    }

    /** With ChemLib loaded, the lab's items count as their ingredient, and quicksilver adds the Quick finish. */
    @GameTest(template = "empty")
    public static void theLabsItemsGoInTheCauldron(GameTestHelper h) {
        if (!ModList.get().isLoaded("chemlib")) { h.succeed(); return; }
        REAGENTS.forEach((id, item) -> {
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(item)));
            AlchemyTables.Ingredient ing = AlchemyTables.ingredientFor(stack);
            h.assertTrue(ing != null && ing.rules().id().equals(id), item + " counts as " + id + ", got " + (ing == null ? null : ing.rules().id()));
        });
        ItemStack hg = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("chemlib:mercury")));
        h.assertTrue(AlchemyTables.finishFor(hg) == AlchemyFinish.QUICK, "quicksilver adds the Quick finish");
        h.succeed();
    }
}
