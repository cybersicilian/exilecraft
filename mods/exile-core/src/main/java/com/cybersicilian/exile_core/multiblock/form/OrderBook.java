package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.form.QueuedProcessor.Line;
import com.cybersicilian.exile_core.multiblock.form.QueuedProcessor.Pass;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import com.cybersicilian.exile_core.multiblock.panel.QueueView;
import com.cybersicilian.exile_core.multiblock.panel.QueueView.Gate;
import com.cybersicilian.exile_core.multiblock.panel.QueueView.Mode;
import com.cybersicilian.exile_core.multiblock.panel.QueueView.Status;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.HashSet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** The controller owns its orders. Fittings are read again on every edit and work deadline.
 * Downgrades park unavailable orders in place. Finishing a list never starts unlimited manual production. */
public final class OrderBook {
    private static final String KEY = "production_orders";
    private static final String ORDER_KEY = "order_key";
    private static final UUID EMPTY = new UUID(0, 0);
    private static final String LANG = "exile_core.machine.production.";
    private static final int[] AMOUNTS = {1, 2, 4, 8, 16, 32, 64, 128, 256, 512};
    private static final int LANES = 8, DEPTH = 4;
    private final FormedMasterBlockEntity machine;
    private final Line line;
    private final int lanes, active, depth;
    private final boolean targets, conditions;
    private final List<List<Order>> queues = new ArrayList<>();
    private boolean enabled, flexible;
    private int revision, cursor;
    private final int[] waits = new int[LANES];
    private final boolean[] served = new boolean[LANES];
    // Attribution for the current work call only; never stock or payment authority.
    private final java.util.Map<UUID, Long> receipts = new java.util.LinkedHashMap<>();

    private static final class Order {
        UUID key;
        int plan, size, remaining, priority;
        Mode mode = Mode.MAKE;
        Gate gate = Gate.ALWAYS;
        ItemStack filter = ItemStack.EMPTY;
        boolean lostFilter;
        int amount() { return AMOUNTS[size]; }
    }

    public static boolean enabled(FormedMachine m) {
        return enabled(m.data());
    }

    public static boolean enabled(CompoundTag data) {
        return data.getCompound(KEY).getBoolean("enabled");
    }

    private static boolean suspended(FormedMachine machine) {
        return enabled(machine) && PanelControl.modular(machine) && machine.level() != null
                && !machine.level().isClientSide && FormBehaviours.of(machine.definition()).orElse(null) instanceof QueuedProcessor;
    }

    private static OrderBook open(FormedMachine machine) {
        if (!(machine instanceof FormedMasterBlockEntity m) || m.level() == null || m.level().isClientSide
                || !PanelControl.modular(m) || !(FormBehaviours.of(m.definition()).orElse(null) instanceof QueuedProcessor host))
            return null;
        var capacity = PanelControl.capacity(m);
        return capacity == null ? null : new OrderBook(m, host.production(m), capacity);
    }

