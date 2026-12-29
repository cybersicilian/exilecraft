import com.cybersicilian.exile_core.compat.RegistrySuppliers;
import com.cybersicilian.exile_core.mixin.compat.CompatMixinPlugin;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import java.lang.management.ManagementFactory;
import java.nio.file.*;
import java.util.*;
import java.util.function.Supplier;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.util.Textifier;
import org.objectweb.asm.util.TraceMethodVisitor;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.BasicVerifier;
import static org.objectweb.asm.Opcodes.*;

/** Java 21. Keep the actual linkage, registration order and typed targets.
 * Replace registry writes and game constructors with observable callbacks in an isolated loader. */
public final class CheckRegistrySuppliers extends ClassLoader {
    private static final int WIDTH = 96;
    private static final List<Supplier<?>> registered = new ArrayList<>();
    private static final List<String> keys = new ArrayList<>(), bodies = new ArrayList<>();
    private static final IllegalStateException ERROR = new IllegalStateException("fixture");
    private static boolean fail;
    public static void add(String key, Supplier<?> callback) {
        registered.add(callback);
        keys.add(key);
    }
    public static void body(String name) {
        if (fail) throw ERROR;
        bodies.add(name);
    }

    // Independent selection from the installed class. Pick the largest homogeneous group
    // of literal registrations, regardless of the production target table.
    private record Group(int opcode, String receiver, String method, String contract, String result) {}
    private static Group group(String owner, AbstractInsnNode op) {
        if (!(op instanceof MethodInsnNode call) || !call.name.toLowerCase(Locale.ROOT).contains("register")
                || !call.desc.startsWith("(Ljava/lang/String;Ljava/util/function/Supplier;)")
                || !(op.getPrevious() instanceof InvokeDynamicInsnNode site)
                || !site.desc.equals("()Ljava/util/function/Supplier;")
                || !(site.getPrevious() instanceof LdcInsnNode key) || !(key.cst instanceof String)
                || site.bsmArgs.length != 3 || !(site.bsmArgs[1] instanceof Handle body)
                || !body.getOwner().equals(owner) || body.getTag() != H_INVOKESTATIC
                || !body.getName().startsWith("lambda$static$")
                || !body.getDesc().equals(site.bsmArgs[2].toString())
                || !(call.owner.equals("net/neoforged/neoforge/registries/DeferredRegister")
                        && (body.getDesc().startsWith("()Lnet/minecraft/") || body.getDesc().startsWith("()Lnet/neoforged/"))
                || body.getDesc().equals("()Lnet/minecraft/world/item/Item;")
                || body.getDesc().equals("()Lnet/minecraft/world/level/block/Block;"))) return null;
        return new Group(call.getOpcode(), call.owner, call.name, call.desc, body.getDesc());
    }

    private static MethodNode init(ClassNode node) {
        return node.methods.stream().filter(m -> m.name.equals("<clinit>")).findFirst().orElseThrow();
    }

    private static Group largest(ClassNode node) {
        var sizes = new LinkedHashMap<Group, Integer>();
        for (var op : init(node).instructions) {
            var selected = group(node.name, op);
            if (selected != null) sizes.merge(selected, 1, Integer::sum);
        }
        return Collections.max(sizes.entrySet(), Map.Entry.comparingByValue()).getKey();
    }

    private static boolean dispatch(AbstractInsnNode op) {
        return op instanceof MethodInsnNode call && call.name.startsWith("exile$registryFactory");
    }

    private static String trace(MethodNode method) {
        var text = new Textifier();
        method.instructions.accept(new TraceMethodVisitor(text));
        return text.getText().toString();
    }

    // Restore only the supplier expressions in the test copy. Everything else, including
    // skipped constructor references, mixed overloads and all keys, must be identical.
    private static void compare(ClassNode original, ClassNode woven, Group target, boolean patch) {
        var replacements = new ArrayList<InvokeDynamicInsnNode>();
        for (var op : init(original).instructions) if (target.equals(group(original.name, op)))
            replacements.add((InvokeDynamicInsnNode) op.getPrevious());
        var code = init(woven).instructions;
        int restored = 0;
        for (var op : code.toArray()) if (dispatch(op)) {
            var index = (IntInsnNode) op.getPrevious();
            assert index.operand == restored % WIDTH;
            assert ((MethodInsnNode) op).name.equals("exile$registryFactory" + (restored / WIDTH));
            code.remove(index);
            code.set(op, replacements.get(restored++).clone(new HashMap<>()));
        }
        assert restored == (patch ? replacements.size() : 0) : original.name;
        assert trace(init(original)).equals(trace(init(woven))) : original.name;
    }

