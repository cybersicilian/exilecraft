package io.github.stainlessstasis.manifold;

import io.github.stainlessstasis.manifold.research.ResearchQueue;
import io.github.stainlessstasis.manifold.research.Technology;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResearchQueueTest {
    private static final ResourceLocation BRASS = ResourceLocation.parse("exile:brass_kit");
    private static final ResourceLocation GLASS = ResourceLocation.parse("exile:shardglass_kit");
    private static final ResourceLocation BELTS = ResourceLocation.parse("exile:belts");
    private static final ResourceLocation LABS = ResourceLocation.parse("exile:labs");
    private static final Map<ResourceLocation, Technology> TREE = Map.of(
            BELTS, new Technology(List.of(), List.of(new Technology.Kit(BRASS, 1)), 3, 10, List.of(), 0),
            LABS, new Technology(List.of(BELTS), List.of(new Technology.Kit(BRASS, 1), new Technology.Kit(GLASS, 2)), 2, 15,
                    List.of(), 1));

    @Test
    void queueingATechnologyQueuesItsPrerequisitesFirst() {
        ResearchQueue q = new ResearchQueue();
        assertEquals(List.of(BELTS, LABS), q.enqueue(LABS, TREE::get));
        assertEquals(List.of(), q.enqueue(BELTS, TREE::get), "already queued");
        assertTrue(q.wants(GLASS, TREE::get));
    }

    @Test
    void kitsFinishTheHeadThenWaitInTheBankForTheNext() {
        ResearchQueue q = new ResearchQueue();
        q.enqueue(LABS, TREE::get);
        assertEquals(List.of(), q.feed(GLASS, 4, TREE::get), "glass waits while belts is the head");
        assertEquals(List.of(), q.feed(BRASS, 2, TREE::get));
        assertEquals(2, q.units(BELTS));
        assertEquals(List.of(BELTS), q.feed(BRASS, 1, TREE::get));
        assertEquals(List.of(), q.feed(BRASS, 1, TREE::get), "one unit of labs");
        assertEquals(1, q.units(LABS));
        assertEquals(List.of(LABS), q.feed(BRASS, 1, TREE::get));
        assertTrue(q.isDone(LABS));
        assertFalse(q.wants(BRASS, TREE::get), "nothing queued wants kits");
        assertEquals(Map.of(), q.bank());
    }
}
