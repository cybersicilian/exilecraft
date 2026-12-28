import com.google.gson.JsonParser;
import com.sun.management.ThreadMXBean;
import java.io.*;
import java.lang.invoke.*;
import java.lang.management.ManagementFactory;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;
import net.minecraft.resources.ResourceLocation;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

/** Replay Sable's real property writes and reads with offline registry and selector stand-ins. */
public final class CheckPhysicsRows extends ClassLoader {
    private static final String STATE = "net.minecraft.world.level.block.state.BlockState";
    private static final String TYPES = "dev/ryanhcode/sable/physics/config/block_properties/";
    private static final String TABLE = TYPES + "PhysicsBlockPropertyTypes";
    public record Slot(int id, Object defaultValue) {}
    public record Condition() {
        public boolean matches(Boolean doubled, Object state) { return doubled; }
    }
    public record Definition(Map<ResourceLocation, Object> properties,
            Optional<Map<Condition, Map<ResourceLocation, Object>>> overrides) {}

    public static final class Registry {
        static final Map<ResourceLocation, Slot> TYPES = new LinkedHashMap<>();
        static {
            for (var name : List.of("mass", "inertia", "volume", "restitution", "friction",
                    "fragile", "floating_material", "floating_scale"))
                TYPES.put(ResourceLocation.fromNamespaceAndPath("sable", name), new Slot(TYPES.size(), new Object()));
        }
        public static int count() { return TYPES.size(); }
        public static Slot getPropertyType(ResourceLocation key) { return Objects.requireNonNull(TYPES.get(key)); }
    }

    private final MethodHandle make, load, read, row;
    private CheckPhysicsRows(boolean share) throws Exception {
        var transformer = OfflineMixin.start("base.json", share ? "share.json" : "stock.json");
        byte[] input;
        try (var stream = getSystemResourceAsStream(STATE.replace('.', '/') + ".class")) {
            input = stream.readAllBytes();
        }
        var state = new ClassNode();
        // Replace the game bootstrap dependencies only after both mixins have been applied.
        var mapper = new SimpleRemapper(Map.of(
                TABLE, Type.getInternalName(Registry.class),
                TABLE + "$PhysicsBlockPropertyType", Type.getInternalName(Slot.class),
                TYPES + "PhysicsBlockPropertiesDefinition", Type.getInternalName(Definition.class),
                TYPES + "BlockStateConditionSet", Type.getInternalName(Condition.class),
                "net/minecraft/world/level/block/state/StateDefinition", "java/lang/Boolean"));
        new ClassReader(transformer.transformClassBytes(STATE, STATE, input))
                .accept(new ClassRemapper(state, mapper), 0);
        state.superName = "java/lang/Object";
        state.signature = null;
        state.interfaces.clear();
        state.methods.removeIf(m -> m.name.startsWith("<") || m.name.equals("asState"));
        state.fields.removeIf(f -> (f.access & ACC_STATIC) != 0);
        for (var method : state.methods) for (var insn : method.instructions)
            if (insn instanceof MethodInsnNode call && call.owner.equals(Type.getInternalName(Condition.class)))
                call.desc = "(Ljava/lang/Boolean;Ljava/lang/Object;)Z";
        var ctor = state.visitMethod(ACC_PUBLIC, "<init>", "()V", null, null);
        ctor.visitVarInsn(ALOAD, 0);
        ctor.visitMethodInsn(INVOKESPECIAL, state.superName, "<init>", "()V", false);
        ctor.visitInsn(RETURN);
        ctor.visitMaxs(1, 1);
        var writer = new ClassWriter(0);
        state.accept(writer);
        byte[] bytes = writer.toByteArray();
        var type = defineClass(STATE, bytes, 0, bytes.length);
        var lookup = MethodHandles.privateLookupIn(type, MethodHandles.lookup());
        make = lookup.findConstructor(type, MethodType.methodType(void.class)).asType(MethodType.methodType(Object.class));
        load = lookup.findVirtual(type, "sable$loadProperties", MethodType.methodType(void.class,
                Boolean.class, Definition.class));
        read = lookup.findVirtual(type, "sable$getProperty", MethodType.methodType(Object.class, Slot.class));
        row = lookup.findGetter(type, "sable$properties", Object[].class);
    }

    private static Definition rule(String name) throws IOException {
        var path = "data/sable/physics_block_properties/" + name + ".json";
        try (var in = new InputStreamReader(getSystemResourceAsStream(path), java.nio.charset.StandardCharsets.UTF_8)) {
            var json = JsonParser.parseReader(in).getAsJsonObject();
            var key = json.getAsJsonObject("properties").keySet().iterator().next();
            var id = ResourceLocation.parse(key);
            Object base = json.getAsJsonObject("properties").get(key).getAsDouble();
            Object doubled = json.getAsJsonObject("overrides").getAsJsonObject("type=double").get(key).getAsDouble();
            return new Definition(Map.of(id, base), Optional.of(Map.of(new Condition(), Map.of(id, doubled))));
        }
    }

