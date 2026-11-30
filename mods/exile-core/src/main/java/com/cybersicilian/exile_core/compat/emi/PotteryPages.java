package com.cybersicilian.exile_core.compat.emi;

import static com.cybersicilian.exile_core.compat.emi.ExileEmi.*;

import com.cybersicilian.exile.rules.pottery.ClayForm;
import com.cybersicilian.exile.rules.pottery.ClayPattern;
import com.cybersicilian.exile_core.fire.FuelTable;
import com.cybersicilian.exile_core.pottery.CharcoalPitBlockEntity;
import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import com.cybersicilian.exile_core.pottery.PotteryTables;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;

/**
 * Act 0's fire and clay (By hand tab): forming clay on the ground, the pit kiln, fuel as heat, the charcoal pit, the
 * crucible and the one-use moulds. None of these has a menu in the world, so each page draws the worksite itself.
 */
final class PotteryPages {
    private PotteryPages() {}

    /** Text width on a 140-wide page, and on the 150-wide metal pages (their lines carry two numbers and units). */
    private static final int TEXT = 132, METAL_WIDTH = 150, METAL_TEXT = METAL_WIDTH - 8;

    /** Clay forming: every layer of the form, bottom first, drawn in clay; balls of clay in, the piece out. */
    static final class Forming extends Page {
        private static final int CELL = 3, GRID = 8 * CELL, GAP = 4, PER_ROW = 4;
        private final PotteryTables.Form form;
        private final EmiIngredient clay;
        private final EmiStack output;
        private final int rows;

        Forming(EmiRecipeCategory category, PotteryTables.Form form) {
            super(category, form.id().withPrefix("/clay_forming/"), 140, 0);
            this.form = form;
            int balls = form.pattern().balls(ClayForm.VOXELS_PER_BALL);
            this.clay = EmiIngredient.of(PotteryRegistry.CLAY, balls);
            this.output = EmiStack.of(BuiltInRegistries.ITEM.get(form.result()), form.count());
            this.rows = Math.max(1, (form.pattern().height() + PER_ROW - 1) / PER_ROW);
            this.height = Math.max(72, 18 + rows * (GRID + GAP + 8));   // the output sits at y 50
            inputs.add(clay);
            outputs.add(output);
        }

        @Override
        protected void draw(WidgetHolder w) {
            ClayPattern p = form.pattern();
            int h = p.height();
            for (int y = 0; y < h; y++) {
                int col = y % PER_ROW, row = y / PER_ROW;
                int gx = 4 + col * (GRID + GAP), gy = 12 + row * (GRID + GAP + 8);
                final int layer = y;
                w.addDrawable(gx, gy, GRID, GRID, (g, mx, my, d) -> {
                    g.fill(0, 0, GRID, GRID, PAPER_SHADE);
                    for (int z = 0; z < 8; z++) for (int x = 0; x < 8; x++) {
                        if (p.get(x, layer, z)) drawBlock(g, Blocks.CLAY, x * CELL, z * CELL, CELL, CELL);
                    }
                    // a faint ghost of the layer below, so the courses read as a stack
                    if (layer > 0) for (int z = 0; z < 8; z++) for (int x = 0; x < 8; x++) {
                        if (!p.get(x, layer, z) && p.get(x, layer - 1, z)) g.fill(x * CELL, z * CELL, x * CELL + CELL, z * CELL + CELL, 0x308C785A);
                    }
                });
                w.addTooltipText(List.of(tr("forming.layer", y + 1, h)), gx, gy, GRID, GRID);
                ink(w, Component.literal(String.valueOf(y + 1)), gx + GRID / 2 - 2, gy + GRID + 1, FADED);
            }
            ink(w, tr("forming.title"), 4, 2, FADED);
            int right = w.getWidth() - 22;
            w.addSlot(clay, right, 12);
            w.addTexture(EmiTexture.EMPTY_ARROW, right - 2, 32);
            w.addTooltipText(List.of(tr("forming.tip")), right - 2, 32, 24, 17);
            w.addSlot(output, right, 50).recipeContext(this);
        }
    }

    /** The pit kiln: the piece, the heat it needs (any fuel adds its burn value) and kindling to catch, the time. */
    static final class Kiln extends Page {
        private final PotteryTables.Firing firing;
        private final EmiIngredient input, kindling;
        private final EmiStack output;
        private final int energy;
        private final Component heatLine, fuelLine, timeLine;

