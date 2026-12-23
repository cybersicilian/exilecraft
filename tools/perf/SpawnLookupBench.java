package com.cybersicilian.exile_core.mixin.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.VarHandle;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LocalMobCapCalculator;

/**
 * Offline check for #3573. Compile this and LocalMobCapMixin.java with javac -proc:none -d OUT
 * on Core's Java 21 compile classpath. Run com.cybersicilian.exile_core.mixin.world.SpawnLookupBench
 * with OUT first. Uses the actual wrapper and Fastutil with a synthetic player lookup. No mixin
 * weaving, entity ticking or TPS measurement. Timing is informational, correctness is asserted.
 */
public final class SpawnLookupBench extends LocalMobCapMixin {
    private static final MethodHandle WRAPPER;
    private static final VarHandle MAP;
    private static final List<ServerPlayer> ONE = Collections.singletonList(null);
    private static volatile long checksum;

    static {
        try {
            var target = LocalMobCapCalculator.class;
            check(target.getDeclaredMethod("getPlayersNear", ChunkPos.class).getReturnType() == List.class);
            var mixin = LocalMobCapMixin.class;
            var lookup = MethodHandles.privateLookupIn(mixin, MethodHandles.lookup());
            MAP = lookup.findVarHandle(mixin, "playersNearChunk", target.getDeclaredField("playersNearChunk").getType());
            WRAPPER = lookup.findVirtual(mixin, "exile$playersNear",
                    MethodType.methodType(List.class, ChunkPos.class, Operation.class));
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private final Long2ObjectMap<List<ServerPlayer>> map = new Long2ObjectOpenHashMap<>();

    private SpawnLookupBench() { MAP.set(this, map); }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Spawn lookup contract changed");
    }

    private List<ServerPlayer> vanilla(ChunkPos pos) {
        return map.computeIfAbsent(pos.toLong(), k -> ((pos.x + pos.z) & 3) == 0 ? List.of() : ONE);
    }

    private List<ServerPlayer> cached(ChunkPos pos, Operation<List<ServerPlayer>> original) throws Throwable {
        return (List<ServerPlayer>) WRAPPER.invokeExact((LocalMobCapMixin) this, pos, original);
    }

    private static int verify(ChunkPos[] trace) throws Throwable {
        var bench = new SpawnLookupBench();
        var calls = new ArrayList<Long>();
        Operation<List<ServerPlayer>> original = args -> {
            long key = ((ChunkPos) args[0]).toLong();
            calls.add(key);
            return bench.map.computeIfAbsent(key, ignored -> new ArrayList<>());
        };
        int expected = 0;
        ChunkPos last = null;
        for (ChunkPos p : trace) {
            if (!p.equals(last)) expected++;
            var result = bench.cached(new ChunkPos(p.toLong()), original);
            check(result != null && result == bench.map.get(p.toLong()) && calls.size() == expected);
            last = p;
        }
        return expected;
    }

    private static ChunkPos[] trace(int radius, int categories) {
        var random = new Random(3573);
        var chunks = new ArrayList<ChunkPos>();
        for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++)
            if (x*x + z*z <= radius*radius) chunks.add(new ChunkPos(x, z));
        var out = new ArrayList<ChunkPos>();
        // Count existing mobs, then visit chunks in shuffled order for spawning.
        for (int i = 0; i < Math.min(160, chunks.size()); i++) out.add(chunks.get(random.nextInt(chunks.size())));
        Collections.shuffle(chunks, random);
        for (var c : chunks) for (int i = 0; i < categories; i++) out.add(c);
        return out.toArray(ChunkPos[]::new);
    }

    private static long time(ChunkPos[] trace, boolean fast, int loops) throws Throwable {
        var cpu = ManagementFactory.getThreadMXBean();
        check(cpu.isCurrentThreadCpuTimeSupported() && cpu.isThreadCpuTimeEnabled());
        long start = cpu.getCurrentThreadCpuTime(), sum = 0;
        for (int i = 0; i < loops; i++) {
            var b = new SpawnLookupBench();
            if (fast) {
                for (var p : trace) sum += b.cached(p, args -> b.vanilla((ChunkPos) args[0])).size();
            } else {
                for (var p : trace) sum += b.vanilla(p).size();
            }
        }
        checksum = sum;
        return cpu.getCurrentThreadCpuTime() - start;
    }

    public static void main(String[] args) throws Throwable {
        for (int radius : new int[]{2, 3, 5, 6, 8}) for (int categories : new int[]{1, 5}) {
            var input = trace(radius, categories);
            int probes = verify(input);
            for (int i = 0; i < 10; i++) time(input, i % 2 == 0, 800);
            long[] before = new long[17], after = new long[17];
            int loops = 9600 / radius;
            for (int i = 0; i < before.length; i++) {
                boolean fastFirst = i % 2 == 0;
                (fastFirst ? after : before)[i] = time(input, fastFirst, loops);
                long first = checksum;
                (fastFirst ? before : after)[i] = time(input, !fastFirst, loops);
                check(first == checksum);
            }
            Arrays.sort(before);
            Arrays.sort(after);
            System.out.printf("radius %d categories %d probes %d -> %d median CPU ns/scan %.1f -> %.1f (%+.1f%%)%n",
                    radius, categories, input.length, probes, (double) before[8] / loops, (double) after[8] / loops,
                    (double) after[8] / before[8] * 100 - 100);
        }
    }
}
