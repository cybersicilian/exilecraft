package com.cybersicilian.exile_core.compat.ae2;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.StackWithBounds;
import appeng.integration.abstraction.ItemListMod;
import appeng.integration.abstraction.ItemListModAdapter;
import appeng.integration.modules.itemlists.CraftingHelper;
import appeng.integration.modules.itemlists.DropTargets;
import appeng.integration.modules.itemlists.EncodingHelper;
import appeng.integration.modules.itemlists.ItemPredicates;
import appeng.core.localization.ItemModText;
import appeng.menu.SlotSemantics;
import appeng.menu.me.common.GridInventoryEntry;
import appeng.menu.me.common.IClientRepo;
import appeng.menu.me.common.MEStorageMenu;
import appeng.menu.me.items.CraftingTermMenu;
import appeng.menu.me.items.PatternEncodingTermMenu;
import appeng.util.CraftingRecipeUtil;
import com.cybersicilian.exile_core.ledger.client.LedgerRecipes;
import com.cybersicilian.exile_core.recipes.FluidThing;
import com.cybersicilian.exile_core.recipes.ItemThing;
import com.cybersicilian.exile_core.recipes.Leaf;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.Thing;
import com.cybersicilian.exile_core.recipes.Things;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/** Applied Energistics' screens and the Ledger: a recipe laid out at a terminal or encoded as a pattern, and filters sketched. */
public final class Ae2Screens implements RecipeBook.Screens {
    private Ae2Screens() {}

    /** Client setup, when the mod is here. */
    public static void init() {
        RecipeBook.add(Ae2Pages::write);
        RecipeBook.source(new Ae2Pages.Facades());
        RecipeBook.hide(ItemPredicates::shouldBeHidden);
        RecipeBook.screens(new Ae2Screens());
        ItemListMod.setAdapter(new ItemListModAdapter() {
            @Override
            public boolean isEnabled() { return true; }

            @Override
            public String getShortName() { return Component.translatable("exile_core.ledger.tab.catalogue").getString(); }

            @Override
            public String getSearchText() { return LedgerRecipes.search(); }

            @Override
            public void setSearchText(String text) { LedgerRecipes.search(text == null ? "" : text); }
        });
    }

    @Nullable
    private static GenericStack stack(Thing t, long amount) {
        if (!t.stack().isEmpty()) return new GenericStack(AEItemKey.of(t.stack()), amount);
        return t.fluid().isEmpty() ? null : new GenericStack(AEFluidKey.of(t.fluid()), amount);
    }

    @Nullable
    private static Thing thing(GenericStack s) {
        if (s.what() instanceof AEItemKey item) return ItemThing.of(item.toStack());
        return s.what() instanceof AEFluidKey fluid ? FluidThing.of(fluid.toStack(1)) : null;
    }

    @Override
    public Thing under(Screen screen, double mx, double my) {
        StackWithBounds s = screen instanceof AEBaseScreen<?> ae ? ae.getStackUnderMouse(mx, my) : null;
        return s == null ? null : thing(s.stack());
    }

    @Override
    public List<RecipeBook.Target> targets(Screen screen, Thing t) {
        GenericStack s = screen instanceof AEBaseScreen<?> ? stack(t, 1) : null;
        if (s == null) return List.of();
        return DropTargets.getTargets((AEBaseScreen<?>) screen).stream().filter(d -> d.canDrop(s)).map(d -> {
            Rect2i at = d.area();
            return new RecipeBook.Target(at.getX(), at.getY(), at.getWidth(), at.getHeight(), () -> d.drop(s));
        }).toList();
    }

    @Override
    public boolean crafts(AbstractContainerScreen<?> screen) { return screen.getMenu() instanceof CraftingTermMenu; }

    @Override
    public List<Thing> holds(AbstractContainerScreen<?> screen) {
        IClientRepo repo = screen.getMenu() instanceof MEStorageMenu menu ? menu.getClientRepo() : null;
        if (repo == null) return List.of();
        return repo.getAllEntries().stream().filter(e -> e.getStoredAmount() > 0)
                .map(e -> thing(new GenericStack(e.getWhat(), 1)) instanceof Thing t ? t.times(e.getStoredAmount()) : null).filter(Objects::nonNull).toList();
    }

    @Override
    public Leaf.Fill fill(AbstractContainerScreen<?> screen, Leaf leaf) {
        RecipeHolder<?> holder = leaf.id() == null ? null : Minecraft.getInstance().level.getRecipeManager().byKey(leaf.id()).orElse(null);
        boolean crafting = holder != null && holder.value() instanceof CraftingRecipe;
        if (screen.getMenu() instanceof PatternEncodingTermMenu menu) return new Encode(menu, leaf, crafting ? holder : null);
        return crafting && screen.getMenu() instanceof CraftingTermMenu menu ? new Lay(menu, holder) : null;
    }

    @Override
    public Runnable patterns(AbstractContainerScreen<?> screen, List<Leaf> leaves) {
        if (!(screen.getMenu() instanceof PatternEncodingTermMenu menu)) return null;
        IClientRepo repo = menu.getClientRepo();
        Set<Object> have = repo == null ? Set.of() : repo.getAllEntries().stream().filter(GridInventoryEntry::isCraftable).map(GridInventoryEntry::getWhat).collect(Collectors.toSet());
        List<Leaf> wanted = leaves.stream().filter(l -> l.outputs().stream().filter(o -> !o.isEmpty()).map(o -> stack(o.first(), 1))
                .noneMatch(o -> o == null || have.contains(o.what()))).toList();
        return () -> Patterns.begin(menu, wanted.stream().map(l -> fill(screen, l)).filter(f -> f != null && f.ready()).toList());
    }

