package com.cybersicilian.exile_core.compat;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Map;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Label;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

/** Share linkage, never the returned supplier, registered item, block or original lambda body. */
public final class RegistrySuppliers {
    private RegistrySuppliers() {}
    private static final String FACTORY = "exile$registryFactory";
    private static final String CREATE = "exile$registryCreate";
    private static final String SUPPLIER = "Ljava/util/function/Supplier;";
    private static final String REG = "net/neoforged/neoforge/registries/Deferred";
    private static final String BSM = "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;"
            + "Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/CallSite;";
    private static final Handle META = new Handle(H_INVOKESTATIC, "java/lang/invoke/LambdaMetafactory",
            "metafactory", BSM, false);

    private record Target(String mod, String version, int count, boolean items) {}
    private static final Map<String, Target> TARGETS = Map.ofEntries(
            Map.entry("com/mcwbridges/kikoz/init/BlockInit", new Target("mcwbridges", "3.1.2", 145, false)),
            Map.entry("com/mcwbridges/kikoz/init/ItemInit", new Target("mcwbridges", "3.1.2", 146, true)),
            Map.entry("com/mcwdoors/kikoz/init/BlockInit", new Target("mcwdoors", "1.1.5", 245, false)),
            Map.entry("com/mcwdoors/kikoz/init/ItemInit", new Target("mcwdoors", "1.1.5", 257, true)),
            Map.entry("com/mcwfurnitures/kikoz/init/BlockInit", new Target("mcwfurnitures", "3.4.1", 652, false)),
            Map.entry("com/mcwfurnitures/kikoz/init/ItemInit", new Target("mcwfurnitures", "3.4.1", 654, true)),
            Map.entry("com/mcwholidays/kikoz/init/BlockInit", new Target("mcwholidays", "1.1.2", 334, false)),
            Map.entry("com/mcwholidays/kikoz/init/ItemInit", new Target("mcwholidays", "1.1.2", 335, true)),
            Map.entry("com/mcwlights/kikoz/init/BlockInit", new Target("mcwlights", "1.1.5", 140, false)),
            Map.entry("com/mcwlights/kikoz/init/ItemInit", new Target("mcwlights", "1.1.5", 140, true)),
            Map.entry("com/mcwfences/kikoz/init/BlockInit", new Target("mcwfences", "1.2.1", 180, false)),
            Map.entry("com/mcwfences/kikoz/init/ItemInit", new Target("mcwfences", "1.2.1", 180, true)),
            Map.entry("com/mcwpaths/kikoz/init/BlockInit", new Target("mcwpaths", "1.1.1", 315, false)),
            Map.entry("com/mcwpaths/kikoz/init/ItemInit", new Target("mcwpaths", "1.1.1", 315, true)),
            Map.entry("com/mcwstairs/kikoz/init/BlockInit", new Target("mcwstairs", "1.0.2", 224, false)),
            Map.entry("com/mcwstairs/kikoz/init/ItemInit", new Target("mcwstairs", "1.0.2", 224, true)),
            Map.entry("com/mcwwindows/kikoz/init/BlockInit", new Target("mcwwindows", "2.4.2", 310, false)),
            Map.entry("com/mcwwindows/kikoz/init/ItemInit", new Target("mcwwindows", "2.4.2", 315, true)),
            Map.entry("com/mcwroofs/kikoz/init/BlockInit", new Target("mcwroofs", "2.3.2", 605, false)),
            Map.entry("com/mcwroofs/kikoz/init/ItemInit", new Target("mcwroofs", "2.3.2", 607, true)),
            Map.entry("com/mcwtrpdoors/kikoz/init/BlockInit", new Target("mcwtrpdoors", "1.1.5", 179, false)),
            Map.entry("com/mcwtrpdoors/kikoz/init/ItemInit", new Target("mcwtrpdoors", "1.1.5", 191, true)),
            Map.entry("com/pam/pamhc2crops/setup/ItemRegistration", new Target("pamhc2crops", "1.0.9", 222, true)),
            Map.entry("com/pam/pamhc2foodcore/setup/Registration", new Target("pamhc2foodcore", "1.0.4", 202, true)),
            Map.entry("com/pam/pamhc2foodextended/setup/Registration", new Target("pamhc2foodextended", "1.0.0", 871, true)),
            Map.entry("com/pam/pamhc2trees/init/BlockRegistration", new Target("pamhc2trees", "1.0.9", 100, false)),
            Map.entry("com/pam/pamhc2trees/init/ItemRegistration", new Target("pamhc2trees", "1.0.9", 156, true))
    );

    public static boolean supported(String className, java.util.function.BiPredicate<String, String> installed) {
        var target = TARGETS.get(className.replace('.', '/'));
        return target != null && installed.test(target.mod, target.version);
    }

