package com.cybersicilian.exile_core.compat;

import java.util.HashMap;
import java.util.Set;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

/** FerriteCore 7.0.3 after its StateHolder field-type rewrite. See docs/state-memory.md. */
public final class StateViews {
    private StateViews() {}
    private static final String DIRECT = "exile$stateView$direct";
    private static final String READY = "com/cybersicilian/exile_core/client/perf/DeferredPropertyViews";
    private static final String SETUP = "malte0811/ferritecore/impl/StateHolderImpl";
    private static final String STATE = "net/minecraft/world/level/block/state/StateHolder";
    private static final String FC = "malte0811/ferritecore/";
    private static final String DUCK = FC + "ducks/FastMapStateHolder";
    private static final String FAST = FC + "fastmap/FastMap";
    private static final String VIEW = FC + "impl/FastMapEntryMap";
    private static final String MAP = "it/unimi/dsi/fastutil/objects/Reference2ObjectMap";
    private static final String TYPE = "L" + MAP + ";";
    private static final String KEYS = "()Lit/unimi/dsi/fastutil/objects/ReferenceSet;";
    private static final String GET = "(Ljava/lang/Object;)Ljava/lang/Object;";
    private static final String HAS = "(Ljava/lang/Object;)Z";
    private static final String PREFIX = "exile$stateView$";
    private static final Set<String> LOOKUPS = Set.of("getValue","getOptionalValue","setValue","trySetValue");
    private static final Set<String> VIEWS = Set.of("getValues","getVanillaPropertyMap","makeNeighbourValues");

    private static final String SHAPER = "net/minecraft/client/renderer/block/BlockModelShaper";
    private static final String BLOCK_STATE = "net/minecraft/world/level/block/state/BlockState";

    // Refuse the shortcut if an earlier transformer has customized the formatter.
    private static boolean standardNames(ClassNode node) {
        String property = "net/minecraft/world/level/block/state/properties/Property";
        String value = "(L" + property + ";Ljava/lang/Comparable;)Ljava/lang/String;";
        boolean formatter = false, naming = false;
        for (var method : node.methods) {
            if (!method.name.equals("getValue") && !method.name.equals("statePropertiesToString")) continue;
            if ((method.access & ACC_STATIC) == 0) return false;
            var ops = new java.util.ArrayList<AbstractInsnNode>();
            for (var op : method.instructions) if (op.getOpcode() >= 0) ops.add(op);
            if (method.name.equals("getValue")) {
                naming = method.desc.equals(value) && ops.size() == 4 && load(ops.get(0), 0)
                        && load(ops.get(1), 1) && ops.get(2) instanceof MethodInsnNode call
                        && call.owner.equals(property) && call.name.equals("getName")
                        && call.desc.equals("(Ljava/lang/Comparable;)Ljava/lang/String;");
            } else {
                formatter = method.desc.equals("(Ljava/util/Map;)Ljava/lang/String;") && ops.size() == 47
                        && ops.get(5) instanceof MethodInsnNode entries && entries.name.equals("entrySet")
                        && ops.get(19) instanceof IntInsnNode comma && comma.operand == ','
                        && ops.get(28) instanceof MethodInsnNode key && key.owner.equals(property)
                        && key.name.equals("getName") && key.desc.equals("()Ljava/lang/String;")
                        && ops.get(32) instanceof IntInsnNode equals && equals.operand == '='
                        && ops.get(40) instanceof MethodInsnNode prop && prop.owner.equals(SHAPER)
                        && prop.name.equals("getValue") && prop.desc.equals(value);
            }
        }
        return formatter && naming;
    }

