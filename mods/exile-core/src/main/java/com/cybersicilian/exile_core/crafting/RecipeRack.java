package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.multiblock.service.ServiceWork;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile.rules.CraftGrid;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.storage.PackAnimals;
import com.cybersicilian.exile_core.storage.StockpileCells;
import com.cybersicilian.exile_core.ui.board.BoardSide;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.PlayerMainInvWrapper;

/**
 * The recipe-card rack beside a stump (design: Crafting). Cards you can make now, from your inventory and the
 * storage in reach (4 blocks at Act 0, from the station file), are lit; cards one ingredient short are dimmed. Picking
 * a card lays its ingredients out on the stump's owned cells; a max pick lays out as many sets as you can afford.
 * Shaped and shapeless recipes that fit the owned cells get a card. So does a recipe of any other kind that names its
 * ingredients ({@code getIngredients}) but decides by its own {@code matches} (two stairs of one kind make a ramp): it
 * gets one card per kind in reach that its first ingredient takes, each laid out from that kind only and checked
 * against the recipe, so a mod's custom recipe joins the rack with no rack code of its own.
 */
public final class RecipeRack {
    private RecipeRack() {}

    private static final int MAX_CARDS = 120;
    static final int MAX_SETS = 64;
    /** Most cards one checked recipe gets: one per kind in reach. */
    private static final int MAX_KINDS = 32;

    /** One source slot and a snapshot of what it held when the plan was made. */
    private record Source(IItemHandler handler, int slot, ItemStack stack) {}

    /** Whole sets planned against the pool: how many, the kind each ingredient takes, and how many from each slot. */
    private record Plan(int sets, ItemStack[] kinds, Map<Long, Integer> take) {}

    private record LayoutKey(ResourceLocation station, net.minecraft.world.level.block.Block block,
                             int size, long cells, int trayPlaces) {}
    private static final RackIndex<LayoutKey, RecipeHolder<CraftingRecipe>> INDEX = new RackIndex<>();

    static final BatchRecipes HAND_GRIDS = new BatchRecipes();

    static void clearIndex() {
        INDEX.clear();
        HAND_GRIDS.clear();
        StumpWork.clearOrders();
    }

    /** Only layout and assignment are shared. Quantities, matches, actors and picks stay live. */
    private static List<RecipeHolder<CraftingRecipe>> candidates(Level level, CraftingStumpBlockEntity stump,
                                                                  CraftGrid grid, boolean tray) {
        var key = new LayoutKey(stump.station(), stump.getBlockState().getBlock(), grid.ringCap(),
                grid.bits(), tray ? stump.places() : -1);
        var manager = level.getRecipeManager();
        // The immutable byName values view changes on both apply and replaceRecipes.
        return INDEX.get(manager.getRecipes(), key, () -> manager.getAllRecipesFor(RecipeType.CRAFTING).stream()
                .filter(h -> (tray ? TrayWork.layout(h.value(), stump) : layout(h.value(), grid)) != null)
                .filter(h -> StationAssignments.INSTANCE.allows(stump.station(), h, level.registryAccess())).toList());
    }