    /** A pattern of each of a list, one hand's work after another: laid out, encoded, taken. */
    private static final class Patterns {
        private static final int EVERY = 4;
        private static final Deque<Runnable> WORK = new ArrayDeque<>();
        private static PatternEncodingTermMenu at;
        private static int wait;
        private static boolean listening;

        static void begin(PatternEncodingTermMenu menu, List<Leaf.Fill> all) {
            at = menu;
            WORK.clear();
            for (Leaf.Fill f : all) {
                WORK.add(() -> {
                    if (menu.getSlots(SlotSemantics.ENCODED_PATTERN).stream().anyMatch(s -> s.hasItem())) {
                        clear();
                        return;
                    }
                    f.go(false);
                });
                // Expanded recipes are encoded directly by the server. Never encode a stale ghost grid over one.
                if (!(f instanceof Encode encode && encode.expanded())) WORK.add(menu::encode);
                WORK.add(() -> menu.getSlots(SlotSemantics.ENCODED_PATTERN).stream().findFirst().ifPresent(s -> {
                    Minecraft mc = Minecraft.getInstance();
                    mc.gameMode.handleInventoryMouseClick(menu.containerId, s.index, 0, ClickType.QUICK_MOVE, mc.player);
                }));
            }
            if (!listening) {
                NeoForge.EVENT_BUS.addListener(Patterns::tick);
                NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> clear());
                listening = true;
            }
        }

        private static void clear() {
            WORK.clear();
            at = null;
            wait = 0;
        }

        private static void tick(ClientTickEvent.Post e) {
            if (at == null || ++wait < EVERY) return;
            wait = 0;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.player.containerMenu != at || WORK.isEmpty()) {
                clear();
                return;
            }
            WORK.remove().run();
            if (WORK.isEmpty()) clear();
        }
    }

    private static boolean fits(@Nullable RecipeHolder<?> r) { return r == null || r.value().canCraftInDimensions(3, 3); }

    /** A pattern of it: of a crafting recipe, else of what goes in and what comes out. */
    private record Encode(PatternEncodingTermMenu menu, Leaf leaf, @Nullable RecipeHolder<?> crafting) implements Leaf.Fill {
        boolean expanded() { return AssemblyPattern.supports(crafting); }

        @Override
        public boolean ready() { return (fits(crafting) || expanded()) && !leaf.inputs().isEmpty(); }

        @Override
        public List<Component> why() {
            if (expanded()) return List.of(Component.translatable("exile_core.assembly_pattern.encode"));
            return fits(crafting) ? List.of() : List.of(ItemModText.RECIPE_TOO_LARGE.text());
        }

        @Override
        public void go(boolean most) {
            if (expanded()) {
                PacketDistributor.sendToServer(new AssemblyEncoder.Encode(menu.containerId, crafting.id()));
            } else if (crafting != null && EncodingHelper.isSupportedCraftingRecipe(crafting.value())) {
                List<List<GenericStack>> in = CraftingRecipeUtil.ensure3by3CraftingMatrix(crafting.value()).stream()
                        .map(i -> Arrays.stream(i.getItems()).map(GenericStack::fromItemStack).filter(Objects::nonNull).toList()).toList();
                EncodingHelper.encodeCraftingRecipe(menu, crafting, in, s -> true);
            } else {
                EncodingHelper.encodeProcessingRecipe(menu, leaf.inputs().stream().filter(i -> !i.isEmpty()).map(Encode::all).toList(),
                        leaf.outputs().stream().filter(o -> !o.isEmpty()).map(o -> stack(o.first(), o.amount())).filter(Objects::nonNull).toList());
            }
        }

        private static List<GenericStack> all(Things t) { return t.options().stream().map(o -> stack(o, t.amount())).filter(Objects::nonNull).toList(); }
    }

    /** The crafting terminal's grid, from the network. */
    private record Lay(CraftingTermMenu menu, RecipeHolder<?> recipe) implements Leaf.Fill {
        private Map<Integer, Ingredient> cells() {
            List<Ingredient> in = recipe.value().getIngredients();
            int wide = recipe.value() instanceof ShapedRecipe s ? s.getWidth() : 3;
            Map<Integer, Ingredient> out = new HashMap<>();
            for (int i = 0; i < in.size(); i++) if (!in.get(i).isEmpty()) out.put(i / wide * 3 + i % wide, in.get(i));
            return out;
        }

        @Override
        public boolean ready() { return fits(recipe) && menu.findMissingIngredients(cells()).missingSlots().size() < cells().size(); }

        @Override
        public List<Component> why() {
            if (!fits(recipe)) return List.of(ItemModText.RECIPE_TOO_LARGE.text());
            var missing = menu.findMissingIngredients(cells());
            if (missing.missingSlots().size() == cells().size()) return List.of(ItemModText.NO_ITEMS.text());
            if (missing.anyMissing()) return List.of(ItemModText.MISSING_ITEMS.text());
            return missing.anyCraftable() ? List.of(ItemModText.CTRL_CLICK_TO_CRAFT.text()) : List.of();
        }

        @Override
        public void go(boolean most) { CraftingHelper.performTransfer(menu, recipe.id(), recipe.value(), Screen.hasControlDown()); }
    }
}
