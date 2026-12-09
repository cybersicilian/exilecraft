package com.cybersicilian.exile_core.recipes.page;

import static com.cybersicilian.exile_core.recipes.page.Paper.*;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile.rules.units.LaserPower;
import com.cybersicilian.exile_core.power.beam.BeamRecipe;
import com.cybersicilian.exile_core.power.beam.BeamRecipes;
import com.cybersicilian.exile_core.recipes.PageKind;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.Things;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * Beam Work (#1345): a page for every {@code exile_core:beam} recipe, made by the Enderic Laser. Blasting by beam has
 * no pages of its own: it runs the smelting recipes the Ledger already shows.
 */
final class BeamPages {
    private BeamPages() {}

    private static final int TEXT = 132;
    private static final Things LASER = Things.item(ResourceLocation.fromNamespaceAndPath("oritech", "laser_arm_block"), Items.REDSTONE_TORCH);
    static final PageKind BEAM = PageKind.of(Paper.id("beam"), LASER);

    static void write(RecipeBook.Writer registry) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        registry.maker(BEAM, LASER);
        for (RecipeHolder<BeamRecipe> h : mc.level.getRecipeManager().getAllRecipesFor(BeamRecipes.TYPE.get())) {
            registry.page(new Work(h));
        }
    }

    /** One item in, its result out, what the beam does to it and what that costs. */
    private static final class Work extends Page {
        private final Things input, output;
        private final Component verbLine, costLine;

        Work(RecipeHolder<BeamRecipe> h) {
            super(BEAM, Paper.id("/beam/" + h.id().getNamespace() + "/" + h.id().getPath()), 140, 0);
            BeamRecipe r = h.value();
            this.input = Things.of(r.ingredient());
            this.output = Things.of(r.result());
            inputs.add(input);
            outputs.add(output);
            catalysts.add(LASER);
            this.verbLine = tr("beam." + r.verb().getSerializedName());
            this.costLine = tr("beam.cost", EnergyUnits.joules(LaserPower.BEAM_WORK_FE));
            this.height = 26 + textHeight(verbLine, TEXT) + textHeight(costLine, TEXT) + 3;
        }

        @Override
        protected void draw(PageSheet w) {
            w.addSlot(input, 4, 4);
            w.addFillingArrow(26, 5, (int) LaserPower.beamWorkTicks(LaserPower.STOCK_LASER_FE_PER_TICK) * 50);
            w.addSlot(output, 54, 4);
            w.addSlot(LASER, 96, 4).catalyst(true);
            int y = inkWrapped(w, verbLine, 4, 26, TEXT, INK);
            inkWrapped(w, costLine, 4, y, TEXT, FADED);
        }
    }
}
