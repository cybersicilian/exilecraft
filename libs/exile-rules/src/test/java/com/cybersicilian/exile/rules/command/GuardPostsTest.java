package com.cybersicilian.exile.rules.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.cybersicilian.exile.rules.command.GuardPosts.Post;
import com.cybersicilian.exile.rules.command.GuardPosts.Spot;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class GuardPostsTest {
    private static final UUID A = new UUID(0, 1), B = new UUID(0, 2), C = new UUID(0, 3);
    /** Posts east, north (z -20) and west of a town at the origin. */
    private static final List<Post> POSTS = List.of(new Post(new Spot(20, 64, 0)), new Post(new Spot(0, 64, -20)),
            new Post(new Spot(-20, 64, 0)));

    private static Map<UUID, Spot> guards(Object... idAndSpot) {
        Map<UUID, Spot> out = new LinkedHashMap<>();
        for (int i = 0; i < idAndSpot.length; i += 2) out.put((UUID) idAndSpot[i], (Spot) idAndSpot[i + 1]);
        return out;
    }

    @Test
    void anEmptyPostTakesTheNearestFreeGuard() {
        Map<Integer, UUID> a = GuardPosts.assign(POSTS, guards(A, new Spot(-18, 64, 0), B, new Spot(18, 64, 0)), Map.of(),
                GuardPosts.order(POSTS, 0, 0, Double.NaN));
        assertEquals(B, a.get(0), "the east post takes the guard standing east");
        assertEquals(A, a.get(1), "the north post takes the guard left");
        assertFalse(a.containsKey(2), "a third post with two guards stands empty");
        assertEquals(1, GuardPosts.unmanned(POSTS.size(), a));
    }

    @Test
    void aGuardKeepsItsPostAndAFallenGuardsPostGoesToTheNextOne() {
        Map<Integer, UUID> held = Map.of(2, B);
        Map<Integer, UUID> a = GuardPosts.assign(POSTS, guards(B, new Spot(20, 64, 0)), held, List.of(0, 1, 2));
        assertEquals(B, a.get(2), "a guard who walked off after a fight still holds its post");
        // B falls; C is drafted.
        Map<Integer, UUID> next = GuardPosts.assign(POSTS, guards(C, new Spot(0, 64, 0)), a, List.of(2, 0, 1));
        assertEquals(C, next.get(2), "the fallen guard's post is taken by the next one");
    }

    @Test
    void whileAWaveComesThePostsFacingItAreFilledFirst() {
        List<Integer> order = GuardPosts.order(POSTS, 0.5, 0.5, Math.PI); // the band musters west
        assertEquals(2, order.get(0));
        Map<Integer, UUID> a = GuardPosts.assign(POSTS, guards(A, new Spot(19, 64, 0)), Map.of(), order);
        assertEquals(A, a.get(2), "the one guard goes to the west post, not the near east one");
    }

    @Test
    void beatsAreCappedAndPostsArePickedByAClickNearThem() {
        Post p = new Post(new Spot(0, 64, 0));
        for (int i = 0; i < GuardPosts.MAX_BEAT + 3; i++) p = p.extend(new Spot(i, 64, 5));
        assertEquals(GuardPosts.MAX_BEAT, p.beat().size());
        assertEquals(GuardPosts.MAX_BEAT + 1, p.walk().size());
        assertEquals(1, GuardPosts.pick(POSTS, new Spot(1, 64, -19)));
        assertEquals(-1, GuardPosts.pick(POSTS, new Spot(10, 64, 10)));
    }

    @Test
    void takingAPostUpMovesTheLaterPostsDown() {
        assertEquals(Map.of(0, A, 1, C), GuardPosts.without(Map.of(0, A, 1, B, 2, C), 1));
    }
}
