package com.cybersicilian.exile_core.compat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

/** Oritech 1.2.14. Register erased factories now and link each typed constructor on first use. */
public final class DeferredScreens {
    private DeferredScreens() {}
    private static final String OWNER = "rearth/oritech/client/init/ModScreens";
    private static final String REGISTRY = "dev/architectury/registry/menu/MenuRegistry";
    private static final String FACTORY = REGISTRY + "$ScreenFactory";
    private static final String MENU = "Lnet/minecraft/world/inventory/MenuType;";
    private static final String ARGS = "Lnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/network/chat/Component;)";
    private static final String SAM = "(Lnet/minecraft/world/inventory/AbstractContainerMenu;" + ARGS
            + "Lnet/minecraft/client/gui/screens/Screen;";
    private static final String PREFIX = "exile$linkScreen$";

    public static boolean apply(ClassNode node) {
        if (!OWNER.equals(node.name) || (node.access & ACC_INTERFACE) != 0) return false;
        MethodNode method = null;
        for (var m : node.methods) {
            if (m.name.startsWith(PREFIX)) return false;
            if (m.name.equals("registerScreens") && m.desc.equals("()V") && m.access == (ACC_PUBLIC | ACC_STATIC))
                method = m;
        }
        if (method == null) return false;

        // Inspect every site first. Don't partially rewrite a changed registry.
        var sites = new ArrayList<InvokeDynamicInsnNode>();
        var bridges = new LinkedHashMap<List<Object>, MethodNode>();
        for (var op : method.instructions) {
            if (!(op instanceof InvokeDynamicInsnNode site)) continue;
            if (!valid(site)) return false;
            sites.add(site);
            bridges.computeIfAbsent(List.of(site.bsmArgs), key -> bridge(site, bridges.size()));
        }
        if (sites.size() != 37 || bridges.size() != 20) return false;
        node.methods.addAll(bridges.values());
        for (var site : sites) {
            var bridge = bridges.get(List.of(site.bsmArgs));
            var call = new Handle(H_INVOKESTATIC, OWNER, bridge.name, SAM, false);
            method.instructions.set(site, new InvokeDynamicInsnNode(site.name, site.desc, site.bsm,
                    site.bsmArgs[0], call, site.bsmArgs[0]));
        }
        return true;
    }

    private static boolean valid(InvokeDynamicInsnNode site) {
        if (!(site.getPrevious() instanceof FieldInsnNode field) || field.getOpcode() != GETSTATIC
                || !OWNER.equals(field.owner) || !MENU.equals(field.desc)
                || !(site.getNext() instanceof MethodInsnNode reg) || reg.getOpcode() != INVOKESTATIC
                || !REGISTRY.equals(reg.owner) || !"registerScreenFactory".equals(reg.name)
                || !reg.desc.equals("(" + MENU + "L" + FACTORY + ";)V")) return false;
        if (!site.name.equals("create") || !site.desc.equals("()L" + FACTORY + ";")
                || site.bsm.getTag() != H_INVOKESTATIC || !site.bsm.getOwner().equals("java/lang/invoke/LambdaMetafactory")
                || !site.bsm.getName().equals("metafactory") || site.bsmArgs.length != 3
                || !Type.getMethodType(SAM).equals(site.bsmArgs[0])
                || !(site.bsmArgs[1] instanceof Handle ctor) || ctor.getTag() != H_NEWINVOKESPECIAL
                || !ctor.getName().equals("<init>") || !ctor.getOwner().startsWith("rearth/oritech/client/ui/")
                || !ctor.getOwner().endsWith("Screen") || !ctor.getDesc().endsWith(ARGS + "V")) return false;
        String typed = ctor.getDesc().substring(0, ctor.getDesc().length() - 1) + "L" + ctor.getOwner() + ";";
        // The centrifuge uses the same constructor with a narrower menu cast.
        if (field.name.equals("CENTRIFUGE_SCREEN"))
            typed = typed.replace("/UpgradableOritechScreenHandler;", "/CentrifugeScreenHandler;");
        return Type.getMethodType(typed).equals(site.bsmArgs[2]);
    }

    private static MethodNode bridge(InvokeDynamicInsnNode site, int index) {
        var m = new MethodNode(ACC_PRIVATE | ACC_STATIC | ACC_SYNTHETIC, PREFIX + index, SAM, null, null);
        // Keep the exact typed factory, including its runtime cast. The JVM links it once per site.
        m.instructions.add(new InvokeDynamicInsnNode(site.name, site.desc, site.bsm, site.bsmArgs.clone()));
        for (int i = 0; i < 3; i++) m.visitVarInsn(ALOAD, i);
        m.visitMethodInsn(INVOKEINTERFACE, FACTORY, site.name, SAM, true);
        m.visitInsn(ARETURN);
        m.visitMaxs(4, 3);
        return m;
    }
}
