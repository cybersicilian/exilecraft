package com.cybersicilian.exile_core.compat;

import java.util.ArrayList;
import java.util.List;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

/** 1.21.1 only. Fail closed unless the original reads and consecutive constructor copies survive. */
public final class StateTraitLayout {
    private StateTraitLayout() {}
    private static final String BLOCK = "net/minecraft/world/level/block/state/BlockBehaviour";
    private static final String STATE = BLOCK + "$BlockStateBase";
    private static final String TEST = "L" + BLOCK + "$StatePredicate;";
    private static final String ROW = "com/cybersicilian/exile_core/client/perf/StateTraits";
    private static final String TYPE = "L" + ROW + ";";
    private static final String FIELD = "exile$traits";
    private static final String REACTION = "exile$reaction";
    private record Copy(String name, String desc, String accessor, String reader) {
        Copy(String name, String desc, String accessor) { this(name, desc, accessor, name); }
    }
    private static final List<Copy> EARLY = List.of(
            new Copy("ignitedByLava", "Z", "ignited"),
            new Copy("pushReaction", "Lnet/minecraft/world/level/material/PushReaction;", "reaction", "getPistonPushReaction"));
    private static final List<Copy> LATE = List.of(
            new Copy("destroySpeed", "F", "speed", "getDestroySpeed"),
            new Copy("requiresCorrectToolForDrops", "Z", "needsTool"),
            new Copy("isRedstoneConductor", TEST, "conductor"),
            new Copy("isSuffocating", TEST, "suffocating"),
            new Copy("isViewBlocking", TEST, "blocking"),
            new Copy("hasPostProcess", TEST, "post"),
            new Copy("emissiveRendering", TEST, "emissive"),
            new Copy("offsetFunction", "L" + BLOCK + "$OffsetFunction;", "offset", "getOffset"),
            new Copy("spawnTerrainParticles", "Z", "particles", "shouldSpawnTerrainParticles"),
            new Copy("instrument", "Lnet/minecraft/world/level/block/state/properties/NoteBlockInstrument;", "sound"),
            new Copy("replaceable", "Z", "replaceable", "canBeReplaced"));
    private static final List<Copy> COPIES = java.util.stream.Stream.concat(EARLY.stream(), LATE.stream()).toList();

    public static boolean apply(ClassNode state) { return apply(state, true); }

    /** Keep all post-callback fields, the air copy and their original reads. No per-state snapshot. */
    public static boolean reactions(ClassNode state) { return apply(state, false); }

