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
    private record Copy(String name, String desc, String accessor, String reader) {
        Copy(String name, String desc, String accessor) { this(name, desc, accessor, name); }
    }
    private static final List<Copy> COPIES = List.of(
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
    private static final List<String> NAMES = COPIES.stream().map(Copy::name).toList();
    private static final String PARAMS = String.join("", COPIES.stream().map(Copy::desc).toList());

    public static boolean apply(ClassNode state) {
        if (!STATE.equals(state.name)) return false;
        var fields = new ArrayList<FieldNode>();
        for (var f : state.fields) {
            if (FIELD.equals(f.name)) return false;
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
                    || !from.name.equals(write.name)) return false;
            if (!(from.getPrevious() instanceof VarInsnNode src) || src.getOpcode() != ALOAD
                    || !(src.getPrevious() instanceof VarInsnNode self) || self.getOpcode() != ALOAD
                    || self.var != 0 || src.var == 0) return false;
            if (i != 0) {
                var prev = previous(init, self);
                // More Culling shadows canOcclude. Its assignment stays exactly where it was,
                // above the pending receiver and tool flag on the operand stack.
                if (i == 1) {
                    if (!(prev instanceof FieldInsnNode put) || put.getOpcode() != PUTFIELD
                            || !isOcclusion(put, STATE)
                            || !(put.getPrevious() instanceof FieldInsnNode get) || get.getOpcode() != GETFIELD
                            || !isOcclusion(get, BLOCK + "$Properties")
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
        // All sources are field reads without callbacks. Keep the first receiver on the stack.
        state.fields.removeAll(fields);
        state.fields.add(new FieldNode(ACC_PRIVATE | ACC_FINAL, FIELD, TYPE, null, null));
        var code = init.instructions;
        discard.forEach(code::remove);
        var last = writes.removeLast();
        writes.forEach(code::remove);
        code.insertBefore(last, new MethodInsnNode(INVOKESTATIC, ROW, "snapshot", "(" + PARAMS + ")" + TYPE, false));
        code.set(last, new FieldInsnNode(PUTFIELD, STATE, FIELD, TYPE));
        init.maxStack += COPIES.size() - 1;
        for (var method : state.methods) {
            for (var insn : method.instructions.toArray()) {
                if (!(insn instanceof FieldInsnNode f) || !reads.contains(f)) continue;
                method.instructions.insertBefore(f, new FieldInsnNode(GETFIELD, STATE, FIELD, TYPE));
                method.instructions.set(f, new MethodInsnNode(INVOKESTATIC, ROW, COPIES.get(NAMES.indexOf(f.name)).accessor,
                        "(" + TYPE + ")" + f.desc, false));
            }
        }
        return true;
    }

    private static boolean isOcclusion(FieldInsnNode access, String owner) {
        return owner.equals(access.owner) && "canOcclude".equals(access.name) && "Z".equals(access.desc);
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
