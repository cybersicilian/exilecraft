import com.cybersicilian.exile_core.client.perf.DeferredStateCodec;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.Direction;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.StateHolder;
import net.minecraft.world.level.block.state.properties.*;

public final class CheckCodecs {
    private static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    private static final BooleanProperty WET = BooleanProperty.create("waterlogged");
    private static final BooleanProperty TOP = BooleanProperty.create("top");
    private static final class Custom extends BooleanProperty {
        int calls;
        Custom() { super("custom"); }
        @Override public Codec<Property.Value<Boolean>> valueCodec() {
            calls++;
            return super.valueCodec();
        }
    }
    private static final class State extends StateHolder<String, State> {
        State(String owner, Reference2ObjectArrayMap<Property<?>, Comparable<?>> values, MapCodec<State> codec) {
            super(owner, values, codec);
        }
        MapCodec<State> map() { return propertiesCodec; }
    }
    private static StateDefinition<String, State> make(boolean last, Property<?>... fields) {
        var builder = new StateDefinition.Builder<String, State>("fixture");
        if (fields.length != 0) builder.add(fields);
        var fallback = new State[1];
        var result = builder.create(owner -> fallback[0], State::new);
        fallback[0] = last ? result.getPossibleStates().getLast() : result.any();
        return result;
    }

    private static void check(boolean trial, boolean last, StringBuilder fixture, Property<?>... fields) throws IOException {
        var definition = make(last, fields);
        var states = definition.getPossibleStates();
        var map = definition.any().map();
        assert (map instanceof DeferredStateCodec) == (trial && fields.length > 0);
        for (var state : states) assert state.map() == map;
        for (var ops : List.of(JsonOps.INSTANCE, JsonOps.COMPRESSED)) {
            var codec = map.codec();
            fixture.append(map.keys(ops).toList()).append('\n');
            for (var state : states) {
                var encoded = codec.encodeStart(ops, state).getOrThrow();
                assert codec.parse(ops, encoded).getOrThrow() == state;
                fixture.append(encoded).append('\n');
            }
        }
        var codec = map.codec();
        for (var state : states) {
            var encoded = codec.encodeStart(NbtOps.INSTANCE, state).getOrThrow();
            assert codec.parse(NbtOps.INSTANCE, encoded).getOrThrow() == state;
            var bytes = new ByteArrayOutputStream();
            NbtIo.writeAnyTag(encoded, new DataOutputStream(bytes));
            fixture.append(HexFormat.of().formatHex(bytes.toByteArray())).append('\n');
        }
        for (String input : List.of("{}", "{\"active\":\"true\"}", "{\"active\":\"bad\"}",
                "{\"age\":-99,\"unknown\":1}", "{\"waterlogged\":null}")) {
            var result = codec.parse(JsonOps.INSTANCE, JsonParser.parseString(input)).getOrThrow();
            int index = states.indexOf(result);
            assert index >= 0 && states.get(index) == result;
            if (input.equals("{}")) assert index == (last ? states.size() - 1 : 0);
            fixture.append(index).append('\n');
        }
    }

    private static void mappings() {
        var pair = Codec.mapPair(Codec.INT.fieldOf("left"), Codec.INT.fieldOf("right"));
        var identity = java.util.function.Function.<com.mojang.datafixers.util.Pair<Integer, Integer>>identity();
        var stock = pair.xmap(identity, identity);
        var trial = DeferredStateCodec.mapped(pair, identity, identity);
        assert stock.getClass() != trial.getClass();
        assert trial.toString().equals(stock.toString());
        assert trial.keys(JsonOps.INSTANCE).toList().equals(stock.keys(JsonOps.INSTANCE).toList());
        for (String raw : List.of("{}", "{\"left\":5}", "{\"left\":1,\"right\":true}",
                "{\"left\":5,\"right\":\"bad\"}", "{\"left\":5,\"right\":6}")) {
            var input = JsonParser.parseString(raw);
            var expected = stock.codec().parse(JsonOps.INSTANCE, input);
            var actual = trial.codec().parse(JsonOps.INSTANCE, input);
            assert expected.result().equals(actual.result());
            assert expected.resultOrPartial().equals(actual.resultOrPartial());
            assert expected.error().map(e -> e.message()).equals(actual.error().map(e -> e.message()));
            assert expected.lifecycle() == actual.lifecycle();
        }
        var clock = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        var maps = new MapCodec<?>[8192];
        long[] bytes = new long[2];
        for (int run = 0; run < 4; run++) {
            int which = run % 2;
            long start = clock.getCurrentThreadAllocatedBytes();
            for (int i = 0; i < maps.length; i++) {
                maps[i] = which == 0 ? pair.xmap(identity, identity)
                        : DeferredStateCodec.mapped(pair, identity, identity);
            }
            bytes[which] = clock.getCurrentThreadAllocatedBytes() - start;
            java.lang.ref.Reference.reachabilityFence(maps);
        }
        assert bytes[1] > 0 && bytes[1] < bytes[0];
        System.out.printf("Mapping construction, bytes each: %d -> %d%n", bytes[0]/maps.length, bytes[1]/maps.length);
        var single = Codec.INT.fieldOf("test");
        var id = java.util.function.Function.<Integer>identity();
        assert DeferredStateCodec.mapped(single, id, id).getClass() == single.xmap(id, id).getClass();
    }

