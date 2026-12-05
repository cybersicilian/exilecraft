package com.cybersicilian.exile_tinkers.recipes;

import static com.cybersicilian.exile_core.recipes.page.Paper.*;

import com.cybersicilian.exile_core.recipes.Leaf;
import com.cybersicilian.exile_core.recipes.PageKind;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.Things;
import com.cybersicilian.exile_core.recipes.page.Page;
import com.cybersicilian.exile_core.recipes.page.PageSheet;
import com.cybersicilian.exile_core.recipes.page.Plate;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.assembly.Assembly;
import com.cybersicilian.exile_tinkers.assembly.ToolPlans;
import com.cybersicilian.exile_tinkers.forge.Forge;
import com.cybersicilian.exile_tinkers.gunsmith.GunBuild;
import com.cybersicilian.exile_tinkers.gunsmith.GunPlans;
import com.cybersicilian.exile_tinkers.vise.Vise;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeHolder;
import slimeknights.tconstruct.library.recipe.TinkerRecipeTypes;
import slimeknights.tconstruct.library.recipe.tinkerstation.ITinkerStationRecipe;
import slimeknights.tconstruct.library.recipe.tinkerstation.building.ToolBuildingRecipe;
import slimeknights.tconstruct.library.tools.part.IToolPart;

/**
 * Hand assembly in the Ledger (#393): one page per tool put together by hand ({@link ToolPlans#byHand}), the parts laid on a
 * bench and struck together with a hammer. The Tinker Station's tool-building pages for those tools are taken out, so
 * the Ledger shows the one way the game makes them; armor, arrows and the rest keep their station pages.
 *
 * <p>Guns (#492) get the same page from their plans ({@link GunPlans}): barrel, lock and stock of any material, plus
 * the gun's fittings. The gunsmith's vise has its own page: clamp a gun, lay a fitting, strike to seat it.
 */
public final class AssemblyPages {
    public static final PageKind ASSEMBLY = PageKind.of(ExileTinkers.id("assembly"),
            blockIcon(net.minecraft.world.level.block.Blocks.CRAFTING_TABLE));
    public static final PageKind VISE = PageKind.of(ExileTinkers.id("vise"), Things.of(Vise.VISE_ITEM.get()));

    private AssemblyPages() {}

    public static void write(RecipeBook.Writer registry) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Things benches = blocks(Assembly.BENCHES);
        Things hammers = Things.of(Forge.HAMMERS);
        registry.maker(ASSEMBLY, benches);
        Set<Item> byHand = new HashSet<>();
        for (RecipeHolder<ITinkerStationRecipe> holder
                : mc.level.getRecipeManager().getAllRecipesFor(TinkerRecipeTypes.TINKER_STATION.get())) {
            if (holder.value() instanceof ToolBuildingRecipe recipe && ToolPlans.byHand(recipe)) {
                byHand.add(recipe.getOutput().asItem());
                List<Things> parts = recipe.getToolParts().stream()
                        .map(p -> Things.of(p.asItem())).toList();
                registry.page(new Assemble(holder.id(), parts, Things.of(recipe.getOutput()), benches, hammers));
            }
        }
        registry.drop(leaf -> leaf.kind().id().getNamespace().equals("tconstruct") && buildsAtStation(leaf, byHand));
        List<Things> guns = new ArrayList<>();
        for (GunPlans.Spec spec : GunPlans.INSTANCE.specs()) {
            List<Things> parts = new ArrayList<>();
            GunBuild.parts().forEach(p -> parts.add(Things.of(p)));
            spec.fittings().forEach(f -> parts.add(Things.of(f)));
            Things gun = Things.of(spec.output());
            guns.add(gun);
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(spec.id().getNamespace(), "gun/" + spec.id().getPath());
            registry.page(new Assemble(id, parts, gun, benches, hammers));
        }
        if (!guns.isEmpty()) {
            Things vise = Things.of(Vise.VISE_ITEM.get());
            registry.maker(VISE, vise);
            registry.page(new ViseFitting(Things.any(guns), vise, hammers));
        }
    }

    /** A station page that builds one of the hand-assembled tools from parts alone (whatever plugin added it). */
    private static boolean buildsAtStation(Leaf leaf, Set<Item> byHand) {
        List<Things> out = leaf.outputs(), in = leaf.inputs();
        return out.size() == 1 && byHand.contains(out.get(0).first().stack().getItem()) && !in.isEmpty()
                && in.stream().allMatch(i -> !i.isEmpty() && i.options().stream().allMatch(s -> s.stack().getItem() instanceof IToolPart));
    }

    /** One tool: its parts in the definition's order, laid on a bench, a hammer to strike them, the tool. */
    static final class Assemble extends Page {
        private static final int SLOT = 18;

        private final List<Things> parts;
        private final Things benches;
        private final Things hammers;
        private final Things tool;

        Assemble(ResourceLocation recipe, List<Things> parts, Things tool, Things benches,
                 Things hammers) {
            super(ASSEMBLY, ExileTinkers.id("/assembly/" + recipe.getNamespace() + "/" + recipe.getPath()),
                    Math.max(128, 4 + parts.size() * SLOT + 4 + 28 + SLOT + 4), 44);
            this.parts = parts;
            this.benches = benches;
            this.hammers = hammers;
            this.tool = tool;
            inputs.addAll(parts);
            catalysts.add(hammers);
            outputs.add(tool);
        }

        @Override
        protected void draw(PageSheet w) {
            Component lay = Component.translatable("exile_tinkers.recipes.assembly.lay");
            for (int i = 0; i < parts.size(); i++) {
                w.addSlot(parts.get(i), 4 + i * SLOT, 4).appendTooltip(lay);
            }
            int x = 4 + Math.max(parts.size(), 3) * SLOT + 4;
            w.addTexture(Plate.EMPTY_ARROW, x, 5);
            w.addSlot(tool, x + 28, 4);
            w.addSlot(benches, 4, 24).catalyst(true).appendTooltip(Component.translatable("exile_tinkers.recipes.assembly.bench"));
            w.addSlot(hammers, 4 + SLOT, 24).catalyst(true)
                    .appendTooltip(Component.translatable("exile_tinkers.recipes.assembly.strike"));
        }
    }

    /** The gunsmith's vise: clamp a gun, lay a fitting on it, strike with a hammer to seat it. */
    static final class ViseFitting extends Page {
        private final Things guns;
        private final Things vise;
        private final Things hammers;

        ViseFitting(Things guns, Things vise, Things hammers) {
            super(VISE, ExileTinkers.id("/vise/fitting"), 128, 26);
            this.guns = guns;
            this.vise = vise;
            this.hammers = hammers;
            inputs.add(guns);
            catalysts.add(hammers);
        }

        @Override
        protected void draw(PageSheet w) {
            w.addSlot(vise, 4, 4).catalyst(true).appendTooltip(Component.translatable("exile_tinkers.recipes.vise.clamp"));
            w.addSlot(guns, 4 + 18 + 4, 4).appendTooltip(Component.translatable("exile_tinkers.recipes.vise.lay"));
            w.addTexture(Plate.EMPTY_ARROW, 4 + 2 * 18 + 8, 5);
            w.addSlot(hammers, 4 + 2 * 18 + 8 + 28, 4).catalyst(true)
                    .appendTooltip(Component.translatable("exile_tinkers.recipes.vise.strike"));
        }
    }
}