    private void parity(boolean shared) throws Throwable {
        var a = make.invokeExact();
        var b = make.invokeExact();
        var mass = ResourceLocation.parse("sable:mass");
        var slot = Registry.getPropertyType(mass);
        assert read.invoke(a, slot) == slot.defaultValue();
        var rule = rule("light");
        load.invoke(a, false, rule);
        load.invoke(b, false, rule);
        assert (row.invoke(a) == row.invoke(b)) == shared;
        load.invoke(a, true, rule);
        assert read.invoke(a, slot) == rule.overrides().get().values().iterator().next().get(mass);
        assert read.invoke(b, slot) == rule.properties().get(mass);
        for (int i = 0; i < 3; i++) {
            Object x = new String("same"), y = new String("same");
            load.invoke(a, false, new Definition(Map.of(mass, x), Optional.empty()));
            load.invoke(b, false, new Definition(Map.of(mass, y), Optional.empty()));
            assert read.invoke(a, slot) == x && read.invoke(b, slot) == y;
            load.invoke(a, false, rule);
            load.invoke(b, false, rule);
            assert (row.invoke(a) == row.invoke(b)) == shared;
        }
        var unknown = ResourceLocation.parse("test:unknown");
        try {
            load.invoke(a, false, new Definition(Map.of(unknown, 7), Optional.empty()));
            throw new AssertionError("Missing rule error");
        } catch (NullPointerException expected) {
            assert read.invoke(b, slot) == rule.properties().get(mass);
        }
        for (var key : Registry.TYPES.values()) if (key != slot)
            assert read.invoke(a, key) == key.defaultValue();
        // Evict the shared row, then apply a second definition to just one state.
        load.invoke(a, false, rule);
        for (int i = 0; i < 40; i++)
            load.invoke(make.invokeExact(), false, new Definition(Map.of(mass, new Object()), Optional.empty()));
        load.invoke(a, true, rule("half_volume"));
        var volume = Registry.getPropertyType(ResourceLocation.parse("sable:volume"));
        assert read.invoke(a, slot) == rule.properties().get(mass);
        assert read.invoke(b, volume) == volume.defaultValue();
        Object x = new Object(), y = new Object();
        var both = Map.of(mass, x, ResourceLocation.parse("sable:volume"), y);
        load.invoke(b, false, new Definition(both, Optional.empty()));
        assert read.invoke(b, slot) == x && read.invoke(b, volume) == y;
        assert read.invoke(a, slot) == rule.properties().get(mass);
    }

    private static long heap() {
        System.gc();
        return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
    }

    private void replay(boolean shared, Path mods) throws Throwable {
        var groups = List.of("stairs", "slabs", "fences", "fence_gates", "doors", "trapdoors");
        int[] sizes = {80, 6, 32, 32, 64, 64};
        int[] counts = new int[sizes.length];
        var members = new HashSet<String>();
        try (var files = Files.list(mods)) {
            for (var file : files.filter(p -> p.toString().endsWith(".jar")).sorted().toList()) try (var jar = new ZipFile(file.toFile())) {
                for (int i = 0; i < counts.length; i++) {
                    var tag = jar.getEntry("data/minecraft/tags/block/" + groups.get(i) + ".json");
                    if (tag == null) continue;
                    try (var in = new InputStreamReader(jar.getInputStream(tag), java.nio.charset.StandardCharsets.UTF_8)) {
                        for (var value : JsonParser.parseReader(in).getAsJsonObject().getAsJsonArray("values")) {
                            if (!value.isJsonPrimitive()) continue;
                            String id = value.getAsString();
                            if (!id.startsWith("#") && id.contains(":") && members.add(id)) counts[i] += sizes[i];
                        }
                    }
                }
            }
        }
        // Model the vanilla state counts of explicitly named tag members. No generated tags or live registry.
        var light = rule("light");
        var veryLight = rule("super_light");
        var half = rule("half_volume");
        var quarter = rule("quarter_volume");
        var states = new Object[Arrays.stream(counts).sum()];
        for (int i = 0; i < states.length; i++) states[i] = make.invokeExact();
        var meter = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
        long before = heap();
        long start = meter.getCurrentThreadAllocatedBytes();
        int next = 0;
        for (int group = 0; group < counts.length; group++) {
            for (int n = 0; n < counts[group]; n++) {
                boolean doubled = group == 1 && n % 3 == 2;
                Object state = states[next++];
                load.invoke(state, doubled, group < 2 ? light : veryLight);
                load.invoke(state, doubled, group < 2 ? half : quarter);
            }
        }
        long allocated = meter.getCurrentThreadAllocatedBytes() - start;
        long delta = heap() - before;
        var distinct = Collections.newSetFromMap(new IdentityHashMap<>());
        var mass = Registry.getPropertyType(ResourceLocation.parse("sable:mass"));
        var volume = Registry.getPropertyType(ResourceLocation.parse("sable:volume"));
        int full = counts[0] + counts[1];
        for (int n = 0; n < states.length; n++) {
            Object state = states[n];
            distinct.add(row.invoke(state));
            boolean doubled = n >= counts[0] && n < full && (n - counts[0]) % 3 == 2;
            double expected = n >= full ? 0.25 : doubled ? 1 : 0.5;
            assert ((Number) read.invoke(state, mass)).doubleValue() == expected;
            assert ((Number) read.invoke(state, volume)).doubleValue() == expected;
        }
        assert states.length > 0 && (shared ? distinct.size() == 3 : distinct.size() == states.length);
        System.out.printf(Locale.ROOT, "%s %,d blocks, %,d states, %,d rows, %+,d bytes net heap, %.2f MiB allocated%n",
                shared ? "shared" : "stock", members.size(), states.length, distinct.size(),
                delta, allocated / 1048576.0);
    }

    public static void main(String[] args) throws Throwable {
        if (!CheckPhysicsRows.class.desiredAssertionStatus()) throw new IllegalStateException("Pass -ea");
        boolean shared = args[0].equals("shared");
        var check = new CheckPhysicsRows(shared);
        check.parity(shared);
        check.replay(shared, Path.of(args[1]));
    }
}
