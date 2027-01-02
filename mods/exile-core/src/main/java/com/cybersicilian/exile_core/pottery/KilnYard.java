package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile_core.multiblock.form.ThermalFlow;
import com.cybersicilian.exile.rules.ProcessJob;
import com.cybersicilian.exile.rules.StageBoard;
import com.cybersicilian.exile_core.fire.FuelTable;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.process.hub.Carry;
import com.cybersicilian.exile_core.process.hub.Courier;
import com.cybersicilian.exile_core.process.hub.HubStores;
import com.cybersicilian.exile_core.process.hub.HubBoard;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.work.Worker;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/**
 * The kiln yard (#2673, docs/process-command-centers.md): the formed built kiln as a process hub. Unfired pieces wait in
 * the yard's containers (any chest, crock or crate within {@link #RADIUS} of the hatch), with fuel, kindling and an
 * igniter. The courier ({@link Courier}) carries one load at a time: pieces to the hatch, then fuel and kindling, then
 * an igniter, and lights it through the same calls a hand makes ({@link KilnHatchBlockEntity#offer},
 * {@link KilnHatchBlockEntity#ignite}), so the firing takes exactly the hand's time. Fired pieces go back out to the
 * first container with room. Only pieces in {@code #exile_core:pottery/firable} are carried, so sand and clay kept
 * nearby stay put. It fires a full load ({@link Mode#FULL}), what is in when told ({@link Mode#NOW}, back to full once
 * lit), or not at all ({@link Mode#HAND}).
 *
 * <p>Every piece is a row on the panel's Jobs band: carried in, fired (time left), carried out, done (in a chest), from
 * a {@link ProcessJob} built from where the piece is now. The state lives in the formed machine's data under
 * {@link #TAG}; server side.
 */
final class KilnYard {
    /** Full loads (default), fire what is in now, or by hand only. */
    enum Mode { FULL, NOW, HAND }

    static final MachineSettings.Def SETTING = new MachineSettings.Def("yard", Items.CHEST, KilnPanel.KEY + "setting.yard", 3);
    static final String TAG = "yard";
    /** How far from the hatch the yard reaches, across and up/down. */
    static final int RADIUS = 6, BELOW = 3, ABOVE = 2;
    /** How often an idle courier looks for its next carry. */
    static final int DECIDE_EVERY = 10;
    /** Why the yard waits (keys under {@code exile_core.hub.why.}). */
    static final String FULL_LOAD = "full_load", FUEL = "fuel", KINDLING = "kindling", IGNITER = "igniter",
            CHESTS_FULL = "chests_full", HELD = "held", BY_HAND = "by_hand";
    private static final String CARRY = "carry", DONE = "done", WHY = "why", IDLE = "idle", IN = "in", LIGHT = "light", OUT = "out";

    private static final String BACK = "return", QUEUE = "hatch_returns";

    private KilnYard() {}

    static boolean carrying(CompoundTag data) { return data.getCompound(TAG).contains(CARRY); }

    /** A piece on the board: as it is now, what it fires into, and where it stands. */
    record Piece(ItemStack shown, ItemStack product, BlockPos at) {}

    static Mode mode(int option) { return Mode.values()[Math.floorMod(option, Mode.values().length)]; }

    // --- the courier --------------------------------------------------------------------------------------------

    /** One tick of the yard. True when its state changed (save and sync the machine). */
    static boolean tick(ServerLevel level, KilnHatchBlockEntity kiln, CompoundTag data, Mode mode) {
        CompoundTag yard = data.getCompound(TAG);
        boolean changed = false;
        if (kiln.lit() && yard.contains(DONE)) {   // a new firing: the last load's done rows go
            yard.remove(DONE);
            changed = true;
        }
        Optional<Carry> carry = Carry.read(yard, CARRY, level.registryAccess());
        if (carry.isPresent()) {
            Carry c = carry.get();
            if (c.left() > 1) {
                c.step(level).orElseThrow().write(yard,CARRY,level.registryAccess());
            } else if (c.left() <= 0 && yard.getInt(IDLE) > 0) {
                yard.putInt(IDLE,yard.getInt(IDLE)-1);
            } else {
                // A quote is not a delivery. Remove the live token before calling another inventory.
                yard.remove(CARRY);
                yard.putInt(IDLE,0);
                yard.remove(WHY);
                arrive(level,kiln,yard,c);
                if (!yard.contains(CARRY)) resume(yard);
                changed = true;
            }
        } else if (resume(yard)) {
            changed = true;
        } else if (mode != Mode.HAND) {
            int idle = yard.getInt(IDLE);   // counted here, not from the game time, so a GameTest can tick it in a loop
            if (idle > 0) yard.putInt(IDLE, idle - 1);
            else {
                Step step = kiln.next();
                // Waiting and blocked kilns still update the reason and idle clock, but need no containers.
                List<HubStores.Bin> nearby = step instanceof Step.Wait || step instanceof Step.Blocked ? List.of() : bins(level, kiln);
                String why = plan(level, kiln, yard, mode, nearby, step);
                changed |= yard.contains(CARRY) || !why.equals(yard.getString(WHY));
                yard.putString(WHY, why);
                yard.putInt(IDLE, DECIDE_EVERY);
            }
        }
        data.put(TAG, yard);
        return changed;
    }

