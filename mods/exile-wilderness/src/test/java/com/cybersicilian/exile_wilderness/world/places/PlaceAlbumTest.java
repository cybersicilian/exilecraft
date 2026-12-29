package com.cybersicilian.exile_wilderness.world.places;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.JudgeService;
import com.cybersicilian.exile_wilderness.world.places.PlaceAlbum.Site;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlaceAlbumTest {
    @TempDir Path root;
    private static final PlaceView VIEW = new PlaceView("minecraft:overworld", PlaceView.Kind.WATER, "Brindle River");
    private static final Site RIVER = new Site(VIEW, "water/12");

    private static byte[] photo(int rgb) throws IOException {
        var image = new BufferedImage(PlaceView.WIDTH, PlaceView.HEIGHT, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(25, 30, rgb);
        var out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    @Test
    void sharedAcrossVisitsAndRestartsButScopedToDiscoveryDimensionAndSave() throws IOException {
        var first = new PlaceAlbum(root, Runnable::run, () -> JudgeService.NONE);
        byte[] shot = photo(42);
        assertTrue(first.wants(RIVER));
        assertTrue(first.submit(RIVER, shot).join());
        first.close();
        var second = new PlaceAlbum(root, Runnable::run, () -> JudgeService.NONE);
        var crossing = new Site(new PlaceView("minecraft:overworld", PlaceView.Kind.WATER, "Brindle River"), "water/12");
        assertFalse(second.wants(crossing));
        assertFalse(second.submit(crossing, photo(43)).join());
        assertArrayEquals(PlaceAlbum.clean(shot), second.read(crossing));
        assertEquals(0, second.read(new Site(VIEW, "water/34")).length);
        assertEquals(0, second.read(new Site(new PlaceView("other:world", VIEW.kind(), VIEW.name()), "water/12")).length);
        assertEquals(0, new PlaceAlbum(root.resolve("another"), Runnable::run, () -> JudgeService.NONE).read(RIVER).length);
    }

    @Test
    void differentSheetsShareOneRiverAndOnlyExploredLabelsResolve() {
        var first = new PhotoIndex();
        var second = new PhotoIndex();
        first.lettered(1, VIEW.dimension(), List.of(new PlaceMaps.Placed("water/12", PlaceMaps.Label.WATER, VIEW.name(), 10, 20)));
        assertEquals(RIVER, first.known(VIEW, 11, 19));
        assertNull(second.known(VIEW, 10, 20));
        second.lettered(2, VIEW.dimension(), List.of(
                new PlaceMaps.Placed("water/12", PlaceMaps.Label.WATER, VIEW.name(), 1500, 4500),
                new PlaceMaps.Placed("water/34", PlaceMaps.Label.WATER, VIEW.name(), 1520, 4500)));
        assertEquals(RIVER, second.known(VIEW, 1500, 4500));
        assertEquals("water/34", second.known(VIEW, 1519, 4500).discovery());
        assertNull(second.known(VIEW, 10, 20));
        assertNull(second.known(new PlaceView("other:world", VIEW.kind(), VIEW.name()), 1500, 4500));
        assertNull(second.known(new PlaceView(VIEW.dimension(), PlaceView.Kind.PLACE, VIEW.name()), 1500, 4500));
        second.lettered(2, VIEW.dimension(), List.of());
        assertNull(second.known(VIEW, 1500, 4500));
    }

    private static final class Delayed implements JudgeService {
        final List<List<View>> pairs = new ArrayList<>();
        final List<CompletableFuture<Optional<Map<String, String>>>> pending = new ArrayList<>();

        public boolean canCompareImages() { return true; }
        public CompletableFuture<Optional<Map<String, String>>> ask(String q, String s, Map<String, Set<String>> schema) {
            throw new AssertionError("Expected two pictures");
        }
        public CompletableFuture<Optional<Map<String, String>>> ask(String q, String s,
                Map<String, Set<String>> schema, List<View> views) {
            pairs.add(views);
            var reply = new CompletableFuture<Optional<Map<String, String>>>();
            pending.add(reply);
            return reply;
        }
        void answer(int i, String winner) {
            pending.get(i).complete(Optional.of(Map.of("winner", winner)));
        }
    }

    @Test
    void concurrentVisitorsFaceLatestWinnerAndLateRepliesCannotWriteAfterStop() throws IOException {
        var judge = new Delayed();
        var album = new PlaceAlbum(root, Runnable::run, () -> judge);
        byte[] a = photo(1), b = photo(2), c = photo(3);
        assertTrue(album.submit(RIVER, a).join());
        assertTrue(album.wants(RIVER));
        var second = album.submit(RIVER, b);
        var third = album.submit(RIVER, c);
        assertEquals(1, judge.pairs.size());
        assertArrayEquals(PlaceAlbum.clean(a), album.read(RIVER));
        judge.answer(0, "B");
        assertTrue(second.join());
        assertArrayEquals(PlaceAlbum.clean(b), judge.pairs.get(1).getFirst().png());
        assertArrayEquals(PlaceAlbum.clean(c), judge.pairs.get(1).getLast().png());
        judge.answer(1, "tie");
        assertFalse(third.join());
        var late = album.submit(RIVER, c);
        album.close();
        judge.answer(2, "B");
        assertFalse(late.join());
        assertArrayEquals(PlaceAlbum.clean(b), album.read(RIVER));
    }

    @Test
    void rejectsExtraChunksAndForgedHeadersBeforeStorage() throws IOException {
        var album = new PlaceAlbum(root, Runnable::run, () -> JudgeService.NONE);
        byte[] extra = photo(17);
        extra[37] = 't';
        assertFalse(album.submit(RIVER, extra).join());
        byte[] forged = photo(17);
        forged[25] = 0;
        assertFalse(album.submit(RIVER, forged).join());
        assertEquals(0, album.read(RIVER).length);
    }
}
