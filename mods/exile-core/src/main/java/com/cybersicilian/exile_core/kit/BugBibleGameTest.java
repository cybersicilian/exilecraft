package com.cybersicilian.exile_core.kit;

import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Bug Collector's Bible recipe (tools/guides/gen_bug_bible.py) loads, and a book and a flower craft the whole book. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BugBibleGameTest {
    private static final ResourceLocation RECIPE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "bug_collectors_bible");
    private static final int MIN_PAGES = 30;

    private BugBibleGameTest() {}

    @GameTest(template = "empty")
    public static void bookAndFlowerMakeTheBible(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RecipeHolder<?> holder = level.getRecipeManager().byKey(RECIPE).orElse(null);
        if (holder == null || !(holder.value() instanceof CraftingRecipe recipe)) {
            helper.fail("No crafting recipe " + RECIPE + " (did its result fail to decode?)");
            return;
        }
        CraftingInput input = CraftingInput.of(2, 1, List.of(new ItemStack(Items.BOOK), new ItemStack(Items.POPPY)));
        if (!recipe.matches(input, level)) {
            helper.fail("A book and a poppy do not match " + RECIPE);
            return;
        }
        ItemStack result = recipe.assemble(input, level.registryAccess());
        WrittenBookContent book = result.get(DataComponents.WRITTEN_BOOK_CONTENT);
        if (!result.is(Items.WRITTEN_BOOK) || book == null || !book.title().raw().equals("Bug Collector's Bible")) {
            helper.fail("Expected the Bug Collector's Bible, got " + result);
            return;
        }
        if (book.pages().size() < MIN_PAGES) {
            helper.fail("The Bible has " + book.pages().size() + " pages; expected at least " + MIN_PAGES);
            return;
        }
        helper.succeed();
    }
}