    /** Starts the carry {@code step} wants, or says why it can't (empty: nothing to do). */
    private static String plan(ServerLevel level, KilnHatchBlockEntity kiln, CompoundTag yard, Mode mode, List<HubStores.Bin> bins, Step step) {
        BlockPos hatch = kiln.getBlockPos();
        return switch (step) {
            case Step.Take t -> {
                Optional<HubStores.Bin> to = HubStores.roomFor(bins, t.what());
                if (to.isEmpty()) yield CHESTS_FULL;
                Carry.start(OUT, kiln.takeFired(), hatch, to.get().at()).write(yard, CARRY, level.registryAccess());
                yield "";
            }
            case Step.Load l when "piece".equals(l.what()) -> {
                int room = kiln.room() - kiln.pieceCount();
                if (room > 0 && fetch(level, yard, bins, s -> s.is(PotteryRegistry.FIRABLE) && l.takes().test(s), room, IN, hatch)) yield "";
                if (kiln.pieces().isEmpty()) yield "";
                if (mode == Mode.FULL && room > 0) yield FULL_LOAD;
                yield l.orElse().map(next -> plan(level, kiln, yard, mode, bins, next)).orElse("");
            }
            case Step.Load l -> fetch(level, yard, bins, l.takes(), Integer.MAX_VALUE, IN, hatch) ? ""
                    : kiln.kindling() < FuelTable.kilnMinKindling() ? KINDLING : FUEL;
            case Step.Stroke s -> fetch(level, yard, bins, st -> !st.isEmpty() && s.tool().test(st), 1, LIGHT, hatch) ? "" : IGNITER;
            case Step.Wait w -> "";
            case Step.Blocked b -> "";
        };
    }

    /** Takes up to {@code most} of the first yard stack {@code takes} accepts and sets it off to the hatch. */
    private static boolean fetch(ServerLevel level, CompoundTag yard, List<HubStores.Bin> bins, Predicate<ItemStack> takes, int most,
                                 String kind, BlockPos hatch) {
        Optional<HubStores.Taken> got = HubStores.take(bins, takes, most);
        got.ifPresent(t -> Carry.start(kind, t.stack(), t.from().at(), hatch).write(yard, CARRY, level.registryAccess()));
        return got.isPresent();
    }

    /** Only transfer custody into an actual accepting handler. Keep a rejected or partial
     * remainder in the same saved carry, including a returned igniter or empty bucket. */
    private static void arrive(ServerLevel level, KilnHatchBlockEntity kiln, CompoundTag yard, Carry c) {
        if (c.item().isEmpty()) return;
        if (IN.equals(c.kind()) || LIGHT.equals(c.kind())) {
            var hand = Worker.mob(FakePlayerFactory.getMinecraft(level), skill -> 0, rest -> {
                returning(level,yard,c,rest);
                return ItemStack.EMPTY;
            });
            Courier.arrive(level,kiln.getBlockPos());
            if (IN.equals(c.kind())) kiln.offer(hand,c.item());
            else kiln.ignite(hand,c.item());
            returning(level,yard,c,c.item());
            return;
        }
        List<HubStores.Bin> stores = bins(level,kiln);
        ItemStack left = c.item().copy();
        for (var bin : stores) {
            if (!bin.at().equals(c.to())) continue;
            left = net.neoforged.neoforge.items.ItemHandlerHelper.insertItem(bin.items(),left,false);
            int n = c.item().getCount() - left.getCount();
            if (n > 0) {
                var arrived = c.item().copyWithCount(n);
                Courier.arrive(level,bin.at());
                if (OUT.equals(c.kind())) record(level,yard,bin.at(),arrived);
                ThermalFlow.delivered(kiln, OUT.equals(c.kind()) ? "kiln_bin" : "kiln_return",
                        c.from(),bin.at(),arrived,n);
            }
            break;
        }
        if (left.isEmpty()) return;
        // Walk any reroute from the refused bin. Never teleport the load to another chest.
        for (var bin : stores) {
            if (bin.at().equals(c.to())) continue;
            var refused = net.neoforged.neoforge.items.ItemHandlerHelper.insertItem(bin.items(),left.copy(),true);
            if (refused.getCount() < left.getCount()) {
                Carry.start(c.kind(),left,c.to(),bin.at()).write(yard,CARRY,level.registryAccess());
                return;
            }
        }
        new Carry(c.kind(),left,c.from(),c.to(),c.total(),0).write(yard,CARRY,level.registryAccess());
        yard.putInt(IDLE,DECIDE_EVERY);
        yard.putString(WHY,CHESTS_FULL);
    }

