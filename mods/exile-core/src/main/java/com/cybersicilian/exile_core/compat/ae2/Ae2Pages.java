package com.cybersicilian.exile_core.compat.ae2;

import static com.cybersicilian.exile_core.recipes.page.Paper.FADED;
import static com.cybersicilian.exile_core.recipes.page.Paper.INK;

import appeng.api.config.CondenserOutput;
import appeng.api.features.P2PTunnelAttunementInternal;
import appeng.api.implementations.items.IStorageComponent;
import appeng.api.upgrades.IUpgradeableItem;
import appeng.api.upgrades.Upgrades;
import appeng.core.AEConfig;
import appeng.core.AppEng;
import appeng.core.FacadeCreativeTab;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.core.localization.ButtonToolTips;
import appeng.core.localization.GuiText;
import appeng.core.localization.ItemModText;
import appeng.items.parts.FacadeItem;
import appeng.recipes.AERecipeTypes;
import appeng.recipes.entropy.EntropyRecipe;
import appeng.recipes.game.StorageCellUpgradeRecipe;
import appeng.recipes.handlers.InscriberProcessType;
import appeng.recipes.handlers.InscriberRecipe;
import appeng.recipes.transform.TransformRecipe;
import com.cybersicilian.exile_core.recipes.FluidThing;
import com.cybersicilian.exile_core.recipes.ItemThing;
import com.cybersicilian.exile_core.recipes.Leaf;
import com.cybersicilian.exile_core.recipes.PageKind;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.RecipeBook.Look;
import com.cybersicilian.exile_core.recipes.RecipeBook.Writer;
import com.cybersicilian.exile_core.recipes.Thing;
import com.cybersicilian.exile_core.recipes.Things;
import com.cybersicilian.exile_core.recipes.page.LaidPage;
import com.cybersicilian.exile_core.recipes.page.Paper;
import com.cybersicilian.exile_core.recipes.page.Plate;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/** Applied Energistics' recipes, which it tells no recipe library but EMI: what its machines and its tools do. */
final class Ae2Pages {
    private static final PageKind INSCRIBER = kind("inscriber", AEBlocks.INSCRIBER.asItem().getDescription(), AEBlocks.INSCRIBER);
    private static final PageKind CHARGER = kind("charger", AEBlocks.CHARGER.asItem().getDescription(), AEBlocks.CHARGER);
    private static final PageKind CONDENSER = kind("condenser", AEBlocks.CONDENSER.asItem().getDescription(), AEBlocks.CONDENSER);
    private static final PageKind ENTROPY = kind("entropy", AEItems.ENTROPY_MANIPULATOR.asItem().getDescription(), AEItems.ENTROPY_MANIPULATOR);
    private static final PageKind TRANSFORM = kind("item_transformation", ItemModText.TRANSFORM_CATEGORY.text(), AEItems.CERTUS_QUARTZ_CRYSTAL_CHARGED);
    private static final PageKind P2P = kind("p2p_attunement", ItemModText.P2P_TUNNEL_ATTUNEMENT.text(), AEParts.ME_P2P_TUNNEL);
    private static final PageKind UPGRADES = kind("upgrades", Component.translatable("recipe_kind.ae2.upgrades"), AEItems.SPEED_CARD);
    private static final PageKind FACADES = kind("facades", Component.translatable("recipe_kind.ae2.facades"), AEParts.CABLE_ANCHOR);
    private static final PageKind NOTES = kind("notes", Component.translatable("recipe_kind.ae2.notes"), AEBlocks.MYSTERIOUS_CUBE);

    private Ae2Pages() {}

    private static PageKind kind(String id, Component title, ItemLike icon) {
        Things t = Things.of(icon);
        return new PageKind(AppEng.makeId(id), title, (g, x, y) -> t.first().draw(g, x, y));
    }

    private static <I extends RecipeInput, R extends Recipe<I>> List<RecipeHolder<R>> all(RecipeType<R> type) { return recipes().getAllRecipesFor(type); }

