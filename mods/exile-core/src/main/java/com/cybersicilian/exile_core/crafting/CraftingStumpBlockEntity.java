package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.cue.Cue;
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
import net.minecraft.network.chat.Component;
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
public final class CraftingStumpBlockEntity extends BlockEntity implements KeepsState, Shows, com.cybersicilian.exile_core.work.Workable.Station {
    @Override
    public java.util.Set<String> spilledKeys() { return java.util.Set.of("Items", "result", Shelf.KEY); }

    /** The station's kind sets the cap (design: The grid): a stump tops out at 3x3, a grand assembly table at 6x6. */
    private final StationKind kind;
    private final int size;
    private final long start;

    private long cells;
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

    public CraftingStumpBlockEntity(BlockPos pos, BlockState state) {
        super(CraftingRegistry.STUMP_BE.get(), pos, state);
        kind = CraftingStumpBlock.kind(state);
        size = kind.cap();
        start = CraftGrid.startBits(size);
        cells = start;
        items = NonNullList.withSize(size * size, ItemStack.EMPTY);
        shelf = kind.shelf() == null ? null : new Shelf(kind.shelf(), this::synced);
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

    /** Whether any cell beyond the starting 2x2 has been inlaid. */
    public boolean upgraded() { return cells != start; }

    public boolean owns(int row, int col) { return grid().owns(row, col); }

    public ItemStack item(int row, int col) { return items.get(row * size + col); }

    /** What the grid makes now (empty when nothing). */
    public ItemStack result() { return result; }

    /** Finished crafts as last synced (client animation only). */
    public int crafts() { return crafts; }

    /** The last recipe worked on this stump, or null. */
    @Nullable
    public net.minecraft.resources.ResourceLocation last() { return last; }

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
        CraftGrid g = grid();
        int ring = CraftGrid.ringOf(row, col);
        if (g.owns(row, col)) return;
        if (ring > size) {
            Cue.no(player, worldPosition);
            return;
        }
        if (!g.canBuy(row, col)) {
            Cue.no(player, worldPosition);   // a new cell must touch an inlaid one
            return;
        }
        if (!skilled(player, ring)) return;
        StationAssignments.Cost cost = StationAssignments.INSTANCE.station(station()).cellCost(ring);
        if (cost != null && !player.getAbilities().instabuild && !pay(player, cost)) {
            Cue.want(player, worldPosition, Cue.of(cost.tag()));   // a ghost of the coin it takes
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
        Cue.no(player, worldPosition);
        Cue.glance(player, worldPosition, Cue.Gauge.PROGRESS, have / (double) need, new ItemStack(getBlockState().getBlock()));
        return false;
    }

    /** What a bare cell costs: a ghost of its coin over the stump (use again to pay). */
    void showCost(ServerPlayer player, int row, int col) {
        int ring = CraftGrid.ringOf(row, col);
        StationAssignments.Cost cost = StationAssignments.INSTANCE.station(station()).cellCost(ring);
        if (cost == null || !grid().canBuy(row, col)) {
            buy(player, row, col); // explains why not, or (free cell) inlays it
            return;
        }
        Cue.show(player, worldPosition, Cue.of(cost.tag()));
    }

    private static Component coinName(StationAssignments.Cost cost) {
        return Component.translatable("tag.item." + cost.tag().location().getNamespace() + "."
                + cost.tag().location().getPath().replace('/', '.'));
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

    /** The laid-out items, trimmed to their bounding box, and where that box sits on the grid. */
    record Layout(CraftingInput input, int top, int left) {}

    @Nullable
    Layout layout() {
        int top = size, left = size, bottom = -1, right = -1;
        for (int r = 0; r < size; r++) {
            for (int c = 0; c < size; c++) {
                if (item(r, c).isEmpty()) continue;
                top = Math.min(top, r);
                bottom = Math.max(bottom, r);
                left = Math.min(left, c);
                right = Math.max(right, c);
            }
        }
        if (bottom < 0) return null;
        int w = right - left + 1, h = bottom - top + 1;
        List<ItemStack> list = new ArrayList<>(w * h);
        for (int r = top; r <= bottom; r++) for (int c = left; c <= right; c++) list.add(item(r, c));
        return new Layout(CraftingInput.of(w, h, list), top, left);
    }

    /** The recipe the layout makes here: the stump's own recipes first, then the ones your own grid could do. */
    @Nullable
    RecipeHolder<CraftingRecipe> match(@Nullable Layout layout) {
        if (layout == null || level == null) return null;
        RecipeHolder<CraftingRecipe> fallback = null;
        for (RecipeHolder<CraftingRecipe> h : level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, layout.input(), level)) {
            if (!StationAssignments.INSTANCE.allows(station(), h, level.registryAccess())) continue;
            if (StationAssignments.INSTANCE.owns(station(), h, level.registryAccess())) return h;
            if (fallback == null) fallback = h;
        }
        return fallback;
    }

    /**
     * Works the recipe on the grid once, or, sneaking, a whole batch: as often as the grid allows, then the stump
     * lays the same recipe out again from your inventory and the storage in reach and keeps going, until something
     * runs out or {@link #BATCH_CAP} crafts. A batch on a bare grid repeats the last recipe worked here. Trains the
     * station's skill per craft.
     */
    void craft(ServerPlayer player, boolean all) {
        if (level == null) return;
        StationAssignments.Station station = StationAssignments.INSTANCE.station(station());
        if (all && gridEmpty() && last != null) RecipeRack.layOut(player, this, last, RecipeRack.MAX_SETS);
        int made = 0, botched = 0;
        ItemStack shown = ItemStack.EMPTY;
        for (int n = 0; n < (all ? BATCH_CAP : 1); n++) {
            Layout layout = layout();
            RecipeHolder<CraftingRecipe> h = match(layout);
            if (h == null && all && last != null && made > 0) {
                // the grid ran dry (or only leftovers remain): hand them back and lay the next sets out from reach
                returnAll(player);
                if (RecipeRack.layOut(player, this, last, RecipeRack.MAX_SETS) == 0) break;
                layout = layout();
                h = match(layout);
            }
            if (h == null) break;
            RecipeSkills.Rule rule = RecipeSkills.INSTANCE.rule(h.id());   // a skill's recipe (grafting): its level, its XP
            if (rule != null && !rule.allows(player)) {
                if (made == 0) RecipeSkills.refuse(player, worldPosition, rule);
                break;
            }
            last = h.id();
            ItemStack out = h.value().assemble(layout.input(), level.registryAccess());
            if (out.isEmpty()) break;
            if (rule != null && rule.reach(player).botches(level.random.nextDouble())) {
                // reaching above your skill (ReachRules): the set is spent, the lesson is kept
                int spentSet = spend(layout, h, back -> give(player, back), true).used();
                ExileXp.award(player, rule.skill(), rule.xp() > 0 ? rule.xp() : spentSet * station.xpPerIngredient());
                if (botched++ == 0) RecipeSkills.botched(player, worldPosition, rule);
                continue;
            }
            Spent spent = spend(layout, h, back -> give(player, back), true);
            int used = spent.used();
            List<ItemStack> consumed = spent.consumed();
            out.onCraftedBy(level, player, out.getCount());
            // a Cooking station (the prep table) makes dishes: stamped with batch day and grade, trained as Cooking
            boolean dish = station.skill() == com.cybersicilian.exile.rules.Skill.COOKING
                    && com.cybersicilian.exile_core.food.FoodStacks.food(out) != null;
            if (dish) com.cybersicilian.exile_core.food.Cooking.dishCooked(player, out, level, null);
            String saving = SkillPassives.materialStat(station.skill());   // Construction: less material per piece
            if (saving != null && !SkillPassives.craftsBack(level, out, consumed)) SkillPassives.spareOne(player, consumed, saving);
            // the stump is a crafting grid too: hints and progression hear what was made here
            com.cybersicilian.exile_core.hints.ExileHints.fire(player, "craft", out.copy());
            double xp = rule != null && rule.xp() > 0 ? rule.xp() : used * station.xpPerIngredient();
            com.cybersicilian.exile.rules.Skill trains = rule != null ? rule.skill() : station.skill();
            String key = "make:" + BuiltInRegistries.ITEM.getKey(out.getItem());
            if (shown.isEmpty()) shown = out.copy();
            give(player, out);
            if (dish) { /* Cooking.dishCooked trained it */ }
            else if (n == 0) ExileXp.awardFirst(player, trains, xp, key);
            else ExileXp.award(player, trains, xp);
            made++;
        }
        if (made == 0) {
            if (botched > 0) changed();
            else if (all && last != null) Cue.no(player, worldPosition);
            return;
        }
        sound(SoundEvents.WOOD_HIT, 0.9f, 0.8f);
        crafted(shown);
        changed();
    }

    /** What one craft took off the grid: how many items, and those that didn't come back as a remainder. */
    record Spent(int used, List<ItemStack> consumed) {}

    /**
     * Takes one set off the grid for a craft of {@code h}. A remainder (an emptied bucket) stays on its cell when
     * {@code keep} and the cell emptied, else goes to {@code back}.
     */
    Spent spend(Layout layout, RecipeHolder<CraftingRecipe> h, java.util.function.Consumer<ItemStack> back, boolean keep) {
        NonNullList<ItemStack> rest = h.value().getRemainingItems(layout.input());
        int w = layout.input().width(), used = 0;
        List<ItemStack> consumed = new ArrayList<>();
        for (int i = 0; i < rest.size(); i++) {
            int idx = (layout.top() + i / w) * size + layout.left() + i % w;
            ItemStack here = items.get(idx);
            if (!here.isEmpty()) {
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
        return new Spent(used, consumed);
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
        Layout layout = layout();
        RecipeHolder<CraftingRecipe> h = match(layout);
        result = h == null ? ItemStack.EMPTY : h.value().assemble(layout.input(), level.registryAccess());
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
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        tag.putInt("crafts", crafts);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    // The owned cells travel with the item when the stump is broken (loot table copy_components) and come back on placing.
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (cells != start) components.set(CraftingRegistry.CELLS.get(), cells);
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
    }
}