    private OrderBook(FormedMasterBlockEntity machine, Line line, PanelControl.Capacity capacity) {
        var grade = capacity.grade();
        this.machine = machine;
        this.line = line;
        lanes = capacity.channels();
        active = capacity.active();
        depth = grade == PanelGrade.BRASS ? 1 : DEPTH;
        targets = grade.compareTo(PanelGrade.COBALT) >= 0;
        conditions = grade == PanelGrade.DURATIUM;
        for (int i = 0; i < LANES; i++) queues.add(new ArrayList<>());
        var data = machine.data().getCompound(KEY);
        enabled = data.getBoolean("enabled");
        revision = data.getInt("revision");
        cursor = Math.floorMod(data.getInt("cursor"), LANES);
        flexible = data.getBoolean("flexible");
        int[] saved = data.getIntArray("waits");
        for (int i=0;i<Math.min(saved.length,LANES);i++) waits[i]=Math.clamp(saved[i],0,LANES*2);
        // Bound recovery to the existing 8×4 queue. Only a new or repaired row needs randomness.
        var entries = data.getList("orders", Tag.TAG_COMPOUND);
        var seen = new HashSet<UUID>();
        var ambiguous = new HashSet<UUID>();
        int[] admitted = new int[LANES];
        int total = 0;
        for (int i = 0; i < entries.size() && total < LANES * DEPTH; i++) {
            var tag = entries.getCompound(i);
            int lane = tag.getInt("lane");
            if (lane < 0 || lane >= LANES || admitted[lane] >= DEPTH) continue;
            admitted[lane]++;
            total++;
            if (tag.hasUUID(ORDER_KEY)) {
                UUID id = tag.getUUID(ORDER_KEY);
                if (!seen.add(id)) ambiguous.add(id);
            }
        }
        boolean migrated = false;
        for (var entry : entries) {
            var t = (CompoundTag) entry;
            int lane = t.getInt("lane");
            if (lane < 0 || lane >= LANES || queues.get(lane).size() >= DEPTH) continue;
            var order = new Order();
            UUID id = t.hasUUID(ORDER_KEY) ? t.getUUID(ORDER_KEY) : EMPTY;
            // Neither copy of an ambiguous identifier can serve as a safe return target.
            if (EMPTY.equals(id) || ambiguous.contains(id)) {
                do id = UUID.randomUUID(); while (!seen.add(id));
                t.putUUID(ORDER_KEY, id);
                migrated = true;
            }
            order.key = id;
            order.plan = t.getInt("plan");
            order.size = Math.clamp(t.getInt("size"), 0, AMOUNTS.length - 1);
            order.remaining = Math.clamp(t.getInt("left"), 1, order.amount());
            order.priority = Math.clamp(t.getInt("priority"), 0, 2);
            order.mode = Mode.values()[Math.clamp(t.getInt("mode"), 0, Mode.values().length - 1)];
            order.gate = Gate.values()[Math.clamp(t.getInt("gate"), 0, Gate.values().length - 1)];
            order.filter = ItemStack.parseOptional(machine.level().registryAccess(), t.getCompound("filter"));
            order.lostFilter = t.contains("filter") && order.filter.isEmpty();
            queues.get(lane).add(order);
        }
        // Persist on first authorized server read even if no edit follows. Do not advance or
        // reorder production, reset an outstanding wait or drop an unknown legacy field.
        if (migrated) machine.changed();
    }

    private void save() {
        var data = new CompoundTag();
        // Edits leave the last successful work-call receipt intact.
        var previous = machine.data().getCompound(KEY);
        if (receipts.isEmpty() && previous.contains("dispatch_receipts", Tag.TAG_LIST))
            data.put("dispatch_receipts", previous.getList("dispatch_receipts", Tag.TAG_COMPOUND).copy());
        else if (!receipts.isEmpty()) {
            var paid = new ListTag();
            receipts.forEach((key, units) -> {
                var row = new CompoundTag();
                row.putUUID(ORDER_KEY, key);
                row.putLong("units", units);
                paid.add(row);
            });
            data.put("dispatch_receipts", paid);
        }
        data.putBoolean("enabled", enabled);
        data.putBoolean("flexible", flexible);
        data.putInt("revision", ++revision);
        data.putInt("cursor", cursor);
        data.putIntArray("waits", waits.clone());
        var list = new ListTag();
        for (int lane = 0; lane < LANES; lane++) for (var order : queues.get(lane)) {
            var t = new CompoundTag();
            t.putUUID(ORDER_KEY, order.key);
            t.putInt("lane", lane);
            t.putInt("plan", order.plan);
            t.putInt("size", order.size);
            t.putInt("left", order.remaining);
            t.putInt("priority", order.priority);
            t.putInt("mode", order.mode.ordinal());
            t.putInt("gate", order.gate.ordinal());
            if (!order.filter.isEmpty()) t.put("filter", order.filter.save(machine.level().registryAccess()));
            else if (order.lostFilter) t.put("filter", new CompoundTag());
            list.add(t);
        }
        data.put("orders", list);
        machine.data().put(KEY, data);
        machine.changed();
    }

    /** All arguments other than the revision describe a bounded gesture, never quantities or inventory content. */
    public static boolean edit(FormedMachine machine, ServerPlayer player, String command, int revision) {
        var book = open(machine);
        if (book == null) {
            if (!command.equals("toggle:0:0") || !suspended(machine)) return false;
            var data = machine.data().getCompound(KEY);
            if (revision != data.getInt("revision")) return false;
            data.putBoolean("enabled", false);
            data.putInt("revision", revision + 1);
            machine.changed();
            return true;
        }
        if (book.revision != revision || command.length() > 32) return false;
        var args = command.split(":", -1);
        if (args.length != 3) return false;
        try {
            if (!book.change(args[0], Integer.parseInt(args[1]), Integer.parseInt(args[2]), player.getMainHandItem()))
                return false;
        } catch (NumberFormatException bad) { return false; }
        book.save();
        return true;
    }