    /** Sends the player the cards this stump can show now. */
    static void open(ServerPlayer player, CraftingStumpBlockEntity stump) {
        Level level = stump.getLevel();
        if (level == null) return;
        HolderLookup.Provider reg = level.registryAccess();
        List<Source> pool = pool(player, level, stump.getBlockPos());
        StackedContents have = new StackedContents();
        Set<Item> present = new HashSet<>();
        for (Source src : pool) account(src.stack(), have, present);
        for (ItemStack s : stump.items()) account(s, have, present);
        CraftGrid grid = usableGrid(stump);
        boolean tray = stump.kind().tray();
        List<RackPayloads.Card> ready = new ArrayList<>(), shortOne = new ArrayList<>();
        for (RecipeHolder<CraftingRecipe> h : candidates(level, stump, grid, tray)) {
            if (ready.size() >= MAX_CARDS) break;
            CraftingRecipe r = h.value();
            List<int[]> cells = tray ? TrayWork.layout(r, stump) : layout(r, grid);
            if (cells == null) continue;
            List<Ingredient> ings = ingredients(r);
            if (checked(r)) {
                for (Item kind : kinds(pool, ings.get(0))) {
                    Plan plan = plan(pool, ings, 1, kind);
                    ItemStack out = plan.sets() == 0 ? ItemStack.EMPTY : assembled(r, grid, cells, plan.kinds(), level);
                    if (!out.isEmpty()) ready.add(new RackPayloads.Card(h.id(), out, true, kind, side(r, ings, 0, kind, out, present, cells, stump.size())));
                }
                continue;
            }
            if (r.isSpecial()) continue;
            ItemStack out = r.getResultItem(reg);
            if (out.isEmpty()) continue;
            long absent = 0;   // bit k: ingredient k is nowhere in reach
            int missing = 0;
            for (int k = 0; k < ings.size() && missing <= 1; k++) {
                if (cells.get(k)[0] < 0) continue;   // the station itself, on a tray: an upgrade in place
                if (!anyPresent(ings.get(k), present)) { absent |= bit(k); missing++; }
            }
            boolean can = missing == 0 && (tray ? plan(pool, laid(ings, cells), 1, null).sets() > 0 : have.canCraft(r, null));
            if (missing == 0 && !can) absent |= bit(firstShort(pool, ings));   // there in kind, not in number
            if (missing > 1) continue;
            BoardSide slip = side(r, ings, absent, null, out, present, tray ? null : cells, stump.size());
            (can ? ready : shortOne).add(new RackPayloads.Card(h.id(), out.copy(), can, Items.AIR, slip));
        }
        List<RackPayloads.Card> cards = new ArrayList<>(ready);
        cards.addAll(shortOne);
        if (cards.size() > MAX_CARDS) cards = new ArrayList<>(cards.subList(0, MAX_CARDS));
        ToClient.send(player, new RackPayloads.Cards(stump.getBlockPos(), cards));
        // the first board stood up: how a world board is worked, on a card by it
        com.cybersicilian.exile_core.hints.ExileHints.fire(player, "exile_core:board", "rack", com.cybersicilian.exile_core.hints.HintTip.Where.of(stump.getBlockState(), stump.getBlockPos()));
    }

    /** Lays a card's ingredients out on the stump, after handing back whatever was there. */
    static void pick(ServerPlayer player, RackPayloads.Pick pick) {
        Level level = player.level();
        if (player.distanceToSqr(Vec3.atCenterOf(pick.pos())) > 64) return;
        if (level.getBlockEntity(pick.pos()) instanceof RackHost host) {
            host.pickCard(player, pick.recipe(), pick.max());
            return;
        }
        if (!(level.getBlockEntity(pick.pos()) instanceof CraftingStumpBlockEntity stump)) return;
        stump.returnAll(player);
        if (layOut(player, stump, pick.recipe(), pick.max() ? MAX_SETS : 1, pick.kind()) == 0) {
            Cue.want(player, pick.pos(), wanted(player, stump, pick.recipe()));   // not enough in reach for one set
        } else {
            if (stump.kind().tray()) stump.picked(pick.recipe());   // the tray's bill reads as the picked card first
            pulseSide(player, stump, pick.recipe());
        }
    }

    /**
     * After a card is laid out, a ghost of what it makes stands at the side nearest the player (#2677): laying out
     * crafts nothing, and the second use, on that side, is the one that does.
     */
    static void pulseSide(ServerPlayer player, CraftingStumpBlockEntity stump, ResourceLocation id) {
        Level level = player.level();
        ItemStack out = level.getRecipeManager().byKey(id)
                .map(h -> h.value().getResultItem(level.registryAccess())).orElse(ItemStack.EMPTY);
        BlockPos pos = stump.getBlockPos();
        Vec3 c = Vec3.atCenterOf(pos);
        net.minecraft.core.Direction side = net.minecraft.core.Direction.getNearest(player.getX() - c.x, 0, player.getZ() - c.z);
        Vec3 at = new Vec3(c.x + side.getStepX() * 0.62, pos.getY() + stump.kind().top() - 0.25, c.z + side.getStepZ() * 0.62);
        Cue.show(player, at, out.isEmpty() ? new ItemStack(stump.getBlockState().getBlock()) : out);
    }