    private static void simultaneous() throws Exception {
        var source = make(true, TOP, ACTIVE).any().map();
        var field = DeferredStateCodec.field(TOP, TOP.valueCodec(), TOP.getName());
        assert field == DeferredStateCodec.field(TOP, TOP.valueCodec(), TOP.getName());
        var other = BooleanProperty.create(TOP.getName());
        assert TOP.equals(other) && field != DeferredStateCodec.field(other, other.valueCodec(), other.getName());
        assert field != DeferredStateCodec.field(TOP, other.valueCodec(), TOP.getName());
        assert field != DeferredStateCodec.field(TOP, TOP.valueCodec(), "different");
        for (int i = 0; i < 2048; i++) {
            var prop = BooleanProperty.create("active" + i);
            assert DeferredStateCodec.field(prop, prop.valueCodec(), prop.getName())
                    .keys(JsonOps.INSTANCE).allMatch(key -> key.getAsString().equals(prop.getName()));
        }
        var calls = new AtomicInteger();
        var shared = new DeferredStateCodec<>(() -> {
            calls.incrementAndGet();
            return source;
        });
        assert calls.get() == 0;
        var start = new CyclicBarrier(4);
        try (var pool = Executors.newFixedThreadPool(4)) {
            var jobs = new java.util.ArrayList<java.util.concurrent.Future<?>>();
            for (int i = 0; i < 4; i++) jobs.add(pool.submit(() -> {
                start.await();
                assert shared.keys(JsonOps.INSTANCE).toList().equals(source.keys(JsonOps.INSTANCE).toList());
                return null;
            }));
            for (var job : jobs) job.get();
        }
        assert calls.get() == 1;
        var attempts = new AtomicInteger();
        var retry = new DeferredStateCodec<>(() -> {
            if (attempts.incrementAndGet() == 1) throw new IllegalStateException("expected");
            return source;
        });
        try {
            retry.keys(JsonOps.INSTANCE);
            throw new AssertionError("lost exception");
        } catch (IllegalStateException expected) {
            assert expected.getMessage().equals("expected");
        }
        assert retry.keys(JsonOps.INSTANCE).toList().equals(source.keys(JsonOps.INSTANCE).toList());
        assert attempts.get() == 2;
    }

    private static volatile Object roots;

    private static long heap() {
        System.gc();
        return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
    }

    private static StateDefinition<String, State> sample(boolean distinct) {
        if (!distinct) return make(false, TOP, ACTIVE, WET);
        return make(false, BooleanProperty.create("top"), BooleanProperty.create("active"),
                BooleanProperty.create("waterlogged"));
    }

