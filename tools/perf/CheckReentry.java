import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;
import org.objectweb.asm.tree.*;

/** Exercise compiled cleanup bodies without starting a game, initializing registries or loading mod classes.
 * Replace game objects with identity tokens. Keep the actual branches, stores, locks and collection calls.
 * This does not dispatch NeoForge events or model the reachability of other mods' references. */
public final class CheckReentry extends ClassLoader {
    public static final class Token {
        public static final Token EMPTY = new Token();
        boolean client = true;
        public Token getLevel() { return this; }
        public Token level() { return this; }
        public Token getServer() { return this; }
        public boolean isClientSide() { return client; }
    }

    private static final String LOGOUT = "client/event/ClientPlayerNetworkEvent$LoggingOut";
    private static final String UNLOAD = "event/level/LevelEvent$Unload";
    private static final String STOP = "event/server/ServerStoppedEvent";
    private final List<Path> compiled;

    public static void main(String[] args) throws Exception {
        new CheckReentry(Path.of(args[0]));
    }

    private CheckReentry(Path dir) throws Exception {
        try (var files = Files.walk(dir)) { compiled = files.toList(); }
        check(LOGOUT, "HudPlate seenFor FIRST_SEEN SHOWN TRENDS lastFrame leftWing");
        check(LOGOUT, "ClientSky level view");
        check(LOGOUT, "HintCards lastLevel CARDS lastFrame focused drawn");
        check(LOGOUT, "SketchCarry on sketch");
        check(LOGOUT, "Ae2Screens$Patterns at WORK wait");
        check(UNLOAD, "AtlasFinder cachedFor cached cachedTick");
        check(UNLOAD, "SpecimenGlassRenderer figuresFor FIGURES");
        check(UNLOAD, "SpecimenCaseRenderer modelsOf MODELS");
        check(UNLOAD, "PosterPainter sittersOf SITTERS");
        check(UNLOAD, "CritterJarRenderer madeIn MADE");
        check(STOP, "TabsOnDemand builtFor");
        check(STOP, "MachineRuns indexed ids TICKING");
        check(STOP, "ProgressTriggers indexed hintsInUse");
        check(STOP, "Patterns handIndexed handByItem TOLD");
        check(STOP, "Grinding known GROUND");
        check(STOP, "OreDressing known BROKEN WASHED");
        check(STOP, "MetalStock known PRESSED ROLLED");
        check(STOP, "BuildCrafts INDEX HELD QUIET");
        check(STOP, "SurveyReadings depositsFor deposits CRATERS ASKED");
        System.out.println("Re-entry cleanup passed for 5 logout, 5 level unload and 9 server stop handlers.");
    }

    private void check(String event, String specification) throws Exception {
        var names = List.of(specification.split(" "));
        String file = names.getFirst() + ".class";
        Path path = compiled.stream().filter(p -> p.getFileName().toString().equals(file)).findFirst().orElseThrow();
        ClassNode source = new ClassNode();
        new ClassReader(Files.readAllBytes(path)).accept(source, ClassReader.SKIP_DEBUG);
        String desc = "(Lnet/neoforged/neoforge/" + event + ";)V";
        var handlers = source.methods.stream().filter(m -> m.desc.equals(desc)).toList();
        if (handlers.size() != 1) throw new AssertionError(file + " event hooks " + handlers.size());
        MethodNode handler = handlers.getFirst();
        ClassNode copy = new ClassNode();
        copy.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, source.name, null, "java/lang/Object", null);
        for (FieldNode f : source.fields) if (names.contains(f.name)) {
            copy.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, f.name, f.desc, null, null);
        }
        if (copy.fields.size() != names.size() - 1) throw new AssertionError(file + " missing field");
        for (MethodNode m : source.methods) {
            if (m != handler && !m.name.equals("syncLevel") && !m.name.equals("clear")) continue;
            m.access = Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC;
            for (var ins : m.instructions) {
                if (ins instanceof MethodInsnNode call && call.owner.equals("net/minecraft/world/level/LevelAccessor")) {
                    call.setOpcode(Opcodes.INVOKEVIRTUAL);
                    call.itf = false;
                }
            }
            copy.methods.add(m);
        }
        ClassWriter writer = new ClassWriter(0);
        copy.accept(new ClassRemapper(writer, new Remapper() {
            @Override public String map(String name) {
                if (name.equals(source.name) || name.startsWith("java/")) return name;
                return Type.getInternalName(Token.class);
            }
        }));
        byte[] bytes = writer.toByteArray();
        Class<?> test = defineClass(null, bytes, 0, bytes.length);
        var clear = test.getMethod(handler.name, Token.class);
        for (int visit = 0; visit < 2; visit++) {
            Token owner = new Token();
            for (var field : test.getFields()) field.set(null, filled(field.getType(), owner));
            if (event.equals(UNLOAD) || file.equals("TabsOnDemand.class")) {
                clear.invoke(null, new Token());
                if (event.equals(UNLOAD)) {
                    owner.client = false;
                    clear.invoke(null, owner);
                    owner.client = true;
                }
                verify(test, owner, false);
            }
            clear.invoke(null, owner);
            verify(test, owner, true);
            clear.invoke(null, owner);
            verify(test, owner, true);
        }
    }

    private static Object filled(Class<?> type, Token owner) {
        if (type == Token.class) return owner;
        if (type == Map.class) return new HashMap<>(Map.of(owner, owner));
        if (type == List.class) return List.of(owner);
        if (type == Set.class) return Set.of(owner);
        if (type == Deque.class) return new ArrayDeque<>(List.of(owner));
        if (type == ThreadLocal.class) {
            var ticking = new ThreadLocal<Token>();
            ticking.set(owner);
            return ticking;
        }
        if (type == int.class || type == long.class) return 42;
        throw new AssertionError(type);
    }

    private static void verify(Class<?> type, Token owner, boolean released) throws Exception {
        for (var f : type.getFields()) {
            Object value = f.get(null);
            boolean ok = switch (value) {
                case Map<?, ?> m -> released ? m.isEmpty() : m.containsKey(owner);
                case Collection<?> c -> released ? c.isEmpty() : c.contains(owner);
                case ThreadLocal<?> t -> t.get() == (released ? null : owner);
                case Number n -> n.intValue() == (released ? f.getName().equals("cachedTick") ? -1 : 0 : 42);
                case null, default -> value == (released ? f.getName().equals("cached") ? Token.EMPTY : null : owner);
            };
            if (!ok) throw new AssertionError(f + " released=" + released);
        }
    }
}