    private static byte[] isolate(ClassNode node, Group selected, boolean patch) {
        // Copy the original key, supplier creation and target for every typed register call.
        var writer = new ClassWriter(0);
        writer.visit(V21,ACC_PUBLIC,node.name,null,"java/lang/Object",null);
        var start = writer.visitMethod(ACC_STATIC,"<clinit>","()V",null,null);
        start.visitCode();
        for (var m : node.methods) {
            if (m.name.equals("<clinit>")) {
                for (var op : m.instructions) if (patch ? dispatch(op.getPrevious()) : selected.equals(group(node.name, op))) {
                    var make = op.getPrevious();
                    var key = make.getPrevious();
                    if (make instanceof MethodInsnNode) key = key.getPrevious();
                    assert key instanceof LdcInsnNode;
                    for (var part = key; part != op; part = part.getNext()) part.accept(start);
                    start.visitMethodInsn(INVOKESTATIC,"CheckRegistrySuppliers","add",
                            "(Ljava/lang/String;Ljava/util/function/Supplier;)V",false);
                }
            } else if (m.name.startsWith("exile$registry")) m.accept(writer);
            else if (m.name.startsWith("lambda$static$") && m.desc.startsWith("()L")) {
                var target = writer.visitMethod(m.access,m.name,m.desc,null,null);
                target.visitCode();
                target.visitLdcInsn(node.name + "/" + m.name);
                target.visitMethodInsn(INVOKESTATIC,"CheckRegistrySuppliers","body","(Ljava/lang/String;)V",false);
                target.visitInsn(ACONST_NULL);
                target.visitInsn(ARETURN);
                target.visitMaxs(1,0);
                target.visitEnd();
            }
        }
        start.visitInsn(RETURN);
        start.visitMaxs(2,0);
        start.visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }

    private static final String MIXIN = "com.cybersicilian.exile_core.mixin.compat.registry.RegistrySuppliersMixin";
    private static final String FLAG = "exilecraft.experiment.registrySuppliers";

    private static void install(String mod, String version) {
        LoadingModList.installed.put(mod, new ModFileInfo(List.of(CheckOptimizationOptions.mod(mod,version))));
    }

    // Read the actual marker selected by the classpath. Nightly .8 covers
    // fewer classes. Its other callbacks still run through their stock sites.
    private static Set<String> marked(boolean packaged) throws Exception {
        var node = new ClassNode();
        try (var in = ClassLoader.getSystemResourceAsStream(MIXIN.replace('.', '/')+".class")) {
            new ClassReader(in).accept(node,ClassReader.SKIP_CODE);
        }
        var annotation = node.invisibleAnnotations.stream()
                .filter(a->a.desc.equals("Lorg/spongepowered/asm/mixin/Mixin;")).findFirst().orElseThrow();
        var names = (List<?>)annotation.values.get(annotation.values.indexOf("targets")+1);
        var result = new HashSet<String>();
        for (var name : names) result.add((String)name);
        assert result.size()==names.size();
        assert result.size()==(packaged?92:144);
        for (var type : List.of(RegistrySuppliers.class, CompatMixinPlugin.class)) {
            var location=type.getProtectionDomain().getCodeSource().getLocation();
            assert location.getPath().endsWith("/nightly.jar")==packaged : location;
        }
        return result;
    }

    private static void gates(List<String> entries, boolean patch, Set<String> marked) {
        LoadingModList.installed = new HashMap<>();
        var plugin = new CompatMixinPlugin();
        var neo = "neoforge";
        for (String row : entries) {
            var parts = row.split("\t");
            String target = parts[0].replace('/','.'), id = parts[1], version = parts[2];
            System.clearProperty("exilecraft.experiment.shared");
            System.setProperty("exilecraft.compact","true");
            System.setProperty(FLAG,"true");
            install(neo,"21.1.267");
            LoadingModList.installed.remove(id);
            assert !plugin.shouldApplyMixin(target,MIXIN);
            install(id,"0.0.0");
            assert !plugin.shouldApplyMixin(target,MIXIN);
            install(id,version);
            boolean supported=marked.contains(target);
            assert plugin.shouldApplyMixin(target,MIXIN)==supported;
            assert !plugin.shouldApplyMixin(target+"Changed",MIXIN);
            install(neo,"21.1.268");
            assert !plugin.shouldApplyMixin(target,MIXIN);
            install(neo,"21.1.267");
            System.setProperty("exilecraft.compact","false");
            assert !plugin.shouldApplyMixin(target,MIXIN);
            System.setProperty("exilecraft.experiment.shared","true");
            assert plugin.shouldApplyMixin(target,MIXIN)==supported;
            System.clearProperty(FLAG);
            assert !plugin.shouldApplyMixin(target,MIXIN);
        }
        System.setProperty("exilecraft.compact",System.getProperty("test.compact","false"));
        // Do not inherit the last missing-owner control's profile or option flags.
        System.setProperty("exilecraft.experiment.shared",Boolean.toString(!Boolean.getBoolean("exilecraft.compact")));
        System.setProperty(FLAG, Boolean.toString(patch));
    }

