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
    private static final List<String> NAMES = COPIES.stream().map(Copy::name).toList();

    public static boolean apply(ClassNode state) {
        if (!STATE.equals(state.name)) return false;
        var fields = new ArrayList<FieldNode>();
        for (var f : state.fields) {
            if (FIELD.equals(f.name) || REACTION.equals(f.name)) return false;
            if (NAMES.contains(f.name)) {
                if (f.access != (ACC_PRIVATE | ACC_FINAL) || !COPIES.get(NAMES.indexOf(f.name)).desc.equals(f.desc)
                        || f.invisibleAnnotations != null) return false;
                if (f.visibleAnnotations != null && !(f.name.equals("offsetFunction")
                        && f.visibleAnnotations.size() == 1
                        && f.visibleAnnotations.getFirst().desc.equals("Ljavax/annotation/Nullable;"))) return false;
                fields.add(f);
            }
        }
        if (fields.size() != NAMES.size()) return false;
        var writes = new ArrayList<FieldInsnNode>();
        var reads = new ArrayList<FieldInsnNode>();
        MethodNode init = null;
        for (var method : state.methods) {
            if (method.name.equals("<init>")) {
                if (init != null) return false;
                init = method;
            }
            for (var insn : method.instructions) {
                if (!(insn instanceof FieldInsnNode f) || !STATE.equals(f.owner) || !NAMES.contains(f.name)) continue;
                if (!COPIES.get(NAMES.indexOf(f.name)).desc.equals(f.desc)) return false;
                if (f.getOpcode() == PUTFIELD && method.name.equals("<init>")) writes.add(f);
                else if (f.getOpcode() == GETFIELD && (method.name.equals(COPIES.get(NAMES.indexOf(f.name)).reader)
                        || (f.name.equals("offsetFunction") && method.name.equals("hasOffsetFunction")))) reads.add(f);
                else return false;
            }
        }
        if (reads.stream().filter(r -> r.name.equals("offsetFunction")).count() != 2) return false;
        if (init == null || writes.size() != NAMES.size() || reads.size() != NAMES.size() + 1) return false;
        int slot = -1;
        var discard = new ArrayList<AbstractInsnNode>();
        for (int i = 0; i < writes.size(); i++) {
            var write = writes.get(i);
            if (!write.name.equals(NAMES.get(i)) || reads.stream().noneMatch(r -> r.name.equals(write.name))) return false;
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
        removeUnusedAirCopy(state, init);
        // Validate both sequences before changing either. No call separates the
        // field reads within one group. Keep each group's first receiver on the stack.
        state.fields.removeAll(fields);
        discard.forEach(init.instructions::remove);
        combine(state, init, writes.subList(0, EARLY.size()), EARLY, REACTION, "B", "packReaction");
        combine(state, init, writes.subList(EARLY.size(), writes.size()), LATE, FIELD, TYPE, "snapshot");
        init.maxStack += LATE.size() - 1;
        for (var method : state.methods) {
            for (var insn : method.instructions.toArray()) {
                if (!(insn instanceof FieldInsnNode f) || !reads.contains(f)) continue;
                var copy = COPIES.get(NAMES.indexOf(f.name));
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
}