    /** What would fill the first ingredient one set of this recipe can't find in reach; nothing when none is short. */
    static ItemStack[] wanted(ServerPlayer player, CraftingStumpBlockEntity stump, ResourceLocation id) {
        Level level = player.level();
        RecipeHolder<?> any = level.getRecipeManager().byKey(id).orElse(null);
        if (any == null || !(any.value() instanceof CraftingRecipe recipe)) return new ItemStack[0];
        List<Ingredient> ings = ingredients(recipe);
        int k = firstShort(pool(player, level, stump.getBlockPos()), ings);
        return k < 0 ? new ItemStack[0] : ings.get(k).getItems();
    }

    /** The first ingredient one set can't find in the pool, each taking one from it in turn; -1 when none is short. */
    private static int firstShort(List<Source> pool, List<Ingredient> ings) {
        int[] left = new int[pool.size()];
        for (int j = 0; j < left.length; j++) left[j] = pool.get(j).stack().getCount();
        for (int k = 0; k < ings.size(); k++) {
            int found = -1;
            for (int j = 0; j < left.length && found < 0; j++) if (left[j] > 0 && ings.get(k).test(pool.get(j).stack())) found = j;
            if (found < 0) return k;
            left[found]--;
        }
        return -1;
    }

    private static long bit(int k) { return k < 0 || k >= Long.SIZE ? 0 : 1L << k; }

    /** A grid slip follows the exact placement used by the ghost and the click. Trays keep their ingredient bill. */
    private static BoardSide side(CraftingRecipe r, List<Ingredient> inputs, long absent, @Nullable Item kind, ItemStack out, Set<Item> present,
                                  @Nullable List<int[]> placement, int size) {
        boolean shaped = placement == null && r instanceof ShapedRecipe;
        List<BoardSide.Cell> cells = new ArrayList<>();
        int k = 0;
        for (Ingredient ing : shaped ? r.getIngredients() : inputs) {
            if (ing.isEmpty()) { cells.add(BoardSide.Cell.GAP); continue; }
            ItemStack[] kinds = kind != null && ing.test(new ItemStack(kind)) ? new ItemStack[]{new ItemStack(kind)} : ing.getItems();
            cells.add(BoardSide.cell(kinds, 1, present::contains, (absent & bit(k++)) == 0));
        }
        List<ItemStack> results = List.of(out.copy());
        if (placement != null) return new BoardSide(size, diagram(size, placement, cells, BoardSide.Cell.GAP), results);
        return shaped ? new BoardSide(((ShapedRecipe) r).getWidth(), cells, results) : BoardSide.listed(cells, results);
    }

    /** {@link #layOut(ServerPlayer, CraftingStumpBlockEntity, ResourceLocation, int, Item)} of any kind. */
    static int layOut(ServerPlayer player, CraftingStumpBlockEntity stump, ResourceLocation id, int maxSets) {
        return layOut(player, stump, id, maxSets, Items.AIR);
    }