    // Only replace the adjacent full-map read and vanilla formatting call. Leave the
    // original ID and ModelResourceLocation construction (including variant pooling) intact.
    private static boolean shaper(ClassNode node) {
        String desc = "(Lnet/minecraft/resources/ResourceLocation;L" + BLOCK_STATE
                + ";)Lnet/minecraft/client/resources/model/ModelResourceLocation;";
        for (var m : node.methods) {
            if (!m.name.equals("stateToModelLocation") || !m.desc.equals(desc) || (m.access & ACC_STATIC) == 0)
                continue;
            var ops = new java.util.ArrayList<AbstractInsnNode>();
            for (var op : m.instructions) if (op.getOpcode() >= 0) ops.add(op);
            if (ops.size() != 8 || !load(ops.get(3), 1)
                    || !(ops.get(4) instanceof MethodInsnNode map) || map.getOpcode() != INVOKEVIRTUAL
                    || !map.owner.equals(BLOCK_STATE) || !map.name.equals("getValues")
                    || !map.desc.equals("()Ljava/util/Map;")
                    || !(ops.get(5) instanceof MethodInsnNode format) || format.getOpcode() != INVOKESTATIC
                    || !format.owner.equals(SHAPER) || !format.name.equals("statePropertiesToString")
                    || !format.desc.equals("(Ljava/util/Map;)Ljava/lang/String;")
                    || map.getNext() != format) return false;
            m.instructions.remove(map);
            m.instructions.set(format, new MethodInsnNode(INVOKESTATIC,
                    "com/cybersicilian/exile_core/client/perf/StateVariant", "name",
                    "(L" + BLOCK_STATE + ";)Ljava/lang/String;", false));
            return true;
        }
        return false;
    }

    public static boolean apply(ClassNode node) {
        if (SHAPER.equals(node.name)) return standardNames(node) && shaper(node);
        if (node.fields.stream().anyMatch(f -> f.name.equals(DIRECT))) return false;
        if (!STATE.equals(node.name) || !node.interfaces.contains(DUCK) || node.interfaces.contains(READY)) return false;
        var field = node.fields.stream().filter(f -> f.name.equals("values")).findFirst().orElse(null);
        if (field == null || field.access != ACC_PRIVATE || !field.desc.equals(TYPE)) return false;
        var reads = new HashMap<String, FieldInsnNode>();
        var writes = new java.util.HashSet<String>();
        MethodNode populate = null;
        for (var m : node.methods) {
            if (m.name.startsWith(PREFIX)) return false;
            if (m.name.equals("populateNeighbours")) {
                if (populate != null || !m.desc.equals("(Ljava/util/Map;)V") || !plainPopulation(m)) return false;
                populate = m;
            }
            for (var op : m.instructions) {
                if (!(op instanceof FieldInsnNode f) || !f.name.equals("values") || !f.owner.equals(STATE)) continue;
                if (!f.desc.equals(TYPE)) return false;
                if (f.getOpcode() == PUTFIELD) {
                    if (m.name.equals("replacePropertyMap") && !plainSetter(m)) return false;
                    if (!writes.add(m.name)) return false;
                } else if (f.getOpcode() != GETFIELD || reads.put(m.name, f) != null || !validRead(m.name, f)) return false;
            }
        }
        if (populate == null || !writes.equals(Set.of("<init>", "replacePropertyMap"))
                || reads.size() != LOOKUPS.size()+VIEWS.size()+2) return false;

        // Never expose a null view. Ordinary lookups bypass the wrapper while it is absent.
        // The mode is constant across first map access. Only an explicit replacement
        // changes lookup policy. Verify the spare byte in both state layouts.
        field.access |= ACC_VOLATILE;
        node.fields.add(new FieldNode(ACC_PRIVATE | ACC_SYNTHETIC, DIRECT, "Z", null, null));
        for (var m : node.methods) {
            if (m.name.equals("replacePropertyMap") && m.desc.equals("(" + TYPE + ")V")) {
                var mode = new InsnList();
                mode.add(new VarInsnNode(ALOAD, 0));
                mode.add(new VarInsnNode(ALOAD, 1));
                mode.add(new MethodInsnNode(INVOKESTATIC, "java/util/Objects", "isNull", "(Ljava/lang/Object;)Z", false));
                mode.add(new FieldInsnNode(PUTFIELD, STATE, DIRECT, "Z"));
                var exit = m.instructions.getLast();
                while (exit.getOpcode() < 0) exit = exit.getPrevious();
                m.instructions.insertBefore(exit, mode);
            }
            var read = reads.get(m.name);
            if (read == null || !m.instructions.contains(read)) continue;
            if (VIEWS.contains(m.name)) m.instructions.set(read, invoke("map", "()" + TYPE));
            else {
                boolean keys = m.name.equals("getProperties");
                boolean has = m.name.equals("hasProperty");
                var call = keys ? read.getNext() : read.getNext().getNext();
                m.instructions.remove(read);
                m.instructions.set(call, keys ? invoke("keys", KEYS) : has ? invoke("has", HAS) : invoke("get", GET));
            }
        }
        methods(node);
        node.interfaces.add(READY);
        return true;
    }

