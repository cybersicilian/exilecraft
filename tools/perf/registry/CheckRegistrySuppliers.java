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
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.BasicVerifier;
import static org.objectweb.asm.Opcodes.*;

/** Java 21. Keep the actual linkage, registration order and typed targets.
 * Replace registry writes and game constructors with observable callbacks in an isolated loader. */
public final class CheckRegistrySuppliers extends ClassLoader {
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

    private static boolean registration(AbstractInsnNode op) {
        return op instanceof MethodInsnNode call && call.name.equals("register")
                && call.owner.startsWith("net/neoforged/neoforge/registries/DeferredRegister$");
    }

    private static byte[] isolate(ClassNode node) {
        // Copy the original key, supplier creation and target for every typed register call.
        var writer = new ClassWriter(0);
        writer.visit(V21,ACC_PUBLIC,node.name,null,"java/lang/Object",null);
        var start = writer.visitMethod(ACC_STATIC,"<clinit>","()V",null,null);
        start.visitCode();
        for (var m : node.methods) {
            if (m.name.equals("<clinit>")) {
                for (var op : m.instructions) if (registration(op)) {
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

    private static void gates(List<String> entries, boolean patch) {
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
            assert plugin.shouldApplyMixin(target,MIXIN);
            assert !plugin.shouldApplyMixin(target+"Changed",MIXIN);
            install(neo,"21.1.268");
            assert !plugin.shouldApplyMixin(target,MIXIN);
            install(neo,"21.1.267");
            System.setProperty("exilecraft.compact","false");
            assert !plugin.shouldApplyMixin(target,MIXIN);
            System.setProperty("exilecraft.experiment.shared","true");
            assert plugin.shouldApplyMixin(target,MIXIN);
            System.clearProperty(FLAG);
            assert !plugin.shouldApplyMixin(target,MIXIN);
        }
        System.setProperty("exilecraft.compact",System.getProperty("test.compact","false"));
        if (Boolean.getBoolean("exilecraft.compact")) System.clearProperty("exilecraft.experiment.shared");
        if (patch) System.setProperty(FLAG,"true");
    }

    private static void bypass(ClassReader reader) {
        for(int i=0;i<4;i++) {
            var copy = new ClassNode();
            reader.accept(copy,0);
            var init = copy.methods.stream().filter(m->m.name.equals("<clinit>")).findFirst().orElseThrow();
            for(var op:init.instructions) if(registration(op)){
                var site=(InvokeDynamicInsnNode)op.getPrevious();
                switch(i){
                    case 0 -> site.name="different";
                    case 1 -> site.desc="(I)Ljava/util/function/Supplier;";
                    case 2 -> ((MethodInsnNode)op).desc="()V";
                    case 3 -> site.bsmArgs[2]=Type.getMethodType("()Ljava/lang/Object;");
                }
                break;
            }
            int n=copy.methods.size(), count=init.instructions.size();
            assert !RegistrySuppliers.apply(copy);
            assert copy.methods.size()==n && init.instructions.size()==count;
        }
    }

    public static void main(String[] args) throws Exception {
        if (!CheckRegistrySuppliers.class.desiredAssertionStatus()) throw new AssertionError("use -ea");
        boolean patch = args[0].equals("patch");
        var loader = new CheckRegistrySuppliers();
        var expectedKeys = new ArrayList<String>();
        var expectedCalls = new ArrayList<String>();
        var files = new LinkedHashMap<String,byte[]>();
        var entries=Files.readAllLines(Path.of("targets"));
        gates(entries,patch);
        var transformer=OfflineMixin.start("registry.json");
        for (String row : entries) {
            var target=row.split("\t")[0];
            byte[] original;
            try(var in=ClassLoader.getSystemResourceAsStream(target+".class")){original=in.readAllBytes();}
            var reader=new ClassReader(original);
            var node = new ClassNode();
            reader.accept(node,ClassReader.EXPAND_FRAMES);
            bypass(reader);
            for (var m : node.methods) if (m.name.equals("<clinit>")) {
                for (var op : m.instructions) if (registration(op)) {
                    var make=(InvokeDynamicInsnNode)op.getPrevious();
                    expectedKeys.add((String)((LdcInsnNode)make.getPrevious()).cst);
                    expectedCalls.add(node.name+"/"+((Handle)make.bsmArgs[1]).getName());
                }
            }
            String owner = target.replace('/','.');
            var woven = new ClassNode();
            var bytes = transformer.transformClassBytes(owner,owner,original);
            new ClassReader(bytes).accept(woven,ClassReader.EXPAND_FRAMES);
            assert woven.methods.stream().filter(m->m.name.startsWith("exile$registry")).count()==(patch?2:0) : owner;
            for (var m : woven.methods)
                if (m.name.equals("<clinit>") || m.name.startsWith("exile$registry"))
                    new Analyzer<>(new BasicVerifier()).analyze(woven.name,m);
            if (patch) assert !RegistrySuppliers.apply(woven);
            files.put(owner,isolate(woven));
        }
        var meta = ManagementFactory.getMemoryPoolMXBeans().stream()
                .filter(p->p.getName().equals("Metaspace")).findFirst().orElseThrow();
        var classes=ManagementFactory.getClassLoadingMXBean();
        var thread=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
        if (!thread.isCurrentThreadCpuTimeSupported()) throw new AssertionError();
        System.gc();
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
        assert registered.size()==8244 && files.size()==27;
        var identities=Collections.newSetFromMap(new IdentityHashMap<Supplier<?>,Boolean>());
        var implementations=new HashSet<Class<?>>();
        for(var f:registered){assert identities.add(f);implementations.add(f.getClass());}
        assert implementations.size()==(patch?27:8244);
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
        fail=true;
        try {registered.getLast().get();throw new AssertionError();}catch(IllegalStateException ex){assert ex==ERROR;}
        System.out.printf("%s entries=%d owners=%d supplierClasses=%d classes=%d meta=%d afterCalls=%d alloc=%d linkCpuMs=%.2f firstCpuMs=%.2f repeatCpuMs=%.2f%n",
                args[0],keys.size(),files.size(),implementations.size(),loaded,used,afterCalls,
                bytes,(linked-start)/1e6,first/1e6,(calls-first)/1e6);
    }
}
