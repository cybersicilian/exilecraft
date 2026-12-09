package io.github.stainlessstasis.manifold.factory_component.belt;

import io.github.stainlessstasis.manifold.util.BeltConstants;
import it.unimi.dsi.fastutil.doubles.Double2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** One client-side lane revision, shared by the loaded belts that received the same packet entry. */
public final class BeltClientLane {
    public static final BeltClientLane EMPTY = new BeltClientLane(List.of(), List.of(), 0);

    private final List<BlockPos> blocks;
    private final List<BeltLane.ItemSnapshot> items;
    private final long tick;
    private final Long2IntOpenHashMap segments;
    private final Map<History, Motion> motions = new HashMap<>();

    public BeltClientLane(List<BlockPos> blocks, List<BeltLane.ItemSnapshot> items, long tick) {
        this.blocks = List.copyOf(blocks);
        this.items = List.copyOf(items);
        this.tick = tick;
        segments = new Long2IntOpenHashMap(blocks.size());
        segments.defaultReturnValue(-1);
        for (int i = 0; i < this.blocks.size(); i++) segments.putIfAbsent(this.blocks.get(i).asLong(), i);
    }

    public List<BlockPos> blocks() { return blocks; }

    public List<BeltLane.ItemSnapshot> items() { return items; }

    public int segment(BlockPos pos) { return segments.get(pos.asLong()); }

    public @Nullable Motion motionAfter(BeltClientLane previous) {
        if (items.isEmpty()) return null;
        long delta = tick - previous.tick;
        // A newly loaded belt can lack the history of its neighbors. Keep that history separate,
        // and retain only the previous item list so revisions never form a chain.
        History history = delta > 0 && !previous.items.isEmpty()
                ? new History(previous.items, delta) : History.UNMATCHED;
        return motions.computeIfAbsent(history, key -> new Motion(items, blocks.size(), key));
    }

    private record History(List<BeltLane.ItemSnapshot> items, long delta) {
        private static final History UNMATCHED = new History(List.of(), 0);

        @Override
        public boolean equals(Object other) {
            return other instanceof History history && items == history.items && delta == history.delta;
        }

        @Override
        public int hashCode() { return 31 * System.identityHashCode(items) + Long.hashCode(delta); }
    }

    public static final class Motion {
        private final List<BeltLane.ItemSnapshot> items;
        private final int length;
        private final History history;
        private Double2ObjectOpenHashMap<Frame> frames;
        private double[] velocities;
        private boolean[] matched;

        private Motion(List<BeltLane.ItemSnapshot> items, int length, History history) {
            this.items = items;
            this.length = length;
            this.history = history;
        }

        /** Segments with the same history, speed and render time read the same sampled lane. */
        public Frame sample(double elapsed, double speed) {
            if (frames == null) {
                matchPreviousItems();
                frames = new Double2ObjectOpenHashMap<>(1);
            }
            Frame frame = frames.get(speed);
            if (frame == null) {
                frame = new Frame(length, items.size());
                frames.put(speed, frame);
            }
            double time = Math.max(elapsed, 0);
            if (frame.ready && Double.compare(frame.elapsed, time) == 0) return frame;

            Arrays.fill(frame.ends, 0);
            double previous = length;
            for (int i = 0; i < items.size(); i++) {
                double raw = items.get(i).position() + (matched[i] ? velocities[i] : speed) * time;
                double cap = i == 0 ? length : Math.max(previous - BeltConstants.MIN_GAP, 0);
                double position = Math.clamp(raw, 0, cap);
                previous = position;
                int segment = (int) Math.min(Math.floor(position), length - 1);
                if (frame.ends[segment] == 0) frame.starts[segment] = i;
                frame.ends[segment] = i + 1;
                frame.offsets[i] = Math.clamp(position - segment, 0, 1);
            }
            frame.elapsed = time;
            frame.ready = true;
            return frame;
        }

        private void matchPreviousItems() {
            velocities = new double[items.size()];
            matched = new boolean[items.size()];
            if (history.items().isEmpty()) return;
            var byId = new Long2ObjectOpenHashMap<BeltLane.ItemSnapshot>(history.items().size());
            for (BeltLane.ItemSnapshot item : history.items()) byId.putIfAbsent(item.id(), item);
            for (int i = 0; i < items.size(); i++) {
                BeltLane.ItemSnapshot now = items.get(i);
                BeltLane.ItemSnapshot before = byId.get(now.id());
                if (before == null) continue;
                velocities[i] = (now.position() - before.position()) / history.delta();
                matched[i] = true;
            }
        }
    }

    public static final class Frame {
        // The gap clamp keeps segment indices nonincreasing, so each segment owns one contiguous range.
        private final int[] starts;
        private final int[] ends;
        private final double[] offsets;
        private double elapsed;
        private boolean ready;

        private Frame(int segments, int items) {
            starts = new int[segments];
            ends = new int[segments];
            offsets = new double[items];
        }

        public int first(int segment) { return ends[segment] == 0 ? 0 : starts[segment]; }

        public int end(int segment) { return ends[segment]; }

        public double offset(int item) { return offsets[item]; }
    }
}
