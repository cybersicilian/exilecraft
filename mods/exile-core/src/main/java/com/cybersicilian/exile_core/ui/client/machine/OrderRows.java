package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.panel.QueueView;
import com.cybersicilian.exile_core.ui.client.machine.MachineRows.Cell;
import com.cybersicilian.exile_core.ui.client.machine.MachineRows.Row;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiFunction;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** An order stays on its own line. Narrow cabinets wrap between whole controls, retaining the lane number. */
record OrderRows(Font font, int width, QueueView view, BiFunction<String, Integer, Runnable> send) {
    private static Component tr(String key, Object... args) {
        return Component.translatable("exile_core.machine.production." + key, args);
    }

    private Runnable command(String verb, int lane, int index) {
        return verb == null ? null : send.apply(verb + ":" + lane + ":" + index, view.revision());
    }

    private Cell button(int lane, int index, ItemStack icon, Component caption, String name, String verb, String back) {
        int room = width - MachineRows.LABEL;
        var shown = MachineRows.fit(font, caption, room - MachineKit.chipWidth(font, icon, Component.empty()));
        int size = MachineKit.chipWidth(font, icon, shown);
        var title = tr(name).copy().append(" · ").append(caption);
        var help = name.equals("amount") ? tr("amount.help", view.unit()) : tr(name + ".help");
        return new Cell(size, title, help, command(verb, lane, index), command(back, lane, index), null,
                (g, x, y, lit) -> MachineKit.chip(g, font, x, y, icon, shown, lit));
    }

    private void pack(List<Row> rows, Component label, List<Cell> cells) {
        int used = 0;
        var line = new ArrayList<Cell>();
        for (var cell : cells) {
            if (!line.isEmpty() && used + cell.width() > width - MachineRows.LABEL) {
                rows.add(new Row(label, List.copyOf(line)));
                used = 0;
                line.clear();
            }
            line.add(cell);
            used += cell.width() + MachineRows.GAP;
        }
        if (!line.isEmpty()) rows.add(new Row(label, List.copyOf(line)));
    }

    void append(List<Row> rows) {
        var bar = new ArrayList<Cell>();
        bar.add(button(0, 0, new ItemStack(Items.WRITABLE_BOOK), tr(view.enabled() ? "enabled" : "manual"),
                "toggle", "toggle", null));
        if (view.enabled() && view.conditions())
            bar.add(button(0, 0, ItemStack.EMPTY, tr(view.flexible() ? "shared" : "fixed"), "assist", "assist", null));
        for (int lane = 0; lane < view.lanes(); lane++) {
            int id = lane;
            if (!view.enabled() && lane > 0) break;
            if (view.rows().stream().filter(r -> r.lane() == id).count() < view.depth())
                bar.add(button(lane, 0, ItemStack.EMPTY, tr("addLane", lane + 1), "add", "add", null));
        }
        pack(rows, tr("orders"), bar);
        if (!view.enabled()) return;
        for (var row : view.rows()) {
            int i = row.lane(), j = row.position();
            var cells = new ArrayList<Cell>();
            var any = ItemStack.EMPTY;
            if (view.filters()) cells.add(button(i, j, row.filter(),
                    row.filter().isEmpty() ? tr("any") : row.filter().getHoverName(), "filter", "filter", "clear"));
            boolean selectable = view.plans() > 1;
            cells.add(button(i, j, any, row.plan(), selectable ? "plan" : "product",
                    selectable ? "plan" : null, selectable ? "plan-" : null));
            if (view.depth() > 1) cells.add(button(i, j, any, tr("mode." + row.mode().name().toLowerCase(Locale.ROOT)), "mode", "mode", "mode-"));
            var quantity = row.mode() == QueueView.Mode.MAINTAIN || row.amount() == row.remaining()
                    ? Integer.toString(row.amount()) : row.remaining() + "/" + row.amount();
            cells.add(button(i, j, any, Component.literal(quantity), "amount", "amount", "amount-"));
            if (view.targets()) cells.add(button(i, j, any, tr("priority." + row.priority()), "priority", "priority", "priority-"));
            if (view.conditions()) cells.add(button(i, j, any, tr("gate." + row.gate().name().toLowerCase(Locale.ROOT)),
                    "gate", "gate", "gate-"));
            cells.add(button(i, j, any, tr("status." + row.status().name().toLowerCase(Locale.ROOT)), "state", null, null));
            if (j > 0) cells.add(button(i, j, any, Component.literal("↑"), "up", "up", null));
            cells.add(button(i, j, any, Component.literal("×"), "remove", "remove", null));
            pack(rows, Component.literal((i + 1) + "." + (j + 1)), cells);
        }
    }
}
