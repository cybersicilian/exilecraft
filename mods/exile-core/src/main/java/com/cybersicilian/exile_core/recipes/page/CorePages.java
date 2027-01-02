package com.cybersicilian.exile_core.recipes.page;

import static com.cybersicilian.exile_core.recipes.page.Paper.*;

import com.cybersicilian.exile.rules.CraftGrid;
import com.cybersicilian.exile.rules.alchemy.AlchemyFinish;
import com.cybersicilian.exile.rules.alchemy.AlchemyMap;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.alchemy.AlchemyTables;
import com.cybersicilian.exile_core.crafting.CraftingRegistry;
import com.cybersicilian.exile_core.crafting.StationAssignments;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.campfire.CampfireRegistry;
import com.cybersicilian.exile_core.food.kitchen.KitchenRecipes;
import com.cybersicilian.exile_core.workshop.WorkshopRecipes;
import com.cybersicilian.exile_core.workshop.Workshops;
import com.cybersicilian.exile_core.pottery.KilnRecipes;
import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import com.cybersicilian.exile_core.pottery.PotteryTables;
import com.cybersicilian.exile_core.recipes.PageKind;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.Things;
import com.cybersicilian.exile_core.storage.StockpileRegistry;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * Exile Core's recipe pages: a kind for every hands-on process the pack has, so the Ledger explains the world rather
 * than a crafting table that isn't there. Crafting recipes are filed under the station that makes them; the By hand
 * processes (clay forming, the pit kiln, fuel as heat, the charcoal pit, the crucible and moulds, lighting a fire, the
 * salt pan, stockpiles) and the cauldron's brews and the Cook's Table's dishes each get their own pages. The vanilla
 * Crafting pages of the same recipes, on a table the pack doesn't have, are dropped.
 *
 * <p>The tables are server data; a remote client gets them from {@code viewer/ViewerTables}, which has the pages
 * written again.
 */
public final class CorePages {
    private CorePages() {}

    /** The kinds other mods' plugins file vanilla's own recipes under, by the recipe type's id. */
    public static final ResourceLocation CRAFTING = ResourceLocation.withDefaultNamespace("crafting"),
            CAMPFIRE_COOKING = ResourceLocation.withDefaultNamespace("campfire_cooking");

    public static final PageKind HAND = PageKind.of(Paper.id("hand"), HAND_ICON);
    public static final PageKind STUMP = PageKind.of(Paper.id("crafting_stump"), Things.of(stump()));
    public static final PageKind CLAY_FORMING = PageKind.of(Paper.id("clay_forming"), Things.of(Items.CLAY_BALL));
    public static final PageKind BUILT_KILN = PageKind.of(Paper.id("built_kiln"), Things.of(PotteryRegistry.KILN_HATCH_ITEM.get()));
    public static final PageKind PIT_KILN = PageKind.of(Paper.id("pit_kiln"), blockIcon(PotteryRegistry.PIT_KILN.get()));
    public static final PageKind FIRE_FUEL = PageKind.of(Paper.id("fire_fuel"), Plate.FULL_FLAME.icon());
    public static final PageKind CHARCOAL_PIT = PageKind.of(Paper.id("charcoal_pit"), Things.of(PotteryRegistry.CHARCOAL_PILE_ITEM.get()));
    public static final PageKind CRUCIBLE = PageKind.of(Paper.id("crucible"), Things.of(PotteryRegistry.CRUCIBLE_ITEM.get()));
    public static final PageKind MOULD_CASTING = PageKind.of(Paper.id("mould_casting"), Things.of(PotteryRegistry.PICK_HEAD_MOULD_ITEM.get()));
    public static final PageKind FIRE_LIGHTING = PageKind.of(Paper.id("fire_lighting"), Things.of(CampfireRegistry.BOW_DRILL.get()));
    public static final PageKind SALT_PAN = PageKind.of(Paper.id("salt_pan"), Things.of(CampfireRegistry.SALT_PAN_ITEM.get()));
    public static final PageKind STOCKPILE = PageKind.of(Paper.id("stockpile"), Things.of(Items.STICK));
    public static final PageKind ALCHEMY = PageKind.of(Paper.id("alchemy"), Things.of(AlchemyRegistry.CAULDRON_ITEM.get()));
    public static final PageKind ALCHEMY_FINISH = PageKind.of(Paper.id("alchemy_finish"), Things.of(AlchemyRegistry.BENCH_ITEM.get()));
    public static final PageKind COOKS_TABLE = PageKind.of(Paper.id("cooks_table"), Things.of(ExileFood.COOKS_TABLE_ITEM.get()));