    private boolean change(String action, int lane, int index, ItemStack held) {
        if (lane < 0 || lane >= lanes || index < 0 || index >= depth) return false;
        var queue = queues.get(lane);
        if (action.equals("toggle")) { enabled = !enabled; return true; }
        if (action.equals("assist") && conditions) { flexible = !flexible; return true; }
        if (action.equals("add") && queue.size() < depth) {
            if (queue.isEmpty()) waits[lane] = 0;
            var o = new Order();
            o.key = UUID.randomUUID();
            o.plan = line.selected();
            o.remaining = o.amount();
            if (line.filters() && !held.isEmpty() && line.accepts(held)) o.filter = held.copyWithCount(1);
            queue.add(o);
            enabled = true;
            return true;
        }
        if (index >= queue.size()) return false;
        var o = queue.get(index);
        int step = action.endsWith("-") ? -1 : 1;
        switch (action) {
            case "remove" -> queue.remove(index);
            case "up" -> {
                if (index == 0) return false;
                java.util.Collections.swap(queue, index, index - 1);
            }
            case "plan", "plan-" -> {
                o.key = UUID.randomUUID();
                o.plan = Math.floorMod(o.plan + step, line.plans());
                o.remaining = o.amount();
            }
            case "amount", "amount-" -> {
                o.key = UUID.randomUUID();
                o.size = Math.floorMod(o.size + step, AMOUNTS.length);
                o.remaining = o.amount();
            }
            case "mode", "mode-" -> {
                if (depth == 1) return false;
                o.key = UUID.randomUUID();
                o.mode = Mode.values()[Math.floorMod(o.mode.ordinal() + step, targets ? 3 : 2)];
                o.remaining = o.amount();
            }
            case "priority", "priority-" -> {
                if (!targets) return false;
                o.priority = Math.floorMod(o.priority + step, 3);
            }
            case "gate", "gate-" -> {
                if (!conditions) return false;
                o.gate = Gate.values()[Math.floorMod(o.gate.ordinal() + step, Gate.values().length)];
            }
            case "filter", "clear" -> {
                if (!line.filters()) return false;
                if (action.equals("clear")) o.filter = ItemStack.EMPTY;
                else if (!held.isEmpty() && line.accepts(held)) o.filter = held.copyWithCount(1);
                else {
                    var options = line.inputs();
                    int next = 0;
                    for (int i = 0; i < options.size(); i++)
                        if (ItemStack.isSameItemSameComponents(options.get(i), o.filter)) next = i + 1;
                    o.filter = next == options.size() ? ItemStack.EMPTY : options.get(next).copyWithCount(1);
                }
                o.key = UUID.randomUUID();
                o.lostFilter = false;
                o.remaining = o.amount();
            }
            default -> { return false; }
        }
        return true;
    }

    private Pass attempt(Order o, boolean execute) { return attempt(o,execute,null); }

    private Pass attempt(Order o, boolean execute,
                         com.cybersicilian.exile.rules.multiblock.upgrade.RackTree.Row<FrameTool> head) {
        if (o.lostFilter || o.plan < 0 || o.plan >= line.plans()) return Pass.stop(Status.RECIPE);
        if (depth == 1 && (o.mode != Mode.MAKE || queues.getFirst().size() > 1)) return Pass.stop(Status.GRADE);
        if ((!targets && o.mode == Mode.MAINTAIN) || (!conditions && o.gate != Gate.ALWAYS)) return Pass.stop(Status.GRADE);
        if (o.gate != Gate.ALWAYS && !MachineSettings.admits(machine,o.gate == Gate.SIGNAL))
            return Pass.stop(Status.SIGNAL);
        int target = o.mode == Mode.MAINTAIN ? o.amount() : 0;
        if (head!=null && line instanceof StockLine stock)
            return stock.pass(o.plan,o.filter,target==0?o.remaining:Integer.MAX_VALUE,target,execute,head);
        return line.pass(o.plan, o.filter, target == 0 ? o.remaining : Integer.MAX_VALUE, target, execute);
    }

    /** A satisfied stock target yields its place until stock falls again. Other blocked orders retain FIFO order. */
    private int head(int lane) {
        var queue = queues.get(lane);
        int i = 0;
        while (i + 1 < Math.min(depth, queue.size()) && queue.get(i).mode == Mode.MAINTAIN
                && attempt(queue.get(i), false).status() == Status.STOCKED) i++;
        return i;
    }