    private static boolean apply(ClassNode state, boolean full) {
        if (!STATE.equals(state.name)) return false;
        var copies = full ? COPIES : EARLY;
        var names = copies.stream().map(Copy::name).toList();
        var fields = new ArrayList<FieldNode>();
        for (var f : state.fields) {
            if (FIELD.equals(f.name) || REACTION.equals(f.name)) return false;
            if (names.contains(f.name)) {
                if (f.access != (ACC_PRIVATE | ACC_FINAL) || !copies.get(names.indexOf(f.name)).desc.equals(f.desc)
                        || f.invisibleAnnotations != null) return false;
                if (f.visibleAnnotations != null && !(f.name.equals("offsetFunction")
                        && f.visibleAnnotations.size() == 1
                        && f.visibleAnnotations.getFirst().desc.equals("Ljavax/annotation/Nullable;"))) return false;
                fields.add(f);
            }
        }
        if (fields.size() != names.size()) return false;
        var writes = new ArrayList<FieldInsnNode>();
        var reads = new ArrayList<FieldInsnNode>();
        MethodNode init = null;
        for (var method : state.methods) {
            if (method.name.equals("<init>")) {
                if (init != null) return false;
                init = method;
            }
            for (var insn : method.instructions) {
                if (!(insn instanceof FieldInsnNode f) || !STATE.equals(f.owner) || !names.contains(f.name)) continue;
                if (!copies.get(names.indexOf(f.name)).desc.equals(f.desc)) return false;
                if (f.getOpcode() == PUTFIELD && method.name.equals("<init>")) writes.add(f);
                else if (f.getOpcode() == GETFIELD && (method.name.equals(copies.get(names.indexOf(f.name)).reader)
                        || (f.name.equals("offsetFunction") && method.name.equals("hasOffsetFunction")))) reads.add(f);
                else return false;
            }
        }
        if (full && reads.stream().filter(r -> r.name.equals("offsetFunction")).count() != 2) return false;
        if (init == null || writes.size() != names.size() || reads.size() != names.size() + (full ? 1 : 0)) return false;
        int slot = -1;
        var discard = new ArrayList<AbstractInsnNode>();
        for (int i = 0; i < writes.size(); i++) {
            var write = writes.get(i);
            if (!write.name.equals(names.get(i)) || reads.stream().noneMatch(r -> r.name.equals(write.name))) return false;
            if (!(write.getPrevious() instanceof FieldInsnNode from) || from.getOpcode() != GETFIELD
                    || !from.owner.equals(BLOCK + "$Properties") || !write.desc.equals(from.desc)
                    || !from.name.equals(write.name.equals("destroySpeed") ? "destroyTime" : write.name)) return false;
            if (!(from.getPrevious() instanceof VarInsnNode src) || src.getOpcode() != ALOAD
                    || !(src.getPrevious() instanceof VarInsnNode self) || self.getOpcode() != ALOAD
                    || self.var != 0 || src.var == 0) return false;
            // Each group has its own receiver. The map-color callback between them
            // runs after the reaction write and before the speed and trait reads.
            if (i != 0 && i != EARLY.size()) {
                var prev = previous(init, self);
                // Leave the original liquid and canOcclude copies on the stack
                // above the pending arguments. More Culling reads canOcclude directly.
                String between = switch (write.name) {
                    case "pushReaction" -> "liquid";
                    case "isRedstoneConductor" -> "canOcclude";
                    default -> null;
                };
                if (between != null) {
                    if (!(prev instanceof FieldInsnNode put) || put.getOpcode() != PUTFIELD
                            || !isFlag(put, STATE, between)
                            || !(put.getPrevious() instanceof FieldInsnNode get) || get.getOpcode() != GETFIELD
                            || !isFlag(get, BLOCK + "$Properties", between)
                            || !(get.getPrevious() instanceof VarInsnNode load) || load.getOpcode() != ALOAD
                            || load.var != slot || !(load.getPrevious() instanceof VarInsnNode receiver)
                            || receiver.getOpcode() != ALOAD || receiver.var != 0) return false;
                    prev = previous(init, receiver);
                }
                if (prev != writes.get(i - 1) || src.var != slot) return false;
                discard.add(self);
            }
            slot = src.var;
        }
        // NeoForge delegates isAir to Block.isAir(state). The old private boolean is
        // still written once. Preserve the source read but omit the unused copy.
        if (full) removeUnusedAirCopy(state, init);
        // Validate both sequences before changing either. No call separates the
        // field reads within one group. Keep each group's first receiver on the stack.
        state.fields.removeAll(fields);
        discard.forEach(init.instructions::remove);
        combine(state, init, writes.subList(0, EARLY.size()), EARLY, REACTION, "B", "packReaction");
        if (full) combine(state, init, writes.subList(EARLY.size(), writes.size()), LATE, FIELD, TYPE, "snapshot");
        // The liquid copy briefly sits above both the receiver and lava flag.
        init.maxStack += full ? LATE.size() - 1 : 2;
        for (var method : state.methods) {
            for (var insn : method.instructions.toArray()) {
                if (!(insn instanceof FieldInsnNode f) || !reads.contains(f)) continue;
                var copy = copies.get(names.indexOf(f.name));
                boolean early = EARLY.contains(copy);
                String desc = early ? "B" : TYPE;
                method.instructions.insertBefore(f, new FieldInsnNode(GETFIELD, STATE, early ? REACTION : FIELD, desc));
                method.instructions.set(f, new MethodInsnNode(INVOKESTATIC, ROW, copy.accessor,
                        "(" + desc + ")" + f.desc, false));
            }
        }
        return true;
    }