    /**
     * Lays up to {@code maxSets} whole sets of a recipe's ingredients onto the stump's (empty) grid, from the
     * player's inventory and the storage in reach; returns how many sets went down (0 if not even one). A checked
     * recipe is laid out from {@code kind} (air: the first kind in reach that it accepts).
     */
    static int layOut(ServerPlayer player, CraftingStumpBlockEntity stump, ResourceLocation id, int maxSets, Item kind) {
        Level level = player.level();
        RecipeHolder<?> any = level.getRecipeManager().byKey(id).orElse(null);
        if (any == null || !(any.value() instanceof CraftingRecipe recipe)) return 0;
        if (!StationAssignments.INSTANCE.allows(stump.station(), any, level.registryAccess())) return 0;
        List<int[]> cells = layout(recipe, stump);
        if (cells == null) return 0;
        List<Ingredient> ings = ingredients(recipe);
        if (stump.kind().tray()) {
            // the station standing in for itself (an upgrade in place) is laid by nobody
            ings = laid(ings, cells);
            cells = cells.stream().filter(c -> c[0] >= 0).toList();
        }

        // Plan against a snapshot of every source slot, one whole set at a time, so a short set takes nothing.
        List<Source> pool = pool(player, level, stump.getBlockPos());
        Plan plan = null;
        if (!checked(recipe)) plan = plan(pool, ings, maxSets, null);
        else for (Item k : kind == Items.AIR ? kinds(pool, ings.get(0)) : List.of(kind)) {
            Plan p = plan(pool, ings, maxSets, k);
            if (p.sets() > 0 && !assembled(recipe, stump.grid(), cells, p.kinds(), level).isEmpty()) { plan = p; break; }
        }
        if (plan == null || plan.sets() == 0) return 0;
        for (Map.Entry<Long, Integer> e : plan.take().entrySet()) {
            int k = (int) (e.getKey() >>> 32), j = (int) (e.getKey() & 0xFFFFFFFFL);
            Source src = pool.get(j);
            ItemStack got = src.handler().extractItem(src.slot(), e.getValue(), false);
            if (got.isEmpty()) continue;
            int[] cell = cells.get(k);
            ItemStack here = stump.item(cell[0], cell[1]);
            if (here.isEmpty()) stump.setItem(cell[0], cell[1], got);
            else if (ItemStack.isSameItemSameComponents(here, got)) here.grow(got.getCount());
            else player.getInventory().placeItemBackInInventory(got);
        }
        stump.changed();
        return plan.sets();
    }

    /** Every non-empty slot of every source, snapshotted. */
    private static List<Source> pool(ServerPlayer player, Level level, BlockPos pos) {
        List<Source> pool = new ArrayList<>();
        for (IItemHandler h : sources(player, level, pos)) {
            for (int i = 0; i < h.getSlots(); i++) {
                ItemStack s = h.getStackInSlot(i);
                if (!s.isEmpty()) pool.add(new Source(h, i, s.copy()));
            }
        }
        return pool;
    }

    /**
     * Plans up to {@code maxSets} whole sets, each ingredient keeping to the kind its first set took. With a
     * {@code prefer}red kind, every ingredient that accepts it takes only it.
     */
    private static Plan plan(List<Source> pool, List<Ingredient> ings, int maxSets, @Nullable Item prefer) {
        int[] left = new int[pool.size()];
        for (int j = 0; j < pool.size(); j++) left[j] = pool.get(j).stack().getCount();
        ItemStack[] kind = new ItemStack[ings.size()];
        Map<Long, Integer> take = new HashMap<>(); // (cell index << 32 | pool index) -> count
        int sets = 0;
        while (sets < maxSets) {
            int[] spare = left.clone();
            ItemStack[] chosen = kind.clone();
            List<long[]> set = new ArrayList<>();
            boolean whole = true;
            for (int k = 0; k < ings.size() && whole; k++) {
                Ingredient ing = ings.get(k);
                boolean only = prefer != null && ing.test(new ItemStack(prefer));
                int found = -1;
                for (int j = 0; j < pool.size() && found < 0; j++) {
                    ItemStack s = pool.get(j).stack();
                    if (spare[j] <= 0 || !ing.test(s) || only && !s.is(prefer)) continue;
                    if (chosen[k] != null && (!ItemStack.isSameItemSameComponents(chosen[k], s) || sets + 1 > s.getMaxStackSize())) continue;
                    found = j;
                }
                if (found < 0) whole = false;
                else {
                    spare[found]--;
                    if (chosen[k] == null) chosen[k] = pool.get(found).stack();
                    set.add(new long[]{k, found});
                }
            }
            if (!whole) break;
            left = spare;
            kind = chosen;
            for (long[] e : set) take.merge((e[0] << 32) | e[1], 1, Integer::sum);
            sets++;
        }
        return new Plan(sets, kind, take);
    }