    public static boolean apply(ClassNode node) {
        var pin = TARGETS.get(node.name);
        if (pin == null || (node.access & ACC_INTERFACE) != 0) return false;
        String kind = pin.items ? "Item" : "Block";
        String result = pin.items ? "Lnet/minecraft/world/item/Item;" : "Lnet/minecraft/world/level/block/Block;";
        String register = REG + "Register$" + kind + "s";
        String contract = "(Ljava/lang/String;" + SUPPLIER + ")L" + REG + kind + ";";
        var local = new HashSet<String>();
        MethodNode init = null;
        for (var m : node.methods) {
            if (m.name.equals(FACTORY) || m.name.equals(CREATE)) return false;
            if (m.name.equals("<clinit>")) init = m;
            if (m.name.startsWith("lambda$static$") && m.desc.equals("()" + result)
                    && m.access == (ACC_PRIVATE | ACC_STATIC | ACC_SYNTHETIC)) local.add(m.name);
        }
        if (init == null) return false;
        var sites = new ArrayList<InvokeDynamicInsnNode>();
        // Only local, no-argument factories immediately consumed by the typed registration overload.
        for (var op : init.instructions) {
            if (!(op instanceof InvokeDynamicInsnNode site) || !site.desc.equals("()" + SUPPLIER)) continue;
            // Pam's Food Core also registers its creative tab here via the generic overload.
            if (!(op.getNext() instanceof MethodInsnNode call) || !call.owner.equals(register)) continue;
            if (!site.name.equals("get") || !META.equals(site.bsm) || site.bsmArgs.length != 3
                    || !Type.getMethodType("()Ljava/lang/Object;").equals(site.bsmArgs[0])
                    || !Type.getMethodType("()" + result).equals(site.bsmArgs[2])
                    || !(site.bsmArgs[1] instanceof Handle body) || body.getTag() != H_INVOKESTATIC
                    || body.isInterface() || !node.name.equals(body.getOwner()) || !body.getDesc().equals("()" + result)
                    || !local.remove(body.getName())
                    || !(op.getPrevious() instanceof LdcInsnNode key) || !(key.cst instanceof String)
                    || call.getOpcode() != INVOKEVIRTUAL || call.itf || !call.name.equals("register")
                    || !call.desc.equals(contract))
                return false;
            sites.add(site);
        }
        if (sites.size() != pin.count) return false;

        // One capturing lambda site per owner. Its selector is private to that class.
        // Each branch calls the exact original implementation with no cast or reflection.
        int access = ACC_PRIVATE | ACC_STATIC | ACC_SYNTHETIC;
        var create = new MethodNode(access, CREATE, "(I)" + result, null, null);
        var factory = new MethodNode(access, FACTORY, "(I)" + SUPPLIER, null, null);
        var first = sites.getFirst();
        factory.visitVarInsn(ILOAD, 0);
        factory.visitInvokeDynamicInsn("get", factory.desc, META, first.bsmArgs[0],
                new Handle(H_INVOKESTATIC, node.name, CREATE, create.desc, false), first.bsmArgs[2]);
        factory.visitInsn(ARETURN);
        factory.visitMaxs(1, 1);

        Label[] labels = new Label[sites.size()];
        for (int i = 0; i < labels.length; i++) labels[i] = new Label();
        var bad = new Label();
        create.visitVarInsn(ILOAD, 0);
        create.visitTableSwitchInsn(0, labels.length - 1, bad, labels);
        for (int i = 0; i < labels.length; i++) {
            var site = sites.get(i);
            var body = (Handle) site.bsmArgs[1];
            branch(create, labels[i]);
            create.visitMethodInsn(INVOKESTATIC, node.name, body.getName(), body.getDesc(), false);
            create.visitInsn(ARETURN);
            init.instructions.insertBefore(site, new IntInsnNode(SIPUSH, i));
            init.instructions.set(site, new MethodInsnNode(INVOKESTATIC, node.name, FACTORY, factory.desc, false));
        }
        branch(create, bad);
        create.visitTypeInsn(NEW, "java/lang/AssertionError");
        create.visitInsn(DUP);
        create.visitMethodInsn(INVOKESPECIAL, "java/lang/AssertionError", "<init>", "()V", false);
        create.visitInsn(ATHROW);
        create.visitMaxs(2, 1);
        node.methods.add(create);
        node.methods.add(factory);
        return true;
    }

    private static void branch(MethodNode method, Label label) {
        method.visitLabel(label);
        method.visitFrame(F_NEW, 1, new Object[]{INTEGER}, 0, null);
    }
}