    private List<Integer> sequence() {
        var ids = new ArrayList<Integer>();
        for (int i = 0; i < active; i++) {
            int lane = (cursor + i) % active;
            if (!queues.get(lane).isEmpty()) ids.add(lane);
        }
        if (targets && ids.size() > 1) {
            int[] priority = new int[active];
            // Each priority step buys four starts. A ready station sharing a scarce input
            // eventually runs even against a higher-priority repeating order.
            for (int i : ids) priority[i] = 4 * queues.get(i).get(head(i)).priority + waits[i];
            ids.sort(Comparator.comparingInt((Integer i) -> priority[i]).reversed());
        }
        return ids;
    }

    private final List<PaidLanes.Lane> paid = new ArrayList<>();
    private int completedPasses;

    private int dispatch(int lane) { return dispatch(lane,null).units(); }

    private Pass dispatch(int lane,com.cybersicilian.exile.rules.multiblock.upgrade.RackTree.Row<FrameTool> head) {
        var list = queues.get(lane);
        if (list.isEmpty()) return Pass.stop(Status.WAITING);
        int index = head(lane);
        var order = list.get(index);
        UUID dispatchedKey = order.key;
        var pass = attempt(order,true,head);
        if (pass.units() <= 0) return pass;
        receipts.merge(dispatchedKey, (long) pass.units(), (a, b) ->
                a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b);
        served[lane] = true;
        completedPasses++;
        if (pass.debit() != null) paid.add(pass.debit().at(lane, order.plan, pass.units()));
        if (order.mode != Mode.MAINTAIN && (order.remaining -= pass.units()) == 0) {
            list.remove(index);
            if (order.mode == Mode.REPEAT) {
                order.remaining = order.amount();
                list.add(order);
            }
        }
        return pass;
    }

    static boolean workHeads(FormedMasterBlockEntity machine,int budget) {
        if (machine.data().getCompound(RackDispatch.KEY).getBoolean("free_run")) return SawStations.work(machine,budget);
        var book=open(machine);
        if (book==null || !book.enabled || !MachineSettings.running(machine)
                || book.active<=1 || !(book.line instanceof StockLine)) return false;
        int[] units={0};
        boolean more=RackDispatch.work(machine,(channel,head)->{
            if (channel>=book.active) return Pass.stop(Status.CHAMBER);
            Pass last=Pass.stop(Status.WAITING);
            for (int lane:channel<0?book.sequence():List.of(channel)) {
                last=book.dispatch(lane,head);
                if (last.units()>0) {
                    units[0]+=last.units();
                    book.waits[lane]=0;
                    book.cursor=(lane+1)%book.active;
                    break;
                }
            }
            return last;
        },budget);
        if (units[0]>0) {
            book.line.finish(units[0]);
            PaidLanes.publish(machine, book.paid, book.completedPasses);
            book.save();
        }
        return more;
    }

    /** How many paid tool stations should engage on the next stroke? Never execute a quote.
     * A flexible drive couples its spare stations if at least one order has work. */
    public static int demand(FormedMachine machine) {
        var book = open(machine);
        if (book == null || !book.enabled || !MachineSettings.running(machine)) return 0;
        int ready = 0;
        for (int lane : book.sequence()) {
            if (book.attempt(book.queues.get(lane).get(book.head(lane)),false).status() == Status.READY) ready++;
        }
        return ready > 0 && book.conditions && book.flexible ? book.active : ready;
    }

    /** Called only at an existing work deadline after the host interlocks. */
    public static void run(FormedMachine machine) { run(machine, LANES); }

    /** A drive can supply fewer passes than the desk has orders. Never promote an idle
     * station for free when a command or the installed gear changes during a stroke. */
    public static void run(FormedMachine machine, int powered) {
        if (powered < 1) return;
        var book = open(machine);
        if (book == null || !book.enabled || !MachineSettings.running(machine)) return;
        int limit = Math.min(powered, book.active);
        if (book.line instanceof StockLine line && limit>1)
            limit=RackDispatch.start(book.machine,line,limit);
        if (book.targets && book.active>1) for (int lane : book.sequence()) {
            var next=book.queues.get(lane).get(book.head(lane));
            if (book.attempt(next,false).status()==Status.READY)
                book.waits[lane]=Math.min(2*LANES,book.waits[lane]+1);
        }
        int spent = 0, units = 0;
        for (int lane : book.sequence()) {
            if (spent >= limit) break;
            int n = book.dispatch(lane);
            if (n > 0) { spent++; units += n; }
        }
        if (book.conditions && book.flexible && spent > 0) {
            // Reassign only unused slots. Re-read heads and stock after each successful pass.
            while (spent < limit) {
                int before = spent;
                for (int lane : book.sequence()) {
                    int n = book.dispatch(lane);
                    if (n > 0) { units += n; if (++spent == limit) break; }
                }
                if (spent == before) break;
            }
        }
        if (units > 0) {
            for (int i=0;i<book.active;i++) if (book.served[i]) book.waits[i]=0;
            book.cursor = (book.cursor + 1) % book.active;
            book.line.finish(units);
            PaidLanes.publish(machine, book.paid, book.completedPasses);
            book.save();
        }
    }

