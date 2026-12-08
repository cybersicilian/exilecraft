package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile.rules.ProcessJob;
import com.cybersicilian.exile.rules.StageBoard;
import com.cybersicilian.exile_core.fire.FuelTable;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedPartBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.process.hub.Courier;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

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

    private KilnYard() {}

    /** A container in the yard. */
    record Bin(BlockPos at, IItemHandler items) {}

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
        if (yard.contains(CARRY)) {
            CompoundTag c = yard.getCompound(CARRY);
            ItemStack item = ItemStack.parseOptional(level.registryAccess(), c.getCompound("item"));
            BlockPos from = BlockPos.of(c.getLong("from")), to = BlockPos.of(c.getLong("to"));
            int left = c.getInt("left") - 1, total = Math.max(1, c.getInt("total"));
            if (left > 0) {
                c.putInt("left", left);
                Courier.step(level, from, to, item, 1 - left / (double) total, level.getGameTime());
            } else {
                yard.remove(CARRY);
                Courier.arrive(level, to);
                arrive(level, kiln, yard, c.getString("kind"), item, from, to);
                yard.putInt(IDLE, 0);   // set down: the next carry is planned at once
                changed = true;
            }
        } else if (mode != Mode.HAND) {
            int idle = yard.getInt(IDLE);   // counted here, not from the game time, so a GameTest can tick it in a loop
            if (idle > 0) yard.putInt(IDLE, idle - 1);
            else {
                String why = plan(level, kiln, yard, mode, bins(level, kiln), kiln.next());
                changed |= yard.contains(CARRY) || !why.equals(yard.getString(WHY));
                yard.putString(WHY, why);
                yard.putInt(IDLE, DECIDE_EVERY);
            }
        }
        data.put(TAG, yard);
        return changed;
    }

    /** Starts the carry {@code step} wants, or says why it can't (empty: nothing to do). */
    private static String plan(ServerLevel level, KilnHatchBlockEntity kiln, CompoundTag yard, Mode mode, List<Bin> bins, Step step) {
        BlockPos hatch = kiln.getBlockPos();
        return switch (step) {
            case Step.Take t -> {
                Optional<Bin> to = bins.stream().filter(b -> ItemHandlerHelper.insertItem(b.items(), t.what().copy(), true).isEmpty()).findFirst();
                if (to.isEmpty()) yield CHESTS_FULL;
                start(level, yard, OUT, kiln.takeFired(), hatch, to.get().at());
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
    private static boolean fetch(ServerLevel level, CompoundTag yard, List<Bin> bins, Predicate<ItemStack> takes, int most,
                                 String kind, BlockPos hatch) {
        for (Bin b : bins) {
            for (int i = 0; i < b.items().getSlots(); i++) {
                ItemStack peek = b.items().getStackInSlot(i);
                if (peek.isEmpty() || !takes.test(peek)) continue;
                ItemStack got = b.items().extractItem(i, Math.min(most, peek.getCount()), false);
                if (got.isEmpty()) continue;
                start(level, yard, kind, got, b.at(), hatch);
                return true;
            }
        }
        return false;
    }

    private static void start(ServerLevel level, CompoundTag yard, String kind, ItemStack item, BlockPos from, BlockPos to) {
        CompoundTag c = new CompoundTag();
        c.putString("kind", kind);
        c.put("item", item.saveOptional(level.registryAccess()));
        c.putLong("from", from.asLong());
        c.putLong("to", to.asLong());
        int ticks = Courier.ticks(from, to);
        c.putInt("total", ticks);
        c.putInt("left", ticks);
        yard.put(CARRY, c);
    }

    /** The carry is set down: pieces and fuel go in, an igniter lights it and comes back, fired pieces go in a chest. */
    private static void arrive(ServerLevel level, KilnHatchBlockEntity kiln, CompoundTag yard, String kind, ItemStack item,
                               BlockPos from, BlockPos to) {
        List<Bin> bins = bins(level, kiln);
        Worker hand = hand(level, bins, kiln.getBlockPos());
        switch (kind) {
            case IN -> {
                kiln.offer(hand, item);
                store(level, bins, from, item);   // what the kiln left goes back where it came from
            }
            case LIGHT -> {
                kiln.ignite(hand, item);
                store(level, bins, from, item);
            }
            default -> {
                ItemStack done = item.copy();
                store(level, bins, to, item);
                ListTag list = yard.getList(DONE, Tag.TAG_COMPOUND);
                CompoundTag d = new CompoundTag();
                d.put("item", done.saveOptional(level.registryAccess()));
                d.putLong("at", to.asLong());
                list.add(d);
                while (list.size() > StageBoard.MAX_ROWS) list.remove(0);
                yard.put(DONE, list);
            }
        }
    }

    /** Puts {@code stack} in the container at {@code first}, else any in the yard, else sets it down there. */
    private static void store(ServerLevel level, List<Bin> bins, BlockPos first, ItemStack stack) {
        if (stack.isEmpty()) return;
        ItemStack rest = stack.copy();   // a handler may keep the stack it is given, so the caller's is emptied first
        stack.setCount(0);
        for (Bin b : bins) if (b.at().equals(first)) rest = ItemHandlerHelper.insertItem(b.items(), rest, false);
        for (Bin b : bins) if (!rest.isEmpty()) rest = ItemHandlerHelper.insertItem(b.items(), rest, false);
        if (!rest.isEmpty()) Block.popResource(level, first, rest);
    }

    /** The yard's hands at the hatch: it spends what it uses, and what it is handed goes to the yard's containers. */
    private static Worker hand(ServerLevel level, List<Bin> bins, BlockPos hatch) {
        return Worker.mob(FakePlayerFactory.getMinecraft(level), skill -> 0, rest -> {
            store(level, bins, hatch, rest.copy());
            return ItemStack.EMPTY;
        });
    }

    /** The containers in the yard, nearest rows first; never the kiln itself or another machine's formed cells. */
    static List<Bin> bins(ServerLevel level, KilnHatchBlockEntity kiln) {
        BlockPos h = kiln.getBlockPos();
        List<Bin> out = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(h.offset(-RADIUS, -BELOW, -RADIUS), h.offset(RADIUS, ABOVE, RADIUS))) {
            BlockEntity be = level.getBlockEntity(p);
            if (be == null || be instanceof KilnHatchBlockEntity || be instanceof FormedPartBlockEntity
                    || be instanceof FormedMasterBlockEntity) continue;
            IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, p, null);
            if (items != null) out.add(new Bin(p.immutable(), items));
        }
        return out;
    }

    // --- the board ----------------------------------------------------------------------------------------------

    /** Every piece in the yard as a job: carried in, fired, carried out, done. */
    static List<StageBoard.Entry<Piece>> entries(ServerLevel level, KilnHatchBlockEntity kiln, CompoundTag data, Mode mode) {
        CompoundTag yard = data.getCompound(TAG);
        String why = mode == Mode.HAND ? BY_HAND : yard.getString(WHY);
        BlockPos hatch = kiln.getBlockPos();
        List<Bin> bins = bins(level, kiln);
        List<StageBoard.Entry<Piece>> out = new ArrayList<>();
        int out0 = bins.isEmpty() ? ProcessJob.MIN_CARRY_TICKS : Courier.ticks(hatch, bins.get(0).at());
        for (ItemStack s : kiln.pieces()) {
            if (kiln.fired()) {
                out.add(entry(new Piece(s.copy(), s.copy(), hatch), 0, out0, 2, out0, CHESTS_FULL.equals(why) ? why : null));
            } else if (kiln.lit()) {
                out.add(entry(new Piece(s.copy(), fired(level, s), hatch), 0, kiln.burnLeft(), 1, kiln.burnLeft(), kiln.damped() ? HELD : null));
            } else {
                int fire = kiln.firingTicks(kiln.pieces());
                out.add(entry(new Piece(s.copy(), fired(level, s), hatch), 0, fire, 1, fire, why.isEmpty() ? null : why));
            }
        }
        if (yard.contains(CARRY)) {
            CompoundTag c = yard.getCompound(CARRY);
            ItemStack item = ItemStack.parseOptional(level.registryAccess(), c.getCompound("item"));
            boolean goingOut = OUT.equals(c.getString("kind"));
            if (goingOut || IN.equals(c.getString("kind")) && item.is(PotteryRegistry.FIRABLE)) {
                int total = c.getInt("total"), left = c.getInt("left");
                out.add(goingOut ? entry(new Piece(item, item, BlockPos.of(c.getLong("to"))), 0, total, 2, left, null)
                        : entry(new Piece(item, fired(level, item), hatch), total, kiln.firingTicks(List.of(item)), 0, left, null));
            }
        }
        for (Tag t : yard.getList(DONE, Tag.TAG_COMPOUND)) {
            CompoundTag d = (CompoundTag) t;
            ItemStack item = ItemStack.parseOptional(level.registryAccess(), d.getCompound("item"));
            out.add(entry(new Piece(item, item, BlockPos.of(d.getLong("at"))), 0, 0, 3, 0, null));
        }
        if (mode != Mode.HAND) {
            for (Bin b : bins) {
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