    private static void bypass(ClassReader reader, Group selected) {
        for(int i=0;i<8;i++) {
            var copy = new ClassNode();
            reader.accept(copy,0);
            var init = copy.methods.stream().filter(m->m.name.equals("<clinit>")).findFirst().orElseThrow();
            for(var op:init.instructions) if(selected.equals(group(copy.name, op))){
                var site=(InvokeDynamicInsnNode)op.getPrevious();
                switch(i){
                    case 0 -> site.name="different";
                    case 1 -> site.desc="(I)Ljava/util/function/Supplier;";
                    case 2 -> ((MethodInsnNode)op).desc="()V";
                    case 3 -> site.bsmArgs[2]=Type.getMethodType("()Ljava/lang/Object;");
                    case 4 -> init.instructions.set(site.getPrevious(), new InsnNode(ACONST_NULL));
                    case 5 -> ((MethodInsnNode)op).owner="changed/Other";
                    case 6 -> {
                        var body=(Handle)site.bsmArgs[1];
                        site.bsmArgs[1]=new Handle(body.getTag(), "changed/Other", body.getName(), body.getDesc(), false);
                    }
                    case 7 -> {
                        var body=(Handle)site.bsmArgs[1];
                        // A matching site count cannot compensate for a different result type.
                        String wrong="()Ljava/lang/String;";
                        site.bsmArgs[1]=new Handle(body.getTag(),body.getOwner(),body.getName(),wrong,false);
                        site.bsmArgs[2]=Type.getMethodType(wrong);
                    }
                }
                break;
            }
            int n=copy.methods.size(), count=init.instructions.size();
            assert !RegistrySuppliers.apply(copy);
            assert copy.methods.size()==n && init.instructions.size()==count;
        }
    }

    private static int distinctImplementations() {
        var identities=Collections.newSetFromMap(new IdentityHashMap<Supplier<?>,Boolean>());
        var implementations=new HashSet<Class<?>>();
        for(var f:registered) {
            assert identities.add(f);
            implementations.add(f.getClass());
        }
        return implementations.size();
    }

