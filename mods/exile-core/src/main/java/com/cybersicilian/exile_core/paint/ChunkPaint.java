package com.cybersicilian.exile_core.paint;

import com.cybersicilian.exile_core.net.ToClient;
import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.stream.IntStream;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.attachment.AttachmentSyncHandler;
import net.neoforged.neoforge.attachment.IAttachmentHolder;

/**
 * One chunk's paint (the {@code exile_core:paint} chunk attachment): a sparse map from a block's place in the chunk
 * ({@link #key}) to its {@link Paint}. An empty one is not saved. Saved as one int array of key, paint pairs.
 *
 * <p>Synced by NeoForge's attachment sync ({@link #SYNC}): in full to a player when the chunk is sent to them
 * ({@code ChunkWatchEvent.Sent}), and as deltas (the places changed since the last sync) to everyone tracking the
 * chunk. On the client the received map feeds the draw paths' store ({@code client/PaintClient#received}).
 */
public final class ChunkPaint {
    final Int2IntOpenHashMap paints = new Int2IntOpenHashMap();
    private final IntOpenHashSet pending = new IntOpenHashSet(0);

    public static final Codec<ChunkPaint> CODEC = Codec.INT_STREAM.xmap(ChunkPaint::fromPairs, ChunkPaint::pairs);

    /** A block's place in its chunk: x and z in the low byte, y (signed) above. */
    public static int key(BlockPos pos) { return key(pos.getX(), pos.getY(), pos.getZ()); }

    public static int key(long pos) { return key(BlockPos.getX(pos), BlockPos.getY(pos), BlockPos.getZ(pos)); }

    private static int key(int x, int y, int z) { return y << 8 | (z & 15) << 4 | (x & 15); }

    /** The block at {@code key} in chunk {@code chunk}. */
    public static BlockPos pos(ChunkPos chunk, int key) {
        return new BlockPos(chunk.getMinBlockX() + (key & 15), key >> 8, chunk.getMinBlockZ() + (key >> 4 & 15));
    }

    public boolean isEmpty() { return paints.isEmpty(); }

    public int get(BlockPos pos) { return paints.get(key(pos)); }

    /** Sets (0 clears) the paint at {@code pos}; true if it changed. The caller marks the chunk unsaved and syncs. */
    boolean put(BlockPos pos, int paint) {
        int k = key(pos);
        int old = paint == Paint.NONE ? paints.remove(k) : paints.put(k, paint);
        if (old == paint) return false;
        pending.add(k);
        return true;
    }

    private static ChunkPaint fromPairs(IntStream pairs) {
        ChunkPaint p = new ChunkPaint();
        int[] a = pairs.toArray();
        for (int i = 0; i + 1 < a.length; i += 2) if (a[i + 1] != Paint.NONE) p.paints.put(a[i], a[i + 1]);
        return p;
    }

    private IntStream pairs() {
        int[] a = new int[paints.size() * 2];
        int i = 0;
        for (Int2IntMap.Entry e : paints.int2IntEntrySet()) {
            a[i++] = e.getIntKey();
            a[i++] = e.getIntValue();
        }
        return IntStream.of(a);
    }

    /** Full on first sight of the chunk (nothing when unpainted, so nothing is sent), else the places changed since. */
    public static final AttachmentSyncHandler<ChunkPaint> SYNC = new AttachmentSyncHandler<>() {
        @Override
        public boolean sendToPlayer(IAttachmentHolder holder, ServerPlayer to) {
            return ToClient.canSync(to);
        }

        @Override
        public void write(RegistryFriendlyByteBuf buf, ChunkPaint p, boolean initialSync) {
            if (initialSync && p.paints.isEmpty()) return;
            buf.writeBoolean(initialSync);
            if (initialSync) {
                buf.writeVarInt(p.paints.size());
                for (Int2IntMap.Entry e : p.paints.int2IntEntrySet()) writeEntry(buf, e.getIntKey(), e.getIntValue());
            } else {
                buf.writeVarInt(p.pending.size());
                for (int k : p.pending) writeEntry(buf, k, p.paints.get(k));
                p.pending.clear();
            }
        }

        @Override
        public ChunkPaint read(IAttachmentHolder holder, RegistryFriendlyByteBuf buf, @Nullable ChunkPaint previous) {
            boolean whole = buf.readBoolean();
            ChunkPaint p = whole || previous == null ? new ChunkPaint() : previous;
            for (int n = buf.readVarInt(); n > 0; n--) {
                int k = buf.readInt(), paint = buf.readInt();
                if (paint == Paint.NONE) p.paints.remove(k);
                else p.paints.put(k, paint);
            }
            if (holder instanceof LevelChunk chunk && chunk.getLevel().isClientSide()) {
                com.cybersicilian.exile_core.paint.client.PaintClient.received(chunk.getPos(), p.paints);
            }
            return p;
        }
    };

    private static void writeEntry(RegistryFriendlyByteBuf buf, int key, int paint) {
        buf.writeInt(key);
        buf.writeInt(paint);
    }
}
