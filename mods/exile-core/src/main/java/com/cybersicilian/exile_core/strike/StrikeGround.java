package com.cybersicilian.exile_core.strike;

import com.cybersicilian.exile_core.house.HouseData;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import org.jetbrains.annotations.Nullable;

/**
 * Protected ground, for anything that breaks the world wholesale (#3401; the nuclear port's crater is the first user,
 * docs/plans/hbm-port.md § 2.2 "Claims and multiplayer"). Each module that keeps a kind of claim answers for it through
 * a {@link Provider}: Exile Core its homes, Exile Commons its towns and outpost deeds, Exile Frontier its ziggurats.
 * Exile Core depends on none of them, so they register here at load.
 *
 * <p>Asked per block by a crater's rays, so the answers are kept per chunk: a provider first lists the claims that
 * touch a chunk ({@link Provider#claimsIn}), and a block is then tested only against those. The per-chunk lists last
 * {@link #KEEP_TICKS}.
 */
public final class StrikeGround {
    /** How long a chunk's claim list is kept, in ticks. */
    static final long KEEP_TICKS = 200;

    /** The kinds of protected ground. A town is the worst place to strike: it is a crime there (plan § 2.2). */
    public enum Kind { HOME, OUTPOST, TOWN, ARENA }

    /** The holder of ground no one may build on (a boss arena, an unclimbed ziggurat). */
    public static final UUID NOBODY = new UUID(0L, 0L);

    /**
     * One claim: its kind, a town's id when it is town ground, and who holds a block of it: a character (for a town, its
     * charterer), {@link #NOBODY}, or null where the block is not in the claim.
     */
    public record Claim(Kind kind, @Nullable String town, Function<BlockPos, UUID> holderAt) {
        /** A claim held whole by one holder over the blocks {@code holds} accepts. */
        public static Claim of(Kind kind, @Nullable String town, @Nullable UUID holder, Predicate<BlockPos> holds) {
            UUID h = holder == null ? NOBODY : holder;
            return new Claim(kind, town, p -> holds.test(p) ? h : null);
        }
    }

    /** A claim and the holder of the block asked about. */
    public record Hit(Claim claim, UUID holder) {}

    /** A module's claims. */
    @FunctionalInterface
    public interface Provider {
        /** Adds to {@code out} every claim of this kind touching chunk {@code chunk} of {@code level}. */
        void claimsIn(ServerLevel level, ChunkPos chunk, List<Claim> out);
    }

    private static final List<Provider> PROVIDERS = new CopyOnWriteArrayList<>(List.of(StrikeGround::homes));
    private static final Map<ServerLevel, Cache> CACHES = new WeakHashMap<>();

    private StrikeGround() {}

    /** Adds a module's claims. */
    public static void register(Provider p) {
        PROVIDERS.add(p);
        CACHES.clear();
    }

    /** Takes a provider out again (tests). */
    public static void unregister(Provider p) {
        PROVIDERS.remove(p);
        CACHES.clear();
    }

    /** The first claim holding {@code pos}, and its holder there, if any. */
    public static Optional<Hit> at(ServerLevel level, BlockPos pos) {
        for (Claim c : inChunk(level, new ChunkPos(pos))) {
            UUID h = c.holderAt().apply(pos);
            if (h != null) return Optional.of(new Hit(c, h));
        }
        return Optional.empty();
    }

    /** Every claim touching {@code chunk}, kept for {@link #KEEP_TICKS}. */
    public static List<Claim> inChunk(ServerLevel level, ChunkPos chunk) {
        Cache cache;
        synchronized (CACHES) {
            cache = CACHES.computeIfAbsent(level, l -> new Cache());
        }
        long now = level.getGameTime();
        if (now - cache.since > KEEP_TICKS || now < cache.since) {
            cache.chunks.clear();
            cache.since = now;
        }
        List<Claim> got = cache.chunks.get(chunk.toLong());
        if (got == null) {
            got = new ArrayList<>();
            for (Provider p : PROVIDERS) p.claimsIn(level, chunk, got);
            if (got.isEmpty()) got = List.of();
            cache.chunks.put(chunk.toLong(), got);
        }
        return got;
    }

    /** Exile Core's own: found homes (docs/houses.md), held by their owner's character. */
    private static void homes(ServerLevel level, ChunkPos chunk, List<Claim> out) {
        HouseData data = HouseData.get(level.getServer());
        String dim = level.dimension().location().toString();
        BlockPos mid = new BlockPos(chunk.getMiddleBlockX(), level.getSeaLevel(), chunk.getMiddleBlockZ());
        if (!data.homeNear(dim, mid, 12)) return;
        out.add(new Claim(Kind.HOME, null, p -> data.ownerAt(dim, p).orElse(null)));
    }

    private static final class Cache {
        long since = Long.MIN_VALUE / 2;
        final Long2ObjectOpenHashMap<List<Claim>> chunks = new Long2ObjectOpenHashMap<>();
    }
}
