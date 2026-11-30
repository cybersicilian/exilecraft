package com.cybersicilian.exile_core.compat.emi;

import static com.cybersicilian.exile_core.compat.emi.ExileEmi.*;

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
import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import com.cybersicilian.exile_core.pottery.PotteryTables;
import com.cybersicilian.exile_core.storage.StockpileRegistry;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.recipe.VanillaEmiRecipeCategories;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * Exile Core in EMI: a category for every hands-on process the pack has, so the recipe viewer explains the world
 * rather than a crafting table that isn't there. Crafting recipes are filed under the station that makes them; the
 * By hand processes (clay forming, the pit kiln, fuel as heat, the charcoal pit, the crucible and moulds, lighting a
 * fire, the salt pan, stockpiles) and the cauldron's brews and the Cook's Table's dishes each get their own pages.
 * Items in {@code #c:hidden_from_recipe_viewers} (the progression's cuts: the vanilla crafting table, vanilla gear,
 * coin minting) stay out, and so do recipes that only make them.
 *
 * <p>The tables are server data; a remote client gets them from {@code viewer/ViewerTables}, which reloads EMI.
 */
@EmiEntrypoint
public final class ExileEmiPlugin implements EmiPlugin {
    public static final TagKey<Item> HIDDEN = itemTag("c:hidden_from_recipe_viewers");

    public static final EmiRecipeCategory HAND = category(id("hand"), HAND_ICON);
    public static final EmiRecipeCategory STUMP = category(id("crafting_stump"), EmiStack.of(stump()));
    public static final EmiRecipeCategory CLAY_FORMING = category(id("clay_forming"), EmiStack.of(Items.CLAY_BALL));
    public static final EmiRecipeCategory PIT_KILN = category(id("pit_kiln"), blockIcon(PotteryRegistry.PIT_KILN.get()));
    public static final EmiRecipeCategory FIRE_FUEL = category(id("fire_fuel"), EmiTexture.FULL_FLAME);
    public static final EmiRecipeCategory CHARCOAL_PIT = category(id("charcoal_pit"), EmiStack.of(PotteryRegistry.CHARCOAL_PILE_ITEM.get()));
    public static final EmiRecipeCategory CRUCIBLE = category(id("crucible"), EmiStack.of(PotteryRegistry.CRUCIBLE_ITEM.get()));
    public static final EmiRecipeCategory MOULD_CASTING = category(id("mould_casting"), EmiStack.of(PotteryRegistry.PICK_HEAD_MOULD_ITEM.get()));
    public static final EmiRecipeCategory FIRE_LIGHTING = category(id("fire_lighting"), EmiStack.of(CampfireRegistry.BOW_DRILL.get()));
    public static final EmiRecipeCategory SALT_PAN = category(id("salt_pan"), EmiStack.of(CampfireRegistry.SALT_PAN_ITEM.get()));
    public static final EmiRecipeCategory STOCKPILE = category(id("stockpile"), EmiStack.of(Items.STICK));
    public static final EmiRecipeCategory ALCHEMY = category(id("alchemy"), EmiStack.of(AlchemyRegistry.CAULDRON_ITEM.get()));
    public static final EmiRecipeCategory ALCHEMY_FINISH = category(id("alchemy_finish"), EmiStack.of(AlchemyRegistry.BENCH_ITEM.get()));
    public static final EmiRecipeCategory COOKS_TABLE = category(id("cooks_table"), EmiStack.of(ExileFood.COOKS_TABLE_ITEM.get()));

    private static Item stump() {
        DeferredBlock<?> oak = CraftingRegistry.STUMPS.get("oak");
        return oak != null ? oak.get().asItem() : Items.OAK_LOG;
    }

    private static final List<EmiRecipeCategory> CATEGORIES = List.of(HAND, STUMP, CLAY_FORMING, PIT_KILN, FIRE_FUEL,
            CHARCOAL_PIT, CRUCIBLE, MOULD_CASTING, FIRE_LIGHTING, SALT_PAN, STOCKPILE, ALCHEMY, ALCHEMY_FINISH, COOKS_TABLE);

