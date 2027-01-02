package com.cybersicilian.exile_core.teleporter;

import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.Bays;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.teleporter.TeleporterPad.Send;
import com.cybersicilian.exile_core.teleporter.TeleporterPad.Step;
import com.google.gson.JsonObject;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** One short-lived reservation touches two controllers. Neither a save nor a
 * client packet contains the roster. Only the source may commit the request. */
final class PadTransit {
    private PadTransit() {}
    private static final Map<FormedMachine, Request> ACTIVE = new WeakHashMap<>();
    private static final int PULSE = 12;
    private static final int DEFAULT = 20;

    static int duration() {
        return MultiblockTable.INSTANCE.get(TeleporterPad.ID).map(spec -> {
            JsonObject properties = spec.properties();
            if (!properties.has("teleporter_pad") || !properties.get("teleporter_pad").isJsonObject()) return DEFAULT;
            var value = properties.getAsJsonObject("teleporter_pad").get("alignment_ticks");
            if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) return DEFAULT;
            try {
                int n = value.getAsBigDecimal().intValueExact();
                return n > 0 && n <= 100 ? n : DEFAULT;
            } catch (ArithmeticException | NumberFormatException invalid) { return DEFAULT; }
        }).orElse(DEFAULT);
    }

    private record Passenger(UUID id, long units) {
        static Passenger of(Entity e) { return new Passenger(e.getUUID(), TeleporterPad.mass(List.of(e))); }
    }

    /** A checked quote is local to a single server tick. Costs below are per mass unit. */
    record Quote(Step step, FormedMasterBlockEntity destination, List<Entity> cargo, List<Vec3> positions,
                 long trip, long catchCost) {
        static Quote refused(Step why) { return new Quote(why, null, List.of(), List.of(), 0, 0); }
        List<Passenger> manifest() {
            return cargo.stream().map(Passenger::of).sorted(java.util.Comparator.comparing(Passenger::id)).toList();
        }
    }

    private record Request(WeakReference<FormedMasterBlockEntity> source,
                           WeakReference<FormedMasterBlockEntity> receiver, long start, int period,
                           List<Passenger> cargo, long trip, long catchCost, int originDecks, int arrivalDecks, WeakReference<net.minecraft.server.level.ServerPlayer> operator) {
        boolean matches(Quote quote) {
            return quote.step == Step.READY && quote.destination == receiver.get()
                    && cargo.equals(quote.manifest()) && trip == quote.trip && catchCost == quote.catchCost
                    && originDecks == Bays.count(source.get()) && arrivalDecks == Bays.count(quote.destination);
        }
    }

    static boolean busy(FormedMachine pad) { return ACTIVE.containsKey(pad); }

    static Step phase(FormedMachine pad, ServerLevel level) {
        Request request = ACTIVE.get(pad);
        if (request == null) return inspect(pad, level, false).step;
        return request.source.get() == pad ? Step.SENDING : Step.RECEIVING;
    }

    static void keyChanged(FormedMachine pad, ServerLevel level) {
        display(pad, phase(pad, level));
    }

    static long bill(long mass, long unit) {
        return mass < 1 || unit < 1 || mass > Long.MAX_VALUE / unit ? Long.MAX_VALUE : mass * unit;
    }

    /** Never load a distant chunk for a status light or retry. */
    static Quote inspect(FormedMachine from, ServerLevel level, boolean load) {
        if (!(from instanceof FormedMasterBlockEntity m) || !present(m, level) || !MachineSettings.running(m))
            return Quote.refused(Step.HELD);
        var link = TeleporterPad.link(m, level, load);
        if (link.partner() == null) return Quote.refused(switch (link.pairing()) {
            case NO_KEY -> Step.NO_KEY;
            case CROSSED -> Step.CROSSED;
            default -> Step.NO_PARTNER;
        });
        var far = TeleporterPad.pad(level, link.partner(), false).orElse(null);
        if (far == null || !present(far, level)) return Quote.refused(Step.UNLOADED);
        if (m == far) return Quote.refused(Step.CROSSED);
        if (!MachineSettings.running(far)) return Quote.refused(Step.FAR_HELD);
        if (ACTIVE.get(far) != ACTIVE.get(m)) return Quote.refused(Step.BUSY);
        var cargo = TeleporterPad.boarding(m, level);
        long mass = TeleporterPad.mass(cargo);
        long trip = TeleporterPad.sendFe(m, TeleporterPad.distance(m.controllerPos(), far.controllerPos()));
        long receive = TeleporterPad.catchFe(far);
        if (load && cargo.isEmpty()) return Quote.refused(Step.NO_BODIES);
        if (!BeamCharge.covers(m, bill(mass, trip))) return Quote.refused(Step.NO_BEAM);
        if (!BeamCharge.covers(far, bill(mass, receive))) return Quote.refused(Step.FAR_DARK);
        var slots = TeleporterPad.destinations(level, m, far, cargo, TeleporterPad.padBox(far));
        if (slots.size() != cargo.size()) return Quote.refused(Step.NO_ROOM);
        return new Quote(Step.READY, far, cargo, slots, trip, receive);
    }

    private static boolean present(FormedMasterBlockEntity m, ServerLevel level) {
        return m != null && !m.isRemoved() && !m.unforming() && m.level() == level && TeleporterPad.ID.equals(m.definition())
                && level.hasChunkAt(m.controllerPos()) && level.getBlockEntity(m.controllerPos()) == m
                && m.knownLayout().isPresent();
    }

    static Send begin(FormedMachine from, ServerLevel level) {
        return begin(from, level, null);
    }

    static Send begin(FormedMachine from, ServerLevel level, net.minecraft.server.level.ServerPlayer operator) {
        if (busy(from)) return new Send(0, Step.BUSY);
        if (!(from instanceof FormedMasterBlockEntity m)) return new Send(0, Step.HELD);
        if (TeleporterPad.boarding(m, level).isEmpty()) return new Send(0, Step.NO_BODIES);
        Quote q = inspect(m, level, true);
        if (q.step != Step.READY) {
            display(m, q.step);
            return new Send(0, q.step);
        }
        var far = q.destination;
        var request = new Request(new WeakReference<>(m), new WeakReference<>(far), level.getGameTime(), duration(),
                q.manifest(), q.trip, q.catchCost, Bays.count(m), Bays.count(far), new WeakReference<>(operator));
        ACTIVE.put(m, request);
        ACTIVE.put(far, request);
        display(m, Step.SENDING);
        display(far, Step.RECEIVING);
        return new Send(0, Step.SENDING);
    }

    static void cancel(FormedMachine pad) {
        Request r = ACTIVE.get(pad);
        if (r != null) close(r, Step.HELD);
    }

    static void tick(FormedMachine m, ServerLevel level) {
        var r = ACTIVE.get(m);
        long now = level.getGameTime();
        if (r == null) {
            if ((now + m.controllerPos().asLong()) % 10 == 0 || MachineActivity.state(m.data()).isEmpty())
                display(m, inspect(m, level, false).step);
            return;
        }
        var from = r.source.get();
        var far = r.receiver.get();
        long elapsed = now - r.start;
        if (!present(from, level) || !present(far, level) || elapsed < 0 || elapsed > r.period
                || ACTIVE.get(from) != r || ACTIVE.get(far) != r) {
            close(r, Step.UNLOADED);
            return;
        }
        if (m != from) return;
        Quote q = inspect(from, level, false);
        if (!r.matches(q)) {
            close(r, q.step == Step.READY ? Step.HELD : q.step);
            return;
        }
        if (elapsed < r.period) {
            display(from, Step.SENDING);
            display(far, Step.RECEIVING);
            return;
        }
        // Leave both pads reserved through callbacks. A second use in this
        // tick cannot initiate another arrival or a return trip mid-transfer.
        int accepted = 0;
        long spent = 0, caught = 0;
        try {
            for (int i = 0; i < q.cargo.size(); i++) {
                Entity body = q.cargo.get(i);
                if (ACTIVE.get(from) != r || ACTIVE.get(far) != r || !body.isAlive() || body.level() != level
                        || !present(from, level) || !present(far, level)) break;
                // A transfer hook may have stopped a pad, intercepted the next
                // passenger or changed the destination since the group check.
                if (i > 0) {
                    var check = inspect(from, level, false);
                    int at = check.cargo.indexOf(body);
                    if (check.step != Step.READY || check.destination != far || at < 0
                            || r.originDecks != Bays.count(from) || r.arrivalDecks != Bays.count(far)
                            || !r.cargo.contains(Passenger.of(body)) || check.trip != q.trip || check.catchCost != q.catchCost
                            || !check.positions.get(at).equals(q.positions.get(i))) break;
                }
                long units = TeleporterPad.mass(List.of(body));
                long debit = bill(units, q.trip), receipt = bill(units, q.catchCost);
                if (!transfer(level, from, far, body, q.positions.get(i), debit, receipt)) break;
                accepted++;
                spent += debit;
                caught += receipt;
            }
        } finally {
            if (accepted > 0) {
                MachineRecord.add(from, accepted);
                var operator = r.operator.get();
                if (operator != null && operator.level() == level)
                    com.cybersicilian.exile_core.progress.OperatorCredit.award(operator, from.definition().toString());
                MachineActivity.emit(from, "pad_depart", PULSE, null, null, ItemStack.EMPTY, accepted, -1, spent);
                MachineActivity.emit(far, "pad_arrive", PULSE, null, null, ItemStack.EMPTY, accepted, -1, caught);
                TeleporterPad.flash(level, TeleporterPad.baseBox(from));
                TeleporterPad.flash(level, TeleporterPad.baseBox(far));
            }
            close(r, accepted == 0 ? Step.NO_ROOM : Step.SENT);
        }
    }

    private static boolean transfer(ServerLevel level, FormedMasterBlockEntity from, FormedMasterBlockEntity far,
                                    Entity body, Vec3 target, long trip, long catchCost) {
        long before = BeamCharge.get(from), other = BeamCharge.get(far);
        if (before < trip || other < catchCost || body.isPassenger() || body.isVehicle()) return false;
        long paid = BeamCharge.drain(from, trip), received = BeamCharge.drain(far, catchCost);
        boolean arrived = false;
        try {
            if (paid != trip || received != catchCost) return false;
            arrived = body.teleportTo(level, target.x, target.y, target.z, Set.<RelativeMovement>of(),
                    body.getYRot(), body.getXRot()) && body.level() == level && body.position().distanceToSqr(target) < 1.e-6;
            if (arrived) body.resetFallDistance();
            return arrived;
        } finally {
            if (!arrived) {
                BeamCharge.fill(from, paid, Math.max(before, TeleporterPad.CHARGE_FE));
                BeamCharge.fill(far, received, Math.max(other, TeleporterPad.CHARGE_FE));
            }
        }
    }

    private static void close(Request r, Step outcome) {
        var from = r.source.get();
        var far = r.receiver.get();
        boolean a = from != null && ACTIVE.remove(from, r);
        boolean b = far != null && ACTIVE.remove(far, r);
        if (a && !from.isRemoved() && from.level() != null) display(from, outcome);
        if (b && !far.isRemoved() && far.level() != null) display(far, outcome == Step.SENT ? Step.ARRIVED : Step.HELD);
    }

    /** All public data are local. A key's name or contents are never part of this projection. */
    private static void display(FormedMachine m, Step step) {
        var fields = new CompoundTag();
        ItemStack key = TeleporterPad.key(m);
        if (!key.isEmpty()) fields.putString("key_item", BuiltInRegistries.ITEM.getKey(key.getItem()).toString());
        fields.putLong("charge", TeleporterPad.charge(m));
        fields.putLong("limit", TeleporterPad.CHARGE_FE);
        fields.putInt("decks", Bays.count(m));
        fields.putString("status", step.name().toLowerCase(Locale.ROOT));
        Request request = ACTIVE.get(m);
        if (request != null) {
            fields.putLong("start", request.start);
            fields.putInt("period", request.period);
            fields.putInt("count", request.cargo.size());
        }
        if (MachineActivity.sample(m, fields) || step == Step.SENT || step == Step.ARRIVED) m.changed();
    }
}
