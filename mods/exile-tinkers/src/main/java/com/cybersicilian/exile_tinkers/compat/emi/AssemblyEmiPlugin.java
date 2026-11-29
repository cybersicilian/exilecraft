package com.cybersicilian.exile_tinkers.compat.emi;

import static com.cybersicilian.exile_core.compat.emi.ExileEmi.*;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.assembly.Assembly;
import com.cybersicilian.exile_tinkers.assembly.ToolPlans;
import com.cybersicilian.exile_tinkers.forge.Forge;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeHolder;
import slimeknights.tconstruct.library.recipe.TinkerRecipeTypes;
import slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationRecipe;
import slimeknights.tconstruct.library.recipe.tinkerstation.building.ToolBuildingRecipe;
import slimeknights.tconstruct.library.tools.part.IToolPart;

/**
 * Hand assembly in EMI (#393): one page per tool put together by hand ({@link ToolPlans#byHand}), the parts laid on a
 * bench and struck together with a hammer. The Tinker Station's tool-building pages for those tools are taken out, so
 * the viewer shows the one way the game makes them; armor, arrows and the rest keep their station pages.
 */
@EmiEntrypoint
public final class AssemblyEmiPlugin implements EmiPlugin {
    public static final EmiRecipeCategory ASSEMBLY = category(ExileTinkers.id("assembly"),
            blockIcon(net.minecraft.world.level.block.Blocks.CRAFTING_TABLE));

    @Override
    public void register(EmiRegistry registry) {
        registry.addCategory(ASSEMBLY);
        EmiIngredient benches = blocks(Assembly.BENCHES);
        EmiIngredient hammers = EmiIngredient.of(Forge.HAMMERS);
        registry.addWorkstation(ASSEMBLY, benches);
        Set<Item> byHand = new HashSet<>();
        for (RecipeHolder<ITinkerStationRecipe> holder
                : registry.getRecipeManager().getAllRecipesFor(TinkerRecipeTypes.TINKER_STATION.get())) {
            if (holder.value() instanceof ToolBuildingRecipe recipe && ToolPlans.byHand(recipe)) {
                byHand.add(recipe.getOutput().asItem());
                registry.addRecipe(new Assemble(holder.id(), recipe, benches, hammers));
            }
        }
        registry.removeRecipes(r -> r.getCategory() != ASSEMBLY && buildsAtStation(r, byHand));
    }

    /** A station page that builds one of the hand-assembled tools from parts alone (whatever plugin added it). */
    static boolean buildsAtStation(EmiRecipe recipe, Set<Item> byHand) {
        List<EmiStack> out = recipe.getOutputs();
        if (out.size() != 1 || !byHand.contains(out.getFirst().getItemStack().getItem())) {
            return false;
        }
        List<EmiIngredient> in = recipe.getInputs();
        return !in.isEmpty() && in.stream().allMatch(i -> !i.isEmpty()
                && i.getEmiStacks().stream().allMatch(s -> s.getItemStack().getItem() instanceof IToolPart));
    }

    /** One tool: its parts in the definition's order, laid on a bench, a hammer to strike them, the tool. */
    static final class Assemble extends Page {
        private static final int SLOT = 18;

        private final List<EmiIngredient> parts;
        private final EmiIngredient benches;
        private final EmiIngredient hammers;
        private final EmiStack tool;

        Assemble(ResourceLocation recipe, ToolBuildingRecipe building, EmiIngredient benches, EmiIngredient hammers) {
            super(ASSEMBLY, ExileTinkers.id("/assembly/" + recipe.getNamespace() + "/" + recipe.getPath()), 128, 44);
            this.parts = building.getToolParts().stream().map(p -> (EmiIngredient) EmiStack.of(p.asItem())).toList();
            this.benches = benches;
            this.hammers = hammers;
            this.tool = EmiStack.of(building.getOutput());
            inputs.addAll(parts);
            catalysts.add(hammers);
            outputs.add(tool);
        }

        @Override
        protected void draw(WidgetHolder w) {
            Component lay = Component.translatable("exile_tinkers.emi.assembly.lay");
            for (int i = 0; i < parts.size(); i++) {
                w.addSlot(parts.get(i), 4 + i * SLOT, 4).appendTooltip(lay);
            }
            int x = 4 + Math.max(parts.size(), 3) * SLOT + 4;
            w.addTexture(EmiTexture.EMPTY_ARROW, x, 5);
            w.addSlot(tool, x + 28, 4).recipeContext(this);
            w.addSlot(benches, 4, 24).catalyst(true).appendTooltip(Component.translatable("exile_tinkers.emi.assembly.bench"));
            w.addSlot(hammers, 4 + SLOT, 24).catalyst(true)
                    .appendTooltip(Component.translatable("exile_tinkers.emi.assembly.strike"));
        }
    }
}