    private static void measure(String mode, boolean distinct) throws Exception {
        var clock = ManagementFactory.getThreadMXBean();
        for (int i = 0; i < 300; i++) {
            var state = sample(distinct).any();
            state.map().codec().encodeStart(JsonOps.INSTANCE, state).getOrThrow();
        }
        var last = sample(false).getPossibleStates().getLast();
        var input = last.map().codec().encodeStart(JsonOps.INSTANCE, last).getOrThrow();
        var result = new StateDefinition<?, ?>[3072];
        var times = new long[result.length];
        roots = result;
        heap();
        long base = heap(), start = clock.getCurrentThreadCpuTime();
        for (int i = 0; i < result.length; i++) result[i] = sample(distinct);
        long build = clock.getCurrentThreadCpuTime() - start;
        long initial = heap() - base;
        assert initial > 0;
        long quarter = 0;
        for (int i = 0; i < result.length; i++) {
            var state = (State) result[i].any();
            start = clock.getCurrentThreadCpuTime();
            var encoded = state.map().codec().encodeStart(JsonOps.INSTANCE, state).getOrThrow();
            times[i] = clock.getCurrentThreadCpuTime() - start;
            assert encoded.getAsJsonObject().size() == 3;
            if (i + 1 == result.length / 4) quarter = heap() - base;
        }
        long end = heap() - base;
        start = clock.getCurrentThreadCpuTime();
        int fields = 0;
        for (var def : result) {
            var state = (State) def.any();
            fields += state.map().codec().encodeStart(JsonOps.INSTANCE, state).getOrThrow().getAsJsonObject().size();
        }
        long repeat = clock.getCurrentThreadCpuTime() - start;
        assert fields == result.length * 3;
        // Repeated readers must still select each definition's own state object.
        var encode = new long[9];
        var decode = new long[9];
        for (int run = -4; run < encode.length; run++) {
            start = clock.getCurrentThreadCpuTime();
            for (var def : result) {
                var state = (State) def.any();
                var roundtrip = state.map().codec().parse(JsonOps.INSTANCE, input).getOrThrow();
                assert roundtrip == def.getPossibleStates().getLast();
            }
            if (run >= 0) decode[run] = clock.getCurrentThreadCpuTime() - start;
            start = clock.getCurrentThreadCpuTime();
            fields = 0;
            for (var def : result) {
                var state = (State) def.any();
                fields += state.map().codec().encodeStart(JsonOps.INSTANCE, state).getOrThrow().getAsJsonObject().size();
            }
            assert fields == result.length * 3;
            if (run >= 0) encode[run] = clock.getCurrentThreadCpuTime() - start;
        }
        long used = heap() - base;
        java.util.Arrays.sort(encode);
        java.util.Arrays.sort(decode);
        System.out.printf(Locale.ROOT, "%s distinct=%s afterBoth=%d encodeMs=%.2f decodeMs=%.2f%n",
                mode, distinct, used, encode[4]/1e6, decode[4]/1e6);
        java.util.Arrays.sort(times);
        System.out.printf(Locale.ROOT,
                "%s distinct=%s definitions=%d initial=%d quarter=%d all=%d buildMs=%.2f"
                + " firstP95us=%.2f firstMaxus=%.2f repeatMs=%.2f%n",
                mode, distinct, result.length, initial, quarter, end, build/1e6,
                times[(int) Math.ceil(0.95 * times.length)-1]/1e3, times[times.length-1]/1e3, repeat/1e6);
        roots = null;
    }

    public static void main(String[] args) throws Exception {
        boolean published = args[0].equals("published");
        assert DeferredStateCodec.class.getProtectionDomain().getCodeSource().getLocation().getPath().endsWith("/exile_core.jar") == published;
        boolean trial = args[0].equals("test") || published;
        var custom = new Custom();
        assert !(make(false, WET, custom, ACTIVE).any().map() instanceof DeferredStateCodec);
        assert custom.calls == 1;
        var fixture = new StringBuilder();
        for (boolean last : List.of(false, true)) {
            check(trial, last, fixture);
            check(trial, last, fixture, ACTIVE);
            check(trial, last, fixture, WET, TOP, ACTIVE, BooleanProperty.create("hidden"),
                    BooleanProperty.create("disabled"), BooleanProperty.create("powered"));
            check(trial, last, fixture, WET, IntegerProperty.create("age", 0, 3), ACTIVE);
            check(trial, last, fixture, DirectionProperty.create("facing"),
                    EnumProperty.create("axis", Direction.Axis.class), ACTIVE);
        }
        Files.writeString(Path.of(args[0] + ".txt"), fixture.toString());
        if (trial) simultaneous();
        if (trial && !published) mappings();
        if (!args[0].equals("negative")) measure(args[0], Boolean.parseBoolean(args[1]));
    }
}
