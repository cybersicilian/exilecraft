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
                    || !field(node, EMPTY, FACES, ACC_PRIVATE | ACC_STATIC | ACC_FINAL)
                    || !field(node, "exile_compat$stale", "Z", ACC_PRIVATE | ACC_VOLATILE)) return false;
            for (int i = 0; i < 3; i++)
                if (!field(node, NAMES[i], TYPES[i], ACC_PRIVATE | (i == 0 ? ACC_VOLATILE : 0))) return false;
            var sites = new ArrayList<Site>();
            int[] counts = new int[6];
            MethodNode clinit = null;
            FieldInsnNode ready = null;
            for (var m : node.methods) {
                if (m.name.equals("<clinit>")) clinit = m;
                for (var op : m.instructions) {
                    if (!(op instanceof FieldInsnNode f) || !STATE.equals(f.owner)) continue;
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
            if (ready == null || !java.util.Arrays.equals(counts, new int[]{1,1,1,2,8,5})) return false;

            node.fields.removeIf(f -> java.util.Arrays.asList(NAMES).contains(f.name));
            node.fields.add(new FieldNode(ACC_PRIVATE | ACC_VOLATILE, "exile$slots", SLOT, null, null));
            int shared = ACC_PRIVATE | ACC_STATIC | ACC_FINAL;
            node.fields.add(new FieldNode(shared, "exile$slotHandle", HANDLE, null, null));
            node.fields.add(new FieldNode(shared, "exile$slotEmpty", SLOT, null, null));
            var setup = new InsnList();
            setup.add(new MethodInsnNode(INVOKESTATIC, "java/lang/invoke/MethodHandles", "lookup", "()"+LOOKUP, false));
            setup.add(new MethodInsnNode(INVOKESTATIC, DATA, "bind", "("+LOOKUP+")"+HANDLE, false));
            setup.add(new FieldInsnNode(PUTSTATIC, STATE, "exile$slotHandle", HANDLE));
            clinit.instructions.insert(setup);
            var defaults = new InsnList();
            defaults.add(new FieldInsnNode(GETSTATIC, STATE, EMPTY, FACES));
            defaults.add(new MethodInsnNode(INVOKESTATIC, DATA, "empty", "("+FACES+")"+SLOT, false));
            defaults.add(new FieldInsnNode(PUTSTATIC, STATE, "exile$slotEmpty", SLOT));
            clinit.instructions.insert(ready, defaults);
            clinit.maxStack++;
            var changed = new java.util.HashSet<MethodNode>();
            for (var site : sites) {
                var code = site.method.instructions;
                var f = site.instruction;
                if (site.write) {
                    code.insertBefore(f, new FieldInsnNode(GETSTATIC, STATE, "exile$slotHandle", HANDLE));
                    code.insertBefore(f, new FieldInsnNode(GETSTATIC, STATE, "exile$slotEmpty", SLOT));
                    code.insertBefore(f, new InsnNode(ICONST_0 + site.slot));
                    code.set(f, new MethodInsnNode(INVOKESTATIC, DATA, "write",
                            "("+OBJECT+OBJECT+HANDLE+SLOT+"I)V", false));
                    if (changed.add(site.method)) site.method.maxStack += 3;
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
    }
}
