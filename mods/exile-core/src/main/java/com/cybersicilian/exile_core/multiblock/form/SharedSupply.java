package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces.Charge;
import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces.Tank;
import java.util.List;
import java.util.function.Predicate;
import net.neoforged.neoforge.fluids.FluidStack;

/** A local-first view for a single server operation. No pooled inventory to save, redistribute or drop. */
public record SharedSupply(List<FormedMachine> line, String tank, String power, boolean sharePower) {
    public int fe() {
        if (!sharePower) return Charge.stored(line.getFirst(), power);
        return (int) Math.min(Integer.MAX_VALUE, line.stream().mapToLong(p -> Charge.stored(p, power)).sum());
    }

    /** The local fluid selects the recipe, even if its fitting was removed. Never blend grades or components. */
    public FluidStack fluid(Predicate<FluidStack> accepts) {
        var kind = Tank.held(line.getFirst(), tank);
        for (int i = 1; i < line.size(); i++) {
            var other = Tank.held(line.get(i), tank);
            if (other.isEmpty() || !accepts.test(other)) continue;
            if (kind.isEmpty()) kind = other;
            else if (FluidStack.isSameFluidSameComponents(kind, other)) kind.grow(other.getAmount());
        }
        return kind;
    }

    /** Called after input, research and output checks, with no external capability calls between check and debit. */
    public boolean spend(FluidStack kind, int mb, int cost) {
        var available = fluid(s -> FluidStack.isSameFluidSameComponents(kind, s));
        if (fe() < cost || available.getAmount() < mb
                || mb > 0 && !FluidStack.isSameFluidSameComponents(kind, available)) return false;
        for (var peer : line) {
            if (cost > 0) {
                int n = Math.min(cost, Charge.stored(peer, power));
                if (n > 0) Charge.spend(peer, power, n);
                cost -= n;
            }
            if (mb > 0 && FluidStack.isSameFluidSameComponents(kind, Tank.held(peer, tank)))
                mb -= Tank.use(peer, tank, mb).getAmount();
            if (mb == 0 && cost == 0) break;
        }
        return true;
    }
}
