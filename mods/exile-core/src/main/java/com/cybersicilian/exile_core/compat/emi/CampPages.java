package com.cybersicilian.exile_core.compat.emi;

import static com.cybersicilian.exile_core.compat.emi.ExileEmi.*;

import com.cybersicilian.exile.rules.Stockpiles;
import com.cybersicilian.exile_core.fire.FuelTable;
import com.cybersicilian.exile_core.food.campfire.CampfireRegistry;
import com.cybersicilian.exile_core.storage.StockpileRegistry;
import com.cybersicilian.exile_core.storage.StockpileSizeTable;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/** The camp: lighting a fire with the bow drill, the salt pan, and roping a stockpile. */
final class CampPages {
    private CampPages() {}

    /** Text width on a 140-wide page. */
    private static final int TEXT = 132;

    /** Campfires are placed cold; the bow drill lights them (chance with Cooking, worse in damp air, never in rain). */
    static final class Lighting extends Page {
        private final EmiStack drill, cold, lit;

        Lighting(EmiRecipeCategory category, EmiStack campfire, String name) {
            super(category, id("/fire_lighting/" + name), 140, 52);
            this.drill = EmiStack.of(CampfireRegistry.BOW_DRILL.get());
            this.cold = campfire.copy();
            this.lit = campfire.copy();
            inputs.add(cold);
            catalysts.add(drill);
            outputs.add(lit);
            this.height = 26 + textHeight(tr("lighting.how"), TEXT) + 2;
        }

        @Override
        public boolean supportsRecipeTree() { return false; }

        @Override
        protected void draw(WidgetHolder w) {
            w.addSlot(cold, 4, 4).appendTooltip(tr("lighting.cold"));
            w.addTexture(EmiTexture.PLUS, 25, 8);
            w.addSlot(drill, 38, 4).catalyst(true).appendTooltip(tr("lighting.draw"));
            w.addTexture(EmiTexture.EMPTY_ARROW, 60, 5);
            w.addAnimatedTexture(EmiTexture.FULL_FLAME, 88, 6, 2500, false, true, true);
            w.addSlot(lit, 104, 4).recipeContext(this).appendTooltip(tr("lighting.lit", time(FuelTable.campfireLightEnergy() * FuelTable.campfireTicksPerUnit())));
            inkWrapped(w, tr("lighting.how"), 4, 26, TEXT, FADED);
        }
    }

    /** The salt pan: water in (a bucket, or a source block beside it), sun and wind or a fire beneath, salt out. */
    static final class SaltPan extends Page {
        private final EmiStack pan, water, salt;

        SaltPan(EmiRecipeCategory category) {
            super(category, id("/salt_pan/seawater"), 140, 62);
            this.pan = EmiStack.of(CampfireRegistry.SALT_PAN_ITEM.get());
            this.water = EmiStack.of(Items.WATER_BUCKET);
            this.salt = stack(ResourceLocation.fromNamespaceAndPath("chemlib", "sodium_chloride_dust"),
                    BuiltInRegistries.ITEM.get(id("sea_salt")));
            inputs.add(water);
            catalysts.add(pan);
            outputs.add(salt);
            this.height = 26 + textHeight(tr("salt_pan.how"), TEXT) + 2;
        }

        @Override
        protected void draw(WidgetHolder w) {
            w.addSlot(water, 4, 4).appendTooltip(tr("salt_pan.water"));
            w.addSlot(pan, 24, 4).catalyst(true);
            w.addDrawable(46, 5, 16, 16, (g, mx, my, d) -> drawBlock(g, Blocks.CAMPFIRE, 0, 0, 16, 16));
            w.addTooltipText(List.of(tr("salt_pan.fire")), 46, 5, 16, 16);
            w.addFillingArrow(66, 5, 8000);
            w.addSlot(salt, 96, 4).recipeContext(this);
            inkWrapped(w, tr("salt_pan.how"), 4, 26, TEXT, FADED);
        }
    }

    /** A stockpile: four stick posts at the corners of a rectangle, roped round with cordage. */
    static final class Stockpile extends Page {
        private final EmiStack sticks;
        private final EmiIngredient cordage;

        Stockpile(EmiRecipeCategory category) {
            super(category, id("/stockpile/roped"), 140, 92);
            this.sticks = EmiStack.of(Items.STICK, 4);
            this.cordage = EmiIngredient.of(StockpileRegistry.CORDAGE);
            inputs.add(sticks);
            inputs.add(cordage);
            int sizes = textHeight(tr("stockpile.sizes"), TEXT);
            for (Stockpiles.Size s : StockpileSizeTable.INSTANCE.sizes()) sizes += textHeight(size(s), TEXT - 6);
            this.height = 48 + sizes + 4 + textHeight(how(), TEXT) + 2;
        }

        private static Component size(Stockpiles.Size s) {
            return tr("stockpile.size", s.minLevel(), s.maxSide(), s.maxHeight());
        }

        private static Component how() { return tr("stockpile.how", StockpileSizeTable.INSTANCE.perCell()); }

        @Override
        public boolean supportsRecipeTree() { return false; }

        @Override
        protected void draw(WidgetHolder w) {
            w.addSlot(sticks, 4, 4).appendTooltip(tr("stockpile.posts"));
            w.addSlot(cordage, 4, 24).appendTooltip(tr("stockpile.rope", StockpileSizeTable.INSTANCE.ropeBlocksPerCordage()));
            // a plan of the roped ground: four posts, rope between them, the pile cells inside
            w.addDrawable(28, 4, 40, 40, (g, mx, my, d) -> {
                g.fill(2, 2, 38, 38, 0xFFB79A6A);
                for (int i = 0; i < 4; i++) for (int k = 0; k < 4; k++) g.fill(8 + i * 7, 8 + k * 7, 13 + i * 7, 13 + k * 7, 0x40000000);
                int rope = 0xFF8A6A3A;
                g.fill(3, 3, 37, 4, rope);
                g.fill(3, 36, 37, 37, rope);
                g.fill(3, 3, 4, 37, rope);
                g.fill(36, 3, 37, 37, rope);
                for (int[] p : new int[][] {{1, 1}, {34, 1}, {1, 34}, {34, 34}}) g.fill(p[0], p[1], p[0] + 5, p[1] + 5, 0xFF5A3A1A);
            });
            w.addTooltipText(List.of(tr("stockpile.plan")), 28, 4, 40, 40);
            // the largest pile at each Construction level, under the plan
            int y = 48;
            y = inkWrapped(w, tr("stockpile.sizes"), 4, y, TEXT, INK);
            for (Stockpiles.Size s : StockpileSizeTable.INSTANCE.sizes()) {
                y = inkWrapped(w, size(s), 10, y, TEXT - 6, s.minLevel() == 0 ? INK : FADED);
            }
            inkWrapped(w, how(), 4, y + 4, TEXT, FADED);
        }
    }
}