    // The two targets may be loaded in either order. A missing or incompatible holder
    // never acquires READY, so even a transformed factory still builds the stock view.
    public static boolean factory(ClassNode owner) {
        if (!SETUP.equals(owner.name)) return false;
        MethodNode target = null;
        MethodInsnNode constructor = null;
        for (var m : owner.methods) {
            if (m.name.startsWith(PREFIX)) return false;
            for (var op : m.instructions) {
                if (!(op instanceof MethodInsnNode init) || !init.owner.equals(VIEW)) continue;
                if (constructor != null || !m.name.equals("populateNeighbors") || (m.access & ACC_STATIC) == 0
                        || !m.desc.equals("(Ljava/util/Map;L" + DUCK + ";)V")
                        || init.getOpcode() != INVOKESPECIAL || !init.name.equals("<init>")
                        || !init.desc.equals("(L" + DUCK + ";)V") || !load(init.getPrevious(), 1)
                        || !(init.getNext() instanceof MethodInsnNode set) || set.getOpcode() != INVOKEINTERFACE
                        || !set.owner.equals(DUCK) || !set.name.equals("replacePropertyMap")
                        || !set.desc.equals("(" + TYPE + ")V")) return false;
                var dup = init.getPrevious().getPrevious();
                if (dup == null || dup.getOpcode() != DUP || !(dup.getPrevious() instanceof TypeInsnNode create)
                        || create.getOpcode() != NEW || !create.desc.equals(VIEW) || !load(create.getPrevious(), 1))
                    return false;
                target = m;
                constructor = init;
            }
        }
        if (constructor == null) return false;
        var make = method(owner, "make", "(L" + DUCK + ";)" + TYPE);
        make.access |= ACC_STATIC;
        var eager = new org.objectweb.asm.Label();
        make.visitVarInsn(ALOAD, 0);
        make.visitTypeInsn(INSTANCEOF, READY);
        make.visitJumpInsn(IFEQ, eager);
        make.visitInsn(ACONST_NULL);
        make.visitInsn(ARETURN);
        make.visitLabel(eager);
        make.visitTypeInsn(NEW, VIEW);
        make.visitInsn(DUP);
        make.visitVarInsn(ALOAD, 0);
        make.visitMethodInsn(INVOKESPECIAL, VIEW, "<init>", constructor.desc, false);
        make.visitInsn(ARETURN);
        var dup = constructor.getPrevious().getPrevious();
        target.instructions.remove(dup.getPrevious());
        target.instructions.remove(dup);
        target.instructions.set(constructor, new MethodInsnNode(INVOKESTATIC, SETUP, make.name, make.desc, false));
        return true;
    }

    private static boolean plainSetter(MethodNode m) {
        if (!m.desc.equals("(" + TYPE + ")V")) return false;
        var ops = new java.util.ArrayList<AbstractInsnNode>();
        for (var op : m.instructions) if (op.getOpcode() >= 0) ops.add(op);
        return (ops.size() == 4 || (ops.size() == 5 && ops.get(2) instanceof TypeInsnNode cast
                && cast.getOpcode() == CHECKCAST && cast.desc.equals(MAP)))
                && load(ops.get(0), 0) && load(ops.get(1), 1) && ops.get(ops.size()-2).getOpcode() == PUTFIELD
                && ops.getLast().getOpcode() == RETURN;
    }

    private static boolean plainPopulation(MethodNode m) {
        var ops = new java.util.ArrayList<AbstractInsnNode>();
        for (var op : m.instructions) if (op.getOpcode() >= 0) ops.add(op);
        return ops.size() == 4 && load(ops.get(0), 1) && load(ops.get(1), 0)
                && ops.get(2) instanceof MethodInsnNode c && c.getOpcode() == INVOKESTATIC
                && c.owner.equals(FC + "impl/StateHolderImpl") && c.name.equals("populateNeighbors")
                && c.desc.equals("(Ljava/util/Map;L" + DUCK + ";)V") && ops.get(3).getOpcode() == RETURN;
    }

    private static boolean load(AbstractInsnNode op, int slot) {
        return op instanceof VarInsnNode v && v.getOpcode() == ALOAD && v.var == slot;
    }