    public static void main(String[] args) throws Exception {
        if (!CheckRegistrySuppliers.class.desiredAssertionStatus()) throw new AssertionError("use -ea");
        boolean nightly=Boolean.getBoolean("test.nightly8");
        boolean enabled=!args[0].equals("stock");
        boolean packaged=nightly && !args[0].equals("patch");
        var marked=marked(packaged);
        var loader = new CheckRegistrySuppliers();
        var expectedKeys = new ArrayList<String>();
        var expectedCalls = new ArrayList<String>();
        var files = new LinkedHashMap<String,byte[]>();
        var entries=Files.readAllLines(Path.of("targets"));
        gates(entries,enabled,marked);
        var transformer=OfflineMixin.start("registry.json");
        int groups = 0, transformed = 0;
        for (String row : entries) {
            int beforeKeys = expectedKeys.size();
            var target=row.split("\t")[0];
            byte[] original;
            try(var in=ClassLoader.getSystemResourceAsStream(target+".class")){original=in.readAllBytes();}
            var reader=new ClassReader(original);
            var node = new ClassNode();
            reader.accept(node,ClassReader.EXPAND_FRAMES);
            var selected = largest(node);
            boolean patch=enabled && marked.contains(target.replace('/','.'));
            if (patch) bypass(reader, selected);
            for (var m : node.methods) if (m.name.equals("<clinit>")) {
                for (var op : m.instructions) if (selected.equals(group(node.name, op))) {
                    var make=(InvokeDynamicInsnNode)op.getPrevious();
                    expectedKeys.add((String)((LdcInsnNode)make.getPrevious()).cst);
                    expectedCalls.add(node.name+"/"+((Handle)make.bsmArgs[1]).getName());
                }
            }
            int groupCount = Math.ceilDiv(expectedKeys.size() - beforeKeys, WIDTH);
            int sites=expectedKeys.size()-beforeKeys;
            groups += patch ? groupCount : sites;
            if (patch) transformed+=sites;
            String owner = target.replace('/','.');
            var woven = new ClassNode();
            var bytes = transformer.transformClassBytes(owner,owner,original);
            new ClassReader(bytes).accept(woven,ClassReader.EXPAND_FRAMES);
            assert woven.methods.stream().filter(m->m.name.startsWith("exile$registry")).count()==(patch?2*groupCount:0) : owner;
            for (var m : woven.methods)
                if (m.name.equals("<clinit>") || m.name.startsWith("exile$registry"))
                    new Analyzer<>(new BasicVerifier()).analyze(woven.name,m);
            if (patch) assert !RegistrySuppliers.apply(woven);
            files.put(owner,isolate(woven, selected, patch));
            compare(node, woven, selected, patch);
        }
        var meta = ManagementFactory.getMemoryPoolMXBeans().stream()
                .filter(p->p.getName().equals("Metaspace")).findFirst().orElseThrow();
        var classes=ManagementFactory.getClassLoadingMXBean();
        var thread=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
        if (!thread.isCurrentThreadCpuTimeSupported()) throw new AssertionError();
        var memory=ManagementFactory.getMemoryMXBean();
        memory.getHeapMemoryUsage();
        System.gc();
        long heapBefore=memory.getHeapMemoryUsage().getUsed();
        long before=meta.getUsage().getUsed(), k=classes.getTotalLoadedClassCount();
        long alloc=thread.getCurrentThreadAllocatedBytes(), start=thread.getCurrentThreadCpuTime();
        for (var entry:files.entrySet()) {
            var bytes=entry.getValue();
            loader.defineClass(entry.getKey(),bytes,0,bytes.length);
            Class.forName(entry.getKey(),true,loader);
        }
        long linked=thread.getCurrentThreadCpuTime(), bytes=thread.getCurrentThreadAllocatedBytes()-alloc;
        long loaded=classes.getTotalLoadedClassCount()-k, used=meta.getUsage().getUsed()-before;
        assert keys.equals(expectedKeys) && bodies.isEmpty();
        assert registered.size()==(nightly?16694:17615) && files.size()==(nightly?141:144);
        int selectedSites=packaged?14778:registered.size();
        assert transformed==(enabled?selectedSites:0) : transformed;
        assert distinctImplementations()==groups;
        int expectedGroups=packaged?2114:nightly?252:263;
        assert groups==(enabled?expectedGroups:registered.size()) : groups;
        long calls=0, first=0;
        for(int pass=0;pass<2;pass++) {
            bodies.clear();
            long mark=thread.getCurrentThreadCpuTime();
            for(var f:registered)assert f.get()==null;
            calls+=thread.getCurrentThreadCpuTime()-mark;
            if(pass==0)first=calls;
            assert bodies.equals(expectedCalls);
        }
        long afterCalls=meta.getUsage().getUsed()-before;
        long[] later = new long[30];
        for (int pass=0; pass<later.length; pass++) {
            bodies.clear();
            long mark=thread.getCurrentThreadCpuTime();
            for (var f:registered) assert f.get()==null;
            later[pass]=thread.getCurrentThreadCpuTime()-mark;
            assert bodies.equals(expectedCalls);
        }
        long endMeta=meta.getUsage().getUsed()-before;
        // Hold the same input bytes and expected callback sequence across both GCs.
        // Keep validation sets in a separate frame so they cannot inflate this delta.
        System.gc();
        long retained=memory.getHeapMemoryUsage().getUsed()-heapBefore;
        java.lang.ref.Reference.reachabilityFence(loader);
        java.lang.ref.Reference.reachabilityFence(files);
        java.lang.ref.Reference.reachabilityFence(expectedCalls);
        java.lang.ref.Reference.reachabilityFence(expectedKeys);
        java.lang.ref.Reference.reachabilityFence(transformer);
        long shallow=0;
        for (var f:registered) shallow+=Sizes.size(f);
        System.out.printf("%s heapAfterGc=%d supplierBytes=%d transformed=%d%n",args[0],retained,shallow,transformed);
        Arrays.sort(later);
        System.out.printf(Locale.ROOT,"%s passes=3-32 medianMs=%.3f maxMs=%.3f meta=%d%n",
                args[0], (later[14]+later[15])/2e6, later[29]/1e6, endMeta);
        fail=true;
        try {registered.getLast().get();throw new AssertionError();}catch(IllegalStateException ex){assert ex==ERROR;}
        System.out.printf("%s entries=%d owners=%d supplierClasses=%d classes=%d meta=%d afterCalls=%d alloc=%d linkCpuMs=%.2f firstCpuMs=%.2f repeatCpuMs=%.2f%n",
                args[0],keys.size(),files.size(),groups,loaded,used,afterCalls,
                bytes,(linked-start)/1e6,first/1e6,(calls-first)/1e6);
    }
}
