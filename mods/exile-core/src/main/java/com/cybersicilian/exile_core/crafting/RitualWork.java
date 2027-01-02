package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Spell;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.Locale;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** A reading of the four real reservoirs and an in-progress channel. The
 * contribution mask predicts the next draw, never a debit. Only rite_paid
 * moves full measures from the chalices. The caster and their bar stay private. */
final class RitualWork {
    private RitualWork() {}

    private static CompoundTag view(FormedMachine m) {
        var state = MachineActivity.state(m.data()).copy();
        state.putString("kind", "heartblood");
        return state;
    }

    private static void cups(FormedMachine m, CompoundTag state) {
        int mask = HeartbloodCircle.cups(m);
        state.putInt("mask", mask);
        state.putInt("partial", ChaliceInlet.partial(m));
        state.putInt("partial_slot", ChaliceInlet.partial(m) > 0 ? RitualRules.firstCup(mask, false) : -1);
        state.putInt("measure", RitualRules.CUP_MB);
        state.putBoolean("inlet", MachineSettings.running(m));
        if (state.getBoolean("channeling")) {
            int left = RitualRules.remaining(mask, state.getInt("cups_due"));
            state.putInt("selected", left < 0 ? 0 : mask ^ left);
        }
    }

    static void restore(FormedMachine m, boolean free) {
        TableWork.restore(m, m.controllerPos().above());
        var state = view(m);
        if (free && m.data().contains("cairn_duration")) {
            // The saved animation timestamps do not own a channel after reload.
            m.data().remove("cairn_duration");
            m.data().remove("cairn_start");
            m.data().remove("cairn_cast");
            state.putString("status", "idle");
            state.putBoolean("channeling", false);
            state.putInt("selected", 0);
            cups(m, state);
            MachineActivity.sample(m, state);
            m.changed();
            return;
        }
        if (!state.contains("status")) state.putString("status", "idle");
        if (state.getInt("measure") != RitualRules.CUP_MB
                || state.getBoolean("inlet") != MachineSettings.running(m)
                || state.getInt("mask") != HeartbloodCircle.cups(m)
                || state.getInt("partial") != ChaliceInlet.partial(m)) {
            cups(m, state);
            if (MachineActivity.sample(m, state)) m.changed();
        }
    }

    /** The fractional measure sits in the first unfilled cup. A bottle can
     * displace it into another corner without contributing a second dose.
     * Use the existing device as the source only if it is actually known. */
    static void transfer(FormedMachine m, int slot, int delta) {
        if (delta == 0) return;
        var state = view(m);
        if (!state.contains("status")) state.putString("status", "idle");
        cups(m, state);
        MachineActivity.sample(m, state);
        var at = HeartbloodCircle.cupPos(m, slot);
        MachineActivity.emit(m, delta > 0 ? "cup_in" : "cup_out", 12,
                delta > 0 ? null : at, delta > 0 ? at : null, ItemStack.EMPTY, Math.abs(delta), slot, 0);
    }

    static void pumped(FormedMachine m, int mask, int partial, int accepted) {
        int remaining = accepted;
        for (int i = 0; remaining > 0 && i < 4; i++) {
            if ((mask & (1 << i)) != 0) continue;
            int amount = Math.min(RitualRules.CUP_MB - partial, remaining);
            transfer(m, i, amount);
            remaining -= amount;
            partial = 0;
        }
    }

    static void begin(FormedMachine m, Spell spell, int tier, boolean free, long now) {
        TableWork.restore(m, m.controllerPos().above());
        var state = new CompoundTag();
        var old = MachineActivity.state(m.data());
        if (old.contains("table")) state.put("table", TableWork.table(old).copy());
        state.putString("kind", "heartblood");
        state.putString("status", "channel");
        state.putString("rite", spell.action().key());
        state.putString("school", spell.school().name().toLowerCase(Locale.ROOT));
        state.putLong("start", now);
        state.putInt("period", spell.ticks());
        state.putInt("tier", tier);
        state.putBoolean("channeling", true);
        state.putBoolean("free", free);
        state.putInt("due", spell.cost());
        state.putInt("cups_due", spell.blood());
        state.putInt("drawn", 0);
        state.putInt("spent_cups", 0);
        state.putInt("offering_due", spell.count());
        if (spell.count() > 0) state.putString("offering", TableWork.id(new ItemStack(spell.offering())));
        cups(m, state);
        MachineActivity.sample(m, state);
    }

    static void progress(FormedMachine m, int paid) {
        if (MachineActivity.state(m.data()).getInt("drawn") == paid) return;
        var state = view(m);
        state.putInt("drawn", paid);
        cups(m, state);
        if (MachineActivity.sample(m, state)) m.changed();
    }

    /** Called once, after the effect and the real debits. The retained altar
     * pattern is not an offering, and an effect is not a deliverable item. */
    static void paid(FormedMachine m, int before, int after, int mana, int offering) {
        var state = end(m, "done", mana, 0);
        int debited = before & ~after;
        state.putInt("before", before);
        state.putInt("after", after);
        state.putInt("spent_cups", debited);
        state.putInt("offering_paid", offering);
        MachineActivity.sample(m, state);
        var centre = m.controllerPos().above();
        for (int i = 0; i < 4; i++) if ((debited & (1 << i)) != 0)
            MachineActivity.emit(m, "rite_paid", 12, HeartbloodCircle.cupPos(m, i), centre,
                    ItemStack.EMPTY, RitualRules.CUP_MB, i, debited);
        MachineActivity.emit(m, "rite_done", 18, centre, null, ItemStack.EMPTY, 1, -1, debited);
    }

    static void abort(FormedMachine m, String reason, int paid, float refund) {
        if (m.level() == null || (m instanceof net.minecraft.world.level.block.entity.BlockEntity be && be.isRemoved())) return;
        var state = end(m, reason, paid, refund);
        MachineActivity.sample(m, state);
        MachineActivity.emit(m, "rite_stop", 10, m.controllerPos().above(), null, ItemStack.EMPTY, 0, -1, paid);
        m.changed();
    }

    private static CompoundTag end(FormedMachine m, String status, int drawn, float refund) {
        var state = view(m);
        state.putBoolean("channeling", false);
        state.putString("status", status);
        state.putInt("drawn", drawn);
        state.putFloat("refund", refund);
        state.putLong("ended", m.level().getGameTime());
        state.putInt("selected", 0);
        cups(m, state);
        return state;
    }
}