    private static void removeUnusedAirCopy(ClassNode state, MethodNode init) {
        var field = state.fields.stream().filter(f -> f.name.equals("isAir")).findFirst().orElse(null);
        if (field == null || !field.desc.equals("Z") || field.access != (ACC_PRIVATE | ACC_FINAL)
                || field.visibleAnnotations != null || field.invisibleAnnotations != null) return;
        FieldInsnNode write = null;
        boolean delegates = false;
        for (var method : state.methods) for (var op : method.instructions) {
            if (method.name.equals("isAir") && method.desc.equals("()Z") && op instanceof MethodInsnNode call
                    && call.owner.equals("net/minecraft/world/level/block/Block") && call.name.equals("isAir")
                    && call.desc.equals("(Lnet/minecraft/world/level/block/state/BlockState;)Z")) delegates = true;
            if (!(op instanceof FieldInsnNode f) || !isFlag(f, STATE, "isAir")) continue;
            if (method != init || f.getOpcode() != PUTFIELD || write != null
                    || !(f.getPrevious() instanceof FieldInsnNode from) || from.getOpcode() != GETFIELD
                    || !isFlag(from, BLOCK + "$Properties", "isAir")) return;
            write = f;
        }
        if (delegates && write != null) {
            init.instructions.set(write, new InsnNode(POP2));
            state.fields.remove(field);
        }
    }

    private static void combine(ClassNode state, MethodNode init, List<FieldInsnNode> writes, List<Copy> copies,
                                String field, String type, String factory) {
        state.fields.add(new FieldNode(ACC_PRIVATE | ACC_FINAL, field, type, null, null));
        var code = init.instructions;
        var last = writes.getLast();
        for (var write : writes) if (write != last) code.remove(write);
        String params = String.join("", copies.stream().map(Copy::desc).toList());
        code.insertBefore(last, new MethodInsnNode(INVOKESTATIC, ROW, factory, "(" + params + ")" + type, false));
        code.set(last, new FieldInsnNode(PUTFIELD, STATE, field, type));
    }

    private static boolean isFlag(FieldInsnNode access, String owner, String name) {
        return owner.equals(access.owner) && name.equals(access.name) && "Z".equals(access.desc);
    }

    private static AbstractInsnNode previous(MethodNode init, AbstractInsnNode self) {
        var prev = self.getPrevious();
        while (prev instanceof LabelNode || prev instanceof LineNumberNode) {
            if (prev instanceof LabelNode label && isTarget(init, label)) return null;
            prev = prev.getPrevious();
        }
        return prev;
    }

    private static boolean isTarget(MethodNode init, LabelNode label) {
        if (!init.tryCatchBlocks.isEmpty()) return true;
        for (var op : init.instructions) {
            if (op instanceof JumpInsnNode jump && jump.label == label
                    || op instanceof TableSwitchInsnNode || op instanceof LookupSwitchInsnNode) return true;
        }
        return false;
    }

    /** Run after the providers. Only the verified accesses can be replaced together. */
    public static final class Slots {
        private Slots() {}
        private static final String DATA = "com/cybersicilian/exile_core/client/perf/StateSlots";
        private static final String SLOT = "L" + DATA + ";";
        private static final String HANDLE = "Ljava/lang/invoke/VarHandle;";
        private static final String LOOKUP = "Ljava/lang/invoke/MethodHandles$Lookup;";
        private static final String OBJECT = "Ljava/lang/Object;";
        private static final String EMPTY = "moreculling$EMPTY_OCCLUSION_SHAPES";
        private static final String FULL = "moreculling$FULL_BLOCK_OCCLUSION_SHAPES";
        private static final String FACES = "[Lnet/minecraft/world/phys/shapes/VoxelShape;";
        private static final String FRAME = "Lxfacthd/framedblocks/api/block/cache/StateCache;";
        private static final String SOFT = "Ljava/lang/ref/SoftReference;";
        private static final String[] NAMES = {"mfix$model", "framedblocks$cache", "moreculling$cullingShapesByFace"};
        private static final String[] TYPES = {SOFT, FRAME, FACES};
        private static final String[] READ = {"model","frame","faces"};

