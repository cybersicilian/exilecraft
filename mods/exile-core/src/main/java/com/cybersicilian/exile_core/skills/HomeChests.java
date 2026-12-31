package com.cybersicilian.exile_core.skills;

import static com.cybersicilian.exile_core.skills.OddJobsWaveTenPerks.*;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.house.ChestSeats;
import com.cybersicilian.exile_core.house.HouseData;
import com.cybersicilian.exile_core.house.Houses;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import com.cybersicilian.exile_core.lockpick.Locks;
import com.cybersicilian.exile_core.storage.LoadedStorage;
import com.cybersicilian.exile_core.storage.StorageBoxBlockEntity;
import com.cybersicilian.exile_core.storage.StorageRules;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

/** One set of access checks for the Ledger, sorting, pickup and crafting. Read each physical half once. */
public final class HomeChests {
    private HomeChests() {}

    static void actions() {
        PerkAction.add(MATCHING_SET, "touching chests of one kind", "Sort the whole row together.",
                c -> c.edit() && chest(c.p, c.b, false) != null, HomeChests::sort);
        PerkAction.add(ASSIGNED_SEATING, "an item and a chest at home",
                "Send this kind of item here at home. Repeat to release it.",
                c -> c.edit() && !c.h.isEmpty() && !StorageRules.refusedInItemStorage(c.h)
                        && Houses.inHome(c.p, c.p.blockPosition()) && chest(c.p, c.b, true) != null, c -> {
                    var be = c.l.getBlockEntity(c.b);
                    if (be == null || !ChestSeats.toggle(c.p, be, c.h)) return false;
                    if (c.b.equals(ChestSeats.destination(c.p, c.h))) Cue.show(c.p, c.b, c.h.copyWithCount(1));
                    else Cue.done(c.l, c.b);
                    return true;
                });
    }

    static boolean accessible(ServerPlayer p, BlockPos pos, boolean home) {
        var level = p.serverLevel();
        if (!PerkAction.allowed(p, pos) || Locks.keepsOut(level, pos, p) || home && !Houses.inHome(p, pos)) return false;
        var be = level.getBlockEntity(pos);
        if (!(be instanceof Container) || be.isRemoved()) return false;
        if (be instanceof RandomizableContainerBlockEntity loot && loot.getLootTable() != null) return false;
        if (be instanceof BaseContainerBlockEntity box && !box.canOpen(p)) return false;
        return !(be instanceof ChestBlockEntity) || !ChestBlock.isChestBlockedAt(level, pos);
    }