    private Pass preview() {
        Pass first = null;
        for (int lane : sequence()) {
            var pass = attempt(queues.get(lane).get(head(lane)), false);
            if (pass.status() == Status.READY) return pass;
            if (first == null) first = pass;
        }
        if (first != null) return first;
        return Pass.stop(queues.stream().anyMatch(q -> !q.isEmpty()) ? Status.CHAMBER : Status.WAITING);
    }

    /** Only for the network drawing. Read the same non-mutating quote as the desk.
     * No material can be ordered or paid from this index. */
    static int nextStockSlot(FormedMasterBlockEntity machine) {
        if (!enabled(machine) || !MachineSettings.running(machine)) return 0;
        var book = open(machine);
        if (book == null || !(book.line instanceof StockLine line) || line.stock().kinds() < 2) return 0;
        var batch = book.preview().bill().batch();
        if (batch == null || batch.costs().isEmpty()) return 0;
        var input = batch.costs().getFirst().icon();
        for (int i = 1; i < line.stock().kinds(); i++)
            if (ItemStack.isSameItemSameComponents(input, line.stock().kind(i))) return i;
        return 0;
    }

    public static MachinePanel.State state(FormedMachine m) {
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        var book = open(m);
        var reason = book == null ? Status.GRADE : book.preview().status();
        var kind = switch (reason) {
            case READY -> MachinePanel.Kind.WORKING;
            case INPUT, POWER, FLUID -> MachinePanel.Kind.STARVED;
            case FULL, RECIPE, CHAMBER, GRADE -> MachinePanel.Kind.BLOCKED;
            default -> MachinePanel.Kind.IDLE;
        };
        var reading = MachinePanel.State.of(kind, Component.translatable(LANG + "status." + reason.name().toLowerCase(Locale.ROOT)));
        return reason == Status.POWER ? PanelReadings.powerShortage(m, reading) : reading;
    }

    public static MachinePanel.Recipe show(FormedMachine machine, MachinePanel.Recipe manual) {
        var book = open(machine);
        if (book == null) {
            if (!suspended(machine)) return manual;
            var parked = new QueueView(machine.data().getCompound(KEY).getInt("revision"), true, 0, 0, 0,
                    false, false, false, false, 1, Component.empty(), List.of());
            return new MachinePanel.Recipe(List.of(), false, false, null, parked);
        }
        var rows = new ArrayList<QueueView.Row>();
        boolean running = book.enabled && MachineSettings.running(machine);
        for (int lane = 0; lane < book.lanes; lane++) {
            var queue = book.queues.get(lane);
            int head = running && lane < book.active ? book.head(lane) : 0;
            for (int i = 0; i < Math.min(book.depth, queue.size()); i++) {
                var o = queue.get(i);
                var status = !running ? Status.PAUSED : lane >= book.active ? Status.CHAMBER : i < head
                        ? Status.STOCKED : i > head ? Status.WAITING : book.attempt(o, false).status();
                var name = o.plan >= 0 && o.plan < book.line.plans() ? book.line.name(o.plan) : Component.literal("?");
                rows.add(new QueueView.Row(lane, i, name, o.filter, o.amount(), o.remaining, o.mode, o.priority, o.gate, status, o.key));
            }
        }
        var view = new QueueView(book.revision, book.enabled, book.lanes, book.active, book.depth,
                book.targets, book.conditions, book.flexible, book.line.filters(), book.line.plans(),
                Component.translatable(LANG + "unit." + book.line.unit()), List.copyOf(rows));
        var recipe = book.enabled ? book.preview().bill() : manual;
        return new MachinePanel.Recipe(recipe.queue(), recipe.locked(), recipe.selectable(), recipe.batch(), view);
    }
}