        private static boolean field(ClassNode n, String name, String type, int access) {
            return n.fields.stream().anyMatch(f -> f.name.equals(name) && f.desc.equals(type) && f.access == access);
        }

        private static boolean accepts(MethodNode method, FieldInsnNode f, int slot, boolean write) {
            if (!TYPES[slot].equals(f.desc) || method.name.equals("<clinit>")) return false;
            if (method.name.equals("<init>")) {
                if (!write) return false;
                if (slot == 1) return f.getPrevious() instanceof InsnNode op && op.getOpcode() == ACONST_NULL;
                return slot == 2 && f.getPrevious() instanceof FieldInsnNode get && get.getOpcode() == GETSTATIC
                        && get.owner.equals(STATE) && get.name.equals(EMPTY) && get.desc.equals(FACES);
            }
            return switch (slot) {
                case 0 -> method.name.equals(write ? "mfix$setModel" : "mfix$getModel");
                case 1 -> method.name.equals(write ? "framedblocks$initCache" : "framedblocks$getCache");
                default -> method.name.equals("moreculling$initShapeCache") || !write
                        && (method.name.equals("moreculling$getFaceCullingShape")
                            || method.name.endsWith("$exile_compat$fillOnFirstUse"));
            };
        }

        private record Site(MethodNode method, FieldInsnNode instruction, int slot, boolean write) {}

        public static boolean apply(ClassNode node) {
            if (!STATE.equals(node.name) || node.fields.stream().anyMatch(f -> f.name.startsWith("exile$slot"))
                    || !field(node, FULL, FACES, ACC_PRIVATE | ACC_STATIC | ACC_FINAL)
                    || !field(node, EMPTY, FACES, ACC_PRIVATE | ACC_STATIC | ACC_FINAL)
                    || !field(node, "exile_compat$stale", "Z", ACC_PRIVATE | ACC_VOLATILE)) return false;
            for (int i = 0; i < 3; i++)
                if (!field(node, NAMES[i], TYPES[i], ACC_PRIVATE | (i == 0 ? ACC_VOLATILE : 0))) return false;
            var sites = new ArrayList<Site>();
            int[] counts = new int[6];
            MethodNode clinit = null;
            FieldInsnNode ready = null, full = null;
            for (var m : node.methods) {
                if (m.name.equals("<clinit>")) clinit = m;
                for (var op : m.instructions) {
                    if (!(op instanceof FieldInsnNode f) || !STATE.equals(f.owner)) continue;
                    if (f.name.equals(FULL) && f.getOpcode() == PUTSTATIC) {
                        if (m != clinit || full != null || !FACES.equals(f.desc)) return false;
                        full = f;
                    }
                    if (f.name.equals(EMPTY) && f.getOpcode() == PUTSTATIC) {
                        if (m != clinit || ready != null || !FACES.equals(f.desc)) return false;
                        ready = f;
                    }
                    for (int i = 0; i < 3; i++) if (NAMES[i].equals(f.name)) {
                        boolean write = f.getOpcode() == PUTFIELD;
                        if ((!write && f.getOpcode() != GETFIELD) || !accepts(m, f, i, write)) return false;
                        counts[2*i + (write ? 1 : 0)]++;
                        sites.add(new Site(m, f, i, write));
                    }
                }
            }
            if (ready == null || full == null || !java.util.Arrays.equals(counts, new int[]{1,1,1,2,8,5})) return false;

            node.fields.removeIf(f -> java.util.Arrays.asList(NAMES).contains(f.name));
            node.fields.add(new FieldNode(ACC_PRIVATE | ACC_VOLATILE, "exile$slots", SLOT, null, null));
            int shared = ACC_PRIVATE | ACC_STATIC | ACC_FINAL;
            node.fields.add(new FieldNode(shared, "exile$slotHandle", HANDLE, null, null));

            var setup = new InsnList();
            setup.add(new MethodInsnNode(INVOKESTATIC, "java/lang/invoke/MethodHandles", "lookup", "()"+LOOKUP, false));
            setup.add(new MethodInsnNode(INVOKESTATIC, DATA, "bind", "("+LOOKUP+")"+HANDLE, false));
            setup.add(new FieldInsnNode(PUTSTATIC, STATE, "exile$slotHandle", HANDLE));
            clinit.instructions.insert(setup);
            install(node, clinit, ready, "exile$slotEmpty");
            install(node, clinit, full, "exile$slotFull");
            clinit.maxStack++;
            var changed = new java.util.HashSet<MethodNode>();
            for (var site : sites) {
                var code = site.method.instructions;
                var f = site.instruction;
                if (site.write) {
                    code.insertBefore(f, new FieldInsnNode(GETSTATIC, STATE, "exile$slotHandle", HANDLE));
                    code.insertBefore(f, new FieldInsnNode(GETSTATIC, STATE, "exile$slotEmpty", SLOT));
                    code.insertBefore(f, new FieldInsnNode(GETSTATIC, STATE, "exile$slotFull", SLOT));
                    code.insertBefore(f, new InsnNode(ICONST_0 + site.slot));
                    code.set(f, new MethodInsnNode(INVOKESTATIC, DATA, "write",
                            "("+OBJECT+OBJECT+HANDLE+SLOT+SLOT+"I)V", false));
                    if (changed.add(site.method)) site.method.maxStack += 4;
                } else {
                    code.insertBefore(f, new FieldInsnNode(GETFIELD, STATE, "exile$slots", SLOT));
                    code.insertBefore(f, new MethodInsnNode(INVOKESTATIC, DATA, READ[site.slot],
                            "("+SLOT+")"+(site.slot == 1 ? OBJECT : TYPES[site.slot]), false));
                    if (site.slot != 1) code.remove(f);
                    else code.set(f, new TypeInsnNode(CHECKCAST, org.objectweb.asm.Type.getType(f.desc).getInternalName()));
                }
            }
            return true;
        }