    @Override
    public void register(EmiRegistry registry) {
        CATEGORIES.forEach(registry::addCategory);
        workstations(registry);
        safely("guide", () -> GuidePages.register(registry, CATEGORIES));   // first, so each guide leads its category
        safely("stations", () -> stations(registry));
        safely("pottery", () -> pottery(registry));
        safely("camp", () -> camp(registry));
        safely("alchemy", () -> alchemy(registry));
        safely("kitchen", () -> KitchenRecipes.INSTANCE.all().forEach(r -> registry.addRecipe(new KitchenPages.Dish(COOKS_TABLE, r))));
        safely("workshops", () -> workshops(registry));
        hide(registry);
        safely("inventory", () -> InventoryEmi.register(registry));
    }

    /** One page set per workshop table (docs/workshops.md); the kitchen's are the Cook's Table pages above. */
    private static void workshops(EmiRegistry registry) {
        Workshops.TABLE_ITEMS.forEach((domain, item) -> {
            EmiStack table = EmiStack.of(item.get());
            EmiRecipeCategory cat = category(id("workshop_" + domain), table);
            registry.addCategory(cat);
            registry.addWorkstation(cat, table);
            WorkshopRecipes.WORKSHOPS.all(domain).forEach(r -> registry.addRecipe(
                    new KitchenPages.Dish(cat, r, item.get().getDefaultInstance(), "workshop/" + domain + "/")));
        });
    }

    private static void safely(String what, Runnable step) {
        try {
            step.run();
        } catch (RuntimeException e) {
            ExileCore.LOGGER.error("EMI: could not add the {} pages", what, e);
        }
    }

    private static void workstations(EmiRegistry r) {
        CraftingRegistry.STUMP_ITEMS.values().forEach(i -> {
            r.addWorkstation(STUMP, EmiStack.of(i.get()));
            // special grid recipes (dyeing, map copying) stay in EMI's own Crafting pages; the stump makes them
            r.addWorkstation(VanillaEmiRecipeCategories.CRAFTING, EmiStack.of(i.get()));
        });
        // the bigger grid stations also make the stump's recipes (exile/stations "also"); their own pages are by station
        CraftingRegistry.STATION_ITEMS.values().forEach(i -> r.addWorkstation(STUMP, EmiStack.of(i.get())));
        r.addWorkstation(CLAY_FORMING, EmiIngredient.of(PotteryRegistry.CLAY));
        r.addWorkstation(PIT_KILN, EmiIngredient.of(PotteryRegistry.KINDLING));
        r.addWorkstation(FIRE_FUEL, EmiStack.of(Items.CAMPFIRE));
        r.addWorkstation(FIRE_FUEL, EmiStack.of(PotteryRegistry.CRUCIBLE_ITEM.get()));
        r.addWorkstation(CHARCOAL_PIT, EmiIngredient.of(PotteryRegistry.IGNITERS));
        r.addWorkstation(CRUCIBLE, EmiStack.of(PotteryRegistry.CRUCIBLE_ITEM.get()));
        for (var m : List.of(PotteryRegistry.PICK_HEAD_MOULD_ITEM, PotteryRegistry.AXE_HEAD_MOULD_ITEM,
                PotteryRegistry.BLADE_MOULD_ITEM, PotteryRegistry.INGOT_MOULD_ITEM)) {
            r.addWorkstation(MOULD_CASTING, EmiStack.of(m.get()));
        }
        r.addWorkstation(FIRE_LIGHTING, EmiStack.of(CampfireRegistry.BOW_DRILL.get()));
        r.addWorkstation(SALT_PAN, EmiStack.of(CampfireRegistry.SALT_PAN_ITEM.get()));
        r.addWorkstation(STOCKPILE, EmiIngredient.of(StockpileRegistry.CORDAGE));
        r.addWorkstation(ALCHEMY, EmiStack.of(AlchemyRegistry.CLAY_CAULDRON_ITEM.get()));
        r.addWorkstation(ALCHEMY, EmiStack.of(AlchemyRegistry.CAULDRON_ITEM.get()));
        for (var tool : List.of(AlchemyRegistry.PADDLE, AlchemyRegistry.LADLE, AlchemyRegistry.BELLOWS)) {
            r.addWorkstation(ALCHEMY, EmiStack.of(tool.get()));
        }
        r.addWorkstation(ALCHEMY, EmiStack.of(AlchemyRegistry.MORTAR.get()));
        r.addWorkstation(ALCHEMY_FINISH, EmiStack.of(AlchemyRegistry.BENCH_ITEM.get()));
        r.addWorkstation(COOKS_TABLE, EmiStack.of(ExileFood.COOKS_TABLE_ITEM.get()));
    }