    /** A recipe the rack can't read the shape of, which names its ingredients and decides by its own matches. */
    static boolean checked(CraftingRecipe recipe) {
        return !(recipe instanceof ShapedRecipe) && !(recipe instanceof ShapelessRecipe) && !ingredients(recipe).isEmpty();
    }

    /** The kinds in the pool an ingredient takes, in pool order, a few at most. */
    private static List<Item> kinds(List<Source> pool, Ingredient ing) {
        Set<Item> out = new java.util.LinkedHashSet<>();
        for (Source src : pool) {
            if (out.size() >= MAX_KINDS) break;
            if (ing.test(src.stack())) out.add(src.stack().getItem());
        }
        return List.copyOf(out);
    }

    /** What one set of {@code kinds} laid on {@code cells} makes, by the recipe's own rule; empty if it doesn't match. */
    private static ItemStack assembled(CraftingRecipe recipe, CraftGrid grid, List<int[]> cells, ItemStack[] kinds, Level level) {
        int size = grid.ringCap();
        List<ItemStack> items = new ArrayList<>(Collections.nCopies(size * size, ItemStack.EMPTY));
        for (int k = 0; k < kinds.length; k++) items.set(cells.get(k)[0] * size + cells.get(k)[1], kinds[k].copyWithCount(1));
        CraftingInput input = CraftingInput.of(size, size, items);
        return recipe.matches(input, level) ? recipe.assemble(input, level.registryAccess()) : ItemStack.EMPTY;
    }

    /** Where a recipe's ingredients go on these cells, in {@link #ingredients} order, or null if it can't fit. */
    @Nullable
    public static List<int[]> layout(CraftingRecipe recipe, CraftGrid grid) {
        if (recipe instanceof ShapedRecipe shaped) {
            int w = shaped.getWidth(), h = shaped.getHeight();
            String[] shape = new String[h];
            for (int r = 0; r < h; r++) {
                StringBuilder row = new StringBuilder();
                for (int c = 0; c < w; c++) row.append(shaped.getIngredients().get(r * w + c).isEmpty() ? ' ' : 'x');
                shape[r] = row.toString();
            }
            return grid.place(shape);
        }
        if (recipe instanceof ShapelessRecipe || checked(recipe)) {
            if (!(recipe instanceof ShapelessRecipe) && !recipe.canCraftInDimensions(grid.ringCap(), grid.ringCap())) return null;
            return shapeless(grid, ingredients(recipe).size());
        }
        return null;
    }

    @Nullable
    static List<int[]> shapeless(CraftGrid grid, int count) {
        if (count <= 0 || count > grid.size()) return null;
        return grid.ownedCells().subList(0, count);
    }

    /** Put filled inputs (in recipe order) at their actual coordinates, keeping gaps and offsets for display. */
    public static <T> List<T> diagram(int size, List<int[]> placement, List<T> inputs, T gap) {
        List<T> slots = new ArrayList<>(Collections.nCopies(size * size, gap));
        for (int i = 0; i < placement.size(); i++) {
            int[] cell = placement.get(i);
            slots.set(cell[0] * size + cell[1], inputs.get(i));
        }
        return slots;
    }

    private static CraftGrid usableGrid(CraftingStumpBlockEntity stump) {
        return new CraftGrid(stump.size(), stump.usableCells());
    }

    /** The station's layout for a recipe: a tray's places ({@link TrayWork#layout}) or the grid's cells. */
    @Nullable
    public static List<int[]> layout(CraftingRecipe recipe, CraftingStumpBlockEntity stump) {
        return stump.kind().tray() ? TrayWork.layout(recipe, stump) : layout(recipe, usableGrid(stump));
    }