        private static void install(ClassNode node, MethodNode clinit, FieldInsnNode source, String field) {
            node.fields.add(new FieldNode(ACC_PRIVATE | ACC_STATIC | ACC_FINAL, field, SLOT, null, null));
            var defaults = new InsnList();
            defaults.add(new FieldInsnNode(GETSTATIC, STATE, source.name, FACES));
            defaults.add(new MethodInsnNode(INVOKESTATIC, DATA, "shared", "("+FACES+")"+SLOT, false));
            defaults.add(new FieldInsnNode(PUTSTATIC, STATE, field, SLOT));
            clinit.instructions.insert(source, defaults);
        }
    }

    /** Fold initial lighting and shape data into the snapshot. No field changes until both passes validate. */
    public static boolean lighting(ClassNode state) {
        return Lighting.apply(state);
    }

    private static final class Lighting {
        private static final String LIGHT = ROW + "$Lit";
        private static final String LIT = "L" + LIGHT + ";";
        private static final String STORAGE = "exile$lit";
        private static final String EMISSION = "lightEmission";
        private static final String SHAPE = "useShapeForLightOcclusion";
        private static final String LIQUID = "liquid";
        private static final String SIFT = "$theSift$ichorLight";
        private static final String HOOK = "(Lnet/minecraft/world/level/block/Block;"
                + "Lit/unimi/dsi/fastutil/objects/Reference2ObjectArrayMap;Lcom/mojang/serialization/MapCodec;"
                + "Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V";

        private static boolean field(FieldNode f, String desc, int access, String annotation) {
            return f.desc.equals(desc) && f.access == access && f.invisibleAnnotations == null
                    && (annotation == null ? f.visibleAnnotations == null : f.visibleAnnotations != null
                    && f.visibleAnnotations.size() == 1 && f.visibleAnnotations.getFirst().desc.equals(annotation));
        }

