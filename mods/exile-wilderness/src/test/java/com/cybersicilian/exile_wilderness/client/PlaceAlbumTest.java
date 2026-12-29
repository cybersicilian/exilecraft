package com.cybersicilian.exile_wilderness.client;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_wilderness.world.places.PlaceView.Kind;
import com.cybersicilian.exile_wilderness.world.places.PlaceView;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlaceAlbumTest {
    private static final PlaceView SITE = new PlaceView("overworld", Kind.PLACE, "Brook");

    @Test
    void onlyNearbyMatchingPlaces(@TempDir Path root) throws IOException {
        var album = new PlaceAlbum(root, "A");
        album.remember(SITE, -70, 9);
        album.remember(SITE, 150, 19);
        assertEquals(album.target(SITE, -70, 9), album.nearest(SITE, -62, 12));
        assertEquals(album.target(SITE, 150, 19), album.nearest(SITE, 101, 9));
        assertNull(album.nearest(SITE, 500, 9));
        assertNull(album.nearest(new PlaceView("nether", Kind.PLACE, "Brook"), -70, 9));
        assertNull(album.nearest(new PlaceView("overworld", Kind.WATER, "Brook"), -70, 9));
        assertNull(album.nearest(new PlaceView("overworld", Kind.PLACE, "Hill"), -70, 9));
    }

    @Test
    void reconnectAndIgnoreOtherFiles(@TempDir Path root) throws IOException {
        var album = new PlaceAlbum(root, "../A");
        var file = album.target(SITE, -4, 81);
        assertEquals(root, file.getParent().getParent());
        Files.createDirectories(file.getParent());
        Files.createFile(file);
        Files.createFile(file.resolveSibling("other.png"));
        assertEquals(file, new PlaceAlbum(root, "../A").nearest(SITE, -4, 81));
        assertNull(new PlaceAlbum(root, "B").nearest(SITE, -4, 81));
    }

    @Test
    void replaceOnlyTheComparedThumbnail(@TempDir Path root) throws IOException {
        var file = root.resolve("test.png");
        byte[] a = java.nio.ByteBuffer.allocate(62).putLong(0x89504E470D0A1A0AL).putLong(0x0000000D49484452L)
                .putInt(512).putInt(288).putLong(54, 0x49454E44AE426082L).array();
        byte[] b = a.clone();
        b[30] = 7;
        Files.write(file, a);
        assertTrue(PlaceAlbum.promote(file, a, b));
        assertArrayEquals(b, Files.readAllBytes(file));
        assertFalse(PlaceAlbum.promote(file, a, a));
        assertArrayEquals(b, Files.readAllBytes(file));
    }
}
