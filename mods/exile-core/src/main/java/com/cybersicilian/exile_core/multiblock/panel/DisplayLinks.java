package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile.rules.wiring.WireColour;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Objects;
import net.minecraft.core.BlockPos;

/** A passive, bounded set of signal inputs shared by adjacent displays.
 * The controller identity is local to this server poll. Only Result crosses the wire. */
public final class DisplayLinks {
    public enum Status {
        NO_WIRE, NO_SOURCE, SELECT, CONFLICT, LIMIT, WALL, WAITING, LIVE;
        public String id() { return name().toLowerCase(Locale.ROOT); }
    }

    /** AUTO is useful with one cable. Explicit tuning cannot switch to a different colour on a cut. */
    public enum Channel {
        AUTO, RED, BLUE, GREEN, YELLOW;
        public String id() { return name().toLowerCase(Locale.ROOT); }
        public static Channel of(WireColour c) { return valueOf(c.name()); }
        public static Channel parse(String id) {
            for (var c : values()) if (c.id().equals(id)) return c;
            return AUTO;
        }
        public int bit() { return this == AUTO ? 0 : 1 << WireColour.valueOf(name()).ordinal(); }
        public Channel next(int connected) {
            var options = values();
            var c = this;
            do { c = options[(c.ordinal()+1)%options.length]; }
            while (c != AUTO && connected != 0 && (c.bit() & connected) == 0);
            return c;
        }
    }

    public record Result(Status status, Channel tuned, int wires, DisplayReading reading) {
        public static final Result EMPTY = new Result(Status.NO_WIRE, Channel.AUTO, 0, null);
        public Result {
            if (status == null || tuned == null || wires < 0 || wires >= 1 << WireColour.values().length
                    || (reading != null) != (status == Status.LIVE)
                    || reading != null && (tuned.bit() & wires) == 0) throw new IllegalArgumentException("link");
        }
        public int analog(DisplayReading.Page page) { return reading == null ? 0 : reading.analog(page); }
    }

    public record Source(BlockPos identity, DisplayReading value) {
        public Source { identity = Objects.requireNonNull(identity).immutable(); }
    }

    /** Cacheable for one sample on one signal net. Duplicate connections to one machine
     * stay one source. A deliberately fitted meter never widens itself into a full plate. */
    public static final class Input {
        private Source chosen;
        private boolean conflict, overLimit;

        public void offer(Source s) {
            if (s == null) return;
            if (chosen != null && !chosen.identity().equals(s.identity())) conflict = true;
            else if (chosen == null || chosen.value() == null || s.value() != null
                    && chosen.value().operation() == DisplayReading.Operating.METER
                    && s.value().operation() != DisplayReading.Operating.METER) chosen = s;
        }

        public void truncate() { overLimit = true; }
        public boolean conflict() { return conflict; }
        private void add(Input input) {
            overLimit |= input.overLimit;
            conflict |= input.conflict;
            offer(input.chosen);
        }

        private Result resolve(Channel c, int wires) {
            Status state = overLimit ? Status.LIMIT : conflict ? Status.CONFLICT : chosen == null ? Status.NO_SOURCE
                    : chosen.value() == null ? Status.WAITING : Status.LIVE;
            return new Result(state, c, wires, state == Status.LIVE ? chosen.value() : null);
        }
    }

    private final EnumMap<Channel, Input> inputs = new EnumMap<>(Channel.class);
    private int wires;

    public void accept(WireColour c, Input input) {
        var channel = Channel.of(c);
        wires |= channel.bit();
        inputs.computeIfAbsent(channel, k -> new Input()).add(input);
    }

    public Result read(Channel requested) {
        if (requested == Channel.AUTO && inputs.size() > 1) return new Result(Status.SELECT, requested, wires, null);
        var chosen = requested == Channel.AUTO && wires != 0 ? inputs.keySet().iterator().next() : requested;
        var input = inputs.get(chosen);
        return input == null ? new Result(Status.NO_WIRE, chosen, wires, null) : input.resolve(chosen, wires);
    }
}