        private static boolean apply(ClassNode state) {
            if (!state.name.equals(STATE)) return false;
            int found = 0;
            for (var f : state.fields) {
                switch (f.name) {
                    case STORAGE -> { return false; }
                    case EMISSION -> {
                        if (!field(f, "I", ACC_PRIVATE, "Lorg/spongepowered/asm/mixin/Final;")) return false;
                    }
                    case SHAPE -> { if (!field(f, "Z", ACC_PRIVATE | ACC_FINAL, null)) return false; }
                    case LIQUID -> {
                        if (!field(f, "Z", ACC_PRIVATE | ACC_FINAL | ACC_DEPRECATED, "Ljava/lang/Deprecated;")) return false;
                    }
                    default -> { continue; }
                }
                found++;
            }
            if (found != 3) return false;
            MethodNode init = null, handler = null;
            MethodInsnNode invoke = null;
            var writes = new ArrayList<String>();
            var reads = new ArrayList<String>();
            for (var m : state.methods) {
                if (m.name.equals("<init>")) {
                    if (init != null || !m.tryCatchBlocks.isEmpty()) return false;
                    init = m;
                }
                if (m.name.endsWith(SIFT)) {
                    if (handler != null || !validHook(m)) return false;
                    handler = m;
                }
                for (var op : m.instructions) {
                    if (m == init && (op instanceof JumpInsnNode || op instanceof TableSwitchInsnNode
                            || op instanceof LookupSwitchInsnNode)) return false;
                    if (op instanceof MethodInsnNode call && call.owner.equals(STATE) && call.name.endsWith(SIFT)) {
                        if (m != init || invoke != null || !call.desc.equals(HOOK) || call.getOpcode() != INVOKESPECIAL)
                            return false;
                        invoke = call;
                        writes.add(SIFT);
                    }
                    if (!(op instanceof FieldInsnNode f) || !f.owner.equals(STATE)) continue;
                    if (f.name.equals(STORAGE) || f.name.equals(FIELD) || f.name.equals(REACTION)) return false;
                    if (f.name.equals("replaceable") && m == init && f.getOpcode() == PUTFIELD) writes.add(FIELD);
                    if (!List.of(EMISSION, SHAPE, LIQUID).contains(f.name)) continue;
                    if (!f.desc.equals(f.name.equals(EMISSION) ? "I" : "Z")) return false;
                    if (m == handler && f.name.equals(EMISSION)) continue;
                    if (m == init && f.getOpcode() == PUTFIELD) writes.add(f.name);
                    else if (f.getOpcode() == GETFIELD && m.desc.equals("()" + f.desc)
                            && m.name.equals(f.name.equals(EMISSION) ? "getLightEmission" : f.name))
                        reads.add(f.name);
                    else return false;
                }
            }
            if (init == null || handler == null || invoke == null || !invoke.name.equals(handler.name)
                    || !writes.equals(List.of(EMISSION, SHAPE, LIQUID, FIELD, SIFT))
                    || reads.size() != 3 || !reads.containsAll(List.of(EMISSION, SHAPE, LIQUID))) return false;
            if (!StateTraitLayout.apply(state)) return false;
            state.fields.removeIf(f -> accessor(f.name) != null);
            state.fields.add(new FieldNode(ACC_PRIVATE | ACC_FINAL, STORAGE, LIT, null, null));
            for (var m : state.methods) for (var op : m.instructions.toArray()) {
                if (m == handler && op.getOpcode() == RETURN) {
                    var code = new InsnList();
                    code.add(new VarInsnNode(ALOAD, 0));
                    code.add(storage(GETFIELD));
                    m.instructions.insertBefore(op, code);
                    m.instructions.set(op, new InsnNode(ARETURN));
                }
                if (!(op instanceof FieldInsnNode f) || !STATE.equals(f.owner)) continue;
                var name = accessor(f.name);
                if (name == null) continue;
                var code = new InsnList();
                if (f.getOpcode() == GETFIELD) {
                    code.add(storage(GETFIELD));
                    code.add(new MethodInsnNode(INVOKESTATIC, LIGHT, name, "(" + LIT + ")" + f.desc, false));
                } else {
                    // Stack is receiver, value. Preserve the receiver only when storing in <init>.
                    code.add(new InsnNode(SWAP));
                    if (m == init) code.add(new InsnNode(DUP_X1));
                    code.add(storage(GETFIELD));
                    code.add(new MethodInsnNode(INVOKESTATIC, LIGHT, name, "(" + f.desc + LIT + ")" + LIT, false));
                    code.add(m == init ? storage(PUTFIELD) : new InsnNode(ARETURN));
                }
                m.instructions.insertBefore(f, code);
                m.instructions.remove(f);
            }
            // Sift's private tail handler returns the original or brightened snapshot. Only
            // the constructor can write the final field. Its branching and fluid-kind write stay intact.
            invoke.desc = handler.desc = HOOK.substring(0, HOOK.length() - 1) + LIT;
            var finish = new InsnList();
            finish.add(new VarInsnNode(ALOAD, 0));
            finish.add(new InsnNode(SWAP));
            finish.add(storage(PUTFIELD));
            init.instructions.insert(invoke, finish);
            init.maxStack++;
            return true;
        }