        Kiln(EmiRecipeCategory category, PotteryTables.Firing firing, int index) {
            super(category, id("/pit_kiln/" + index), 140, 64);
            this.firing = firing;
            this.input = key(firing.input(), 1);
            this.output = EmiStack.of(BuiltInRegistries.ITEM.get(firing.result()), firing.count());
            this.energy = firing.energy() > 0 ? firing.energy() : FuelTable.kilnDefaultEnergy();
            this.kindling = EmiIngredient.of(PotteryRegistry.KINDLING, FuelTable.kilnMinKindling());
            inputs.add(input);
            catalysts.add(kindling);
            catalysts.add(EmiIngredient.of(PotteryRegistry.IGNITERS));
            outputs.add(output);
            this.heatLine = tr("kiln.heat", energy);
            this.fuelLine = tr("kiln.fuel_like", count(Items.STICK), count(Items.OAK_LOG), count(Items.CHARCOAL));
            this.timeLine = tr("kiln.time", time(firing.ticks()));
            this.height = 26 + textHeight(heatLine, TEXT) + 7 + textHeight(fuelLine, TEXT) + textHeight(timeLine, TEXT) + 3;
        }

        @Override
        protected void draw(WidgetHolder w) {
            w.addSlot(input, 4, 4);
            w.addTexture(EmiTexture.EMPTY_FLAME, 26, 6);
            w.addAnimatedTexture(EmiTexture.FULL_FLAME, 26, 6, 4000, false, true, true);
            w.addFillingArrow(44, 5, Math.max(1000, firing.ticks() * 50 / 100));
            w.addSlot(output, 72, 4).recipeContext(this);
            w.addSlot(kindling, 96, 4).catalyst(true).appendTooltip(tr("kiln.kindling"));
            w.addSlot(EmiIngredient.of(PotteryRegistry.IGNITERS), 116, 4).catalyst(true).appendTooltip(tr("kiln.light"));
            // the heat gauge: how much fuel must be packed in, in sticks, logs and charcoal
            int y = inkWrapped(w, heatLine, 4, 26, TEXT, INK);
            w.addDrawable(4, y, TEXT, 4, (g, mx, my, d) -> heat(g, 0, 0, TEXT, energy / (float) Math.max(energy, 1600)));
            y = inkWrapped(w, fuelLine, 4, y + 7, TEXT, FADED);
            inkWrapped(w, timeLine, 4, y, TEXT, FADED);
        }

        private int count(net.minecraft.world.item.Item item) {
            int e = FuelTable.energy(new ItemStack(item));
            return e <= 0 ? 0 : (energy + e - 1) / e;
        }
    }

    /** One fuel: the heat it gives the pit kiln, a campfire and the crucible's fire. */
    static final class Fuel extends Page {
        private static final int LINE = 94;
        private final EmiStack fuel;
        private final int energy;
        private final Component campfire;

        Fuel(EmiRecipeCategory category, ItemStack stack, int energy) {
            super(category, id("/fire_fuel/" + BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().replace(':', '/')), 140, 26);
            this.fuel = EmiStack.of(stack);
            this.energy = energy;
            this.campfire = tr("fuel.campfire", time(energy * FuelTable.campfireTicksPerUnit()));
            this.height = Math.max(26, 14 + textHeight(campfire, LINE) + 2);
            inputs.add(fuel);
        }

        @Override
        public boolean supportsRecipeTree() { return false; }

        @Override
        protected void draw(WidgetHolder w) {
            w.addSlot(fuel, 4, 4);
            w.addTexture(EmiTexture.FULL_FLAME, 25, 6);
            ink(w, tr("fuel.heat", energy), 42, 4);
            inkWrapped(w, campfire, 42, 14, LINE, FADED);
        }
    }

    /** The charcoal pit: a stack of placed logs sealed in earth, lit at the top, left to smoulder. */
    static final class Charcoal extends Page {
        private final EmiIngredient logs, seal;
        private final EmiStack output;

        Charcoal(EmiRecipeCategory category) {
            super(category, id("/charcoal_pit/logs"), 140, 66);
            EmiIngredient fromBlocks = blocks(PotteryRegistry.CHARCOAL_LOGS);
            this.logs = fromBlocks.isEmpty() ? EmiIngredient.of(ItemTags.LOGS_THAT_BURN) : fromBlocks;
            this.seal = EmiIngredient.of(List.of(EmiStack.of(Items.DIRT), EmiStack.of(Items.COARSE_DIRT), EmiStack.of(Items.MUD_BRICKS), EmiStack.of(Items.COBBLESTONE)));
            this.output = EmiStack.of(PotteryRegistry.CHARCOAL_PILE_ITEM.get());
            inputs.add(logs);
            catalysts.add(seal);
            catalysts.add(EmiIngredient.of(PotteryRegistry.IGNITERS));
            outputs.add(output);
            this.height = 26 + textHeight(tr("charcoal.how"), TEXT) + 10 + 4;
        }