    private static Item stump() {
        DeferredBlock<?> oak = CraftingRegistry.STUMPS.get("oak");
        return oak != null ? oak.get().asItem() : Items.OAK_LOG;
    }

    private static final List<PageKind> CATEGORIES = List.of(HAND, STUMP, CLAY_FORMING, PIT_KILN, BUILT_KILN, FIRE_FUEL,
            CHARCOAL_PIT, CRUCIBLE, MOULD_CASTING, FIRE_LIGHTING, SALT_PAN, STOCKPILE, ALCHEMY, ALCHEMY_FINISH, COOKS_TABLE);

    public static void write(RecipeBook.Writer registry) {
        workstations(registry);
        safely("guide", () -> GuidePages.register(registry, CATEGORIES));   // first, so each guide leads its category
        safely("stations", () -> stations(registry));
        safely("pottery", () -> pottery(registry));
        safely("camp", () -> camp(registry));
        safely("alchemy", () -> alchemy(registry));
        safely("kitchen", () -> KitchenRecipes.INSTANCE.all().forEach(r -> registry.page(new KitchenPages.Dish(COOKS_TABLE, r))));
        safely("workshops", () -> workshops(registry));
        safely("ore processing", () -> OrePages.write(registry));
        safely("beam", () -> BeamPages.write(registry));   // beam processing (#1345)
        safely("effects", () -> EffectPages.write(registry));
        safely("professions", () -> ProfessionPages.write(registry));
        safely("world", () -> WorldPage.write(registry));
    }

    /** One page set per workshop table (docs/workshops.md); the kitchen's are the Cook's Table pages above. */
    private static void workshops(RecipeBook.Writer registry) {
        Workshops.TABLE_ITEMS.forEach((domain, item) -> {
            Things table = Things.of(item.get());
            PageKind cat = PageKind.of(Paper.id("workshop_" + domain), table);
            registry.maker(cat, table);
            WorkshopRecipes.WORKSHOPS.all(domain).forEach(r -> registry.page(
                    new KitchenPages.Dish(cat, r, item.get().getDefaultInstance(), "workshop/" + domain + "/")));
        });
    }

    private static void safely(String what, Runnable step) {
        try {
            step.run();
        } catch (RuntimeException e) {
            ExileCore.LOGGER.error("Ledger recipes: could not write the {} pages", what, e);
        }
    }

    private static void workstations(RecipeBook.Writer r) {
        CraftingRegistry.STUMP_ITEMS.values().forEach(i -> {
            r.maker(STUMP, Things.of(i.get()));
            // special grid recipes (dyeing, map copying) stay in vanilla's Crafting pages; the stump makes them
            r.maker(CRAFTING, Things.of(i.get()));
        });
        // the bigger grid stations also make the stump's recipes (exile/stations "also"); their own pages are by station
        otherBenches(r, STUMP, StationAssignments.STUMP);
        r.alternative(STUMP, HAND, leaf -> StationPages.handDiagram(leaf, HAND));
        r.maker(CLAY_FORMING, Things.of(PotteryRegistry.CLAY));
        r.maker(BUILT_KILN, Things.of(PotteryRegistry.KILN_HATCH_ITEM.get()));
        r.maker(PIT_KILN, Things.of(PotteryRegistry.KINDLING));
        r.maker(FIRE_FUEL, Things.of(Items.CAMPFIRE));
        r.maker(FIRE_FUEL, Things.of(PotteryRegistry.CRUCIBLE_ITEM.get()));
        r.maker(CHARCOAL_PIT, Things.of(PotteryRegistry.IGNITERS));
        r.maker(CRUCIBLE, Things.of(PotteryRegistry.CRUCIBLE_ITEM.get()));
        for (var m : List.of(PotteryRegistry.PICK_HEAD_MOULD_ITEM, PotteryRegistry.AXE_HEAD_MOULD_ITEM,
                PotteryRegistry.BLADE_MOULD_ITEM, PotteryRegistry.INGOT_MOULD_ITEM)) {
            r.maker(MOULD_CASTING, Things.of(m.get()));
        }
        r.maker(FIRE_LIGHTING, Things.of(CampfireRegistry.BOW_DRILL.get()));
        r.maker(SALT_PAN, Things.of(CampfireRegistry.SALT_PAN_ITEM.get()));
        r.maker(STOCKPILE, Things.of(StockpileRegistry.CORDAGE));
        r.maker(ALCHEMY, Things.of(AlchemyRegistry.CLAY_CAULDRON_ITEM.get()));
        r.maker(ALCHEMY, Things.of(AlchemyRegistry.CAULDRON_ITEM.get()));
        for (var tool : List.of(AlchemyRegistry.PADDLE, AlchemyRegistry.LADLE, AlchemyRegistry.BELLOWS)) {
            r.maker(ALCHEMY, Things.of(tool.get()));
        }
        r.maker(ALCHEMY, Things.of(AlchemyRegistry.MORTAR.get()));
        r.maker(ALCHEMY_FINISH, Things.of(AlchemyRegistry.BENCH_ITEM.get()));
        r.maker(COOKS_TABLE, Things.of(ExileFood.COOKS_TABLE_ITEM.get()));
    }