    /** The ingredients someone lays: all but the one a tray station stands in for itself ({-1, -1} in {@code cells}). */
    static List<Ingredient> laid(List<Ingredient> ings, List<int[]> cells) {
        List<Ingredient> out = new ArrayList<>();
        for (int k = 0; k < ings.size(); k++) if (cells.get(k)[0] >= 0) out.add(ings.get(k));
        return out;
    }

    /** The recipe's filled slots, in reading order (empty pattern slots skipped). */
    public static List<Ingredient> ingredients(CraftingRecipe recipe) {
        List<Ingredient> out = new ArrayList<>();
        for (Ingredient i : recipe.getIngredients()) if (!i.isEmpty()) out.add(i);
        return out;
    }

    /**
     * The player's own inventory, then the station's own shelf, then every container within the station's reach (grown by the storage ladder,
     * {@code NearbyReach}) and, at a stump or workbench in a carpenter's shop, every shelf of the shop
     * ({@link StationRooms}: the carpenter's shop, #1187; the Arcana study, #1185), each once (a double chest once), then the
     * packs of pack animals within it, then the stockpiles there, top layer first (#270), then the parts pouches lying in
     * any of those: the same storage {@code NearbyStorage} reads, so there is one craft-from-nearby rule.
     */
    static List<IItemHandler> sources(ServerPlayer player, Level level, BlockPos pos) {
        net.minecraft.resources.ResourceLocation station = level.getBlockEntity(pos) instanceof CraftingStumpBlockEntity be
                ? be.station() : StationAssignments.STUMP;
        // the station's own reach, or more where the storage ladder around it grows it
        int reach = Math.max(StationAssignments.INSTANCE.station(station).reach(),
                com.cybersicilian.exile_core.storage.nearby.NearbyReach.INSTANCE.at(level, pos));
        List<IItemHandler> out = new ArrayList<>();
        out.add(new PlayerMainInvWrapper(player.getInventory()));
        IItemHandler own = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);   // a bench's shelf
        if (own != null) out.add(own);
        Set<BlockPos> places = new LinkedHashSet<>();
        BlockPos min = pos.offset(-reach, -reach, -reach), max = pos.offset(reach, reach, reach);
        if (level instanceof net.minecraft.server.level.ServerLevel server) {
            places.addAll(com.cybersicilian.exile_core.storage.LoadedStorage.positions(server, min, max));
            places.remove(pos);
        } else {
            for (BlockPos q : BlockPos.betweenClosed(min, max)) {
                if (!q.equals(pos) && level.getBlockEntity(q) != null) places.add(q.immutable());
            }
        }
        if (station.equals(StationKind.GRAND_ASSEMBLY_TABLE.id()) && level instanceof net.minecraft.server.level.ServerLevel server)
            ServiceWork.shelves(server, pos, reach, places);
        places.addAll(StationRooms.shelves(level, pos));   // a shop's or study's shelves, however far along the room (#1187, #1185)
        // A home chest can supply a card even when the station's ordinary reach is shorter.
        com.cybersicilian.exile_core.skills.HomeChests.supply(player, pos, places, out);
        Set<BlockPos> skip = new HashSet<>();
        for (BlockPos at : places) {
            if (skip.contains(at)) continue;
            BlockState state = level.getBlockState(at);
            if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                skip.add(at.relative(ChestBlock.getConnectedDirection(state)));
            }
            IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, at, null);
            if (h != null) out.add(h);
        }
        out.addAll(PackAnimals.handlers(level, min, max));
        out.add(StockpileCells.in(level, min, max));
        // Parts pouches, carried or lying in any of these, give their screws and gems up too (Ian, 2026-12-06).
        return com.cybersicilian.exile_core.storage.pouch.Pouches.withPouches(out);
    }

    private static void account(ItemStack s, StackedContents have, Set<Item> present) {
        if (s.isEmpty()) return;
        have.accountStack(s);
        present.add(s.getItem());
    }

    private static boolean anyPresent(Ingredient ing, Set<Item> present) {
        for (ItemStack s : ing.getItems()) if (present.contains(s.getItem())) return true;
        return false;
    }
}
