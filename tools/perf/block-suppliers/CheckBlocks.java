import com.cybersicilian.exile_core.compat.RegistrySuppliers;
import com.cybersicilian.exile_core.mixin.compat.CompatMixinPlugin;
import java.lang.management.ManagementFactory;
import java.nio.file.*;
import java.util.*;
import java.lang.invoke.*;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.BasicVerifier;
import org.objectweb.asm.util.Textifier;
import org.objectweb.asm.util.TraceMethodVisitor;
import static org.objectweb.asm.Opcodes.*;

/** Exercise installed constructor linkage, without initializing mod registries or creating real entities. */
public final class CheckBlocks extends ClassLoader {
    private record Family(String key, String base, String factory, String first, String second) {}
    private static final String STRUCTURE = "net/minecraft/world/level/levelgen/structure/";
    private static final Family FAMILY = switch (System.getProperty("test.family","blocks")) {
        case "blocks" -> new Family("block", "net/minecraft/world/level/block/entity/BlockEntity",
                "net/minecraft/world/level/block/entity/BlockEntityType$BlockEntitySupplier",
                "net/minecraft/core/BlockPos", "net/minecraft/world/level/block/state/BlockState");
        case "entities" -> new Family("entity", "net/minecraft/world/entity/Entity",
                "net/minecraft/world/entity/EntityType$EntityFactory",
                "net/minecraft/world/entity/EntityType", "net/minecraft/world/level/Level");
        case "pieces" -> new Family("piece", STRUCTURE+"StructurePiece", STRUCTURE+"pieces/StructurePieceType",
                STRUCTURE+"pieces/StructurePieceSerializationContext", "net/minecraft/nbt/CompoundTag");
        default -> throw new IllegalArgumentException("unknown factory family");
    };
    private static final boolean ENTITIES = FAMILY.key.equals("entity");
    private static final boolean PIECES = FAMILY.key.equals("piece");
    static final String CUSTOM = PIECES ? "twilightforest/world/components/structures/TwilightJigsawPiece" : null;
    static final String METHOD = PIECES ? "load" : "create";
    private static final String MIXIN = "com.cybersicilian.exile_core.mixin.compat.registry."
            + Character.toUpperCase(FAMILY.key.charAt(0)) + FAMILY.key.substring(1) + "SuppliersMixin";
    private static final String FLAG = "exilecraft.experiment." + FAMILY.key + "Suppliers";
    private static final String PREFIX = "exile$" + FAMILY.key + "Factory$";
    static final String BASE = FAMILY.base, INTERFACE = FAMILY.factory, POS = FAMILY.first, STATE = FAMILY.second;
    private static final String FACTORY = "L" + INTERFACE + ";";
    private static final String ARGS="(L"+POS+";L"+STATE+";)";
    private static final String SAM=ARGS+"L"+BASE+";";
    private static final List<Object> registered=new ArrayList<>();
    private static final List<String> expected=new ArrayList<>();
    public static void register(Object factory) { registered.add(factory); }

    private static void install(String id, String version) {
        LoadingModList.installed.put(id, new ModFileInfo(List.of(CheckOptimizationOptions.mod(id, version))));
    }