    private static void otherBenches(RecipeBook.Writer r, PageKind kind, ResourceLocation assigned) {
        CraftingRegistry.STATION_ITEMS.forEach((station, item) -> {
            if (!station.id().equals(assigned) && StationAssignments.INSTANCE.alsoMakes(station.id(), assigned))
                r.maker(kind, Things.of(item.get()));
        });
    }

    // ---- crafting, by station -----------------------------------------------------------------------------------

    private static void stations(RecipeBook.Writer r) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        HolderLookup.Provider registries = mc.level.registryAccess();
        StationAssignments stations = StationAssignments.INSTANCE;
        StationAssignments.Cost ringCost = stations.station(StationAssignments.STUMP).cellCost(3);
        r.page(new StationPages.Inlay(STUMP, Things.of(stump()), ringCost));
        Map<ResourceLocation, PageKind> other = new HashMap<>();
        Set<ResourceLocation> filed = new HashSet<>();
        for (RecipeHolder<CraftingRecipe> holder : mc.level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            try {
                StationPages.Grid grid = StationPages.Grid.of(holder, registries);
                if (grid == null) continue;   // special recipes stay in vanilla's Crafting pages
                StationAssignments.Assignment a = stations.assign(holder, registries);
                ResourceLocation rid = holder.id();
                String path = rid.getNamespace() + "/" + rid.getPath();
                boolean single = grid.used() == 1;
                boolean own = grid.side() <= CraftGrid.HAND_MAX && stations.allows(StationAssignments.HAND, holder, registries);
                if (a.station().equals(StationAssignments.HAND)) {
                    if (single) r.page(new StationPages.Hand(HAND, Paper.id("/hand/" + path), grid));
                    else r.page(stump(Paper.id("/crafting_stump/" + path), grid, false, ringCost, own));
                } else if (a.station().equals(StationAssignments.STUMP)) {
                    boolean byHand = single && !a.named();
                    r.page(stump(Paper.id("/crafting_stump/" + path), grid, byHand, ringCost, own));
                    if (byHand) r.page(new StationPages.Hand(HAND, Paper.id("/hand/" + path), grid));
                } else {
                    // a later station (workbench, carpentry bench...): its own page set, named by its station id
                    PageKind c = other.computeIfAbsent(a.station(), s -> {
                        Item icon = BuiltInRegistries.ITEM.getOptional(s).orElse(Items.STICK);
                        ResourceLocation id = Paper.id("station/" + s.getNamespace() + "/" + s.getPath());
                        PageKind cat = PageKind.of(id, Things.of(icon));
                        if (icon != Items.STICK) {
                            cat = new PageKind(id, Component.translatableWithFallback(id.toLanguageKey("recipe_kind"),
                                    icon.getDescription().getString()), cat.icon());
                            r.maker(cat, Things.of(icon));
                        }
                        otherBenches(r, cat, s);
                        return cat;
                    });
                    ResourceLocation page = Paper.id("/station/" + a.station().getPath() + "/" + path);
                    if (a.station().equals(com.cybersicilian.exile_core.crafting.StationKind.HEARTBLOOD_ALTAR.id())) {
                        r.page(new StationPages.Tray(c, page, grid, 3, 6, tr("heartblood_altar.work")));
                    } else {
                        r.page(new StationPages.Stump(c, page, grid, false, null));
                    }
                }
                filed.add(rid);
            } catch (RuntimeException e) {
                ExileCore.LOGGER.error("Ledger could not file crafting recipe {}", holder.id(), e);
            }
        }
        // vanilla's Crafting pages for the same recipes would show them twice, on a table the pack doesn't have
        r.drop(leaf -> leaf.kind().id().equals(CRAFTING) && leaf.id() != null && filed.contains(leaf.id()));
    }

    private static StationPages.Stump stump(ResourceLocation id, StationPages.Grid grid, boolean byHand,
                                            StationAssignments.Cost cost, boolean ownGrid) {
        return ownGrid ? new StationPages.OwnStump(STUMP, id, grid, byHand, cost) : new StationPages.Stump(STUMP, id, grid, byHand, cost);
    }

    // ---- by hand ------------------------------------------------------------------------------------------------

    private static void pottery(RecipeBook.Writer r) {
        for (PotteryTables.Form f : PotteryTables.forms()) r.page(new PotteryPages.Forming(CLAY_FORMING, f));
        int i = 0;
        for (PotteryTables.Firing f : PotteryTables.firings()) {
            var kind = KilnRecipes.builtOnly(f.result()) ? BUILT_KILN : PIT_KILN;
            r.page(new PotteryPages.Kiln(kind, f, i++));
        }
        i = 0;
        for (PotteryTables.Melting m : PotteryTables.meltings()) {
            PotteryPages.Crucible page = new PotteryPages.Crucible(CRUCIBLE, m, i++);
            if (!page.inputs().get(0).isEmpty()) r.page(page);   // no item in the pack is that metal yet
        }
        i = 0;
        for (PotteryTables.Casting c : PotteryTables.castings()) {
            PotteryPages.Casting page = new PotteryPages.Casting(MOULD_CASTING, c, i++);
            if (!page.outputs().isEmpty() && !page.outputs().get(0).isEmpty()) r.page(page);
        }
        PotteryPages.fuels(FIRE_FUEL).forEach(r::page);
        r.page(new PotteryPages.Charcoal(CHARCOAL_PIT));
    }

    private static void camp(RecipeBook.Writer r) {
        r.page(new CampPages.Lighting(FIRE_LIGHTING, Things.of(Items.CAMPFIRE), "campfire"));
        r.page(new CampPages.Lighting(FIRE_LIGHTING, Things.of(Items.SOUL_CAMPFIRE), "soul_campfire"));
        r.page(new CampPages.SaltPan(SALT_PAN));
        r.page(new CampPages.Stockpile(STOCKPILE));
        // campfire cooking is vanilla's recipe type, already among the library's Campfire pages; the bow drill lights it
        r.maker(CAMPFIRE_COOKING, Things.of(CampfireRegistry.BOW_DRILL.get()));
    }

    private static void alchemy(RecipeBook.Writer r) {
        for (AlchemyTables.MapEntry m : AlchemyTables.maps()) {
            for (AlchemyMap.Node n : m.map().nodes()) {
                AlchemyPages.Brew page = new AlchemyPages.Brew(ALCHEMY, m, n);
                if (page.brewable()) r.page(page);
            }
        }
        for (AlchemyTables.Salt salt : AlchemyTables.salts()) {
            AlchemyPages.Salt page = new AlchemyPages.Salt(ALCHEMY, salt);
            if (!page.inputs().get(0).isEmpty()) r.page(page);
        }
        AlchemyPages.Grind grind = new AlchemyPages.Grind(ALCHEMY);
        if (!grind.inputs().get(0).isEmpty()) r.page(grind);
        for (Map.Entry<AlchemyFinish, List<String>> f : AlchemyTables.finishes().entrySet()) {
            AlchemyPages.Finish page = new AlchemyPages.Finish(ALCHEMY_FINISH, f.getKey(), f.getValue());
            if (!page.inputs().get(0).isEmpty()) r.page(page);
        }
    }
}
