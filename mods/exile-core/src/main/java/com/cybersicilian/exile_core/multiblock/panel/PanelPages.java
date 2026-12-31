package com.cybersicilian.exile_core.multiblock.panel;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.function.IntFunction;

/**
 * Distribute only available controls over the actual connected cells, in reading order.
 * Give every category a place before opening its second drawer. A manually selected view
 * stays with its physical cell across reflow. Never move controls to reflect a new reading.
 */
public final class PanelPages {
    private PanelPages() {}
    public record Bank(String id, int count) {
        public Bank {
            if (id.isBlank() || count < 1) throw new IllegalArgumentException("Empty panel bank");
        }
    }
    public record View(String id, int drawer) {
        public View {
            if (id.isBlank() || drawer < 0) throw new IllegalArgumentException("Invalid panel drawer");
        }
    }

    public static List<View> spread(int cells, List<Bank> banks, IntFunction<View> preference) {
        if (cells < 1 || banks.isEmpty()) throw new IllegalArgumentException("Missing operating surface");
        var views = new ArrayList<View>(cells);
        var used = new HashSet<View>();
        for (int i = 0; i < cells; i++) {
            View choice = preference.apply(i);
            View active = null;
            if (choice != null) for (Bank b : banks) if (b.id.equals(choice.id)) {
                active = new View(b.id, Math.min(b.count - 1, choice.drawer));
                used.add(active);
                break;
            }
            views.add(active);
        }

        // A split creates new independent desks. A lone default must always permit operation.
        View work = new View(banks.getFirst().id, 0);
        int i = 0;
        for (int page = 0; i < cells; page++) {
            boolean more = false;
            for (Bank b : banks) {
                if (b.count <= page) continue;
                more = true;
                View view = new View(b.id, page);
                if (!used.add(view)) continue;
                while (i < cells && views.get(i) != null) i++;
                if (i == cells) break;
                views.set(i++, view);
            }
            if (!more) break;
        }
        // A spare cell can always serve as another operating position.
        for (; i < cells; i++) if (views.get(i) == null) views.set(i, work);
        return List.copyOf(views);
    }
}