    private static void setup(List<String> rows, boolean patch) {
        LoadingModList.installed = new HashMap<>();
        var plugin = new CompatMixinPlugin();
        for (var row : rows) {
            var a = row.split("\t");
            String name = a[0].replace('/', '.'), id = a[1];
            System.clearProperty("exilecraft.experiment.shared");
            System.setProperty("exilecraft.compact", "true");
            System.setProperty(FLAG, "true");
            install("neoforge", "21.1.267");
            LoadingModList.installed.remove(id);
            assert !plugin.shouldApplyMixin(name, MIXIN);
            install(id, "0.0.0");
            assert !plugin.shouldApplyMixin(name, MIXIN);
            install(id, a[2]);
            assert plugin.shouldApplyMixin(name, MIXIN) : row;
            assert !plugin.shouldApplyMixin(name + "Wrong", MIXIN);
            install("neoforge", "21.1.268");
            assert !plugin.shouldApplyMixin(name, MIXIN);
            install("neoforge", "21.1.267");
            System.setProperty("exilecraft.compact", "false");
            assert !plugin.shouldApplyMixin(name, MIXIN);
            System.setProperty("exilecraft.experiment.shared", "true");
            assert plugin.shouldApplyMixin(name, MIXIN);
            System.clearProperty(FLAG);
            assert !plugin.shouldApplyMixin(name, MIXIN);
            for (var key : List.of("entity", "piece", "block")) {
                if (key.equals(FAMILY.key)) continue;
                String other = "exilecraft.experiment." + key + "Suppliers";
                System.setProperty(other, "true");
                assert !plugin.shouldApplyMixin(name, MIXIN);
                System.clearProperty(other);
            }
        }
        boolean compact = !Boolean.getBoolean("test.standard");
        System.setProperty("exilecraft.compact", Boolean.toString(compact));
        System.setProperty("exilecraft.experiment.shared", Boolean.toString(!compact));
        System.setProperty(FLAG, Boolean.toString(patch));
    }

    private static ClassNode node(byte[] bytes) {
        var node=new ClassNode();
        new ClassReader(bytes).accept(node,ClassReader.EXPAND_FRAMES);
        return node;
    }

    private static boolean selected(AbstractInsnNode op) {
        if (!(op instanceof InvokeDynamicInsnNode site) || !site.desc.equals("()"+FACTORY)
                || !(site.bsmArgs[1] instanceof Handle h) || h.getTag()!=H_NEWINVOKESPECIAL) return false;
        String typed=site.bsmArgs[2].toString();
        return typed.equals(SAM) || typed.equals(ARGS+"L"+h.getOwner()+";");
    }

    private static MethodNode target(ClassNode n) {
        return n.methods.stream().filter(m->m.name.equals(n.name.endsWith("/EAESingletons")?"init":"<clinit>"))
                .filter(m->Arrays.stream(m.instructions.toArray()).anyMatch(CheckBlocks::selected)).findFirst().orElseThrow();
    }
    private static List<InvokeDynamicInsnNode> sites(MethodNode m) {
        var result=new ArrayList<InvokeDynamicInsnNode>();
        for(var op:m.instructions) if(selected(op)) result.add((InvokeDynamicInsnNode)op);
        return result;
    }
    private static String trace(MethodNode m) {
        var text=new Textifier();
        m.instructions.accept(new TraceMethodVisitor(text));
        return text.getText().toString();
    }
    private static boolean transform(ClassNode node) {
        if (PIECES) return RegistrySuppliers.Pieces.apply(node);
        return ENTITIES ? RegistrySuppliers.Entities.apply(node) : RegistrySuppliers.BlockEntities.apply(node);
    }

    private static void guards(byte[] bytes) {
        for(int i=0;i<8;i++) {
            var n=node(bytes);
            var m=target(n);
            var site=sites(m).getLast();
            switch(i) {
                case 0 -> site.name="changed";
                case 1 -> site.bsmArgs[2]=Type.getMethodType("()V");
                case 2 -> site.bsmArgs[0]=Type.getMethodType("()V");
                case 3 -> site.desc="(I)"+FACTORY;
                case 4 -> n.name+="Other";
                case 5 -> m.name="wrongMethod";
                case 6 -> n.methods.add(new MethodNode(ACC_STATIC, PREFIX+"select0", "()V", null, null));
                case 7 -> {
                    if (ENTITIES || PIECES) {
                        var copy = sites(m).stream().filter(x -> !x.bsmArgs[1].equals(site.bsmArgs[1])).findFirst().orElseThrow();
                        site.bsmArgs = copy.bsmArgs.clone();
                        break;
                    }
                    if (!n.name.equals("dev/shadowsoffire/apotheosis/Apoth$Tiles")) continue;
                    var boss=sites(m).stream().filter(x -> ((Handle)x.bsmArgs[1]).getOwner()
                            .endsWith("$BossSpawnerTile")).findFirst().orElseThrow();
                    // Same number of well-formed constructors but the required eager one has changed.
                    var replacement=sites(m).stream().filter(x -> x != boss).findFirst().orElseThrow();
                    boss.bsmArgs=replacement.bsmArgs.clone();
                }
            }
            int count=n.methods.size();
            String original=trace(m);
            assert !transform(n);
            assert count==n.methods.size() && original.equals(trace(m));
        }
    }

