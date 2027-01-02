package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Job;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Indexed description of committed stock-line work. A lane can occur twice
 * when the dispatcher lends unused capacity to a neighbour. Dispatch order
 * determines which share of identical goods leaves the table first.
 * This data never drives payment, retries, production or delivery.
 */
public final class PaidLanes {
    private PaidLanes() {}
    private static final String KEY = "paid_lanes";
    private static final int LIMIT = 8, KINDS = 16, HEADER = 9;
    private static final int MAX_WORDS = LIMIT * (HEADER + 2 * KINDS);

    public record Lane(int lane, int plan, int units, int fe, Goods input, FluidStack reagent,
                       List<Goods> outputs, List<Goods> unshipped) {}

    public record Debit(Goods input, FluidStack reagent, int fe, List<Goods> products) {
        static Debit paid(ItemStack input, StockLine.Cost bill, FluidStack used) {
            return new Debit(new Goods(input.copyWithCount(1), bill.inputs()), used.copy(), bill.fe(),
                    new ProcessWork.Batch().addAll(bill.products()).view());
        }

        Lane at(int lane, int plan, int units) {
            return new Lane(lane, plan, units, fe, input, reagent, products, products);
        }
    }

    private static int find(List<Goods> group, Goods item) {
        for (int i = 0; i < group.size(); i++) if (group.get(i).matches(item.sample())) return i;
        return -1;
    }

    private static int fluidIndex(Job job, FluidStack paid) {
        for (int i = 0; i < job.reagents().size(); i++)
            if (FluidStack.isSameFluidSameComponents(job.reagents().get(i), paid)) return i;
        return -1;
    }

    static void publish(FormedMachine m, List<Lane> lanes, int passes) {
        if (lanes.isEmpty() || passes != lanes.size() || passes > LIMIT) return;
        var job = Job.read(m.data(), m.level().registryAccess());
        if (job.start() != m.level().getGameTime() || !job.destination().equals("TABLE")) return;
        var packed = new int[MAX_WORDS];
        int p = 0;
        for (var lane : lanes) {
            if (lane.outputs().isEmpty() || lane.outputs().size() > KINDS) return;
            packed[p++] = lane.lane();
            packed[p++] = lane.plan();
            packed[p++] = lane.units();
            packed[p++] = lane.fe();
            packed[p++] = find(job.inputs(), lane.input());
            packed[p++] = lane.input().units();
            packed[p++] = fluidIndex(job, lane.reagent());
            packed[p++] = lane.reagent().getAmount();
            packed[p++] = lane.outputs().size();
            for (var product : lane.outputs()) {
                packed[p++] = find(job.outputs(), product);
                packed[p++] = product.units();
            }
        }
        var words = Arrays.copyOf(packed, p);
        // Commit may have dropped a large component or a seventeenth kind.
        // Fall back to its aggregate, never attach an incomplete attribution.
        if (decode(words, job).size() == passes)
            m.data().getCompound(ProcessWork.JOB).putIntArray(KEY, words);
    }

    /** Empty for manual cycles, older records or incomplete samples. */
    public static List<Lane> read(CompoundTag data, Job job) {
        var tag = data.getCompound(ProcessWork.JOB);
        if (job.period() <= 0 || !job.destination().equals("TABLE") || job.start() != tag.getLong("start")
                || job.period() != tag.getInt("period") || !tag.contains(KEY)) return List.of();
        return decode(tag.getIntArray(KEY), job);
    }

    static List<Lane> decode(int[] words, Job job) {
        if (words.length == 0 || words.length > MAX_WORDS) return List.of();
        int[] inputs = job.inputs().stream().mapToInt(Goods::units).toArray();
        int[] reagents = job.reagents().stream().mapToInt(FluidStack::getAmount).toArray();
        int[] outputs = job.outputs().stream().mapToInt(Goods::units).toArray();
        int[] shipped = outputs.clone();
        for (var held : job.unshipped()) {
            int i = find(job.outputs(), held);
            if (i < 0 || held.units() <= 0 || held.units() > shipped[i]) return List.of();
            shipped[i] -= held.units();
        }
        var lanes = new ArrayList<Lane>();
        for (int p = 0; p < words.length;) {
            if (lanes.size() >= LIMIT || p + HEADER > words.length) return List.of();
            int lane = words[p++], plan = words[p++], units = words[p++], fe = words[p++];
            int in = words[p++], count = words[p++], liquid = words[p++], mb = words[p++], n = words[p++];
            if (lane < 0 || lane >= LIMIT || plan < 0 || units < 1 || fe < 0 || in < 0 || in >= inputs.length
                    || count < 1 || count > inputs[in] || n < 1 || n > KINDS || p + n * 2 > words.length)
                return List.of();
            inputs[in] -= count;
            var input = new Goods(job.inputs().get(in).sample(), count);
            var reagent = FluidStack.EMPTY;
            if (mb != 0 || liquid != -1) {
                if (liquid < 0 || liquid >= reagents.length || mb <= 0 || mb > reagents[liquid]) return List.of();
                reagents[liquid] -= mb;
                reagent = job.reagents().get(liquid).copyWithAmount(mb);
            }
            var made = new ArrayList<Goods>(n);
            var retained = new ArrayList<Goods>(n);
            for (int i = 0; i < n; i++) {
                int out = words[p++], amount = words[p++];
                if (out < 0 || out >= outputs.length || amount < 1 || amount > outputs[out]) return List.of();
                outputs[out] -= amount;
                var good = new Goods(job.outputs().get(out).sample(), amount);
                made.add(good);
                int sent = Math.min(shipped[out], amount);
                shipped[out] -= sent;
                if (amount > sent) retained.add(new Goods(good.sample(), amount - sent));
            }
            lanes.add(new Lane(lane, plan, units, fe, input, reagent, List.copyOf(made), List.copyOf(retained)));
        }
        for (var group : List.of(inputs, reagents, outputs)) for (int left : group) if (left != 0) return List.of();
        return List.copyOf(lanes);
    }
}