    // ---- crafting, by station -----------------------------------------------------------------------------------

    private static void stations(EmiRegistry r) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        HolderLookup.Provider registries = mc.level.registryAccess();
        StationAssignments stations = StationAssignments.INSTANCE;
        StationAssignments.Cost ringCost = stations.station(StationAssignments.STUMP).cellCost(3);
        r.addRecipe(new StationPages.Inlay(STUMP, EmiStack.of(stump()), ringCost));
        Map<ResourceLocation, EmiRecipeCategory> other = new HashMap<>();
        Set<ResourceLocation> filed = new HashSet<>();
        for (RecipeHolder<CraftingRecipe> holder : r.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            StationPages.Grid grid = StationPages.Grid.of(holder, registries);
            if (grid == null) continue;   // special recipes stay in EMI's Crafting pages
            StationAssignments.Assignment a = stations.assign(holder, registries);
            ResourceLocation rid = holder.id();
            String path = rid.getNamespace() + "/" + rid.getPath();
            boolean single = grid.used() == 1;
            boolean own = stations.allows(StationAssignments.HAND, holder, registries);   // EMI may fill your own grid
            if (a.station().equals(StationAssignments.HAND)) {
                if (single) r.addRecipe(new StationPages.Hand(HAND, id("/hand/" + path), grid));
                else r.addRecipe(stump(id("/crafting_stump/" + path), grid, false, ringCost, own));
            } else if (a.station().equals(StationAssignments.STUMP)) {
                boolean byHand = single && !a.named();
                r.addRecipe(stump(id("/crafting_stump/" + path), grid, byHand, ringCost, own));
                if (byHand) r.addRecipe(new StationPages.Hand(HAND, id("/hand/" + path), grid));
            } else {
                // a later station (workbench, carpentry bench...): its own page set, named by its station id
                EmiRecipeCategory c = other.computeIfAbsent(a.station(), s -> {
                    Item icon = BuiltInRegistries.ITEM.getOptional(s).orElse(Items.STICK);
                    EmiRecipeCategory cat = category(id("station/" + s.getNamespace() + "/" + s.getPath()), EmiStack.of(icon));
                    r.addCategory(cat);
                    if (icon != Items.STICK) r.addWorkstation(cat, EmiStack.of(icon));
                    return cat;
                });
                r.addRecipe(new StationPages.Stump(c, id("/station/" + a.station().getPath() + "/" + path), grid, false, null));
            }
            filed.add(rid);
        }
        // EMI's own Crafting pages for the same recipes would show them twice, on a table the pack doesn't have
        r.removeRecipes(e -> e.getCategory() == VanillaEmiRecipeCategories.CRAFTING && e.getId() != null && filed.contains(e.getId()));
    }

    private static StationPages.Stump stump(ResourceLocation id, StationPages.Grid grid, boolean byHand,
                                            StationAssignments.Cost cost, boolean ownGrid) {
        return ownGrid ? new StationPages.OwnStump(STUMP, id, grid, byHand, cost) : new StationPages.Stump(STUMP, id, grid, byHand, cost);
    }

    // ---- by hand ------------------------------------------------------------------------------------------------

    private static void pottery(EmiRegistry r) {
        for (PotteryTables.Form f : PotteryTables.forms()) r.addRecipe(new PotteryPages.Forming(CLAY_FORMING, f));
        int i = 0;
        for (PotteryTables.Firing f : PotteryTables.firings()) r.addRecipe(new PotteryPages.Kiln(PIT_KILN, f, i++));
        i = 0;
        for (PotteryTables.Melting m : PotteryTables.meltings()) {
            PotteryPages.Crucible page = new PotteryPages.Crucible(CRUCIBLE, m, i++);
            if (!page.getInputs().get(0).isEmpty()) r.addRecipe(page);   // no item in the pack is that metal yet
        }
        i = 0;
        for (PotteryTables.Casting c : PotteryTables.castings()) {
            PotteryPages.Casting page = new PotteryPages.Casting(MOULD_CASTING, c, i++);
            if (!page.getOutputs().isEmpty() && !page.getOutputs().get(0).isEmpty()) r.addRecipe(page);
        }
        PotteryPages.fuels(FIRE_FUEL).forEach(r::addRecipe);
        r.addRecipe(new PotteryPages.Charcoal(CHARCOAL_PIT));
    }

    private static void camp(EmiRegistry r) {
        r.addRecipe(new CampPages.Lighting(FIRE_LIGHTING, EmiStack.of(Items.CAMPFIRE), "campfire"));
        r.addRecipe(new CampPages.Lighting(FIRE_LIGHTING, EmiStack.of(Items.SOUL_CAMPFIRE), "soul_campfire"));
        r.addRecipe(new CampPages.SaltPan(SALT_PAN));
        r.addRecipe(new CampPages.Stockpile(STOCKPILE));
        // campfire cooking is vanilla's recipe type, already in EMI's Campfire pages; the bow drill lights it
        r.addWorkstation(VanillaEmiRecipeCategories.CAMPFIRE_COOKING, EmiStack.of(CampfireRegistry.BOW_DRILL.get()));
    }

    private static void alchemy(EmiRegistry r) {
        for (AlchemyTables.MapEntry m : AlchemyTables.maps()) {
            for (AlchemyMap.Node n : m.map().nodes()) {
                AlchemyPages.Brew page = new AlchemyPages.Brew(ALCHEMY, m, n);
                if (page.brewable()) r.addRecipe(page);
            }
        }
        for (AlchemyTables.Salt salt : AlchemyTables.salts()) {
            AlchemyPages.Salt page = new AlchemyPages.Salt(ALCHEMY, salt);
            if (!page.getInputs().get(0).isEmpty()) r.addRecipe(page);
        }
        AlchemyPages.Grind grind = new AlchemyPages.Grind(ALCHEMY);
        if (!grind.getInputs().get(0).isEmpty()) r.addRecipe(grind);
        for (Map.Entry<AlchemyFinish, List<String>> f : AlchemyTables.finishes().entrySet()) {
            AlchemyPages.Finish page = new AlchemyPages.Finish(ALCHEMY_FINISH, f.getKey(), f.getValue());
            if (!page.getInputs().get(0).isEmpty()) r.addRecipe(page);
        }
    }

    // ---- what stays hidden --------------------------------------------------------------------------------------

    private static void hide(EmiRegistry r) {
        r.removeEmiStacks(s -> !s.getItemStack().isEmpty() && s.getItemStack().is(HIDDEN));
        r.removeRecipes(ExileEmiPlugin::onlyMakesHidden);
    }

    /** A recipe whose every output is hidden (a cut item) teaches nothing; drop it. */
    private static boolean onlyMakesHidden(EmiRecipe recipe) {
        List<EmiStack> out = recipe.getOutputs();
        if (out.isEmpty()) return false;
        for (EmiStack s : out) {
            if (s.getItemStack().isEmpty() || !s.getItemStack().is(HIDDEN)) return false;
        }
        return true;
    }
}
