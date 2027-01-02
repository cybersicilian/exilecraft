package com.cybersicilian.exile_core.multiblock.panel;

import java.util.List;
import java.util.UUID;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Read-only production orders. Commands name a row in this revision, never an item or a recipe supplied by a client. */
public record QueueView(int revision, boolean enabled, int lanes, int active, int depth,
                        boolean targets, boolean conditions, boolean flexible, boolean filters,
                        int plans, Component unit, List<Row> rows) {
    public static final String ACTION = "production";
    public enum Mode { MAKE, REPEAT, MAINTAIN }
    public enum Gate { ALWAYS, SIGNAL, NO_SIGNAL }
    public enum Status { READY, WAITING, INPUT, POWER, FULL, STOCKED, SIGNAL, CHAMBER, GRADE, FLUID, RACK, PAUSED, RECIPE }
    public record Row(int lane, int position, Component plan, ItemStack filter, int amount, int remaining,
                      Mode mode, int priority, Gate gate, Status status, UUID orderKey) {
        public Row { java.util.Objects.requireNonNull(orderKey); }
    }

    /**
     * Resolve only within the current authorized view of the same dimension and controller.
     * A return key locates a row. It does not authorize a mutation or debit. A replacement,
     * removed row, concealed lane or malformed snapshot must not redirect to a similar order.
     */
    public Optional<Row> find(UUID key) {
        Row found = null;
        for (Row row : rows) if (row.orderKey().equals(key)) {
            if (found != null) return Optional.empty();
            found = row;
        }
        return Optional.ofNullable(found);
    }
}