        @Override
        protected void draw(WidgetHolder w) {
            w.addSlot(logs, 4, 4).appendTooltip(tr("charcoal.logs", CharcoalPitBlockEntity.MAX_LOGS));
            w.addSlot(seal, 24, 4).catalyst(true).appendTooltip(tr("charcoal.seal"));
            w.addSlot(EmiIngredient.of(PotteryRegistry.IGNITERS), 44, 4).catalyst(true).appendTooltip(tr("charcoal.light"));
            w.addFillingArrow(66, 5, 6000);
            w.addSlot(output, 96, 4).recipeContext(this).appendTooltip(tr("charcoal.each"));
            int y = inkWrapped(w, tr("charcoal.how"), 4, 26, TEXT, INK);
            ink(w, tr("kiln.time", time(CharcoalPitBlockEntity.TICKS)), 4, y, FADED);
        }
    }

    /** The crucible over a fire: a piece of metal in, molten metal out. */
    static final class Crucible extends Page {
        private final PotteryTables.Melting melting;
        private final EmiIngredient input;
        private final EmiStack output;

        Crucible(EmiRecipeCategory category, PotteryTables.Melting melting, int index) {
            super(category, id("/crucible/" + index), METAL_WIDTH, 40);
            this.melting = melting;
            this.input = key(melting.input(), 1);
            Fluid fluid = BuiltInRegistries.FLUID.get(melting.fluid());
            this.output = EmiStack.of(fluid, melting.amount());
            inputs.add(input);
            catalysts.add(EmiStack.of(PotteryRegistry.CRUCIBLE_ITEM.get()));
            outputs.add(output);
            this.height = Math.max(40, 27 + textHeight(line(), METAL_TEXT) + 3);
        }

        private Component line() { return tr("crucible.line", melting.amount(), time(melting.ticks())); }

        @Override
        protected void draw(WidgetHolder w) {
            w.addSlot(input, 4, 4);
            w.addSlot(EmiStack.of(PotteryRegistry.CRUCIBLE_ITEM.get()), 26, 4).catalyst(true).appendTooltip(tr("crucible.over_fire"));
            w.addFillingArrow(48, 5, Math.max(1000, melting.ticks() * 50));
            w.addSlot(output, 78, 4).recipeContext(this);
            inkWrapped(w, line(), 4, 27, METAL_TEXT, FADED);
        }
    }

    /** A clay mould: pour the metal, let it cool, break the mould for the cast. */
    static final class Casting extends Page {
        private final PotteryTables.Casting casting;
        private final EmiIngredient mould, metal;
        private final EmiStack output;

        Casting(EmiRecipeCategory category, PotteryTables.Casting casting, int index) {
            super(category, id("/mould_casting/" + index), METAL_WIDTH, 40);
            this.casting = casting;
            this.mould = key(casting.mould().toString(), 1);
            this.metal = fluidKey(casting.fluid(), casting.amount());
            ItemStack cast = casting.result().make();
            this.output = cast.isEmpty() ? EmiStack.EMPTY : EmiStack.of(cast);
            inputs.add(mould);
            inputs.add(metal);
            outputs.add(output);
            this.height = Math.max(40, 27 + textHeight(line(), METAL_TEXT) + 3);
        }

        private Component line() { return tr("casting.line", casting.amount(), time(casting.coolTicks())); }

        @Override
        protected void draw(WidgetHolder w) {
            w.addSlot(metal, 4, 4);
            w.addSlot(mould, 24, 4).appendTooltip(tr("casting.one_use"));
            w.addFillingArrow(46, 5, Math.max(1000, casting.coolTicks() * 50));
            w.addSlot(output, 76, 4).recipeContext(this);
            inkWrapped(w, line(), 4, 27, METAL_TEXT, FADED);
        }

        /** A fluid id or {@code #tag} as an ingredient of so many mB. */
        static EmiIngredient fluidKey(String key, long amount) {
            try {
                if (key.startsWith("#")) {
                    return EmiIngredient.of(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.FLUID,
                            ResourceLocation.parse(key.substring(1))), amount);
                }
                ResourceLocation id = ResourceLocation.parse(key);
                return BuiltInRegistries.FLUID.containsKey(id) ? EmiStack.of(BuiltInRegistries.FLUID.get(id), amount) : EmiStack.EMPTY;
            } catch (RuntimeException e) {
                return EmiStack.EMPTY;
            }
        }
    }

    /** Every item a fire takes, with its heat; sorted hottest first. */
    static List<Fuel> fuels(EmiRecipeCategory category) {
        List<Fuel> out = new ArrayList<>();
        for (net.minecraft.world.item.Item item : BuiltInRegistries.ITEM) {
            ItemStack stack = new ItemStack(item);
            if (!FuelTable.burnable(stack)) continue;
            int e = FuelTable.energy(stack);
            if (e > 0) out.add(new Fuel(category, stack, e));
        }
        out.sort((a, b) -> Integer.compare(b.energy, a.energy));
        return out;
    }
}
