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
    private static final Map<String, String> REAGENTS = Map.ofEntries(
            Map.entry("bone_ash", "chemlib:hydroxylapatite"), Map.entry("quicklime", "chemlib:calcium_oxide_dust"),
            Map.entry("mercury", "chemlib:mercury"), Map.entry("magnetite_dust", "chemlib:iron_oxide_dust"),
            Map.entry("sulfur", "chemlib:sulfur_dust"), Map.entry("potash", "chemlib:potassium_carbonate_dust"),
            Map.entry("green_vitriol", "chemlib:iron_ii_sulfate_dust"), Map.entry("litharge", "chemlib:lead_oxide_dust"),
            Map.entry("phosphorus", "chemlib:phosphorus_dust"), Map.entry("verdigris", "chemlib:copper_carbonate_dust"),
            // an element named in alchemy has its chemistry (Ian, 1 Dec 2026): iodine from kelp ash, arsenic from pyrite
            Map.entry("iodine", "chemlib:iodine_dust"), Map.entry("arsenic", "chemlib:arsenic_dust"));

    /**
     * Element salt -> the property its path heads toward across the plan (fully ground, net). Bone ash, quicklime,
     * magnetite and mercury are reagents now and walk only vertically (#1219, {@link AlchemyDepthGameTest}).
     */
    private static final Map<String, AlchemyProperty> HEADINGS = Map.of(
            "green_vitriol", AlchemyProperty.RESTORATIVE,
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

    /** #1219: each element salt also rises or sinks by density, so it moves the brew up or down as it steers. */
    @GameTest(template = "empty")
    public static void elementSaltsAlsoRiseOrSink(GameTestHelper h) {
        Map<String, Integer> sign = Map.of("charcoal", 1, "phosphorus", 1, "potash", 1, "sulfur", 1,
                "green_vitriol", -1, "verdigris", -1, "litharge", -1, "iodine", -1, "arsenic", -1);
        sign.forEach((id, s) -> {
            AlchemyIngredient ing = AlchemyTables.ingredient(id);
            h.assertTrue(ing != null && Math.signum(ing.rise()) == s, id + " should " + (s > 0 ? "rise" : "sink") + ", ends at "
                    + (ing == null ? null : ing.end()));
        });
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void elementSaltsHeadTowardTheirProperty(GameTestHelper h) {
        HEADINGS.forEach((id, prop) -> {
            AlchemyIngredient ing = AlchemyTables.ingredient(id);
            h.assertTrue(ing != null, "the roster has " + id);
            Vec2 end = ing.end().flat(), dir = prop.heading();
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
