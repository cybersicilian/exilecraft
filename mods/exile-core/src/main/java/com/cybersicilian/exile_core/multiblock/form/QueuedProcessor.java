package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.QueueView.Status;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** One instance of the line per scheduling pass. A preview never drains a capability or advances a random source. */
public interface QueuedProcessor {
    Line production(FormedMachine machine);

    record Pass(Status status, int units, MachinePanel.Recipe bill,
                @javax.annotation.Nullable PaidLanes.Debit debit) {
        public Pass(Status status, int units, MachinePanel.Recipe bill) { this(status, units, bill, null); }
        static Pass paid(int units, PaidLanes.Debit debit) {
            return new Pass(Status.READY, units, MachinePanel.Recipe.NONE, debit);
        }
        public static Pass stop(Status status) { return new Pass(status, 0, MachinePanel.Recipe.NONE); }
        public static Pass ready(int units) { return new Pass(Status.READY, units, MachinePanel.Recipe.NONE); }
    }

    interface Line {
        String unit();
        default int plans() { return 1; }
        default int selected() { return 0; }
        Component name(int plan);
        default boolean filters() { return true; }
        default List<ItemStack> inputs() { return List.of(); }
        default boolean accepts(ItemStack stack) { return false; }
        /** Budget counts input pieces, powder batches, bore cuts or individual sheets. Zero target disables restocking. */
        Pass pass(int plan, ItemStack filter, int budget, int target, boolean execute);
        default void finish(int units) {}
    }
}
