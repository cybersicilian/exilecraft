package com.cybersicilian.exile_core.compat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import org.objectweb.asm.Label;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

/** Register erased factories now and link each typed constructor on first use. */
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
        String typed = typed(ctor);
        // The centrifuge uses the same constructor with a narrower menu cast.
        if (field.name.equals("CENTRIFUGE_SCREEN"))
            typed = typed.replace("/UpgradableOritechScreenHandler;", "/CentrifugeScreenHandler;");
        return Type.getMethodType(typed).equals(site.bsmArgs[2]);
    }

    private static MethodNode bridge(InvokeDynamicInsnNode site, int index) {
        var m = new MethodNode(ACC_PRIVATE | ACC_STATIC | ACC_SYNTHETIC, PREFIX + index, SAM, null, null);
        invoke(m, site, FACTORY, 0);
        m.visitMaxs(4, 3);
        return m;
    }

    private static String typed(Handle ctor) {
        return ctor.getDesc().substring(0, ctor.getDesc().length() - 1) + "L" + ctor.getOwner() + ";";
    }

    private static void invoke(MethodNode m, InvokeDynamicInsnNode site, String factory, int first) {
        // Keep the exact typed factory, including its runtime cast. The JVM links it once per site.
        m.instructions.add(new InvokeDynamicInsnNode(site.name, site.desc, site.bsm, site.bsmArgs.clone()));
        for (int i = 0; i < 3; i++) m.visitVarInsn(ALOAD, first + i);
        m.visitMethodInsn(INVOKEINTERFACE, factory, site.name, SAM, true);
        m.visitInsn(ARETURN);
    }

    /** Pinned direct registrations. A single erased factory per owner captures the local
     * constructor index. Only entering its case links the original, fully typed lambda. */
    public static final class NeoForge {
        private NeoForge() {}
        private static final String EVENT = "net/neoforged/neoforge/client/event/RegisterMenuScreensEvent";
        private static final String SCREEN = "net/minecraft/client/gui/screens/MenuScreens$ScreenConstructor";
        private static final String FACTORIES = "(I)L" + SCREEN + ";";
        private static final String CREATE = PREFIX + "create";
        private static final String SELECT = PREFIX + "select";
        private static final String DISPATCH = "(I" + SAM.substring(1);
        private static final Handle META = new Handle(H_INVOKESTATIC, "java/lang/invoke/LambdaMetafactory",
                "metafactory", "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;"
                + "Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/CallSite;", false);

        private record Target(String mod, String version, String method, int count, String eager) {
            Target(String mod, String version, String method, int count) {
                this(mod, version, method, count, null);
            }
        }
        private static final Map<String, Target> TARGETS = Map.ofEntries(
                Map.entry("electrodynamics/client/ElectrodynamicsClientRegister", new Target("electrodynamics", "1.1.1", "registerMenus", 60)),
                Map.entry("com/crist/celestech/CelesTechClient", new Target("celestech", "0.601.2", "pantallas", 32)),
                Map.entry("blusunrize/immersiveengineering/client/ClientProxy", new Target("immersiveengineering", "12.4.2-194", "registerContainersAndScreens", 27)),
                Map.entry("nuclearscience/client/NuclearScienceClientRegister", new Target("nuclearscience", "0.9.4", "registerMenus", 21)),
                Map.entry("com/accbdd/complicated_bees/ComplicatedBees$ClientModEvents", new Target("complicated_bees", "1.21.1-3.6.2", "registerMenuScreens", 17)),
                Map.entry("com/breakinblocks/neovitae/client/event/ClientModEventHandler", new Target("neovitae", "1.1.54", "registerScreens", 16)),
                Map.entry("committee/nova/mods/avaritia/init/registry/ModMenus", new Target("avaritia", "1.4.5", "onClientSetup", 15)),
                Map.entry("de/teamlapen/vampirism/client/core/ModScreens", new Target("vampirism", "1.10.13", "registerScreens", 14)),
                Map.entry("com/brandon3055/draconicevolution/init/DEClient", new Target("draconicevolution", "3.1.4.633",
                        "registerMenuScreens", 13, "com/brandon3055/draconicevolution/client/gui/GeneratorGui$Screen")),
                Map.entry("com/projectreddog/minetorio/client/ClientSetup$ModBus", new Target("minetorio", "1.21.1-0.1.0-beta.112", "registerScreens", 12)),
                Map.entry("com/atsuishio/superbwarfare/init/ModScreens", new Target("superbwarfare", "0.8.9.2", "clientLoad", 11)),
                Map.entry("com/iafenvoy/iceandfire/registry/IafMenus", new Target("iceandfire", "2.2.2", "registerGui", 7)),
                Map.entry("com/blakebr0/mysticalagriculture/client/ModMenuScreens", new Target("mysticalagriculture", "8.0.29", "onRegisterMenuScreens", 7)),
                Map.entry("com/Polarice3/Goety/init/ClientInitEvents", new Target("goety", "3.2.3", "registerScreens", 7)),
                Map.entry("com/jaquadro/minecraft/storagedrawers/client/ClientModBusSubscriber", new Target("storagedrawers", "13.11.4", "clientSetup", 6)),
                Map.entry("io/github/mortuusars/exposure/neoforge/event/NeoForgeClientEvents$ModBus", new Target("exposure", "1.9.21", "registerMenuScreens", 6)),
                Map.entry("dev/shadowsoffire/apotheosis/client/AdventureModuleClient", new Target("apotheosis", "8.9.0", "screens", 5)),
                Map.entry("cyberspace/init/CyberspaceModScreens", new Target("cyberspace", "5.0.2", "clientLoad", 5)),
                Map.entry("slimeknights/tconstruct/tables/TableClientEvents", new Target("tconstruct", "1.21.1-3.12.1-v1.33-dev", "registerScreens", 5)),
                Map.entry("com/aetherteam/aether/inventory/menu/AetherMenuTypes", new Target("aether", "1.5.10",
                        "registerMenuScreens", 5, "com/aetherteam/aether/client/gui/screen/inventory/AetherAccessoriesScreen")),
                Map.entry("de/nightstudio/light_bulb_addon_create_crafts_and__addions/client/ClientSetup", new Target("light_bulb_addon_create_crafts_and__addions", "1.21.1_1.0.10", "onMenuScreens", 5)),
                Map.entry("voltaic/client/VoltaicClientRegister", new Target("voltaic", "1.2.2", "registerMenus", 5)),
                Map.entry("com/glodblock/github/extendedae/client/ClientRegistryHandler", new Target("extendedae", "1.21-2.2.43-neoforge", "registerGui", 4))
        );

        public static boolean supported(String name, BiPredicate<String, String> installed) {
            var pin = TARGETS.get(name.replace('.', '/'));
            return pin != null && installed.test(pin.mod, pin.version);
        }

        public static boolean apply(ClassNode node) {
            var pin = TARGETS.get(node.name);
            if (pin == null || (node.access & ACC_INTERFACE) != 0) return false;
            MethodNode method = null;
            for (var m : node.methods) {
                if (m.name.startsWith(PREFIX)) return false;
                if (m.name.equals(pin.method) && m.desc.equals("(L" + EVENT + ";)V")) method = m;
            }
            if (method == null) return false;
            var sites = new ArrayList<InvokeDynamicInsnNode>();
            for (var op : method.instructions) {
                if (!(op instanceof InvokeDynamicInsnNode site)
                        || !(op.getNext() instanceof MethodInsnNode reg) || !reg.owner.equals(EVENT)) continue;
                // Leave custom factories and calls through mod-specific wrappers alone.
                if (site.bsmArgs.length != 3 || !(site.bsmArgs[1] instanceof Handle ctor)
                        || ctor.getTag() != H_NEWINVOKESPECIAL) continue;
                if (reg.getOpcode() != INVOKEVIRTUAL || reg.itf || !reg.name.equals("register")
                        || !reg.desc.equals("(" + MENU + "L" + SCREEN + ";)V")
                        || !site.name.equals("create") || !site.desc.equals("()L" + SCREEN + ";")
                        || !META.equals(site.bsm) || !Type.getMethodType(SAM).equals(site.bsmArgs[0])
                        || ctor.isInterface() || !ctor.getName().equals("<init>")
                        || !ctor.getDesc().startsWith("(L") || !ctor.getDesc().endsWith(ARGS + "V")
                        || Type.getArgumentTypes(ctor.getDesc()).length != 3
                        || !Type.getMethodType(typed(ctor)).equals(site.bsmArgs[2])) return false;
                sites.add(site);
            }
            if (sites.size() != pin.count) return false;
            // The cold replay found two especially expensive first links. Keep their original
            // registration positions and require the referenced constructor to be present once.
            if (pin.eager != null) {
                sites.removeIf(site -> pin.eager.equals(((Handle) site.bsmArgs[1]).getOwner()));
                if (sites.size() != pin.count - 1) return false;
            }

            int access = ACC_PRIVATE | ACC_STATIC | ACC_SYNTHETIC;
            var factory = new MethodNode(access, SELECT, FACTORIES, null, null);
            var erased = Type.getMethodType(SAM);
            factory.visitVarInsn(ILOAD, 0);
            factory.visitInvokeDynamicInsn("create", FACTORIES, META, erased,
                    new Handle(H_INVOKESTATIC, node.name, CREATE, DISPATCH, false), erased);
            factory.visitInsn(ARETURN);
            factory.visitMaxs(1, 1);

            var create = new MethodNode(access, CREATE, DISPATCH, null, null);
            var labels = new Label[sites.size()];
            for (int i = 0; i < labels.length; i++) labels[i] = new Label();
            var bad = new Label();
            create.visitVarInsn(ILOAD, 0);
            create.visitTableSwitchInsn(0, labels.length - 1, bad, labels);
            for (int i = 0; i < labels.length; i++) {
                var site = sites.get(i);
                branch(create, labels[i]);
                invoke(create, site, SCREEN, 1);
                method.instructions.insertBefore(site, new IntInsnNode(SIPUSH, i));
                method.instructions.set(site, new MethodInsnNode(INVOKESTATIC, node.name, SELECT, FACTORIES, false));
            }
            branch(create, bad);
            create.visitTypeInsn(NEW, "java/lang/AssertionError");
            create.visitInsn(DUP);
            create.visitMethodInsn(INVOKESPECIAL, "java/lang/AssertionError", "<init>", "()V", false);
            create.visitInsn(ATHROW);
            create.visitMaxs(4, 4);
            node.methods.add(factory);
            node.methods.add(create);
            return true;
        }

        private static void branch(MethodNode method, Label label) {
            method.visitLabel(label);
            Object[] locals = {INTEGER, "net/minecraft/world/inventory/AbstractContainerMenu",
                    "net/minecraft/world/entity/player/Inventory", "net/minecraft/network/chat/Component"};
            method.visitFrame(F_NEW, locals.length, locals, 0, null);
        }
    }
}