    static Container chest(ServerPlayer p, BlockPos pos, boolean home) {
        var level = p.serverLevel();
        if (!level.hasChunkAt(pos)) return null;
        var be = level.getBlockEntity(pos);
        if (be == null || !ChestSeats.isChest(be) || !accessible(p, pos, home)) return null;
        var state = be.getBlockState();
        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            var other = pos.relative(ChestBlock.getConnectedDirection(state));
            if (!accessible(p, other, home) || !level.getBlockState(other).is(state.getBlock())) return null;
        }
        return (Container) be;
    }

    static int size(Container box) {
        return box instanceof StorageBoxBlockEntity b ? b.openSlots() : box.getContainerSize();
    }

    /** A place that cannot take the exact stack never participates in a move. */
    private record Slot(Container box, int index) {
        ItemStack read() { return box.getItem(index); }
        boolean fits(ItemStack stack) {
            return stack.getCount() <= box.getMaxStackSize(stack) && box.canPlaceItem(index, stack)
                    && !ChestSeats.refuses(box, stack);
        }
    }

    /** Each input is a complete stack. Seat indices name boxes, -1 means free choice.
     * Reserve space for named kinds first. Nothing moves when the full plan cannot fit. */
    static int[] layout(int[] sizes, int[] seats) {
        int[] start = new int[sizes.length + 1];
        for (int i = 0; i < sizes.length; i++) start[i + 1] = Math.addExact(start[i], sizes[i]);
        int[] plan = new int[start[sizes.length]];
        Arrays.fill(plan, -1);
        int[] next = start.clone();
        for (int i = 0; i < seats.length; i++) {
            int box = seats[i];
            if (box == -1) continue;
            if (box < 0 || box >= sizes.length || next[box] >= start[box + 1]) return null;
            plan[next[box]++] = i;
        }
        int slot = 0;
        for (int i = 0; i < seats.length; i++) if (seats[i] == -1) {
            while (slot < plan.length && plan[slot] >= 0) slot++;
            if (slot == plan.length) return null;
            plan[slot++] = i;
        }
        return plan;
    }

    /** Stable item order within each group. Preserve components, counts and closed slots. */
    static boolean arrange(List<Container> boxes) {
        if (boxes.isEmpty()) return false;
        var slots = new ArrayList<Slot>();
        var stacks = new ArrayList<ItemStack>();
        var indices = new HashMap<BlockPos, Integer>();
        int[] sizes = new int[boxes.size()];
        for (int i = 0; i < boxes.size(); i++) {
            var box = boxes.get(i);
            if (box instanceof BlockEntity be && indices.put(be.getBlockPos(), i) != null) return false;
            sizes[i] = size(box);
            for (int j = 0; j < sizes[i]; j++) {
                var slot = new Slot(box, j);
                slots.add(slot);
                if (!slot.read().isEmpty()) stacks.add(slot.read().copy());
            }
        }
        if (stacks.isEmpty()) return false;
        stacks.sort(Comparator.comparing(s -> BuiltInRegistries.ITEM.getKey(s.getItem()).toString()));
        int[] seats = new int[stacks.size()];
        for (int i = 0; i < stacks.size(); i++) {
            var at = ChestSeats.reserved(boxes.getFirst(), stacks.get(i));
            seats[i] = at == null ? -1 : indices.getOrDefault(at, -2);
        }
        int[] plan = layout(sizes, seats);
        if (plan == null) return false;
        for (int i = 0; i < slots.size(); i++)
            if (plan[i] >= 0 && !slots.get(i).fits(stacks.get(plan[i]))) return false;
        for (int i = 0; i < slots.size(); i++) {
            var slot = slots.get(i);
            var stack = plan[i] < 0 ? ItemStack.EMPTY : stacks.get(plan[i]);
            if (!ItemStack.matches(stack, slot.read())) slot.box.setItem(slot.index, stack);
        }
        boxes.forEach(Container::setChanged);
        return true;
    }

    private static boolean sort(PerkAction c) {
        var pending = new ArrayDeque<BlockPos>();
        var seen = new HashSet<BlockPos>();
        var boxes = new ArrayList<Container>();
        boolean home = Houses.inHome(c.p, c.b);
        pending.add(c.b);
        while (!pending.isEmpty()) {
            var pos = pending.remove();
            if (!seen.add(pos) || !c.l.hasChunkAt(pos) || !c.l.getBlockState(pos).is(c.s.getBlock())) continue;
            var box = chest(c.p, pos, home);
            if (box == null || !home && HouseData.get(c.p.server).ownerAt(c.l.dimension().location().toString(), pos).isPresent()) continue;
            boxes.add(box);
            if (boxes.size() > 64) return false;
            for (var side : Direction.values()) pending.add(pos.relative(side));
        }
        if (!arrange(boxes)) return false;
        Cue.done(c.l, c.b);
        return true;
    }

    private static List<BlockPos> home(ServerPlayer p) {
        var h = HouseData.get(p.server).of(Characters.id(p));
        if (h == null || !h.found() || h.bounds.length < 6
                || !h.dimension.equals(p.level().dimension().location().toString())) return List.of();
        int[] b = h.bounds;
        // Do not enumerate an invalid or over-large saved region.
        long width = (long) (b[3] >> 4) - (b[0] >> 4) + 1, depth = (long) (b[5] >> 4) - (b[2] >> 4) + 1;
        if (width < 1 || depth < 1 || width * depth > 256) return List.of();
        return LoadedStorage.positions(p.serverLevel(), new BlockPos(b[0], b[1], b[2]), new BlockPos(b[3], b[4], b[5]));
    }

    static List<LedgerNotes.Note> stock(ServerPlayer p) {
        if (!ExileSkills.has(p, STOCKTAKE)) return List.of();
        var counts = new TreeMap<String, Long>();
        var names = new HashMap<String, Component>();
        for (BlockPos pos : home(p)) {
            var box = chest(p, pos, true);
            if (box == null) continue;
            for (int i = 0; i < size(box); i++) {
                var item = box.getItem(i);
                if (item.isEmpty()) continue;
                var id = BuiltInRegistries.ITEM.getKey(item.getItem()).toString();
                counts.merge(id, (long) item.getCount(), Long::sum);
                names.putIfAbsent(id, item.getItem().getDescription());
            }
        }
        var result = new ArrayList<LedgerNotes.Note>();
        counts.forEach((id, count) -> result.add(new LedgerNotes.Note("exile_core.tidying.stock", LedgerNotes.UNDATED,
                List.of(names.get(id), Component.literal(Long.toString(count))))));
        return result;
    }

    public static boolean draws(ServerPlayer p, BlockPos pos) {
        return ExileSkills.has(p, FOUND_IT) && Houses.inHome(p, p.blockPosition()) && Houses.inHome(p, pos);
    }

    /** Use physical halves. Exclude both halves from the rack's later capability query. */
    public static void supply(ServerPlayer p, BlockPos center, Set<BlockPos> places, List<IItemHandler> out) {
        if (!draws(p, center) || !p.blockPosition().closerThan(center, TidyPerks.REACH + 0.001)) return;
        for (var pos : home(p)) {
            if (!pos.closerThan(center, TidyPerks.REACH + 0.001)) continue;
            var be = p.level().getBlockEntity(pos);
            if (be == null || !ChestSeats.isChest(be)) continue;
            places.remove(pos);
            var state = be.getBlockState();
            if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE)
                places.remove(pos.relative(ChestBlock.getConnectedDirection(state)));
            var box = chest(p, pos, true);
            if (box != null) out.add(new InvWrapper(box));
        }
    }

    /** Replace exactly one spent ingredient per cell after a paid hand craft. Keep containers and damaged tools. */
    public static void refill(ServerPlayer p, Container grid, List<ItemStack> before) {
        if (before.size() != grid.getContainerSize() || !draws(p, p.blockPosition())) return;
        List<BlockPos> places = null;
        for (int i = 0; i < grid.getContainerSize(); i++) {
            var sample = before.get(i);
            var after = grid.getItem(i);
            if (sample.isEmpty() || sample.getCount() != after.getCount() + 1
                    || !after.isEmpty() && !ItemStack.isSameItemSameComponents(sample, after)) continue;
            if (places == null) places = home(p);
            var one = take(p, sample, places);
            if (!one.isEmpty()) grid.setItem(i, one.copyWithCount(sample.getCount()));
        }
    }

    private static ItemStack take(ServerPlayer p, ItemStack sample, List<BlockPos> places) {
        for (var pos : places) {
            if (!pos.closerThan(p.blockPosition(), TidyPerks.REACH + 0.001)) continue;
            var box = chest(p, pos, true);
            if (box == null) continue;
            for (int j = 0; j < size(box); j++)
                if (ItemStack.isSameItemSameComponents(sample, box.getItem(j))) return box.removeItem(j, 1);
        }
        return ItemStack.EMPTY;
    }
}
