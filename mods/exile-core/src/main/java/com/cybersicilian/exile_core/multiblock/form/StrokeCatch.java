package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Reserve the whole catch on the local table. A single-mouth chute can then
 * take the fractions in order. The table remains the only owner of any rest. */
final class StrokeCatch {
    private StrokeCatch() {}
    static final int SLOTS = 3;
    static final String PENDING = "stroke_dispatch";

    static boolean fits(FormedStock table, List<ItemStack> products) {
        // One compartment per fraction. A second output never turns a single
        // catch into extra storage or mixes the residue of a different cut.
        var trial = FormedStock.empty(products.size());
        for (var held : table.table()) {
            if (products.stream().noneMatch(p -> ItemStack.isSameItemSameComponents(held, p))
                    || trial.lay(held.copy()) != 0) return false;
        }
        return trial.fits(products);
    }

    static boolean ready(FormedMachine m, FormedStock table, @Nullable Fittings.Site outlet,
                         HandProcess.Result result) {
        if (m.data().contains(PENDING) || !fits(table, result.products())) return false;
        return outlet == null || table.table().isEmpty() && Dispatch.accepts(m, outlet, result.display());
    }

    static void stage(FormedMachine m, FormedStock table, @Nullable Fittings.Site outlet,
                      HandProcess.Result result) {
        for (var product : result.products()) table.lay(product);
        if (outlet != null) m.data().putLong(PENDING, m.level().getGameTime());
    }

    private static boolean gravelOnly(FormedMachine machine, FormedStock table) {
        return DressingFrames.MILL.equals(machine.definition()) && table.table().size() == 1
                && table.table().getFirst().is(net.minecraft.world.item.Items.GRAVEL);
    }

    /** Returns true while this machine owes a delivery. No recipient is
     * retained across ticks, refits, unloads or a change in Eject. */
    static boolean flush(FormedMachine m, ServerLevel level) {
        if (!m.data().contains(PENDING)) return false;
        var stock = HandProcess.stock(m);
        // The mill's concentrate goes to the chute. Its gravel stays at the bed,
        // even if the concentrate was withdrawn by hand while the chute was blocked.
        if (stock.table().isEmpty() || gravelOnly(m, stock)) {
            m.data().remove(PENDING);
            m.changed();
            return false;
        }
        if (!MachineSettings.running(m) || !MachineSettings.ejects(m)) return true;
        var site = Dispatch.chute(m).orElse(null);
        if (site == null || !level.isLoaded(site.base()) || !level.isLoaded(site.at())) return true;
        var to = Dispatch.destination(m, site);
        if (to == null) return true;
        var offer = stock.table().getFirst();
        if (!ItemHandlerHelper.insertItemStacked(to, offer.copy(), true).isEmpty()) return true;
        // Even a query can trigger a neighbour change. Never overwrite a
        // newer input, withdrawal, socket or dismantle with our old snapshot.
        stock = HandProcess.stock(m);
        if (m instanceof FormedMasterBlockEntity master && (master.isRemoved() || master.unforming())
                || !m.data().contains(PENDING) || stock.table().isEmpty()
                || !ItemStack.matches(offer, stock.table().getFirst()) || !MachineSettings.running(m)
                || !site.equals(Dispatch.chute(m).orElse(null))) return true;
        // Reserve before the external call so a synchronous pull cannot also
        // take the offered stack. Re-read after it to retain concurrent pulls.
        var paid = stock.lift(0).getFirst();
        HandProcess.reserveStock(m, stock);
        var left = ItemHandlerHelper.insertItemStacked(to, paid.copy(), false);
        int moved = paid.getCount() - left.getCount();
        if (m instanceof FormedMasterBlockEntity master && (master.isRemoved() || master.unforming())) {
            if (!left.isEmpty()) Block.popResource(level, site.at().above(), left);
            return true;
        }
        var after = HandProcess.stock(m);
        if (!left.isEmpty()) after.table().addFirst(left);
        HandProcess.reserveStock(m, after);
        var job = m.data().getCompound(ProcessWork.JOB);
        int kind = -1;
        if (moved > 0 && job.getLong("start") == m.data().getLong(PENDING) && job.contains("output")) {
            ProcessTransit.shipped(job, level.registryAccess(), paid, null, moved);
            job.putLong("chute_at", level.getGameTime());
            job.putInt("chute_count", moved);
            var items = ProcessWork.Job.goods(job, "output", level.registryAccess());
            for (int i = 0; i < items.size(); i++) if (items.get(i).matches(paid)) kind = i;
            if (kind >= 0) job.putInt("chute_kind", kind);
        }
        // A blocked stack can leave after its old process_view expired.
        // Its real identity still survives on the table, even across reload.
        if (moved > 0)
            MachineActivity.emit(m, "chute_out", 10, site.base(), site.at(), paid, moved, kind, left.getCount());
        if (after.table().isEmpty() || gravelOnly(m, after)) m.data().remove(PENDING);
        m.changed();
        if (moved > 0) Cue.made(level, site.at(), List.of(paid.copyWithCount(moved)));
        return true;
    }
}
