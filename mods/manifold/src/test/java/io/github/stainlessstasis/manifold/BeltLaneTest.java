package io.github.stainlessstasis.manifold;

import io.github.stainlessstasis.manifold.factory_component.Payload;
import io.github.stainlessstasis.manifold.factory_component.Port;
import io.github.stainlessstasis.manifold.factory_component.belt.BeltLane;
import io.github.stainlessstasis.manifold.factory_component.consumer.Consumer;
import io.github.stainlessstasis.manifold.factory_component.producer.Producer;
import io.github.stainlessstasis.manifold.util.BeltConstants;
import io.github.stainlessstasis.manifold.util.Scheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Producer -> belt lane -> consumer, ticked the way FactoryNetwork.tickAll ticks them. */
class BeltLaneTest {
    private static final ResourceLocation RAW_IRON = ResourceLocation.withDefaultNamespace("raw_iron");

    static List<GlobalPos> straightLane(int length) {
        List<GlobalPos> blocks = new ArrayList<>();
        for (int i = 0; i < length; i++) blocks.add(GlobalPos.of(Level.OVERWORLD, new BlockPos(i, 64, 0)));
        return blocks;
    }

    @Test
    void laneCarriesAnItemFromProducerToConsumerInLengthOverSpeedTicks() {
        int length = 4;
        double speed = 0.25; // blocks per tick: the far end is 16 ticks away
        Scheduler scheduler = new Scheduler();
        BeltLane lane = new BeltLane(UUID.randomUUID(), straightLane(length), speed, BeltConstants.MIN_GAP);
        Consumer consumer = new Consumer(8, 0);
        lane.setOutput(consumer);
        Producer producer = new Producer(RAW_IRON, 1000, lane, scheduler);
        producer.tryInsertBuffered(1); // one item, so the timing is the lane's alone

        int arrivedAt = -1;
        for (int tick = 1; tick <= 40 && arrivedAt < 0; tick++) {
            scheduler.tick(tick);
            producer.tick(tick);
            lane.tick(tick);
            consumer.tick(tick);
            if (consumer.getConsumedCount() == 1) arrivedAt = tick;
        }

        // Accepted at position 0 on tick 1, then 0.25 per tick: position 4 is reached on tick 1 + 16 - 1.
        assertEquals((int) (length / speed), arrivedAt);
        assertEquals(1, lane.getTotalAccepted());
        assertEquals(1, lane.getTotalDischarged());
        assertEquals(0, lane.getItemCount());
    }

    @Test
    void itemsKeepTheMinimumGapAndJamAtABlockedEnd() {
        BeltLane lane = new BeltLane(UUID.randomUUID(), straightLane(2), 0.5, BeltConstants.MIN_GAP);
        lane.setOutput(new Port() {
            @Override public boolean canAccept(Payload payload) { return false; }
            @Override public void accept(Payload payload) { fail("a blocked output takes nothing"); }
        });

        for (int tick = 1; tick <= 20; tick++) {
            if (lane.canAccept(new Payload(RAW_IRON))) lane.accept(new Payload(RAW_IRON));
            lane.tick(tick);
        }

        // Two blocks hold at most length / gap items, packed from the jammed front.
        assertEquals((int) (2 / BeltConstants.MIN_GAP) + 1, lane.getItemCount());
        assertTrue(lane.isFrontJammed());
        List<BeltLane.ItemSnapshot> items = lane.getItemSnapshots();
        for (int i = 1; i < items.size(); i++) {
            assertTrue(items.get(i - 1).position() - items.get(i).position() >= BeltConstants.MIN_GAP - 1e-9);
        }
    }

    @Test
    void producerFillsItsBufferWhenTheLaneIsFull() {
        Scheduler scheduler = new Scheduler();
        Port blocked = new Port() {
            @Override public boolean canAccept(Payload payload) { return false; }
            @Override public void accept(Payload payload) { fail(); }
        };
        Producer producer = new Producer(RAW_IRON, 1, blocked, scheduler);
        for (int tick = 1; tick <= 200; tick++) {
            scheduler.tick(tick);
            producer.tick(tick);
        }
        assertTrue(producer.isBufferFull());
        assertEquals(64, producer.getBufferedCount()); // raw iron stacks to 64
        assertFalse(producer.isActivelyWorking());
    }
}
