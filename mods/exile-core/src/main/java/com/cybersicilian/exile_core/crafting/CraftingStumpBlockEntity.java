package com.cybersicilian.exile_core.crafting;


import com.cybersicilian.exile_core.skills.Teaching;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.part.Shows;
import com.cybersicilian.exile_core.storage.Shelf;
import com.cybersicilian.exile.rules.CraftGrid;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.SkillPassives;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A crafting stump's state: the cells it owns (a {@link CraftGrid} capped at ring 3, kept on the item when the stump is
 * broken), the items laid on its 3x3 grid, and what that layout makes now (worked out on the server, sent to the
 * client so the renderer can float it over the grid). A recipe matches only through items on owned cells, so its
 * shape fits the cells the stump owns by construction. A bench also keeps the {@link Shelf} under its top, drawn
 * where its things stand ({@link Shows}).
 */
public final class CraftingStumpBlockEntity extends BlockEntity implements KeepsState, Shows, com.cybersicilian.exile_core.work.Workable.Station,
        com.cybersicilian.exile_core.multiblock.panel.MachineHost.Hosted {
    @Override
    public java.util.Set<String> spilledKeys() { return java.util.Set.of("Items", "result", Shelf.KEY); }

    /** The station's kind sets the cap (design: The grid): a stump tops out at 3x3, a grand assembly table at 6x6. */
    private final StationKind kind;
    private final int size;
    private final long start;

    private long cells;
    /**
     * Cells a town inlaid free for its order ({@link #inlayFor}), and the spot they were given at (#2802): they belong to
     * that spot, so they never travel on the item when the station is broken, and a station carried off the spot sheds them.
     */
    private long free;
    @Nullable
    private BlockPos freeAt;
    private final NonNullList<ItemStack> items;
    /** The shelf under a bench's top, or null for a stump or the prep table. */
    @Nullable
    private final Shelf shelf;
    private ItemStack result = ItemStack.EMPTY;
    /** The last recipe worked here, so a sneak-use on a bare grid can work another batch of it. */
    @Nullable
    private net.minecraft.resources.ResourceLocation last;
    /** One batch never makes more than this many crafts (four stacks of most things). */
    static final int BATCH_CAP = 256;
    /**
     * Counts finished crafts, for the client only (sent in the update tag, never saved): when it changes the
     * renderer lifts the last-seen grid items into the result (crafting/client/StumpRenderer).
     */
    private int crafts;
    /** Game time the stump was cut from its log, and the ticks its top then takes nothing ({@link #cutNow}). */
    private long cutAt;
    private static final int CUT_REST = 10;
    /**
     * A tray station's places as its tier stands now (docs/crafting-stations.md): worked out on the server
     * ({@link #refreshTier}) and sent, so the client draws and hits the same places.
     */
    private int places;
    /**
     * A laddered grid station's ring as its tier stands now (docs/crafting-stations.md; Ian, 2026-12-03: "the crafting
     * grid can still be used"): cells past it stay inlaid but lie idle until the tier stands again. Sent like places.
     */
    private int tierRing;
    /** Strokes of work on the tray's current set, and the recipe they were for (never saved: a set starts over). */
    private int strokes;
    @Nullable
    private net.minecraft.resources.ResourceLocation stroking;

    public CraftingStumpBlockEntity(BlockPos pos, BlockState state) {
        super(CraftingRegistry.STUMP_BE.get(), pos, state);
        kind = CraftingStumpBlock.kind(state);
        size = kind.cap();
        start = CraftGrid.startBits(size);
        cells = start;
        items = NonNullList.withSize(size * size, ItemStack.EMPTY);
        shelf = kind.shelf() == null ? null : new Shelf(kind.shelf(), this::synced);
        places = kind.tray() ? 4 : 0;
        tierRing = size;
    }

    /** A tray station's places now (its tier's), or 0 for a grid station. */
    public int places() { return kind.tray() ? Math.min(places, items.size()) : 0; }

    /** A grid station's ring as its tier stands now (its full size off a ladder). */
    public int tierRing() { return kind.tray() ? 0 : Math.min(tierRing, size); }

    /**
     * Reads the tier the station stands at (its ladder, block, multiblock parts and workroom: crafting/tier) and
     * sends its places, or a grid's ring, when they changed. A place or cell past the new count keeps what lies on it.
     */
    public void refreshTier() {
        if (level == null || level.isClientSide) return;
        var standing = com.cybersicilian.exile_core.crafting.tier.StationTiers.at(level, worldPosition, station());
        StationPanel.refreshSlate(this, standing);   // the slate's gauges in the world (#2589)
        if (kind.tray()) {
            int now = standing.map(s -> s.tier().places()).orElse(places);
            if (now != places) {
                places = now;
                synced();
            }
            return;
        }
        int ring = standing.map(s -> Math.min(size, s.tier().ring())).orElse(size);
        if (ring != tierRing) {
            tierRing = ring;
            synced();
        }
    }

    /** One more stroke on the set for {@code recipe}; a different recipe starts the count over. Returns the count. */
    int stroked(net.minecraft.resources.ResourceLocation recipe) {
        if (!recipe.equals(stroking)) {
            stroking = recipe;
            strokes = 0;
        }
        return ++strokes;
    }

    /** A card picked on the rack: on a tray, the bill reads as this recipe first when several share it. */
    void picked(net.minecraft.resources.ResourceLocation recipe) {
        last = recipe;
        changed();
    }

    void resetStrokes() {
        strokes = 0;
        stroking = null;
    }

    /** Empties the tray and shelf before an upgrade in place swaps the block (TrayWork carries them over). */
    void emptyForUpgrade() {
        Collections.fill(items, ItemStack.EMPTY);
        if (shelf != null) shelf.clearContent();
    }

    /** The shelf under a bench's top, or null. */
    @Nullable
    public Shelf shelf() { return shelf; }

    @Override
    public List<Shown> shown() { return shelf == null ? List.of() : shelf.shown(); }

    public StationKind kind() { return kind; }

    /** The station its recipes are assigned to ({@code exile/stations}). */
    public net.minecraft.resources.ResourceLocation station() { return kind.id(); }

    /** The station file this block works by (the stump's, the prep table's, a bench's). */
    public net.minecraft.resources.ResourceLocation stationId() { return kind.id(); }

    /** The grid's side when fully inlaid. */
    public int size() { return size; }

    public CraftGrid grid() { return new CraftGrid(size, cells); }

    /** The cells a recipe may use now. Higher inlays stay saved while a station's tier is reduced. */
    public long usableCells() {
        int ring = tierRing();
        if (ring <= 0) return 0;
        return ring == size ? cells : cells & CraftGrid.square(ring).bits();
    }

    /** Whether any cell beyond the starting 2x2 has been inlaid. */
    public boolean upgraded() { return cells != start; }

    /**
     * A town readies the station for a worker's order (#2800): inlays, free, the fewest cells a recipe for {@code order}
     * needs, preferring one made from {@code from} alone ({@link StumpWork#inlaidFor}). True when it inlaid any.
     */
    public boolean inlayFor(ItemStack order, ItemStack from) {
        if (!(level instanceof net.minecraft.server.level.ServerLevel server)) return false;
        long bits = work.inlaidFor(server, order, from);
        if (bits == cells) return false;
        free |= bits & ~cells;   // the town's gift stays with the spot (#2802)
        freeAt = worldPosition;
        cells = bits;
        changed();
        return true;
    }

    /** The cells a player owns here: every inlaid cell but the town's free ones (#2802). */
    private long ownCells() { return cells & ~free; }

    public boolean owns(int row, int col) {
        if (kind.tray()) return row >= 0 && col >= 0 && col < size && row * size + col < places();
        return grid().owns(row, col) && CraftGrid.ringOf(row, col) <= tierRing();
    }

    public ItemStack item(int row, int col) { return items.get(row * size + col); }

    /** What the grid makes now (empty when nothing). */
    public ItemStack result() { return result; }

    /** Finished crafts as last synced (client animation only). */
    public int crafts() { return crafts; }

    /** The last recipe worked on this stump, or null. */
    @Nullable
    public net.minecraft.resources.ResourceLocation last() { return last; }

    /** Its machine panel (#2556): a station on a ladder has one ({@link StationPanel}); a stump none. */
    @Override
    public java.util.Optional<com.cybersicilian.exile_core.multiblock.panel.MachineHost> machineHost() {
        if (level == null) return java.util.Optional.empty();
        return com.cybersicilian.exile_core.crafting.tier.StationTiers.at(level, worldPosition, station())
                .<com.cybersicilian.exile_core.multiblock.panel.MachineHost>map(s -> new StationPanel(this, s));
    }

    /** Cut from a log this moment (never saved): the use that cut it, still held, must not lay the knife on the grid. */
    void cutNow() { cutAt = level == null ? 0 : level.getGameTime(); }

    boolean justCut() { return level != null && cutAt > 0 && level.getGameTime() - cutAt < CUT_REST; }

    boolean gridEmpty() {
        for (ItemStack s : items) if (!s.isEmpty()) return false;
        return true;
    }

    NonNullList<ItemStack> items() { return items; }

    /** The item laid on a cell (empty if none). */
    public ItemStack at(int row, int col) { return items.get(row * size + col); }

    /** Replaces the item on a cell, as hand tool work does (a rolling pin turns dough into crust in place). */
    public void setAt(int row, int col, ItemStack stack) {
        items.set(row * size + col, stack);
        changed();
    }

    void setItem(int row, int col, ItemStack stack) { items.set(row * size + col, stack); }

    // ---- Hands on the grid ---------------------------------------------------------------------------------

    /** Lays one of the held item (or, sneaking, the whole stack) on an owned cell; a different item there comes back first. */
    void place(Player player, ItemStack held, int row, int col, boolean all) {
        if (!owns(row, col) || held.isEmpty()) return;
        int i = row * size + col;
        ItemStack here = items.get(i);
        if (!here.isEmpty() && !ItemStack.isSameItemSameComponents(here, held)) {
            give(player, here);
            items.set(i, ItemStack.EMPTY);
            here = ItemStack.EMPTY;
        }
        int room = here.isEmpty() ? held.getMaxStackSize() : here.getMaxStackSize() - here.getCount();
        int n = Math.min(all ? held.getCount() : 1, room);
        if (n <= 0) return;
        if (here.isEmpty()) items.set(i, held.copyWithCount(n));
        else here.grow(n);
        if (!player.getAbilities().instabuild) held.shrink(n);
        sound(SoundEvents.WOOD_HIT, 0.6f, 1.4f);
        changed();
    }

    /** Takes a cell's stack back into the inventory. */
    void take(Player player, int row, int col) {
        ItemStack here = item(row, col);
        if (here.isEmpty()) return;
        setItem(row, col, ItemStack.EMPTY);
        StumpWork.lifted(this, row, col, here, player);   // before the inventory takes the stack (#3571)
        give(player, here);
        changed();
    }

    /** Everything on the grid back to the player (before a recipe card lays out a new set). */
    void returnAll(Player player) {
        boolean any = false;
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).isEmpty()) continue;
            give(player, items.get(i));
            items.set(i, ItemStack.EMPTY);
            any = true;
        }
        if (any) changed();
    }

    /** Inlays a bare cell, if it touches an owned one and the player can pay its ring's coins. */
    void buy(ServerPlayer player, int row, int col) {
        if (kind.tray()) {
            Cue.no(player, worldPosition, Why.MISSING);   // a tray's places come with its tier, not with coins
            return;
        }
        CraftGrid g = grid();
        int ring = CraftGrid.ringOf(row, col);
        if (g.owns(row, col)) return;
        if (ring > size) {
            Cue.no(player, worldPosition, Why.PLACE);
            return;
        }
        refreshTier();
        if (ring > tierRing()) {
            Cue.no(player, worldPosition, Why.MISSING);   // the ring past its tier waits for the next one (workroom, parts, block)
            return;
        }
        if (!g.canBuy(row, col)) {
            Cue.no(player, worldPosition, Why.PLACE);   // a new cell must touch an inlaid one
            return;
        }
        if (!skilled(player, ring)) return;
        StationAssignments.Cost cost = StationAssignments.INSTANCE.station(station()).cellCost(ring);
        if (cost != null && !player.getAbilities().instabuild && !pay(player, cost)) {
            Cue.sneakPrice(player, worldPosition, cost.tag(), cost.count(), true);
            return;
        }
        g.buy(row, col);
        cells = g.bits();
        sound(SoundEvents.WOOD_PLACE, 0.8f, 1.2f);
        changed();
        // the step Landfall's Inlay node waits on: the bed, the paraglider and the water wheel need the outer ring
        com.cybersicilian.exile_core.hints.ExileHints.fire(player, "exile_core:stump_inlaid", (String) null);
    }

    /**
     * Rings 4 to 6 also ask for the station's skill (CraftGrid.ringSkill: 20, 45, 70): below it the cell refuses,
     * with a dial over the station showing how near the player is.
     */
    private boolean skilled(ServerPlayer player, int ring) {
        int need = CraftGrid.ringSkill(ring);
        if (need == 0 || player.getAbilities().instabuild) return true;
        com.cybersicilian.exile.rules.Skill skill = StationAssignments.INSTANCE.station(station()).skill();
        if (skill == null) return true;
        int have = ExileXp.of(player).level(skill);
        if (have >= need) return true;
        Cue.no(player, worldPosition, Why.UNSKILLED);
        Cue.glance(player, worldPosition, Cue.Gauge.PROGRESS, have / (double) need, new ItemStack(getBlockState().getBlock()));
        return false;
    }

    /** What a bare cell costs: show the full price and the sneak-use binding without charging. */
    void showCost(ServerPlayer player, int row, int col) {
        int ring = CraftGrid.ringOf(row, col);
        StationAssignments.Cost cost = StationAssignments.INSTANCE.station(station()).cellCost(ring);
        if (cost == null || !grid().canBuy(row, col)) {
            buy(player, row, col); // explains why not, or (free cell) inlays it
            return;
        }
        Cue.sneakPrice(player, worldPosition, cost.tag(), cost.count(), false);
    }

    private static boolean pay(ServerPlayer player, StationAssignments.Cost cost) {
        long each = com.cybersicilian.exile_core.purse.Purse.value(cost.tag());
        if (each > 0) return com.cybersicilian.exile_core.purse.Purse.pay(player, each * cost.count());
        return pay(player.getInventory(), cost);
    }

    private static boolean pay(Inventory inv, StationAssignments.Cost cost) {
        int have = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(cost.tag())) have += inv.getItem(i).getCount();
        if (have < cost.count()) return false;
        int left = cost.count();
        for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.is(cost.tag())) continue;
            int n = Math.min(left, s.getCount());
            s.shrink(n);
            left -= n;
        }
        inv.setChanged();
        return true;
    }

    // ---- Crafting ------------------------------------------------------------------------------------------

    /**
     * A recipe's input as laid out here, and for each of its slots the index of the cell or tray place it comes from
     * (-1 for a gap, or for the station standing in for itself on a tray).
     */
    record Layout(CraftingInput input, int[] cellOf) {}

    /** What the station makes now: the recipe, its layout, and on a tray how it was read ({@code fit}). */
    record Match(RecipeHolder<CraftingRecipe> holder, Layout layout, @Nullable TrayWork.Fit fit) {}

    /** The recipe the grid or tray makes now, or null. */
    @Nullable
    Match matchNow() { return matchNow(null); }

    @Nullable
    private Match matchNow(@Nullable BatchRecipes batch) {
        if (kind.tray()) {
            TrayWork.Fit f = TrayWork.match(this, batch);
            return f == null ? null : new Match(f.holder(), f.layout(), f);
        }
        Layout layout = layout();
        RecipeHolder<CraftingRecipe> h = batch == null || layout == null || level == null
                ? match(layout) : batch.match(this, layout.input());
        return h == null ? null : new Match(h, layout, null);
    }

    /** Whether the sky over the station lets {@code h} come off now ({@link SkyWorkings}: night and moon workings). */
    boolean underItsSky(RecipeHolder<CraftingRecipe> h) {
        return !(level instanceof net.minecraft.server.level.ServerLevel sl) || SkyWorkings.INSTANCE.allows(sl, worldPosition, h.id());
    }

    /** Why a sky working is refused: the wrong place for one that comes off only above the clouds, else the hour. */
    Why skyWhy(RecipeHolder<CraftingRecipe> h) {
        SkyWorkings.Rule r = SkyWorkings.INSTANCE.rule(h.id());
        return r != null && r.aboveClouds() && level != null && level.dimension() != SkyWorkings.WELKIN ? Why.PLACE : Why.TIME;
    }

    @Nullable
    Layout layout() {
        int top = size, left = size, bottom = -1, right = -1;
        for (int r = 0; r < size; r++) {
            for (int c = 0; c < size; c++) {
                if (item(r, c).isEmpty() || !owns(r, c)) continue;   // an idle cell past the tier's ring isn't read
                top = Math.min(top, r);
                bottom = Math.max(bottom, r);
                left = Math.min(left, c);
                right = Math.max(right, c);
            }
        }
        if (bottom < 0) return null;
        int w = right - left + 1, h = bottom - top + 1;
        List<ItemStack> list = new ArrayList<>(w * h);
        int[] cellOf = new int[w * h];
        for (int r = top; r <= bottom; r++) {
            for (int c = left; c <= right; c++) {
                boolean read = owns(r, c);
                cellOf[list.size()] = read ? r * size + c : -1;
                list.add(read ? item(r, c) : ItemStack.EMPTY);
            }
        }
        return new Layout(CraftingInput.of(w, h, list), cellOf);
    }

    /** The recipe the layout makes here: the stump's own recipes first, then the ones your own grid could do; of
     *  those, the most specific (StationAssignments.pick). */
    @Nullable
    RecipeHolder<CraftingRecipe> match(@Nullable Layout layout) {
        if (layout == null || level == null) return null;
        return StationAssignments.INSTANCE.pick(station(),
                level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, layout.input(), level), level.registryAccess());
    }

    private boolean batching;

    /**
     * Works the recipe on the grid once, or, sneaking, a whole batch: as often as the grid allows, then the stump
     * lays the same recipe out again from your inventory and the storage in reach and keeps going, until something
     * runs out or {@link #BATCH_CAP} crafts. A batch on a bare grid repeats the last recipe worked here. Trains the
     * station's skill per craft. Refresh the public grid once after a repeat craft.
     * A mid-batch refill can otherwise look like a second pickup of spent stock.
     */
    void craft(ServerPlayer player, boolean all) {
        if (level == null) return;
        boolean group = all && !batching && TableWork.applies(this);
        if (group) batching = true;
        try {
            craftSets(player, all);
        } finally {
            if (group) {
                batching = false;
                TableWork.changed(this);
            }
        }
    }

    private void craftSets(ServerPlayer player, boolean all) {
        StationAssignments.Station station = StationAssignments.INSTANCE.station(station());
        BatchRecipes batch = all ? new BatchRecipes() : null;
        if (all && gridEmpty() && last != null) RecipeRack.layOut(player, this, last, RecipeRack.MAX_SETS);
        if (kind.tray()) {
            // a tray is worked: strokes at the front edge before the set comes off (more for a bigger bill)
            Match first = matchNow(batch);
            if (first == null || first.fit() == null) {
                Cue.no(player, worldPosition, Why.MISSING);
                return;
            }
            if (!underItsSky(first.holder())) {   // a night or moon working, by day (#2904): no stroke is wasted
                Cue.no(player, worldPosition, skyWhy(first.holder()) == Why.PLACE ? Why.PLACE : Why.TIME);
                return;
            }
            if (!TrayWork.stroke(player, this, first.fit())) return;
        }
        int made = 0, botched = 0;
        var operation=assembly();
        ItemStack shown = ItemStack.EMPTY;
        for (int n = 0; n < (all ? BATCH_CAP : 1); n++) {
            Match m = matchNow(batch);
            if (m == null && all && last != null && made > 0) {
                // the grid ran dry (or only leftovers remain): hand them back and lay the next sets out from reach
                returnAll(player);
                if (RecipeRack.layOut(player, this, last, RecipeRack.MAX_SETS) == 0) break;
                m = matchNow(batch);
            }
            if (m == null) break;
            Layout layout = m.layout();
            RecipeHolder<CraftingRecipe> h = m.holder();
            RecipeSkills.Rule rule = RecipeSkills.INSTANCE.rule(h.id());   // a skill's recipe (grafting): its level, its XP
            if (rule != null && !rule.allows(player)) {
                Teaching.failed(player,rule.skill(),rule.level(),"level");
                Teaching.finish(player);
                if (made == 0) RecipeSkills.refuse(player, worldPosition, rule);
                break;
            }
            if (!underItsSky(h)) {   // the observatory's night and moon workings (#2904)
                if (made == 0) Cue.no(player, worldPosition, skyWhy(h) == Why.PLACE ? Why.PLACE : Why.TIME);
                break;
            }
            last = h.id();
            ItemStack out = h.value().assemble(layout.input(), level.registryAccess());
            if (out.isEmpty()) break;
            boolean reaching = rule != null && rule.reach(player).botches(level.random.nextDouble())
                    || TierWork.botches(player, this, m.fit() != null ? m.fit().rank() : TierWork.rank(this, h.value()),
                            level.random.nextDouble());
            if (reaching) {
                Teaching.failed(player, rule != null ? rule.skill() : station.skill(),
                        rule != null ? rule.level() : 0, rule != null ? "level" : "tier");
                Teaching.finish(player);
                // Stop this batch. Retrying immediately would turn a saved set into unlimited rolls or XP.
                if (Teaching.patient(player)) break;
                // reaching above your skill (ReachRules): the set is spent, the lesson is kept
                Spent lost = spend(layout, h, back -> give(player, back), true);
                if (operation != null) operation.add(h.id(), lost, ItemStack.EMPTY, ItemStack.EMPTY);
                int spentSet = lost.used();
                com.cybersicilian.exile.rules.Skill learns = rule != null ? rule.skill() : station.skill();
                if (learns != null) ExileXp.award(player, learns, rule != null && rule.xp() > 0 ? rule.xp() : spentSet * station.xpPerIngredient());
                if (botched++ == 0) {
                    if (rule != null) RecipeSkills.botched(player, worldPosition, rule);
                    else Cue.no(player, worldPosition, Why.UNSKILLED);
                }
                continue;
            }
            Spent spent = spend(layout, h, back -> give(player, back), true);
            if (m.fit() != null && TrayWork.upgrades(this, m.fit(), out)) {
                // the next tier's station, made on this one: it becomes it where it stands
                last = null;
                Teaching.finish(player);
                TrayWork.upgrade(this);
                return;
            }
            if (made == 0 && !kind.tray()) StumpWork.beat(com.cybersicilian.exile_core.work.Worker.of(player), kind);   // the body's beat (#2884)
            int used = spent.used();
            List<ItemStack> consumed = spent.consumed();
            com.cybersicilian.exile_core.lumber.Joinery.finish(out, consumed);
            out.onCraftedBy(level, player, out.getCount());
            // a Cooking station (the prep table) makes dishes: stamped with batch day and grade, trained as Cooking
            boolean dish = station.skill() == com.cybersicilian.exile.rules.Skill.COOKING
                    && com.cybersicilian.exile_core.food.FoodStacks.food(out) != null;
            if (dish) TierWork.cookDish(player, this, out, consumed);   // flavoured (#3032), capped by the kitchen's tier (#2129)
            if (dish) com.cybersicilian.exile_core.food.GrownWhere.carry(out, consumed);   // tainted ingredients taint it (#2456)
            com.cybersicilian.exile_core.contamination.LandContamination.carryFrom(out, consumed);   // hot ones load it (#2797)
            com.cybersicilian.exile_core.explosive.BlackPowder.carry(out, consumed);   // a charge keeps its powder's grade (#986)
            com.cybersicilian.exile_core.storage.StorageGrade.stamp(out, rule == null ? TierWork.grade(player, this)   // a store comes out at the bench's grade (#3436),
                    : com.cybersicilian.exile_core.storage.StorageGrade.made(TierWork.grade(player, this),   // rougher below its recipe's level
                            ExileXp.of(player).level(rule.skill()), rule.level()));
            String saving = SkillPassives.materialStat(station.skill());   // Construction: less material per piece
            if (!com.cybersicilian.exile_core.skills.HatTricks.spare(player,out,consumed)
                    && saving != null && !SkillPassives.craftsBack(level, out, consumed)) SkillPassives.spareOne(player, consumed, saving);
            // the stump is a crafting grid too: hints and progression hear what was made here
            com.cybersicilian.exile_core.hints.ExileHints.fire(player, "craft", out.copy());
            double xp = rule != null && rule.xp() > 0 ? rule.xp() : used * station.xpPerIngredient();
            com.cybersicilian.exile.rules.Skill trains = rule != null ? rule.skill() : station.skill();
            String key = "make:" + BuiltInRegistries.ITEM.getKey(out.getItem());
            com.cybersicilian.exile_core.skills.Overachiever.made(player,out,
                    dish ? com.cybersicilian.exile.rules.Skill.COOKING : trains);
            com.cybersicilian.exile_core.skills.TextileWork.sew(player,out,consumed);
            com.cybersicilian.exile_core.skills.Workshop.crafted(player, out);
            if (shown.isEmpty()) shown = out.copy();
            var extra=TierWork.extra(player, this, out, level.random.nextDouble());
            if (operation != null) operation.add(h.id(), spent, out, extra);
            give(player, extra);   // finer work wastes less
            give(player, out);
            Teaching.finish(player);
            if (dish) { /* Cooking.dishCooked trained it */ }
            else if (n == 0) ExileXp.awardFirst(player, trains, xp, key);
            else ExileXp.award(player, trains, xp);
            com.cybersicilian.exile_core.recipes.Patterns.handCrafted(player, h.id(), trains);   // toward its pattern (#2570)
            made++;
        }
        if (operation != null) operation.finish("player");
        if (made == 0) {
            if (botched > 0) changed();
            else if (all && last != null) Cue.no(player, worldPosition, Why.MISSING);
            return;
        }
        sound(kind == StationKind.HEARTBLOOD_ALTAR ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.WOOD_HIT, 0.9f, 0.8f);
        crafted(shown);
        if (kind == StationKind.GRAND_ASSEMBLY_TABLE || kind == StationKind.HEARTBLOOD_ALTAR)
            com.cybersicilian.exile_core.multiblock.form.KeptUse.owner(this)
                    .ifPresent(machine -> com.cybersicilian.exile_core.progress.OperatorCredit.award(player, machine.definition().toString()));
        com.cybersicilian.exile_core.multiblock.panel.MachineRecord.add(
                com.cybersicilian.exile_core.multiblock.panel.BlockEntityHost.store(this), made);   // the panel's Record band (#2556)
        changed();
    }

    @Nullable TableWork assembly() {
        return TableWork.applies(this) ? new TableWork(this) : null;
    }

    /** What one craft took off the grid: how many items, and those that didn't come back as a remainder. */
    record Spent(int used, List<ItemStack> consumed, List<TableWork.Cell> picks) {}

    /**
     * Takes one set off the grid for a craft of {@code h}. A remainder (an emptied bucket) stays on its cell when
     * {@code keep} and the cell emptied, else goes to {@code back}.
     */
    Spent spend(Layout layout, RecipeHolder<CraftingRecipe> h, java.util.function.Consumer<ItemStack> back, boolean keep) {
        NonNullList<ItemStack> rest = h.value().getRemainingItems(layout.input());
        int used = 0;
        List<ItemStack> consumed = new ArrayList<>();
        var picks = TableWork.applies(this) ? new ArrayList<TableWork.Cell>() : null;
        for (int i = 0; i < rest.size(); i++) {
            int idx = i < layout.cellOf().length ? layout.cellOf()[i] : -1;
            if (idx < 0) continue;   // a gap, or the station standing in for itself
            ItemStack here = items.get(idx);
            if (!here.isEmpty()) {
                if (picks != null) {
                    var remainder = rest.get(i);
                    boolean placed = !remainder.isEmpty() && keep && here.getCount() == 1;
                    picks.add(new TableWork.Cell(idx, TableWork.id(here), 1, TableWork.id(remainder),
                            remainder.getCount(), placed));
                }
                if (rest.get(i).isEmpty()) consumed.add(here.copyWithCount(1));
                here.shrink(1);
                used++;
                if (here.isEmpty()) items.set(idx, ItemStack.EMPTY);
            }
            ItemStack left = rest.get(i);
            if (left.isEmpty()) continue;
            if (keep && items.get(idx).isEmpty()) items.set(idx, left);
            else back.accept(left);
        }
        return new Spent(used, consumed, picks == null ? List.of() : List.copyOf(picks));
    }

    /**
     * The finish everyone nearby sees and hears: a second, lighter tap of the mallet and a burst of the made thing
     * where the grid's items meet. The lift-and-merge tween is the renderer's, keyed off {@link #crafts}.
     */
    void crafted(ItemStack shown) {
        crafts++;
        if (!(level instanceof net.minecraft.server.level.ServerLevel server)) return;
        sound(SoundEvents.WOOD_PLACE, 0.6f, 1.5f + server.random.nextFloat() * 0.2f);
        double x = worldPosition.getX() + 0.5, y = worldPosition.getY() + kind.top() + 0.4, z = worldPosition.getZ() + 0.5;
        if (!shown.isEmpty()) {
            server.sendParticles(new net.minecraft.core.particles.ItemParticleOption(net.minecraft.core.particles.ParticleTypes.ITEM,
                    shown.copyWithCount(1)), x, y, z, 8, 0.08, 0.05, 0.08, 0.06);
        }
        server.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, x, y, z, 3, 0.1, 0.05, 0.1, 0.01);
    }

    private void updateResult() {
        if (level == null || level.isClientSide) return;
        refreshTier();
        Match m = matchNow();
        result = m == null ? ItemStack.EMPTY : m.holder().value().assemble(m.layout().input(), level.registryAccess());
    }

    // ---- A worker at the station (Workable.Station; the verbs are StumpWork's) ------------------------------

    private final StumpWork work = new StumpWork(this);

    @Override public com.cybersicilian.exile_core.work.Step next() { return work.next(); }

    @Override public boolean offer(com.cybersicilian.exile_core.work.Worker who, ItemStack held) { return work.offer(who, held); }

    @Override public boolean stroke(com.cybersicilian.exile_core.work.Worker who, ItemStack tool) { return work.stroke(who); }

    @Override public ItemStack take(com.cybersicilian.exile_core.work.Worker who) { return work.take(); }

    @Override public java.util.Optional<com.cybersicilian.exile.rules.Skill> skill() {
        return java.util.Optional.ofNullable(StationAssignments.INSTANCE.station(station()).skill());
    }

    // ---- Plumbing ------------------------------------------------------------------------------------------

    private static void give(Player player, ItemStack stack) {
        if (!stack.isEmpty()) player.getInventory().placeItemBackInInventory(stack);
    }

    void sound(net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        if (level != null) level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, volume, pitch);
    }

    void changed() {
        setChanged();
        if (level != null && !level.isClientSide) {
            updateResult();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            if (!batching) TableWork.changed(this);
        }
    }

    /** Saved and sent, the grid untouched (the shelf changed): clients draw what stands on it. */
    private void synced() {
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("cells", cells);
        ContainerHelper.saveAllItems(tag, items, registries);
        if (!result.isEmpty()) tag.put("result", result.save(registries));
        if (last != null) tag.putString("last", last.toString());
        if (shelf != null) shelf.save(tag, registries);
        if (kind.tray()) tag.putInt("places", places);
        else tag.putInt("tier_ring", tierRing);
        if (free != 0 && freeAt != null) {
            tag.putLong("free_cells", free);
            tag.putLong("free_at", freeAt.asLong());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        cells = tag.contains("cells") ? tag.getLong("cells") : start;
        Collections.fill(items, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
        result = tag.contains("result") ? ItemStack.parseOptional(registries, tag.getCompound("result")) : ItemStack.EMPTY;
        last = tag.contains("last") ? net.minecraft.resources.ResourceLocation.tryParse(tag.getString("last")) : null;
        if (tag.contains("crafts")) crafts = tag.getInt("crafts");
        if (shelf != null) shelf.load(tag, registries);
        if (kind.tray() && tag.contains("places")) places = tag.getInt("places");
        if (!kind.tray() && tag.contains("tier_ring")) tierRing = tag.getInt("tier_ring");
        free = tag.getLong("free_cells");
        freeAt = tag.contains("free_at") ? BlockPos.of(tag.getLong("free_at")) : null;
        if (free != 0 && !worldPosition.equals(freeAt)) {   // carried whole off the town's spot: the gift stays there (#2802)
            cells = ownCells() | start;
            free = 0;
            freeAt = null;
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        tag.putInt("crafts", crafts);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    // The owned cells travel with the item when the stump is broken (loot table copy_components) and come back on placing;
    // a town's free inlay does not (#2802).
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        long own = ownCells() | start;
        if (own != start) components.set(CraftingRegistry.CELLS.get(), own);
    }

    @Override
    protected void applyImplicitComponents(BlockEntity.DataComponentInput input) {
        super.applyImplicitComponents(input);
        Long saved = input.get(CraftingRegistry.CELLS.get());
        if (saved != null) cells = saved;
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("cells");
        tag.remove("free_cells");
        tag.remove("free_at");
    }
}
