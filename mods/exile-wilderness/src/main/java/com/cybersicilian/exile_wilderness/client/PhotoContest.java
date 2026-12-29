package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile_wilderness.world.places.PhotoNetwork;
import com.cybersicilian.exile_wilderness.world.places.PhotoPair;
import com.cybersicilian.exile_wilderness.world.places.PlaceView;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.network.PacketDistributor;

/** A server can answer only an outstanding local offer, never request an arbitrary file or frame. */
final class PhotoContest {
    private static int serial;
    final int id = ++serial;
    final PlaceView subject;
    final Path file;
    private final long start = Util.getMillis();
    private byte[] before, candidate;
    private boolean granted;

    PhotoContest(PlaceView subject, Path file) {
        this.subject = subject;
        this.file = file;
    }

    static boolean supported(Minecraft mc) {
        var listener = mc.getConnection();
        if (listener == null || Boolean.getBoolean("exile.atlas.localOnly")) return false;
        var connection = listener.getConnection();
        return (connection.isMemoryConnection() || connection.isEncrypted())
                && listener.hasChannel(PhotoNetwork.Offer.TYPE) && listener.hasChannel(PhotoNetwork.Part.TYPE)
                && listener.hasChannel(PhotoNetwork.Reply.TYPE);
    }

    boolean live() { return Util.getMillis() - start < (candidate == null ? 10000 : 45000); }

    boolean grant() {
        if (granted) return false;
        granted = true;
        return true;
    }

    boolean submit(byte[] next) {
        try {
            before = PlaceAlbum.read(file);
            if (!granted || !live() || !PlaceView.accepts(next) || Arrays.equals(before, next)) return false;
            // Send pixels only. Discard any ancillary data in a locally modified PNG.
            byte[] first;
            try (NativeImage prior = NativeImage.read(before)) {
                first = prior.asByteArray();
            }
            if (!PlaceView.accepts(first) || Arrays.equals(first, next)) return false;
            candidate = next;
            int[] offset = {0};
            PhotoPair.send(first, next, data -> {
                PacketDistributor.sendToServer(new PhotoNetwork.Part(id, offset[0], first.length, first.length + next.length, data));
                offset[0] += data.length;
            });
            return true;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    boolean submitted() { return candidate != null; }

    boolean promote() throws IOException {
        return submitted() && PlaceAlbum.promote(file, before, candidate);
    }
}
