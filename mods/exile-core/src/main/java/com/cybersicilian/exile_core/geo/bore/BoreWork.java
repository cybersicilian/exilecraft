package com.cybersicilian.exile_core.geo.bore;

import com.cybersicilian.exile_core.multiblock.form.BeamWork;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.form.MeteredOutlet;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/** A retained sample, a borrowed calibration and the lens used for a paid cut
 * are three different things. Record the actual products before ProcessWork
 * coalesces adjacent passes into the outlet's one discharge. */
final class BoreWork {
    private BoreWork() {}

    static MeteredOutlet.Receiver receiver(FormedMachine m) {
        return MeteredOutlet.at(m, DeepBore.cell(m, DeepBore.WELL).orElse(null), DeepBore.well(m, m.level()));
    }

    static boolean pending(FormedMachine m) {
        var r = receiver(m);
        return r != null && r.pending();
    }

    static String tune(FormedMachine m, ItemStack stack) {
        var lens = BoreSpec.of(m.definition()).lens(stack).orElse(null);
        return lens == null ? "" : lens.isSample(stack) ? lens.sample() : lens.gem();
    }

    private static void publish(FormedMachine m, CompoundTag q) {
        var installed = DeepBore.lens(m);
        q.putString("lens", BeamWork.item(installed));
        q.putString("setting", tune(m, installed));
        q.putString("tuning", tune(m, DeepBore.calibration(m)));
        for (var role : new String[]{DeepBore.PORT, DeepBore.SPOIL, DeepBore.WELL})
            BeamWork.cell(m, q, role, DeepBore.cell(m, role));
        BeamWork.cell(m, q, "socket", DeepBore.cell(m, DeepBore.LENS));
        BeamWork.tank(q, receiver(m));
        BeamWork.publish(m, q, "bore", DeepBore.CHARGE_FE);
    }

    static void sample(FormedMachine m) {
        publish(m, MachineActivity.state(m.data()).copy());
    }

    static void refresh(FormedMachine m) {
        var state = MachineActivity.state(m.data());
        if (state.isEmpty()) sample(m);
        else {
            var q = state.copy();
            BeamWork.tank(q, receiver(m));
            BeamWork.publish(m, q, "bore", DeepBore.CHARGE_FE);
        }
    }

    /** Return a previously paid remainder once. It consumes neither a cut nor
     * a queue order, including when the operator changed the lens meanwhile. */
    static boolean release(FormedMachine m) {
        var r = receiver(m);
        if (r == null || !r.pending()) return false;
        var issued = r.retry();
        var q = BeamWork.outcome(m, issued.isEmpty() ? "well_full" : "delivered", 0, !issued.isEmpty());
        if (!issued.isEmpty()) {
            var work = new ProcessWork.Operation();
            work.output().fluid(issued, issued.getAmount());
            ProcessWork.chute(m, m.data().getInt(DeepBore.PERIOD), work);
            q.putInt("mb", issued.getAmount());
            q.putString("fluid", BuiltInRegistries.FLUID.getKey(issued.getFluid()).toString());
        }
        publish(m, q);
        return true;
    }

    static void stopped(FormedMachine m, String status) {
        var old = MachineActivity.state(m.data());
        if (old.contains("start") && old.getLong("start") == m.level().getGameTime()) {
            var q = old.copy();
            q.putString("stop", status);
            publish(m, q);
        } else {
            var q = BeamWork.outcome(m, status, 0, false);
            q.putLong("attempt", m.level().getGameTime());
            publish(m, q);
        }
    }

    static DeepBore.Cut refused(FormedMachine m, DeepBore.Step step) {
        stopped(m, step.name().toLowerCase(Locale.ROOT));
        return new DeepBore.Cut(0, 0, step);
    }

    static void paid(FormedMachine m, ItemStack lens, DeepBore.Cut c, FluidStack liquid, ProcessWork.Operation work) {
        var old = MachineActivity.state(m.data());
        var q = BeamWork.outcome(m, "cut", DeepBore.CUT_FE, true);
        var cuts = new ListTag();
        if (old.contains("start") && old.getLong("start") == q.getLong("start")) {
            cuts.addAll(old.getList("cuts", Tag.TAG_COMPOUND));
            q.putLong("charge_used", q.getLong("charge_used") + old.getLong("charge_used"));
        }
        var cut = new CompoundTag();
        cut.putString("lens", BeamWork.item(lens));
        cut.putString("calibration", tune(m, lens));
        cut.putLong("charge_used", DeepBore.CUT_FE);
        cut.putInt("mb", c.mb());
        cut.putInt("items", c.items());
        if (!liquid.isEmpty()) cut.putString("fluid", BuiltInRegistries.FLUID.getKey(liquid.getFluid()).toString());
        var goods = new ListTag();
        for (var g : work.output().view()) {
            var named = new CompoundTag();
            named.putString("item", BeamWork.item(g.sample()));
            named.putInt("count", g.units());
            goods.add(named);
        }
        cut.put("goods", goods);
        if (cuts.size() < 8 && cuts.sizeInBytes() + cut.sizeInBytes() < 12288) cuts.add(cut);
        else q.putBoolean("omitted", true);
        q.put("cuts", cuts);
        ProcessWork.chute(m, m.data().getInt(DeepBore.PERIOD), work);
        publish(m, q);
    }
}