        private static FieldInsnNode storage(int opcode) { return new FieldInsnNode(opcode, STATE, STORAGE, LIT); }

        private static String accessor(String name) {
            return switch (name) {
                case EMISSION -> "light";
                case SHAPE -> "shape";
                case LIQUID -> "liquid";
                case REACTION -> "reaction";
                case FIELD -> "late";
                default -> null;
            };
        }

        private static AbstractInsnNode destination(AbstractInsnNode jump) {
            AbstractInsnNode target = ((JumpInsnNode) jump).label;
            while (target != null && target.getOpcode() < 0) target = target.getNext();
            return target;
        }

        private static boolean validHook(MethodNode m) {
            if (m.access != ACC_PRIVATE || !m.desc.equals(HOOK) || m.signature != null || !m.tryCatchBlocks.isEmpty()) return false;
            var ops = java.util.Arrays.stream(m.instructions.toArray()).filter(op -> op.getOpcode() >= 0).toList();
            int[] expected = {ALOAD, IFNONNULL, ALOAD, ICONST_1, PUTFIELD, RETURN, ALOAD, CHECKCAST,
                    INVOKESTATIC, IFEQ, ALOAD, ALOAD, GETFIELD, BIPUSH, INVOKESTATIC, PUTFIELD, RETURN};
            if (ops.size() != expected.length) return false;
            for (int i = 0; i < expected.length; i++) if (ops.get(i).getOpcode() != expected[i]) return false;
            if (destination(ops.get(1)) != ops.get(6) || destination(ops.get(9)) != ops.get(16)
                    || ((VarInsnNode) ops.get(0)).var != 2) return false;
            for (int i : new int[]{2, 6, 10, 11}) if (((VarInsnNode) ops.get(i)).var != 0) return false;
            var check = (MethodInsnNode) ops.get(8);
            String blockState = "net/minecraft/world/level/block/state/BlockState";
            if (!((TypeInsnNode) ops.get(7)).desc.equals(blockState) || !check.desc.equals("(L" + blockState + ";)Z"))
                return false;
            var max = (MethodInsnNode) ops.get(14);
            var kind = (FieldInsnNode) ops.get(4);
            for (int i : new int[]{12, 15}) {
                var field = (FieldInsnNode) ops.get(i);
                if (!STATE.equals(field.owner) || !EMISSION.equals(field.name) || !"I".equals(field.desc)) return false;
            }
            return kind.owner.equals(STATE) && kind.name.equals("theSift$fluidKind") && kind.desc.equals("B")
                    && check.owner.equals("mielon/thesift/fluid/IchorWaterlogging") && check.name.equals("isIchorlogged")
                    && ((IntInsnNode) ops.get(13)).operand == 12 && max.owner.equals("java/lang/Math")
                    && max.name.equals("max") && max.desc.equals("(II)I");
        }
    }
}