    private static final Set<String> eager=new TreeSet<>();
    private static int groups, eagerSites, custom;
    private static final List<Integer> widths=new ArrayList<>();

    // Extract factory expressions without running arbitrary mod setup. Preserve the actual generated
    // helpers, including NEW instructions. A separate method resolves each real handle without invoking it.
    private static byte[] isolate(ClassNode source,ClassNode woven,int count,boolean patch) throws Exception {
        var from=target(source);
        var sites=sites(from);
        assert sites.size()==count : source.name;
        var m=woven.methods.stream().filter(x->x.name.equals(from.name)&&x.desc.equals(from.desc)).findFirst().orElseThrow();
        new Analyzer<>(new BasicVerifier()).analyze(woven.name,m);
        var writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);
        writer.visit(V21,ACC_PUBLIC,source.name,null,"java/lang/Object",null);
        var init=new MethodNode(ACC_STATIC,"<clinit>","()V",null,null);
        int index=0, emitted=0;
        var deferred=new ArrayList<InvokeDynamicInsnNode>();
        for(var op:m.instructions.toArray()) {
            if(op instanceof MethodInsnNode call && call.name.startsWith(PREFIX+"select")) {
                assert patch && call.owner.equals(woven.name);
                var slot=(IntInsnNode)op.getPrevious();
                int pos=deferred.size();
                assert slot.operand==pos%96 && call.name.equals(PREFIX+"select"+pos/96);
                deferred.add(sites.get(index));
                init.instructions.add(slot.clone(null));
                init.instructions.add(call.clone(null));
                m.instructions.remove(slot);
                m.instructions.set(op,sites.get(index++).clone(null));
            } else if (selected(op)) {
                if(patch) {
                    eager.add(((Handle)((InvokeDynamicInsnNode)op).bsmArgs[1]).getOwner());
                    eagerSites++;
                }
                init.instructions.add(op.clone(null));
                index++;
            } else if (PIECES && op instanceof InvokeDynamicInsnNode loader && loader.desc.equals("()"+FACTORY)) {
                // Twilight Forest has one extra custom static deserializer. Keep its real linkage in both runs.
                var handle=(Handle)loader.bsmArgs[1];
                assert handle.getTag()==H_INVOKESTATIC && handle.getName().equals("defaultDeserialize");
                assert handle.getOwner().equals(CUSTOM);
                init.instructions.add(loader.clone(null));
                init.visitInsn(POP);
                custom++;
                continue;
            } else continue;
            init.visitMethodInsn(INVOKESTATIC,"CheckBlocks","register","(Ljava/lang/Object;)V",false);
        }
        assert trace(from).equals(trace(m)) : source.name;
        for (var method:woven.methods) if(method.name.startsWith(PREFIX)) {
            new Analyzer<>(new BasicVerifier()).analyze(woven.name,method);
            for (var op:method.instructions) {
                if(!(op instanceof TypeInsnNode type) || type.getOpcode()!=NEW || type.desc.equals("java/lang/AssertionError")) continue;
                var ctor=(Handle)deferred.get(emitted++).bsmArgs[1];
                assert ctor.getOwner().equals(type.desc) && op.getNext().getOpcode()==DUP;
                var first=(VarInsnNode)op.getNext().getNext();
                var second=(VarInsnNode)first.getNext();
                assert first.getOpcode()==ALOAD && first.var==1 && second.getOpcode()==ALOAD && second.var==2;
                var call=(MethodInsnNode)second.getNext();
                assert call.getOpcode()==INVOKESPECIAL && call.owner.equals(type.desc) && call.name.equals("<init>");
                assert call.desc.equals(ctor.getDesc()) && call.getNext().getOpcode()==CHECKCAST;
                assert ((TypeInsnNode)call.getNext()).desc.equals(BASE) && call.getNext().getNext().getOpcode()==ARETURN;
            }
            method.accept(writer);
        }
        assert index==count && emitted==deferred.size();
        groups+=Math.ceilDiv(deferred.size(),96);
        init.visitInsn(RETURN);
        init.accept(writer);
        var link=writer.visitMethod(ACC_PUBLIC|ACC_STATIC,"resolve","(I)Ljava/lang/invoke/MethodHandle;",null,null);
        link.visitCode();
        var labels=new Label[count];
        for(int i=0;i<count;i++) labels[i]=new Label();
        link.visitVarInsn(ILOAD,0);
        link.visitTableSwitchInsn(0,count-1,labels[0],labels);
        for (int i=0;i<count;i++) {
            var ctor=(Handle)sites.get(i).bsmArgs[1];
            expected.add(ctor.getOwner());
            link.visitLabel(labels[i]);
            link.visitFrame(F_SAME,0,null,0,null);
            link.visitLdcInsn(ctor);
            link.visitInsn(ARETURN);
        }
        link.visitMaxs(0,0);
        link.visitEnd();
        widths.add(count);
        writer.visitEnd();
        return writer.toByteArray();
    }

    private static void applyAccess(String file, String type, String method) throws Exception {
        String rule = "public-f " + type.replace('/', '.') + " " + method;
        assert Files.readString(Path.of(file)).equals(rule);
        try (var in = getSystemResourceAsStream(type + ".class")) {
            var target = node(in.readAllBytes());
            var methods = target.methods.stream().filter(m -> rule.endsWith(" " + m.name + m.desc)).toList();
            assert methods.size() == 1 && methods.getFirst().access == (ACC_PUBLIC | ACC_FINAL);
            methods.getFirst().access &= ~ACC_FINAL;
            var writer = new ClassWriter(0);
            target.accept(writer);
            var output = Path.of(type + ".class");
            Files.createDirectories(output.getParent());
            Files.write(output, writer.toByteArray());
        }
    }

    public static void main(String[] args) throws Throwable {
        if (args[0].equals("access")) {
            if (PIECES) return;
            applyAccess("access", "net/minecraft/world/entity/Entity",
                    "setRemoved(Lnet/minecraft/world/entity/Entity$RemovalReason;)V");
            if (ENTITIES) applyAccess("dimensions", "net/minecraft/world/entity/LivingEntity",
                    "getDimensions(Lnet/minecraft/world/entity/Pose;)Lnet/minecraft/world/entity/EntityDimensions;");
            return;
        }
        boolean patch=args[0].equals("patch");
        var rows=Files.readAllLines(Path.of("targets"));
        setup(rows,patch);
        var transformer=OfflineMixin.start("blocks.json");
        var files=new LinkedHashMap<String,byte[]>();
        for(var row:rows) {
            var pin=row.split("\t");
            var owner=pin[0].replace('/','.');
            byte[] bytes;
            try(var stream=getSystemResourceAsStream(pin[0]+".class")) { bytes=stream.readAllBytes(); }
            guards(bytes);
            var woven=node(transformer.transformClassBytes(owner,owner,bytes));
            if(patch) assert !transform(woven);
            files.put(owner,isolate(node(bytes),woven,Integer.parseInt(pin[3]),patch));
        }
        Files.write(Path.of("targets-"+args[0]),expected);
        if(patch) Files.write(Path.of("eager"),eager);
        if(!Boolean.getBoolean("test.cold")) {
            for(String name:List.of(BASE,POS,STATE)) Class.forName(name.replace('/','.'),false,CheckBlocks.class.getClassLoader()).getDeclaredConstructors();
        }
        var owners = new TreeSet<String>();
        files.keySet().forEach(name -> owners.add(name.replace('.', '/')));
        if (PIECES) {
            assert custom == 1 && AttributeLinks.collect(expected, owners).isEmpty();
            if (patch) assert eagerSites == 8 && groups == 4;
        }
        var links = ENTITIES ? AttributeLinks.collect(expected, owners) : Set.<String>of();
        if (ENTITIES) {
            var living = Living.targets(expected);
            Files.write(Path.of("living-" + args[0]), living);
            links.addAll(living);
            if (patch) {
                assert eager.containsAll(links) : "early targets deferred";
                assert eagerSites == 274 && groups == 9;
            }
            Files.write(Path.of("links-" + args[0]), links);
        }
        var meta=ManagementFactory.getMemoryPoolMXBeans().stream().filter(p->p.getName().equals("Metaspace")).findFirst().orElseThrow();
        var classes=ManagementFactory.getClassLoadingMXBean();
        var clock=ManagementFactory.getThreadMXBean();
        var loader=new CheckBlocks();
        var probes=new ArrayList<MethodHandle>();
        System.out.println("BEGIN");
        long before=meta.getUsage().getUsed(), start=clock.getCurrentThreadCpuTime(), loaded=classes.getTotalLoadedClassCount();
        for(var entry:files.entrySet()) {
            byte[] body=entry.getValue();
            var type=loader.defineClass(entry.getKey(),body,0,body.length);
            Class.forName(type.getName(),true,loader);
            probes.add(MethodHandles.publicLookup().findStatic(type,"resolve",MethodType.methodType(MethodHandle.class,int.class)));
        }
        long cpu=clock.getCurrentThreadCpuTime()-start;
        long used=meta.getUsage().getUsed()-before, delta=classes.getTotalLoadedClassCount()-loaded;
        System.out.println("REGISTERED");
        long early = used;
        if (ENTITIES) {
            for (var name : links) Class.forName(name.replace('/', '.'), false, CheckBlocks.class.getClassLoader());
            early = meta.getUsage().getUsed() - before;
            System.out.println("ATTRIBUTES");
        }
        int n=expected.size();
        assert registered.size()==n;
        var times=new long[n];
        var repeats=new long[n];
        int k=0;
        boolean reverse=Boolean.getBoolean("test.cold");
        for(int i=0;i<probes.size();i++) {
            int group=reverse?probes.size()-1-i:i;
            var probe=probes.get(group);
            for(int j=0;j<widths.get(group);j++,k++) {
                int ordinal=reverse?n-1-k:k;
                int slot=reverse?widths.get(group)-1-j:j;
                long at=clock.getCurrentThreadCpuTime();
                var handle=(MethodHandle)probe.invokeExact(slot);
                times[k]=clock.getCurrentThreadCpuTime()-at;
                long again=clock.getCurrentThreadCpuTime();
                var second=(MethodHandle)probe.invokeExact(slot);
                repeats[k]=clock.getCurrentThreadCpuTime()-again;
                assert second==handle;
                assert handle.type().returnType().getName().replace('.','/').equals(expected.get(ordinal));
                if(times[k]>2000000) System.out.println("HOT "+expected.get(ordinal)+" "+times[k]);
            }
        }
        System.out.println("END");
        long full=meta.getUsage().getUsed()-before;
        var kinds=new HashSet<Class<?>>();
        for(var item:registered) kinds.add(item.getClass());
        assert kinds.size()==(patch?groups+eagerSites:n);
        Arrays.sort(times);
        Arrays.sort(repeats);
        System.out.println(String.format(Locale.ROOT,"WARM %s resolutionMs=%.3f repeatMs=%.3f maxRepeatMs=%.3f",
                args[0],Arrays.stream(times).sum()/1e6,Arrays.stream(repeats).sum()/1e6,repeats[n-1]/1e6));
        System.out.println(String.format(Locale.ROOT,"RESULT %s sites=%d classes=%d factories=%d meta=%d earlyMeta=%d allMeta=%d registerMs=%.2f p95Ms=%.3f maxMs=%.3f%n",
                args[0],n,delta,kinds.size(),used,early,full,cpu/1e6,times[(int)(n*0.95)]/1e6,times[n-1]/1e6));
        Dispatch.check(files,expected,registered);
    }
}