    private static void record(ServerLevel level, CompoundTag yard, BlockPos at, ItemStack actual) {
        var list = yard.getList(DONE, Tag.TAG_COMPOUND);
        var d = new CompoundTag();
        d.put("item",actual.saveOptional(level.registryAccess()));
        d.putLong("at",at.asLong());
        list.add(d);
        while (list.size() > StageBoard.MAX_ROWS) list.remove(0);
        yard.put(DONE,list);
    }

    private static void returning(ServerLevel level, CompoundTag yard, Carry c, ItemStack rest) {
        if (rest.isEmpty()) return;
        Carry back = Carry.start(BACK,rest.copy(),c.to(),c.from());
        if (!yard.contains(CARRY)) {
            back.write(yard,CARRY,level.registryAccess());
            return;
        }
        var queue = yard.getList(QUEUE,Tag.TAG_COMPOUND);
        var next = new CompoundTag();
        back.write(next,CARRY,level.registryAccess());
        queue.add(next);
        yard.put(QUEUE,queue);
    }

    private static boolean resume(CompoundTag yard) {
        var queue = yard.getList(QUEUE,Tag.TAG_COMPOUND);
        if (queue.isEmpty()) return false;
        yard.put(CARRY,queue.getCompound(0).getCompound(CARRY));
        queue.remove(0);
        if (queue.isEmpty()) yard.remove(QUEUE);
        return true;
    }

    /** Consume the token before handing out an item, even if unforming is re-entered.
     * Completed board entries and kept shelf stock are not additional drops. */
    static List<ItemStack> detach(ServerLevel level, CompoundTag data) {
        var yard = data.getCompound(TAG);
        var items = new ArrayList<ItemStack>();
        do {
            Carry.read(yard,CARRY,level.registryAccess()).map(Carry::item)
                    .filter(s -> !s.isEmpty()).ifPresent(items::add);
            yard.remove(CARRY);
        } while (resume(yard));
        return items;
    }

    static void release(ServerLevel level, CompoundTag data, BlockPos controller) {
        for (var stack : detach(level,data))
            net.minecraft.world.level.block.Block.popResource(level,controller,stack);
    }

    /** The containers in the yard; never a kiln hatch (this one or another). */
    static List<HubStores.Bin> bins(ServerLevel level, KilnHatchBlockEntity kiln) {
        return HubStores.around(level, kiln.getBlockPos(), RADIUS, BELOW, ABOVE, be -> be instanceof KilnHatchBlockEntity);
    }

    // --- the board ----------------------------------------------------------------------------------------------