    private static boolean validRead(String name, FieldInsnNode read) {
        if (VIEWS.contains(name)) return true;
        var next = read.getNext();
        boolean keys = name.equals("getProperties"), has = name.equals("hasProperty");
        if (!keys) {
            if ((!has && !LOOKUPS.contains(name)) || !load(next, 1)) return false;
            next = next.getNext();
        }
        return next instanceof MethodInsnNode c && c.getOpcode() == INVOKEINTERFACE && c.owner.equals(MAP)
                && c.name.equals(keys ? "keySet" : has ? "containsKey" : "get")
                && c.desc.equals(keys ? KEYS : has ? HAS : GET);
    }

    private static MethodInsnNode invoke(String name, String desc) {
        return new MethodInsnNode(INVOKESPECIAL, STATE, PREFIX + name, desc, false);
    }

    private static MethodNode method(ClassNode owner, String name, String desc) {
        var m = new MethodNode(ACC_PRIVATE | ACC_SYNTHETIC, PREFIX + name, desc, null, null);
        owner.methods.add(m);
        m.maxStack = 5;
        m.maxLocals = desc.startsWith("()") ? 1 : 2;
        return m;
    }

    private static void values(MethodNode m) {
        m.visitVarInsn(ALOAD, 0);
        m.visitFieldInsn(GETFIELD, STATE, "values", TYPE);
    }

    private static void methods(ClassNode n) {
        var direct = method(n, "direct", "()Z");
        direct.access = ACC_PUBLIC | ACC_SYNTHETIC;
        direct.visitVarInsn(ALOAD, 0);
        direct.visitFieldInsn(GETFIELD, STATE, DIRECT, "Z");
        direct.visitInsn(IRETURN);

        var map = method(n, "map", "()" + TYPE);
        var ready = new org.objectweb.asm.Label();
        values(map);
        map.visitInsn(DUP);
        map.visitJumpInsn(IFNONNULL, ready);
        map.visitInsn(POP);
        map.visitVarInsn(ALOAD, 0);
        map.instructions.add(invoke("first", "()" + TYPE));
        map.visitLabel(ready);
        map.visitInsn(ARETURN);

        var first = method(n, "first", "()" + TYPE);
        first.access |= ACC_SYNCHRONIZED;
        var installed = new org.objectweb.asm.Label();
        values(first);
        first.visitJumpInsn(IFNONNULL, installed);
        first.visitVarInsn(ALOAD, 0);
        first.visitTypeInsn(NEW, VIEW);
        first.visitInsn(DUP);
        first.visitVarInsn(ALOAD, 0);
        first.visitMethodInsn(INVOKESPECIAL, VIEW, "<init>", "(L" + DUCK + ";)V", false);
        first.visitFieldInsn(PUTFIELD, STATE, "values", TYPE);
        first.visitLabel(installed);
        values(first);
        first.visitInsn(ARETURN);

        // Keep point reads on the same direct path before and after the first map access.
        lookup(n, "keys", "keySet", KEYS);
        lookup(n, "get", "get", GET);
        lookup(n, "has", "containsKey", HAS);
    }

    private static void lookup(ClassNode n, String helper, String operation, String desc) {
        boolean keys = desc.equals(KEYS), has = desc.equals(HAS);
        var m = method(n, helper, desc);
        var original = new org.objectweb.asm.Label();
        m.visitVarInsn(ALOAD, 0);
        m.visitFieldInsn(GETFIELD, STATE, DIRECT, "Z");
        m.visitJumpInsn(IFEQ, original);
        m.visitVarInsn(ALOAD, 0);
        m.visitMethodInsn(INVOKEINTERFACE, DUCK, "getStateMap", "()L" + FAST + ";", true);
        if (keys) {
            m.visitMethodInsn(INVOKEVIRTUAL, FAST, "getPropertySet", KEYS, false);
        } else {
            m.visitVarInsn(ALOAD, 0);
            m.visitMethodInsn(INVOKEINTERFACE, DUCK, "getStateIndex", "()I", true);
            m.visitVarInsn(ALOAD, 1);
            m.visitMethodInsn(INVOKEVIRTUAL, FAST, "getValue", "(ILjava/lang/Object;)Ljava/lang/Comparable;", false);
            if (has) m.visitMethodInsn(INVOKESTATIC, "java/util/Objects", "nonNull", "(Ljava/lang/Object;)Z", false);
        }
        m.visitInsn(has ? IRETURN : ARETURN);
        m.visitLabel(original);
        values(m);
        if (!keys) m.visitVarInsn(ALOAD, 1);
        m.visitMethodInsn(INVOKEINTERFACE, MAP, operation, desc, true);
        m.visitInsn(has ? IRETURN : ARETURN);
    }
}
