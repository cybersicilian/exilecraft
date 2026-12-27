package com.cybersicilian.exile_legends.folk;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class PersonalStoriesTest {
    private final UUID me = UUID.randomUUID();
    private final PersonalStories stories = new PersonalStories();

    @Test void memoryIsPersonalAndSurvivesSave() {
        CompoundTag tag = new CompoundTag();
        FolkData.loadStories(stories, tag);
        assertFalse(stories.visit(me, "farmer", "close_empty", 0, false).isPresent());
        var visit = stories.visit(me, "farmer", "story_seed_a", 0, false).orElseThrow();
        assertTrue(visit.waiting() && visit.rapport() && visit.commit());
        assertFalse(visit.commit());
        assertFalse(stories.hasNews(me, "farmer", 0));
        assertTrue(stories.visit(me, "farmer", "story_seed_a_kind", 0, false).isEmpty());
        FolkData.saveStories(stories, tag);
        var other = new PersonalStories();
        assertFalse(other.hasNews(me, "farmer", 1));
        FolkData.loadStories(other, tag);
        assertFalse(other.hasNews(UUID.randomUUID(), "farmer", 1));
        assertFalse(other.hasNews(me, "smith", 1));
        assertTrue(other.hasNews(me, "farmer", 1));
        var recall = other.visit(me, "farmer", "story_seed", 1, false).orElseThrow();
        assertEquals("story_seed_a", recall.node());
        assertTrue(recall.later());
        assertFalse(recall.commit());
        assertTrue(other.visit(me, "farmer", "story_seed_b_kind", 1, false).isEmpty());
        var finish = other.visit(me, "farmer", "story_seed_a_plain", 1, false).orElseThrow();
        var late = other.visit(me, "farmer", "story_seed_a_kind", 1, false).orElseThrow();
        assertFalse(finish.rapport());
        assertTrue(finish.commit());
        assertFalse(late.commit());
        assertFalse(other.hasNews(me, "farmer", 2));
        assertTrue(other.visit(me, "farmer", "story_seed_b", 2, false).isEmpty());
        assertEquals("story_seed_a_plain", other.visit(me, "farmer", "story_seed", 2, false).orElseThrow().node());
    }

    @Test void confidenceThroughListeningOrExistingFriendship() {
        for (String topic : new String[]{"story_seed", "story_crow"}) {
            assertFalse(stories.confides(me, "farmer"));
            assertTrue(stories.visit(me, "farmer", topic + "_b", 5, false).orElseThrow().commit());
            var finish = stories.visit(me, "farmer", topic + "_b_kind", 6, false).orElseThrow();
            assertTrue(finish.rapport() && finish.commit());
        }
        assertTrue(stories.confides(me, "farmer"));
        UUID friend = UUID.randomUUID();
        assertFalse(stories.confides(friend, "farmer"));
        assertTrue(stories.visit(friend, "farmer", "close_empty_a", 7, true).orElseThrow().commit());
        assertTrue(stories.confides(friend, "farmer"));
    }
}
