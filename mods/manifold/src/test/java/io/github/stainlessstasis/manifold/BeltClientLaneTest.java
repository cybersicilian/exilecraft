package io.github.stainlessstasis.manifold;

import io.github.stainlessstasis.manifold.factory_component.belt.BeltClientLane;
import io.github.stainlessstasis.manifold.factory_component.belt.BeltLane.ItemSnapshot;
import io.github.stainlessstasis.manifold.util.BeltConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class BeltClientLaneTest {
    private static final ResourceLocation ITEM = ResourceLocation.withDefaultNamespace("raw_iron");

    @Test
    void saturatedLaneMatchesOriginalFrameMathAndSegmentOrder() {
        List<BlockPos> blocks = blocks(128);
        int capacity = (int) (blocks.size() / BeltConstants.MIN_GAP) + 1;
        List<ItemSnapshot> current = new ArrayList<>();
        List<ItemSnapshot> previous = new ArrayList<>();
        for (int i = 0; i < capacity; i++) {
            double position = blocks.size() - i * BeltConstants.MIN_GAP;
            current.add(new ItemSnapshot(i, position, ITEM));
            if (i % 7 != 0) previous.add(new ItemSnapshot(i, Math.max(0, position - (i % 5) * 0.06), ITEM));
        }
        var oldLane = new BeltClientLane(blocks, previous, 100);
        var lane = new BeltClientLane(blocks, current, 103);
        var motion = lane.motionAfter(oldLane);
        assertSame(motion, lane.motionAfter(oldLane));
        for (double elapsed : new double[]{-0.25, 0, 0.125, 0.5, 0.99, 1.75, 5.25, 100}) {
            for (double speed : new double[]{0.05, 0.2}) {
                var frame = motion.sample(elapsed, speed);
                assertSame(frame, motion.sample(elapsed, speed));
                assertOriginalFrame(current, previous, 3, elapsed, speed, blocks.size(), frame);
            }
        }
    }

    @Test
    void keepingPreviousSnapshotsSeparateProtectsLateJoinAndTopologyChanges() {
        List<BlockPos> beforeSplit = blocks(5);
        List<BlockPos> afterSplit = beforeSplit.subList(1, 4);
        List<ItemSnapshot> previous = List.of(item(8, 2.65), item(7, 1.55), item(7, 0.8));
        List<ItemSnapshot> current = List.of(item(8, 2.65), item(7, 1.9), item(9, 0.05));
        var oldLane = new BeltClientLane(beforeSplit, previous, 6);
        var lane = new BeltClientLane(afterSplit, current, 8);
        var joined = lane.motionAfter(BeltClientLane.EMPTY);
        var tracked = lane.motionAfter(oldLane);
        assertNotSame(joined, tracked);
        assertEquals(-1, lane.segment(beforeSplit.getFirst()));
        assertEquals(0, lane.segment(afterSplit.getFirst()));
        assertEquals(2, lane.segment(afterSplit.getLast()));
        assertOriginalFrame(current, List.of(), 8, 2.5, 0.25, afterSplit.size(), joined.sample(2.5, 0.25));
        assertOriginalFrame(current, previous, 2, 2.5, 0.25, afterSplit.size(), tracked.sample(2.5, 0.25));
        assertOriginalFrame(current, previous, 2, 3, 0.25, afterSplit.size(), tracked.sample(3, 0.25));
        // Same/decreasing packet tick uses the belt speed in the original renderer.
        assertSame(joined, lane.motionAfter(new BeltClientLane(beforeSplit, previous, 8)));
        assertSame(joined, lane.motionAfter(new BeltClientLane(beforeSplit, previous, 9)));
        assertNull(new BeltClientLane(afterSplit, List.of(), 9).motionAfter(lane));
    }

    private static List<BlockPos> blocks(int count) {
        return IntStream.range(0, count).mapToObj(i -> new BlockPos(i - 5, 128, 8)).toList();
    }

    private static ItemSnapshot item(long id, double position) {
        return new ItemSnapshot(id, position, ITEM);
    }

    /** Port of the former per-belt extraction, including first matching ID and end-of-lane ownership. */
    private static void assertOriginalFrame(List<ItemSnapshot> items, List<ItemSnapshot> previous, long delta,
                                            double elapsed, double speed, int length, BeltClientLane.Frame frame) {
        double[] raw = new double[items.size()];
        for (int i = 0; i < items.size(); i++) {
            ItemSnapshot now = items.get(i);
            ItemSnapshot before = previous.stream().filter(item -> item.id() == now.id()).findFirst().orElse(null);
            double velocity = before != null && delta > 0 ? (now.position() - before.position()) / delta : speed;
            raw[i] = now.position() + velocity * Math.max(elapsed, 0);
        }
        double previousClamped = length;
        List<List<Integer>> expected = IntStream.range(0, length).<List<Integer>>mapToObj(i -> new ArrayList<>()).toList();
        for (int i = 0; i < raw.length; i++) {
            double cap = i == 0 ? length : Math.max(previousClamped - BeltConstants.MIN_GAP, 0);
            previousClamped = Math.clamp(raw[i], 0, cap);
            int segment = (int) Math.min(Math.floor(previousClamped), length - 1);
            expected.get(segment).add(i);
            assertEquals(Math.clamp(previousClamped - segment, 0, 1), frame.offset(i));
        }
        for (int segment = 0; segment < length; segment++) {
            assertEquals(expected.get(segment), IntStream.range(frame.first(segment), frame.end(segment)).boxed().toList());
        }
    }
}
