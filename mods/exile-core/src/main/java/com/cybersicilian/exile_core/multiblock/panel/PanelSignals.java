package com.cybersicilian.exile_core.multiblock.panel;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** An observation, never a list of actions. Unknown readings are absent. Units and labels are translation keys. */
public record PanelSignals(List<Point> points, List<Change> changes) {
    public static final int MAX_POINTS=64, MAX_CHANGES=12;
    public static final PanelSignals EMPTY=new PanelSignals(List.of(), List.of());
    private static final Pattern ID=Pattern.compile("[a-z][a-z0-9_.-]{0,63}");

    public PanelSignals {
        points=List.copyOf(points);
        changes=List.copyOf(changes);
        if (points.size()>MAX_POINTS || changes.size()>MAX_CHANGES) throw new IllegalArgumentException("Oversized instrument set");
        var ids=new HashSet<String>();
        for (var p:points) if (!ids.add(p.key)) throw new IllegalArgumentException("Duplicate instrument reading "+p.key);
    }

    /** Capacity is zero for an unscaled reading. Threshold is a job requirement, not necessarily the end of travel. */
    public record Point(String key, double value, double capacity, double threshold, String unit, String label) {
        public Point {
            if (!ID.matcher(key).matches() || !Double.isFinite(value) || !Double.isFinite(capacity) || capacity<0
                    || !Double.isFinite(threshold) || label.length()>192 || unit.length()>128)
                throw new IllegalArgumentException("Invalid machine reading "+key);
        }
        /** A real tool or retrievable stack. An aggregate slot's display icon has no durability of its own. */
        public static Optional<Point> durability(ItemStack tool) {
            if (tool.isEmpty() || !tool.isDamageableItem()) return Optional.empty();
            int life=tool.getMaxDamage();
            if (life<=0) return Optional.empty();
            return Optional.of(new Point("wear",life-tool.getDamageValue(),life,0,"",tool.getDescriptionId()));
        }

        public static Point cycle(long elapsed, int period) {
            return new Point("cycle",Math.clamp(elapsed,0,period),period,0,
                    "exile_core.machine.dial.unit.ticks","exile_core.machine.dial.cycle");
        }

        public Point named(String id) { return new Point(id,value,capacity,threshold,unit,label); }
        public Point requiring(double amount) { return new Point(key,value,capacity,amount,unit,label); }
    }

    /** The server stamps the event at observation, including time-of-day changes due to sleep or commands. */
    public record Change(long tick, long dayTime, MachinePanel.Kind kind, Component reason) {}

    public Point get(String key) {
        for (var p:points) if (p.key.equals(key)) return p;
        return null;
    }
}