    /** Every piece in the yard as a job: carried in, fired, carried out, done. */
    static List<StageBoard.Entry<Piece>> entries(ServerLevel level, KilnHatchBlockEntity kiln, CompoundTag data, Mode mode) {
        CompoundTag yard = data.getCompound(TAG);
        String why = mode == Mode.HAND ? BY_HAND : yard.getString(WHY);
        BlockPos hatch = kiln.getBlockPos();
        List<HubStores.Bin> bins = bins(level, kiln);
        List<StageBoard.Entry<Piece>> out = new ArrayList<>();
        int out0 = bins.isEmpty() ? ProcessJob.MIN_CARRY_TICKS : Courier.ticks(hatch, bins.get(0).at());
        // All waiting stacks share the slowest piece's time. Resolve it once for this board read.
        int fire = 0;
        for (ItemStack s : kiln.pieces()) {
            if (kiln.fired()) {
                out.add(entry(new Piece(s.copy(), s.copy(), hatch), 0, out0, 2, out0, CHESTS_FULL.equals(why) ? why : null));
            } else if (kiln.lit()) {
                out.add(entry(new Piece(s.copy(), fired(level, s), hatch), 0, kiln.burnLeft(), 1, kiln.burnLeft(), kiln.damped() ? HELD : null));
            } else {
                if (fire == 0) fire = kiln.firingTicks(kiln.pieces());
                out.add(entry(new Piece(s.copy(), fired(level, s), hatch), 0, fire, 1, fire, why.isEmpty() ? null : why));
            }
        }
        Carry.read(yard, CARRY, level.registryAccess()).ifPresent(c -> {
            ItemStack item = c.item();
            boolean goingOut = OUT.equals(c.kind());
            if (goingOut || IN.equals(c.kind()) && item.is(PotteryRegistry.FIRABLE)) {
                out.add(goingOut ? entry(new Piece(item, item, c.to()), 0, c.total(), 2, Math.max(1,c.left()), c.left() <= 0 ? CHESTS_FULL : null)
                        : entry(new Piece(item, fired(level, item), hatch), c.total(), kiln.firingTicks(List.of(item)), 0, c.left(), null));
            }
        });
        for (Tag t : yard.getList(DONE, Tag.TAG_COMPOUND)) {
            CompoundTag d = (CompoundTag) t;
            ItemStack item = ItemStack.parseOptional(level.registryAccess(), d.getCompound("item"));
            out.add(entry(new Piece(item, item, BlockPos.of(d.getLong("at"))), 0, 0, 3, 0, null));
        }
        if (mode != Mode.HAND) {
            for (HubStores.Bin b : bins) {
                for (int i = 0; i < b.items().getSlots(); i++) {
                    ItemStack s = b.items().getStackInSlot(i);
                    if (s.isEmpty() || !s.is(PotteryRegistry.FIRABLE) || KilnRecipes.firing(level, s, true) == null) continue;
                    int in = Courier.ticks(b.at(), hatch);
                    out.add(entry(new Piece(s.copy(), fired(level, s), b.at()), in, kiln.firingTicks(List.of(s)), 0, in, null));
                }
            }
        }
        return out;
    }

    /**
     * A piece's job: carry in ({@code in} ticks), fire ({@code fire}), carry out, done; at stage {@code index} with
     * {@code left} ticks of it to go, stopped for {@code why} or not. A carry already made shows as done.
     */
    private static StageBoard.Entry<Piece> entry(Piece p, int in, int fire, int index, int left, String why) {
        List<ProcessJob.Stage> stages = List.of(new ProcessJob.Stage(ProcessJob.Kind.CARRY, IN, Math.max(in, ProcessJob.MIN_CARRY_TICKS)),
                ProcessJob.Stage.work("fire", fire), new ProcessJob.Stage(ProcessJob.Kind.CARRY, OUT, ProcessJob.MIN_CARRY_TICKS),
                ProcessJob.Stage.collect());
        if (index == 2 && left > ProcessJob.MIN_CARRY_TICKS) {   // the carry out is as long as its walk
            stages = List.of(stages.get(0), stages.get(1), new ProcessJob.Stage(ProcessJob.Kind.CARRY, OUT, left), stages.get(3));
        }
        return new StageBoard.Entry<>(p, ProcessJob.restore(stages, index, left, why));
    }

    /** What a piece fires into (itself if the kiln doesn't fire it). */
    private static ItemStack fired(ServerLevel level, ItemStack s) {
        PotteryTables.Firing f = KilnRecipes.firing(level, s, true);
        return f == null ? s.copy() : new ItemStack(BuiltInRegistries.ITEM.get(f.result()), Math.max(1, f.count() * s.getCount()));
    }

    /** A carry in shows the piece, the firing the hatch, a carry out the fired piece, done the chest it is in. */
    private static final HubBoard.Lookups<Piece> LOOKUPS = new HubBoard.Lookups<>(Piece::product, Piece::at, (p, chip) ->
            switch (chip.kind()) {
                case CARRY -> IN.equals(chip.what()) ? p.shown() : p.product();
                case WORK -> new ItemStack(PotteryRegistry.KILN_HATCH_ITEM.get());
                case COLLECT -> new ItemStack(Items.CHEST);
            });

    /** The Jobs band: a row per piece, stopped first. */
    static List<MachinePanel.Job> jobs(ServerLevel level, KilnHatchBlockEntity kiln, CompoundTag data, Mode mode) {
        return HubBoard.jobs(entries(level, kiln, data, mode), LOOKUPS);
    }

    /** The first stopped piece, for the State band; null when none waits. */
    static StageBoard.Row<Piece> firstStopped(ServerLevel level, KilnHatchBlockEntity kiln, CompoundTag data, Mode mode) {
        return HubBoard.firstStopped(entries(level, kiln, data, mode));
    }
}
