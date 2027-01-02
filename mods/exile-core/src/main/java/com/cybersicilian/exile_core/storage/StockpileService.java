package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.Stockpiles;
import com.cybersicilian.exile_core.api.StockpileAccess;
import com.cybersicilian.exile_core.character.Characters;
import java.util.ArrayList;
import java.util.HashSet;
import com.cybersicilian.exile_core.world.LoadedBlockGrid;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.ObjLongConsumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import com.cybersicilian.exile_core.storage.pouch.Pouches;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Exile Core's {@link StockpileAccess} (design bible: Storage). What is stored in a box is the blocks standing in
 * stockpiles there, counting piles ({@link StockpilePileBlock}, up to {@code per_cell} of one block in a cell), plus
 * the items in item containers there (blocks in {@code #exile_core:items_only}). Taking a block takes it from the
 * top layer first, a pile shrinking before the cell empties; storing a block tops up piles of it, then places it in
 * the lowest free stockpile cell resting on the floor or on another block. Loose goods can fill crates. Only
 * loaded positions are touched, only on the server. Ordinary block entities remain separate from pile contents.
 */
public final class StockpileService implements StockpileAccess {
    public static final StockpileService INSTANCE = new StockpileService();

    private StockpileService() {}

    // --- stockpile blocks --------------------------------------------------------------------------------------

    /** How many items a plain stored block counts as: a double slab is two slabs. 0 for nothing storable (or a pile). */
    static int units(BlockState s) {
        // Air, liquids and anything with a block entity (a crate standing in the pile) are not stored blocks.
        if (s.isAir() || s.hasBlockEntity() || s.getBlock().asItem() == Items.AIR) return 0;
        if (s.hasProperty(BlockStateProperties.SLAB_TYPE) && s.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE) return 2;
        return 1;
    }

    /** What one stockpile cell holds: a kind and how many. */
    public record Held(Item item, int count, @Nullable ItemStack cargo) {
        public Held(Item item, int count) { this(item, count, null); }

        boolean isCrate() { return cargo != null; }

        ItemStack stack(int amount) {
            return cargo == null ? new ItemStack(item, amount) : cargo.copyWithCount(amount);
        }

        /** Empty cells and block piles keep the yard's block allowance. Only a crate changes its share. */
        int capacityChange(int perCell) {
            return cargo == null ? 0 : Stockpiles.crateCapacity(cargo.getMaxStackSize()) - perCell;
        }
    }

    /** What the cell at {@code bp} holds: a pile's contents, or a plain block's units; null for nothing. */
    @Nullable
    public static Held held(Level level, BlockPos bp, BlockState s) {
        if (s.is(StockpileRegistry.PILE.get())) {
            return level.getBlockEntity(bp) instanceof StockpilePileBlockEntity p && p.count() > 0 ? new Held(
                    p.item(), p.count(), p.isCrate() ? p.one() : null) : null;
        }
        int n = units(s);
        return n == 0 ? null : new Held(s.getBlock().asItem(), n);
    }

    /** Takes up to {@code want} from the cell (which holds {@code h}); returns how many were taken. */
    static int takeFrom(Level level, BlockPos bp, BlockState s, Held h, int want) {
        int t = Math.min(want, h.count());
        if (t <= 0) return 0;
        if (s.is(StockpileRegistry.PILE.get()) && level.getBlockEntity(bp) instanceof StockpilePileBlockEntity p) {
            p.take(t);
            if (p.count() == 0) level.setBlock(bp, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        } else if (t < h.count()) {
            if (!level.setBlock(bp, s.setValue(BlockStateProperties.SLAB_TYPE, SlabType.BOTTOM), Block.UPDATE_ALL)) return 0;
        } else if (!level.setBlock(bp, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL)) {
            return 0;
        }
        return t;
    }

    /** Whether a cell is taken up for the height rule: anything solid that a block could not simply replace. */
    static boolean occupied(BlockState s) { return !s.isAir() && !s.canBeReplaced(); }

    /** Whether the block at {@code bp} can be lifted off without leaving anything stored above it hanging. */
    private static boolean onTop(Level level, Stockpiles.Area area, BlockPos bp) {
        return bp.getY() >= area.topY() || !occupied(level.getBlockState(bp.above()));
    }

    private static List<Pos> allCells(Stockpiles.Area area) {
        return area.cellsIn(new Pos(area.minX(), area.y(), area.minZ()), new Pos(area.maxX(), area.topY(), area.maxZ()));
    }

    /** All goods in one stockpile grouped by item id, excluding unrelated containers. */
    public Map<ResourceLocation, Long> stockpileContents(Level level, Stockpiles.Area area) {
        Map<ResourceLocation, Long> out = new LinkedHashMap<>();
        for (Pos p : allCells(area)) {
            BlockPos bp = StockpileData.block(p);
            if (!level.isLoaded(bp)) continue;
            Held h = held(level, bp, level.getBlockState(bp));
            if (h != null) out.merge(BuiltInRegistries.ITEM.getKey(h.item()), (long) h.count(), Long::sum);
        }
        return out;
    }

    /** Corner board groups exact variants, so picking a picture always lifts that variant. */
    StockpilePayloads.View view(ServerPlayer viewer, BlockPos post, Stockpiles.Area area) {
        ServerLevel level = viewer.serverLevel();
        StockpileData data = StockpileData.get(level);
        int per = data.perCell(area), capacity = area.capacity() * per, used = 0;
        Map<ItemStack, int[]> seen = net.neoforged.neoforge.common.util.ItemStackMap.createTypeAndTagLinkedMap();
        for (Pos p : allCells(area)) {
            BlockPos bp = StockpileData.block(p);
            if (!level.isLoaded(bp)) continue;
            Held h = held(level, bp, level.getBlockState(bp));
            if (h == null) continue;
            used += h.count();
            capacity += h.capacityChange(per);
            int[] e = seen.computeIfAbsent(h.stack(1), k -> new int[2]);
            e[0] += h.count();
            if (onTop(level, area, bp)) e[1] = 1;
        }
        List<StockpilePayloads.Entry> out = new ArrayList<>();
        seen.forEach((item, e) -> out.add(new StockpilePayloads.Entry(item, e[0], e[1] == 1)));
        out.sort((a, b) -> b.count() != a.count() ? Integer.compare(b.count(), a.count())
                : BuiltInRegistries.ITEM.getKey(a.item().getItem()).compareTo(BuiltInRegistries.ITEM.getKey(b.item().getItem())));
        var dimensions = StockpileDimensions.of(area, data.cap(area),
                !data.isFixed(area) && Characters.id(viewer).equals(data.owner(area)));
        return new StockpilePayloads.View(post, used, capacity, dimensions, out);
    }

    /**
     * Lifts up to {@code amount} of {@code item} out of one stockpile, only from cells with nothing stored on them,
     * top layer first, so nothing is left hanging. Removes them from the world; returns what was lifted.
     */
    ItemStack takeFromTop(Level level, Stockpiles.Area area, ItemStack item, int amount) {
        if (level.isClientSide() || item.isEmpty() || amount <= 0) return ItemStack.EMPTY;
        ItemStack result = ItemStack.EMPTY;
        List<Pos> cells = allCells(area);
        int count = 0;
        // Top down: emptying a cell can uncover another of the same kind under it, which the same pass then reaches.
        for (int i = cells.size() - 1; i >= 0 && count < amount; i--) {
            BlockPos bp = StockpileData.block(cells.get(i));
            if (!level.isLoaded(bp)) continue;
            BlockState s = level.getBlockState(bp);
            Held h = held(level, bp, s);
            if (h == null || h.item() != item.getItem() || !onTop(level, area, bp)) continue;
            ItemStack here = h.stack(1);
            if (!ItemStack.isSameItemSameComponents(item, here)) continue;
            result = here;
            amount = Math.min(amount, here.getMaxStackSize());
            count += takeFrom(level, bp, s, h, amount - count);
        }
        return count == 0 ? ItemStack.EMPTY : result.copyWithCount(count);
    }

    /** Withdraw physical stock from exactly the fixed bay registered to this controller, for its owning character.
     * The caller must deliver the returned stack; no inventories or adjacent bays are searched. */
    public ItemStack takeOwnedFixedBay(ServerPlayer requester, BlockPos controller, ItemStack item, int amount) {
        ServerLevel level = requester.serverLevel();
        if (!StorageConfig.STORAGE_11 || !level.getServer().isSameThread() || !requester.mayBuild()
                || requester.isSpectator() || !LoadedBlockGrid.ready(level, controller)
                || !level.mayInteract(requester, controller)) return ItemStack.EMPTY;
        StockpileData data = StockpileData.get(level);
        Stockpiles.Area area = data.byStake(controller);
        if (area == null || !data.isFixed(area) || !Characters.id(requester).equals(data.owner(area)))
            return ItemStack.EMPTY;
        for (Pos cell : allCells(area)) {
            BlockPos at = StockpileData.block(cell);
            if (!LoadedBlockGrid.ready(level, at) || !level.mayInteract(requester, at)
                    || !area.equals(data.containing(at))) return ItemStack.EMPTY;
        }
        return takeFromTop(level, area, item, amount);
    }

    private static List<Stockpiles.Area> areas(Level level, BlockPos min, BlockPos max) {
        if (!(level instanceof ServerLevel sl)) return List.of();
        return StockpileData.get(sl).touching(min, max);
    }

    private static BlockPos lo(BlockPos a, BlockPos b) {
        return new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()));
    }

    private static BlockPos hi(BlockPos a, BlockPos b) {
        return new BlockPos(Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()));
    }

    // --- item containers ---------------------------------------------------------------------------------------

    /**
     * Item handlers of the items-only containers in the box (a double chest is read once, from one half), then the
     * packs of any pack animal standing in it ({@link PackAnimals}).
     */
    /** Positions of block entities inside the box, from its loaded chunks only, in a stable order. */
    private static List<BlockPos> blockEntitiesIn(Level level, BlockPos min, BlockPos max) {
        List<BlockPos> out = new ArrayList<>();
        for (int cx = min.getX() >> 4; cx <= max.getX() >> 4; cx++) {
            for (int cz = min.getZ() >> 4; cz <= max.getZ() >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                // A ticket can exist before the chunk is ready (#3573). Never wait for generation
                // while counting town supplies. getChunkNow is restricted to the server thread.
                var chunk = level instanceof ServerLevel server && server.getServer().isSameThread()
                        ? server.getChunkSource().getChunkNow(cx, cz) : level.getChunk(cx, cz);
                if (chunk == null) continue;
                for (BlockPos p : chunk.getBlockEntities().keySet()) {
                    if (p.getX() >= min.getX() && p.getX() <= max.getX() && p.getY() >= min.getY() && p.getY() <= max.getY()
                            && p.getZ() >= min.getZ() && p.getZ() <= max.getZ()) out.add(p);
                }
            }
        }
        out.sort(java.util.Comparator.comparingInt((BlockPos p) -> p.getY()).thenComparingInt(p -> p.getZ()).thenComparingInt(p -> p.getX()));
        return out;
    }

    /** The right chest's capability includes both halves. Never ask for it before checking the second half. */
    static boolean withinPublicStore(Level level, BlockPos pos, BlockPos min, BlockPos max) {
        return withinPublicStore(level, pos, min, max, p -> false);
    }

    private static boolean withinPublicStore(Level level, BlockPos pos, BlockPos min, BlockPos max,
                                              Predicate<BlockPos> known) {
        if (!publicCell(level, pos, min, max)) return false;
        BlockState state = level.getBlockState(pos);
        if (!state.hasProperty(BlockStateProperties.CHEST_TYPE)) return !known.test(pos);
        ChestType type = state.getValue(BlockStateProperties.CHEST_TYPE);
        if (type == ChestType.SINGLE) return !known.test(pos);
        if (type != ChestType.RIGHT || !(state.getBlock() instanceof net.minecraft.world.level.block.ChestBlock)) return false;
        BlockPos other = pos.relative(net.minecraft.world.level.block.ChestBlock.getConnectedDirection(state));
        if (!publicCell(level, other, min, max) || (known.test(pos) && known.test(other))) return false;
        BlockState partner = level.getBlockState(other);
        return partner.is(state.getBlock()) && partner.getValue(BlockStateProperties.CHEST_TYPE) == ChestType.LEFT
                && partner.getValue(BlockStateProperties.HORIZONTAL_FACING) == state.getValue(BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override
    public boolean publicHost(Level level, BlockPos pos) {
        return !level.isClientSide() && level.hasChunkAt(pos) && level.getBlockEntity(pos) != null
                && withinPublicStore(level, pos, pos.offset(-1, 0, -1), pos.offset(1, 0, 1));
    }

    private static boolean publicCell(Level level, BlockPos p, BlockPos min, BlockPos max) {
        return p.getX() >= min.getX() && p.getX() <= max.getX() && p.getY() >= min.getY() && p.getY() <= max.getY()
                && p.getZ() >= min.getZ() && p.getZ() <= max.getZ() && LoadedBlockGrid.ready(level, p)
                && !(level.getBlockEntity(p) instanceof RemoteStore) && INSTANCE.stockpileOwner(level, p).isEmpty();
    }

    private static List<IItemHandler> containers(Level level, BlockPos min, BlockPos max) {
        return containers(level, min, max, false);
    }

    private static List<IItemHandler> containers(Level level, BlockPos min, BlockPos max, boolean fixedOnly) {
        return containers(level, min, max, fixedOnly, p -> false);
    }

    private static List<IItemHandler> containers(Level level, BlockPos min, BlockPos max, boolean fixedOnly,
                                                  Predicate<BlockPos> known) {
        var hosts = hosts(level, min, max, fixedOnly, known);
        return fixedOnly ? hosts : Pouches.withPouches(hosts);
    }

    private static List<IItemHandler> hosts(Level level, BlockPos min, BlockPos max, boolean fixedOnly,
                                            Predicate<BlockPos> known) {
        List<IItemHandler> out = new ArrayList<>();
        // Item containers all have block entities, so look only at the block entities of the loaded chunks the box
        // touches: a town-sized box is hundreds of thousands of blocks but a few dozen block entities.
        for (BlockPos p : blockEntitiesIn(level, min, max)) {
            if (fixedOnly && !withinPublicStore(level, p, min, max, known)) continue;
            IItemHandler h = container(level, p);
            if (h != null) out.add(h);
        }
        if (!fixedOnly) out.addAll(PackAnimals.handlers(level, min, max));
        return out;
    }

    /** The store a block entity at {@code p} is, or null: an items-only container, or a remote store's far storage. */
    @Nullable
    private static IItemHandler container(Level level, BlockPos p) {
        // A remote store (a factory building's controller) counts its far storage as stored here.
        if (level.getBlockEntity(p) instanceof RemoteStore remote) return remote.remoteStore();
        BlockState s = level.getBlockState(p);
        if (!s.is(StorageRules.ITEMS_ONLY)) return null;
        if (s.hasProperty(BlockStateProperties.CHEST_TYPE) && s.getValue(BlockStateProperties.CHEST_TYPE) == ChestType.LEFT) return null;
        return level.getCapability(Capabilities.ItemHandler.BLOCK, p.immutable(), null);
    }

    // --- StockpileAccess ---------------------------------------------------------------------------------------

    @Override
    public Map<ResourceLocation, Long> contents(Level level, BlockPos min, BlockPos max) {
        if (level.isClientSide()) return Map.of();
        Map<ResourceLocation, Long> out = new LinkedHashMap<>();
        visitContents(level, min, max, false,
                (sample, units) -> out.merge(BuiltInRegistries.ITEM.getKey(sample.getItem()), units, Long::sum));
        return out;
    }

    @Override
    public Optional<Map<ResourceLocation, Long>> fixedContents(Level level, BlockPos min, BlockPos max) {
        Map<ResourceLocation, Long> out = new LinkedHashMap<>();
        boolean counted = visitFixed(level, min, max,
                (sample, units) -> out.merge(BuiltInRegistries.ITEM.getKey(sample.getItem()), units, Long::sum));
        return counted ? Optional.of(out) : Optional.empty();
    }

    @Override
    public boolean visitFixed(Level level, BlockPos min, BlockPos max, ObjLongConsumer<ItemStack> visit) {
        return visitNewFixed(level, min, max, p -> false, visit);
    }

    @Override
    public boolean visitNewFixed(Level level, BlockPos min, BlockPos max, Predicate<BlockPos> known,
                                 ObjLongConsumer<ItemStack> visit) {
        if (!(level instanceof ServerLevel server) || !server.getServer().isSameThread()) return false;
        visitContents(level, min, max, true, known, visit);
        return true;
    }

    private void visitContents(Level level, BlockPos min, BlockPos max, boolean fixedOnly, ObjLongConsumer<ItemStack> visit) {
        visitContents(level, min, max, fixedOnly, p -> false, visit);
    }

    private void visitContents(Level level, BlockPos min, BlockPos max, boolean fixedOnly,
                               Predicate<BlockPos> known, ObjLongConsumer<ItemStack> visit) {
        BlockPos a = lo(min, max), b = hi(min, max);
        visitContents(level, a, b, fixedOnly, known, visit, () -> containers(level, a, b, fixedOnly, known));
    }

    private void visitContents(Level level, BlockPos a, BlockPos b, boolean fixedOnly, Predicate<BlockPos> known,
                               ObjLongConsumer<ItemStack> visit, Supplier<List<IItemHandler>> targets) {
        for (Stockpiles.Area area : areas(level, a, b)) {
            if (fixedOnly && StockpileData.get((ServerLevel) level).owner(area) != null) continue;
            for (Pos p : area.cellsIn(StockpileData.pos(a), StockpileData.pos(b))) {
                BlockPos bp = StockpileData.block(p);
                if (fixedOnly ? known.test(bp) || !LoadedBlockGrid.ready(level, bp) : !level.isLoaded(bp)) continue;
                Held h = held(level, bp, level.getBlockState(bp));
                if (h != null) visit.accept(h.stack(1), h.count());
            }
        }
        for (IItemHandler h : targets.get()) {
            for (int i = 0; i < h.getSlots(); i++) {
                ItemStack st = h.getStackInSlot(i);
                if (!st.isEmpty()) visit.accept(fixedOnly ? st.copyWithCount(1) : st, st.getCount());
            }
        }
    }

    @Override
    public ItemStack take(Level level, BlockPos min, BlockPos max, Predicate<ItemStack> filter, int amount, boolean simulate) {
        return withdraw(level, min, max, filter, amount, simulate, Selection.ANY_STORE).stack();
    }

    @Override
    public Map<Item, Integer> fixedAvailable(Level level, BlockPos center, int radius) {
        if (radius < 0 || !(level instanceof ServerLevel server) || !server.getServer().isSameThread()) return Map.of();
        BlockPos a = center.offset(-radius, -radius, -radius), b = center.offset(radius, radius, radius);
        Map<Item, Integer> out = new LinkedHashMap<>();
        StockpileData data = StockpileData.get(server);
        for (Stockpiles.Area area : areas(level, a, b)) {
            if (data.owner(area) != null) continue;
            for (Pos cell : area.cellsIn(StockpileData.pos(a), StockpileData.pos(b))) {
                BlockPos at = StockpileData.block(cell);
                if (!LoadedBlockGrid.ready(level, at)) continue;
                Held held = held(level, at, level.getBlockState(at));
                if (held != null && (!held.isCrate()
                        || ItemStack.isSameItemSameComponents(held.cargo(), new ItemStack(held.item())))) {
                    addPlain(out, held.item(), held.count());
                }
            }
        }
        for (IItemHandler h : containers(level, a, b, true)) {
            for (int slot = 0; slot < h.getSlots(); slot++) {
                ItemStack at = h.getStackInSlot(slot);
                if (at.isEmpty() || !ItemStack.isSameItemSameComponents(at, new ItemStack(at.getItem()))) continue;
                ItemStack free = h.extractItem(slot, at.getCount(), true);
                if (!free.isEmpty() && ItemStack.isSameItemSameComponents(at, free))
                    addPlain(out, free.getItem(), Math.min(at.getCount(), free.getCount()));
            }
        }
        return Map.copyOf(out);
    }

    private static void addPlain(Map<Item, Integer> out, Item item, int count) {
        if (count > 0) out.merge(item, count, (a, b) -> (int) Math.min(Integer.MAX_VALUE, (long) a + b));
    }

    @Override
    public ItemStack takeFixedNear(Level level, BlockPos center, int radius, Predicate<ItemStack> filter,
                                   int amount, boolean simulate) {
        if (radius < 0) return ItemStack.EMPTY;
        return takeFixed(level, center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius),
                filter, amount, simulate);
    }

    @Override
    public ItemStack takeFixed(Level level, BlockPos min, BlockPos max, Predicate<ItemStack> filter,
                               int amount, boolean simulate) {
        if (!(level instanceof ServerLevel server) || !server.getServer().isSameThread()) return ItemStack.EMPTY;
        return withdraw(level, min, max, filter, amount, simulate, Selection.FIXED_STACK).stack();
    }

    @Override
    public int withdrawFixed(Level level, BlockPos min, BlockPos max, Predicate<ItemStack> filter,
                             int amount, boolean simulate) {
        if (!(level instanceof ServerLevel server) || !server.getServer().isSameThread()) return 0;
        return withdraw(level, min, max, filter, amount, simulate, Selection.FIXED_UNITS).units();
    }

    private enum Selection { ANY_STORE, FIXED_STACK, FIXED_UNITS }

    private record Withdrawal(ItemStack sample, int units) {
        ItemStack stack() {
            return units == 0 || sample.isEmpty() ? ItemStack.EMPTY : sample.copyWithCount(units);
        }
    }

    private Withdrawal withdraw(Level level, BlockPos min, BlockPos max, Predicate<ItemStack> filter,
                                int amount, boolean simulate, Selection selection) {
        if (level.isClientSide() || amount <= 0) return new Withdrawal(ItemStack.EMPTY, 0);
        boolean fixedOnly = selection != Selection.ANY_STORE;
        boolean single = selection != Selection.FIXED_UNITS;
        BlockPos a = lo(min, max), b = hi(min, max);
        ItemStack kind = null;   // only a stack request locks the kind on its first match
        int count = 0;

        // Blocks first, from the top layer down.
        for (Stockpiles.Area area : areas(level, a, b)) {
            if (fixedOnly && StockpileData.get((ServerLevel) level).owner(area) != null) continue;
            List<Pos> cells = area.cellsIn(StockpileData.pos(a), StockpileData.pos(b));
            for (int i = cells.size() - 1; i >= 0 && count < amount; i--) {
                BlockPos bp = StockpileData.block(cells.get(i));
                if (fixedOnly ? !LoadedBlockGrid.ready(level, bp) : !level.isLoaded(bp)) continue;
                BlockState s = level.getBlockState(bp);
                Held h = held(level, bp, s);
                if (h == null) continue;
                ItemStack here = h.stack(1);
                if (kind == null ? !filter.test(here) : !ItemStack.isSameItemSameComponents(kind, here)) continue;
                if (single && kind == null) {
                    kind = here;
                    amount = Math.min(amount, kind.getMaxStackSize());   // one stack at most
                }
                int want = Math.min(h.count(), amount - count);
                if (simulate) count += want;
                else count += takeFrom(level, bp, s, h, want);
            }
        }

        // Then items from the containers.
        for (IItemHandler h : containers(level, a, b, fixedOnly)) {
            for (int i = 0; i < h.getSlots() && count < amount; i++) {
                ItemStack st = h.getStackInSlot(i);
                if (st.isEmpty()) continue;
                if (kind == null ? !filter.test(st) : !ItemStack.isSameItemSameComponents(kind, st)) continue;
                int want = single && kind == null ? Math.min(amount, st.getMaxStackSize()) : amount - count;
                ItemStack got = h.extractItem(i, want, simulate);
                if (got.isEmpty()) continue;
                if (single && kind == null) {
                    kind = got.copyWithCount(1);
                    amount = Math.min(amount, kind.getMaxStackSize());
                }
                count += got.getCount();
            }
        }
        return new Withdrawal(kind == null ? ItemStack.EMPTY : kind, count);
    }

    /**
     * As {@link #take}, from the store {@link #locateNear} names first, so goods leave the store the taker walked to; the
     * other stores only make up the rest of the same kind.
     */
    @Override
    public ItemStack takeNear(Level level, BlockPos center, int radius, Predicate<ItemStack> filter, int amount, boolean simulate) {
        BlockPos a = center.offset(-radius, -radius, -radius), b = center.offset(radius, radius, radius);
        Optional<BlockPos> near = locateNear(level, center, radius, filter);
        if (near.isEmpty()) return take(level, a, b, filter, amount, simulate);   // a pack animal's load, or nothing
        ItemStack got = take(level, near.get(), near.get(), filter, amount, simulate);
        if (got.isEmpty()) return take(level, a, b, filter, amount, simulate);
        int rest = Math.min(amount, got.getMaxStackSize()) - got.getCount();
        if (rest <= 0 || simulate) return simulate && rest > 0 ? take(level, a, b, t -> ItemStack.isSameItemSameComponents(t, got), amount, true) : got;
        got.grow(take(level, a, b, t -> ItemStack.isSameItemSameComponents(t, got), rest, false).getCount());
        return got;
    }

    /**
     * The store nearest {@code center} that holds a matching item, so whoever walks to it does not cross town past a
     * nearer one: of each stockpile the cell taken from first (top layer first), and every container.
     */
    @Override
    public Optional<BlockPos> locateNear(Level level, BlockPos center, int radius, Predicate<ItemStack> filter) {
        return nearest(level, center, radius, filter, false);
    }

    @Override
    public Optional<BlockPos> locateFixedNear(Level level, BlockPos center, int radius, Predicate<ItemStack> filter) {
        if (!(level instanceof ServerLevel server) || !server.getServer().isSameThread()) return Optional.empty();
        return nearest(level, center, radius, filter, true);
    }

    private Optional<BlockPos> nearest(Level level, BlockPos center, int radius, Predicate<ItemStack> filter, boolean fixedOnly) {
        if (level.isClientSide() || radius < 0) return Optional.empty();
        BlockPos a = center.offset(-radius, -radius, -radius), b = center.offset(radius, radius, radius);
        BlockPos best = null;
        for (Stockpiles.Area area : areas(level, a, b)) {
            if (fixedOnly && StockpileData.get((ServerLevel) level).owner(area) != null) continue;
            BlockPos p = topCell(level, area, a, b, filter, fixedOnly);
            if (p != null && (best == null || p.distSqr(center) < best.distSqr(center))) best = p;
        }
        for (BlockPos p : blockEntitiesIn(level, a, b)) {
            if (best != null && p.distSqr(center) >= best.distSqr(center)) continue;
            if (fixedOnly) {
                if (!withinPublicStore(level, p, a, b, ignored -> false)) continue;
                var h = container(level, p);
                if (h != null && holds(h, filter)) best = p.immutable();
            } else if (stores(level, p, filter)) best = p.immutable();
        }
        return Optional.ofNullable(best);
    }

    /** The cell of {@code area} within the box that a matching item is taken from first, or null. */
    @Nullable
    private static BlockPos topCell(Level level, Stockpiles.Area area, BlockPos a, BlockPos b, Predicate<ItemStack> filter, boolean fixedOnly) {
        List<Pos> cells = area.cellsIn(StockpileData.pos(a), StockpileData.pos(b));
        for (int i = cells.size() - 1; i >= 0; i--) {
            BlockPos bp = StockpileData.block(cells.get(i));
            if (fixedOnly ? !LoadedBlockGrid.ready(level, bp) : !level.isLoaded(bp)) continue;
            Held h = held(level, bp, level.getBlockState(bp));
            if (h != null && filter.test(h.stack(1))) return bp;
        }
        return null;
    }

    /** Whether the container at {@code p}, or a pouch in it, holds a matching item. */
    private static boolean stores(Level level, BlockPos p, Predicate<ItemStack> filter) {
        IItemHandler h = container(level, p);
        if (h == null) return false;
        if (holds(h, filter)) return true;
        for (IItemHandler pouch : com.cybersicilian.exile_core.storage.pouch.Pouches.inside(h)) {
            if (holds(pouch, filter)) return true;
        }
        return false;
    }

    /** Where {@link #take} would take a matching item first: a stockpile cell, top layer first, then a container. */
    @Override
    public Optional<BlockPos> locate(Level level, BlockPos min, BlockPos max, Predicate<ItemStack> filter) {
        if (level.isClientSide()) return Optional.empty();
        BlockPos a = lo(min, max), b = hi(min, max);
        for (Stockpiles.Area area : areas(level, a, b)) {
            BlockPos p = topCell(level, area, a, b, filter, false);
            if (p != null) return Optional.of(p);
        }
        for (BlockPos p : blockEntitiesIn(level, a, b)) if (stores(level, p, filter)) return Optional.of(p.immutable());
        return Optional.empty();
    }

    private static boolean holds(IItemHandler h, Predicate<ItemStack> filter) {
        for (int i = 0; i < h.getSlots(); i++) {
            ItemStack st = h.getStackInSlot(i);
            if (!st.isEmpty() && filter.test(st)) return true;
        }
        return false;
    }

    @Override
    public ItemStack put(Level level, BlockPos min, BlockPos max, ItemStack stack, boolean simulate) {
        return put(level, min, max, stack, simulate, false);
    }

    @Override
    public ItemStack putFixedNear(Level level, BlockPos center, int radius, ItemStack stack, boolean simulate) {
        if (radius < 0) return stack;
        return putFixed(level, center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius),
                stack, simulate);
    }

    @Override
    public ItemStack putFixed(Level level, BlockPos min, BlockPos max, ItemStack stack, boolean simulate) {
        if (!(level instanceof ServerLevel server) || !server.getServer().isSameThread()) return stack;
        return put(level, min, max, stack, simulate, true);
    }

    @Override
    public Deposit depositNear(Level level, BlockPos center, int radius) {
        if (!(level instanceof ServerLevel server) || radius < 0) return StockpileAccess.super.depositNear(level, center, radius);
        BlockPos a = center.offset(-radius, -radius, -radius), b = center.offset(radius, radius, radius);
        // Discover once per button press. Read capacity on every insert. A placed block or pile
        // may change a neighbour's capabilities, so reacquire after a structural change.
        java.util.function.LongSupplier version = () -> com.cybersicilian.exile_core.house.ChunkStamps.version(server);
        var stores = new DepositTargets<>(() -> hosts(level, a, b, false, p -> false), version);
        var batch = new DepositTargets<>(() -> Pouches.withPouches(stores.get()), version);
        return new Deposit() {
            public Map<ResourceLocation, Long> contents() {
                // A pouch view snapshots the kinds it held. Reopen those views for the final count.
                batch.invalidate();
                Map<ResourceLocation, Long> out = new LinkedHashMap<>();
                visitContents(level, a, b, false, p -> false,
                        (sample, units) -> out.merge(BuiltInRegistries.ITEM.getKey(sample.getItem()), units, Long::sum), batch);
                return out;
            }

            public ItemStack put(ItemStack stack) {
                var left = StockpileService.this.put(level, a, b, stack, false, false, batch);
                if (left.getCount() < stack.getCount() && stack.getItem() instanceof com.cybersicilian.exile_core.storage.pouch.PartsPouchItem)
                    batch.invalidate();
                return left;
            }
        };
    }

    /** A rack feeds just this physical cell. Never fall back to a chest, animal, pouch or remote store. */
    ItemStack putPile(ServerLevel level, BlockPos pos, ItemStack stack, boolean simulate) {
        return put(level, pos, pos, stack, simulate, true, List::of);
    }

    private ItemStack put(Level level, BlockPos min, BlockPos max, ItemStack stack, boolean simulate, boolean fixedOnly) {
        BlockPos a = lo(min, max), b = hi(min, max);
        return put(level, a, b, stack, simulate, fixedOnly, () -> containers(level, a, b, fixedOnly));
    }

    private ItemStack put(Level level, BlockPos a, BlockPos b, ItemStack stack, boolean simulate, boolean fixedOnly,
                          Supplier<List<IItemHandler>> targets) {
        if (level.isClientSide() || stack.isEmpty()) return stack;
        ItemStack left = stack.copy();

        Item item = left.getItem();
        boolean crate = !StorageRules.isPlaceable(left);
        // Keep existing destinations for automatic item deliveries. Overflow can use the yard.
        if (crate) {
            left = putInContainers(targets.get(), left, simulate);
            if (left.isEmpty()) return left;
        }
        Block block = item instanceof BlockItem bi ? bi.getBlock() : null;
        // A yard cell holds one whole block. Never unpack half a door or bed as loose stock.
        if (crate || block != null && !(block instanceof EntityBlock)
                && !block.defaultBlockState().hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                && !block.defaultBlockState().hasProperty(BlockStateProperties.BED_PART)) {
            StockpileData data = StockpileData.get((ServerLevel) level);
            BlockState place = crate ? StockpileRegistry.PILE.get().defaultBlockState() : block.defaultBlockState();
            // Fill matching crates or block piles before claiming new space.
            for (Stockpiles.Area area : areas(level, a, b)) {
                if (fixedOnly && data.owner(area) != null) continue;
                int per = data.perCell(area);
                for (Pos p : area.cellsIn(StockpileData.pos(a), StockpileData.pos(b))) {
                    if (left.isEmpty() || !crate && per < 2) break;
                    BlockPos bp = StockpileData.block(p);
                    if (fixedOnly ? !LoadedBlockGrid.ready(level, bp) : !level.isLoaded(bp)) continue;
                    BlockState s = level.getBlockState(bp);
                    if (crate) {
                        if (s.is(StockpileRegistry.PILE.get())) left.shrink(StockpileCrates.topUp(level, bp, left, simulate));
                        continue;
                    }
                    Held h = held(level, bp, s);
                    if (h == null || h.isCrate() || h.item() != item || h.count() >= per) continue;
                    boolean pile = s.is(StockpileRegistry.PILE.get());
                    if (!pile && (!s.is(block) || h.count() != 1)) continue;   // a double slab stays as it is
                    if (!pile && !level.isUnobstructed(StockpileRegistry.PILE.get().defaultBlockState(), bp,
                            CollisionContext.empty())) continue;
                    int add = Math.min(per - h.count(), left.getCount());
                    if (!simulate) {
                        if (!pile && !level.setBlock(bp, StockpileRegistry.PILE.get().defaultBlockState(), Block.UPDATE_ALL)) continue;
                        if (!(level.getBlockEntity(bp) instanceof StockpilePileBlockEntity pb)) {
                            if (!pile && level.getBlockState(bp).is(StockpileRegistry.PILE.get())) {
                                level.setBlock(bp, s, Block.UPDATE_ALL);
                            }
                            continue;
                        }
                        pb.set(item, h.count() + add);
                        add = Math.min(add, Math.max(0, pb.count() - h.count()));
                    }
                    left.shrink(add);
                }
            }
            // Then new cells, lowest first, resting on the floor or on a block.
            Set<BlockPos> filled = new HashSet<>();
            for (Stockpiles.Area area : areas(level, a, b)) {
                if (fixedOnly && data.owner(area) != null) continue;
                int per = fixedOnly && !crate ? data.perCell(area) : 1;
                for (Pos p : area.cellsIn(StockpileData.pos(a), StockpileData.pos(b))) {
                    if (left.isEmpty()) break;
                    BlockPos bp = StockpileData.block(p);
                    if (fixedOnly ? !LoadedBlockGrid.ready(level, bp) : !level.isLoaded(bp)) continue;
                    if (!level.getBlockState(bp).canBeReplaced()) continue;
                    BlockPos below = bp.below();
                    boolean resting = p.y() == area.y() || filled.contains(below) || !level.getBlockState(below).isAir();
                    if (!resting || !place.canSurvive(level, bp)
                            || !crate && !level.isUnobstructed(place, bp, CollisionContext.empty())) continue;
                    int moved = crate ? StockpileCrates.place(level, bp, left, simulate)
                            : placeLoad(level, bp, place, left, per, simulate);
                    if (moved == 0) continue;
                    filled.add(bp);
                    left.shrink(moved);
                }
            }
        }

        // Do not turn the last few planks into chest inventory when every physical yard is full.
        if (crate || left.isEmpty() || fixedOnly && StorageRules.refusedInItemStorage(left)) return left;
        return putInContainers(targets.get(), left, simulate);
    }

    /** Pack an incoming public load into as few cells as possible. A first load of soil must leave
     * places for stone and timber. A lone block stays a block and the dry run checks the same collisions. */
    private static int placeLoad(Level level, BlockPos at, BlockState block, ItemStack load, int per, boolean simulate) {
        int n = Math.min(per, load.getCount());
        if (n > 1 && load.getComponentsPatch().isEmpty() && units(block) == 1) {
            BlockState pile = StockpileRegistry.PILE.get().defaultBlockState();
            if (level.isUnobstructed(pile, at, CollisionContext.empty()) && pile.canSurvive(level, at)) {
                if (simulate) return n;
                BlockState before = level.getBlockState(at);
                if (!level.setBlock(at, pile, Block.UPDATE_ALL)) return 0;
                if (level.getBlockEntity(at) instanceof StockpilePileBlockEntity placed) {
                    placed.set(load.getItem(), n);
                    return placed.count();
                }
                if (level.getBlockState(at).is(pile.getBlock())) level.setBlock(at, before, Block.UPDATE_ALL);
                return 0;
            }
        }
        return simulate || level.setBlock(at, block, Block.UPDATE_ALL) ? 1 : 0;
    }

    private static ItemStack putInContainers(List<IItemHandler> targets, ItemStack left, boolean simulate) {
        for (IItemHandler h : targets) {
            if (left.isEmpty()) break;
            left = ItemHandlerHelper.insertItemStacked(h, left, simulate);
        }
        return left;
    }

    @Override
    public boolean isUnownedStockpile(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel sl)) return false;
        Stockpiles.Area a = StockpileData.get(sl).containing(pos);
        return a != null && StockpileData.get(sl).owner(a) == null;
    }

    @Override
    public Optional<java.util.UUID> stockpileOwner(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel sl)) return Optional.empty();
        Stockpiles.Area a = StockpileData.get(sl).containing(pos);
        return a == null ? Optional.empty() : Optional.ofNullable(StockpileData.get(sl).owner(a));
    }

    @Override
    public void setStockpileOwner(Level level, BlockPos pos, @Nullable java.util.UUID owner) {
        if (!(level instanceof ServerLevel sl)) return;
        StockpileData data = StockpileData.get(sl);
        Stockpiles.Area a = data.containing(pos);
        if (a != null) data.setOwner(a, owner);
    }
}