    private static RecipeManager recipes() { return Minecraft.getInstance().level.getRecipeManager(); }

    static void write(Writer w) {
        w.maker(INSCRIBER, Things.of(AEBlocks.INSCRIBER));
        all(AERecipeTypes.INSCRIBER).forEach(h -> w.page(inscribe(h.id(), h.value())));
        Things crank = Things.of(AEBlocks.CRANK);
        w.maker(CHARGER, Things.of(AEBlocks.CHARGER));
        all(AERecipeTypes.CHARGER).forEach(h -> w.page(new LaidPage(CHARGER, h.id(), 130, 50).in(Things.of(h.value().getIngredient()), 30, 7)
                .plate(Plate.EMPTY_ARROW, 52, 8).out(Things.of(h.value().getResultItem()), 80, 7).keep(crank, 2, 29)
                .text(ItemModText.CHARGER_REQUIRED_POWER.text(10, 1600), 24, 30, FADED)));
        all(AERecipeTypes.TRANSFORM).forEach(h -> w.page(transform(h.id(), h.value())));
        w.maker(ENTROPY, Things.of(AEItems.ENTROPY_MANIPULATOR));
        all(AERecipeTypes.ENTROPY).forEach(h -> w.page(entropy(h.id(), h.value())));
        w.maker(CONDENSER, Things.of(AEBlocks.CONDENSER));
        condense(w, CondenserOutput.MATTER_BALLS, AEItems.MATTER_BALL, ButtonToolTips.MatterBalls);
        condense(w, CondenserOutput.SINGULARITY, AEItems.SINGULARITY, ButtonToolTips.Singularity);
        attune(w);
        upgrades(w);
        note(w, AEItems.CERTUS_QUARTZ_CRYSTAL, GuiText.CertusQuartzObtain.text());
        note(w, AEBlocks.CRANK, ItemModText.CRANK_DESCRIPTION.text());
        if (AEConfig.instance().isSpawnPressesInMeteoritesEnabled()) {
            for (ItemLike press : List.of(AEItems.LOGIC_PROCESSOR_PRESS, AEItems.CALCULATION_PROCESSOR_PRESS, AEItems.ENGINEERING_PROCESSOR_PRESS, AEItems.SILICON_PRESS)) {
                note(w, press, GuiText.inWorldCraftingPresses.text());
            }
        }
    }

    private static LaidPage inscribe(ResourceLocation id, InscriberRecipe r) {
        LaidPage p = new LaidPage(INSCRIBER, id, 108, 58);
        boolean kept = r.getProcessType() == InscriberProcessType.INSCRIBE;
        Things top = Things.of(r.getTopOptional()), foot = Things.of(r.getBottomOptional());
        if (kept) p.keep(top, 2, 2).keep(foot, 2, 38);
        else p.in(top, 2, 2).in(foot, 2, 38);
        return p.in(Things.of(r.getMiddleInput()), 26, 20).arrow(50, 21, 100).out(Things.of(r.getResultItem()), 82, 20);
    }

    private static LaidPage transform(ResourceLocation id, TransformRecipe r) {
        int n = r.getIngredients().size(), cols = (n + 2) / 3, x = 4 + cols * 18;
        LaidPage p = new LaidPage(TRANSFORM, id, x + 90, 72).byHand(true);
        for (int i = 0; i < n; i++) p.in(Things.of(r.getIngredients().get(i)), 4 + i / 3 * 18, 16 + i % 3 * 18);
        p.plate(Plate.EMPTY_ARROW, x + 2, 35);
        if (r.circumstance.isFluid()) {
            List<Things> in = r.circumstance.getFluidsForRendering().stream().map(f -> Things.of(f, 1000)).toList();
            p.keep(Things.any(in), x + 30, 34);
        } else if (r.circumstance.isExplosion()) {
            p.keep(Things.any(List.of(Things.of(AEBlocks.TINY_TNT), Things.of(Items.TNT))), x + 30, 34);
        }
        return p.plate(Plate.EMPTY_ARROW, x + 50, 35).out(Things.of(r.getResultItem()), x + 72, 34)
                .text((r.circumstance.isExplosion() ? ItemModText.EXPLOSION : ItemModText.SUBMERGE_IN).text(), 4, 3, FADED);
    }

