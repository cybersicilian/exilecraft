package com.cybersicilian.exile_core.net;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Fixed numeric measurements. No paths, account identifiers, log excerpts or stack samples. */
public record TrialSample(String build, long session, int sequence, int elapsed, int visit,
        boolean compact, int heapMiB, long working, long peak, long available, long pages,
        long dedicated, long shared, int p99Ms, int pressure, long gcMs, long layers,
        long spares, long meshes, long uploads, long particles, int cap) implements CustomPacketPayload {
    public static final Type<TrialSample> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            ExileCore.MODID,"windows_trial_v1"));
    @Override public Type<TrialSample> type() { return TYPE; }

    public static final StreamCodec<FriendlyByteBuf, TrialSample> CODEC = StreamCodec.of((b,s) -> {
        b.writeUtf(s.build,64);
        b.writeLong(s.session).writeInt(s.sequence).writeInt(s.elapsed).writeInt(s.visit);
        b.writeBoolean(s.compact).writeInt(s.heapMiB);
        b.writeLong(s.working).writeLong(s.peak).writeLong(s.available).writeLong(s.pages);
        b.writeLong(s.dedicated).writeLong(s.shared).writeInt(s.p99Ms).writeInt(s.pressure);
        b.writeLong(s.gcMs).writeLong(s.layers).writeLong(s.spares).writeLong(s.meshes);
        b.writeLong(s.uploads).writeLong(s.particles).writeInt(s.cap);
    }, b -> new TrialSample(b.readUtf(64),b.readLong(),b.readInt(),b.readInt(),b.readInt(),
            b.readBoolean(),b.readInt(),b.readLong(),b.readLong(),b.readLong(),b.readLong(),
            b.readLong(),b.readLong(),b.readInt(),b.readInt(),b.readLong(),b.readLong(),
            b.readLong(),b.readLong(),b.readLong(),b.readLong(),b.readInt()));

    public boolean valid() {
        if (!build.matches("[a-f0-9]{64}") || sequence < 1 || sequence > 400 || elapsed < 0 || elapsed > 1800
                || visit < 1 || visit > 1800 || heapMiB <= 0 || heapMiB > 1048576
                || p99Ms < -1 || p99Ms > 1800000 || pressure < -1 || pressure > 3
                || gcMs < -1 || gcMs > 1800000 || (cap != 0 && cap != 4)) return false;
        for (long n : new long[]{working, peak, available, pages, dedicated, shared})
            if (n < -1 || n > (1L << 48)) return false;
        for (long n : new long[]{layers, spares, meshes, uploads, particles})
            if (n < 0 || n > (1L << 46)) return false;
        return (peak < 0 || peak >= working) && (pressure >= 0 ||
                (layers == 0 && spares == 0 && meshes == 0 && uploads == 0 && particles == 0 && cap == 0));
    }

    static String mib(long bytes) { return bytes < 0 ? "?" : Long.toString(bytes >> 20); }
    public String label() { return Long.toUnsignedString(session,16); }
    public String summary() {
        return "trial=" + label() + " build=" + build.substring(0,12) + " #" + sequence + " " + elapsed
                + "s visit=" + visit + (compact ? " Compact" : " Standard") + " heapMiB=" + heapMiB
                + " gameMiB=" + mib(working) + " peakBytes=" + peak + " freeMiB=" + mib(available)
                + " pagesIn/s=" + pages + " GPUded/sharedMiB=" + mib(dedicated) + "/" + mib(shared)
                + " p99ms=" + p99Ms + " pressure=" + pressure + " GCms=" + gcMs
                + " layersB=" + layers + " spareB=" + spares + " meshB=" + meshes
                + " uploads=" + uploads + " particles=" + particles + " cap=" + cap;
    }
}
