package com.cybersicilian.exile_wilderness.world.places;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.JudgeService;
import com.cybersicilian.exile.rules.judge.Json;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;

class PlaceViewTest {
    private static final PlaceView RIVER = new PlaceView("minecraft:overworld", PlaceView.Kind.WATER, "King’s \"Brook\"");
    private static byte[] sample(int length) {
        return ByteBuffer.allocate(length).putLong(0x89504E470D0A1A0AL).putLong(0x0000000D49484452L)
                .putInt(512).putInt(288).putLong(length - 8, 0x49454E44AE426082L).array();
    }

    private static final class Judge implements JudgeService {
        String answer;
        int calls;
        public boolean canCompareImages() { return true; }
        public CompletableFuture<Optional<Map<String,String>>> ask(String q, String s, Map<String,Set<String>> schema) {
            throw new AssertionError("No text fallback");
        }
        public CompletableFuture<Optional<Map<String,String>>> ask(String q, String s, Map<String,Set<String>> schema, List<View> views) {
            calls++;
            assertEquals(MAP_THUMBNAIL, q);
            assertEquals(RIVER.name(), ((Map<?,?>)Json.parse(s)).get("location_name"));
            assertEquals(Set.of("A", "B", "tie"), schema.get("winner"));
            assertEquals(List.of("A", "B"), views.stream().map(View::label).toList());
            assertArrayEquals(sample(60), views.get(0).png());
            assertArrayEquals(sample(61), views.get(1).png());
            return answer == null ? CompletableFuture.failedFuture(new RuntimeException())
                    : CompletableFuture.completedFuture(Optional.of(Map.of("winner", answer)));
        }
    }

    @Test
    void onlyBReplacesAndInvalidPairsAreFree() {
        var judge = new Judge();
        byte[] a = sample(60), b = sample(61);
        assertFalse(RIVER.prefersNew(JudgeService.NONE, a, b).join());
        assertFalse(RIVER.prefersNew(judge, a, a).join());
        assertFalse(RIVER.prefersNew(judge, a, new byte[62]).join());
        assertEquals(0, judge.calls);
        for (String choice : new String[]{"A","B","tie","bad",null}) {
            judge.answer = choice;
            assertEquals("B".equals(choice), RIVER.prefersNew(judge, a, b).join());
        }
        assertEquals(5, judge.calls);
    }

    @Test
    void transferIsOrderedAndBounded() {
        var upload = new PhotoUpload();
        byte[] a = sample(PlaceView.MAX_BYTES);
        PhotoUpload.send(a, (offset, part) -> assertTrue(upload.add(offset, a.length, part)));
        assertArrayEquals(a, upload.complete());
        assertFalse(upload.add(0, 1, new byte[1]));
        assertFalse(new PhotoUpload().add(0, PlaceView.MAX_BYTES + 2, new byte[1]));
        assertFalse(new PhotoUpload().add(0, Integer.MAX_VALUE, new byte[1]));
        assertFalse(new PhotoUpload().add(0, 2, new byte[3]));
        assertFalse(new PhotoUpload().add(3, 4, new byte[1]));
        var partial = new PhotoUpload();
        assertTrue(partial.add(0, 30001, new byte[30000]));
        assertNull(partial.complete());
        assertFalse(partial.add(30000, 30002, new byte[2]));
    }
}