    private static LaidPage entropy(ResourceLocation id, EntropyRecipe r) {
        boolean heat = r.getMode() == appeng.recipes.entropy.EntropyMode.HEAT;
        Things in = thing(r.getInput().block().map(EntropyRecipe.BlockInput::block).orElse(null), r.getInput().fluid().map(EntropyRecipe.FluidInput::fluid).orElse(null));
        Things out = thing(r.getOutput().block().map(EntropyRecipe.BlockOutput::block).orElse(null), r.getOutput().fluid().map(EntropyRecipe.FluidOutput::fluid).orElse(null));
        LaidPage p = new LaidPage(ENTROPY, id, 130, 52).text((heat ? ItemModText.ENTROPY_MANIPULATOR_HEAT : ItemModText.ENTROPY_MANIPULATOR_COOL).text(1600), 4, 2, INK)
                .in(in, 30, 14).plate(Plate.EMPTY_ARROW, 53, 15).text((heat ? ItemModText.RIGHT_CLICK : ItemModText.SHIFT_RIGHT_CLICK).text(), 4, 38, FADED);
        int x = 84;
        if (!out.isEmpty()) {
            p.out(out, x, 14);
            x += 18;
        }
        for (ItemStack drop : r.getDrops()) {
            p.out(Things.of(drop), x, 14);
            x += 18;
        }
        return p;
    }

    private static Things thing(@Nullable Block block, @Nullable Fluid fluid) {
        if (fluid == null || fluid == Fluids.EMPTY) return block == null ? Things.EMPTY : Things.of(block);
        return Things.of(fluid instanceof FlowingFluid f ? f.getSource() : fluid, 1000);
    }

    private static void condense(Writer w, CondenserOutput what, ItemLike out, ButtonToolTips tip) {
        List<Things> cells = Stream.of(AEItems.CELL_COMPONENT_1K, AEItems.CELL_COMPONENT_4K, AEItems.CELL_COMPONENT_16K, AEItems.CELL_COMPONENT_64K, AEItems.CELL_COMPONENT_256K)
                .filter(c -> c.asItem() instanceof IStorageComponent s && s.getBytes(c.stack()) * 8 >= what.requiredPower).map(Things::of).toList();
        w.page(new LaidPage(CONDENSER, AppEng.makeId("/" + what.name().toLowerCase(java.util.Locale.ROOT)), 120, 64).keep(Things.any(cells), 4, 4)
                .plate(Plate.EMPTY_ARROW, 28, 5).out(Things.of(out), 58, 4).text(Component.translatable(tip.getTranslationKey(), what.requiredPower), 4, 26, FADED).shownOnly());
    }

    private static void attune(Writer w) {
        for (P2PTunnelAttunementInternal.Resultant to : P2PTunnelAttunementInternal.getApiTunnels()) {
            List<Things> with = BuiltInRegistries.ITEM.stream().map(ItemStack::new).filter(s -> !s.isEmpty() && to.stackPredicate().test(s)).map(Things::of).toList();
            attune(w, Things.any(with), to.tunnelType(), ItemModText.P2P_API_ATTUNEMENT.text().append("\n").append(to.description()));
        }
        P2PTunnelAttunementInternal.getTagTunnels().forEach((tag, to) -> attune(w, Things.of(tag), to, ItemModText.P2P_TAG_ATTUNEMENT.text()));
    }

    private static void attune(Writer w, Things with, Item to, Component how) {
        if (with.isEmpty()) return;
        w.page(new LaidPage(P2P, null, 92, 26).keep(with, 6, 4).plate(Plate.EMPTY_ARROW, 32, 5).out(Things.of(to), 66, 4).tip(32, 5, 24, 17, how).byHand(true));
    }

    private static void upgrades(Writer w) {
        for (RecipeHolder<?> h : all(RecipeType.CRAFTING)) {
            if (!(h.value() instanceof StorageCellUpgradeRecipe r)) continue;
            w.page(new LaidPage(UPGRADES, h.id(), 130, 26).in(Things.of(r.getInputCell()), 4, 4).plate(Plate.PLUS, 25, 7).in(Things.of(r.getInputComponent()), 41, 4)
                    .plate(Plate.EMPTY_ARROW, 63, 5).out(Things.of(r.getResultCell()), 90, 4).out(Things.of(r.getResultComponent()), 108, 4).byHand(true));
        }
        Upgrades.getUpgradableItems().forEach((tool, cards) -> cards.forEach(card -> {
            ItemStack made = new ItemStack(tool);
            tool.getUpgrades(made).addItems(new ItemStack(card));
            w.page(new LaidPage(UPGRADES, upgradeId(tool, card), 112, 26).in(Things.of(tool), 4, 4).plate(Plate.PLUS, 25, 7).in(Things.of(card), 41, 4)
                    .plate(Plate.EMPTY_ARROW, 63, 5).out(Things.of(made), 90, 4).byHand(true).shownOnly());
        }));
    }

    private static ResourceLocation upgradeId(IUpgradeableItem tool, Item card) {
        return AppEng.makeId("/add_item_upgrade/" + BuiltInRegistries.ITEM.getKey(tool.asItem()).getPath() + "/" + BuiltInRegistries.ITEM.getKey(card).getPath());
    }

    private static void note(Writer w, ItemLike of, Component words) {
        w.page(new LaidPage(NOTES, null, 140, Math.max(26, 8 + Paper.textHeight(words, 112))).out(Things.of(of), 4, 4).text(words, 28, 5, INK).shownOnly());
    }

    /** A facade of every block that can be one, written when it is asked for: there are as many as there are blocks. */
    static final class Facades implements RecipeBook.Source {
        /** Asked for, not kept: this source is made before items are registered. */
        private static Things anchor() { return Things.of(AEParts.CABLE_ANCHOR); }

        @Override
        public Collection<PageKind> kinds(@Nullable Thing t, Look look) {
            return candidates(t, look).anyMatch(facade -> !textureOf(facade).isEmpty()) ? List.of(FACADES) : List.of();
        }

        @Override
        public List<Leaf> leaves(PageKind kind, @Nullable Thing t, Look look) {
            if (!kind.equals(FACADES)) return List.of();
            return candidates(t, look).map(Facades::page).filter(Objects::nonNull).toList();
        }

        private static Stream<ItemStack> candidates(@Nullable Thing t, Look look) {
            if (!AEConfig.instance().isEnableFacadeRecipesInRecipeViewer()) return Stream.empty();
            boolean all = t == null || look == Look.USING && anchor().takes(t);
            Stream<ItemStack> facades = all ? FacadeCreativeTab.getDisplayItems().stream()
                    : Stream.of(look == Look.MAKING ? t.stack() : AEItems.FACADE.get().createFacadeForItem(t.stack(), false));
            return facades.filter(f -> f.getItem() instanceof FacadeItem);
        }

        private static ItemStack textureOf(ItemStack facade) {
            return ((FacadeItem) facade.getItem()).getTextureItem(facade);
        }

        @Nullable
        private static Leaf page(ItemStack facade) {
            ItemStack of = textureOf(facade);
            if (of.isEmpty()) return null;
            Things anchor = anchor();
            LaidPage p = new LaidPage(FACADES, null, 118, 60).in(anchor, 22, 4).in(anchor, 4, 22).in(Things.of(of), 22, 22).in(anchor, 40, 22).in(anchor, 22, 40);
            return p.plate(Plate.EMPTY_ARROW, 62, 22).out(Things.of(facade.copyWithCount(4)), 92, 21).byHand(true);
        }

        @Override
        public List<Things> makers(PageKind kind) { return List.of(); }
    }
}
