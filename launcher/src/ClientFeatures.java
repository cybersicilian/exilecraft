package exile;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

import static exile.Optimization.*;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** A group owns whole verified files. No edits to mods, options.txt or player resource packs. */
final class ClientFeatures {
    static final String SUPPORT="META-INF/exilecraft/client-features-v1";
    private final Map<String,Pin> pins;
    private final Map<String,List<String>> dependencies;
    record Pin(String option,String sha512) {}
    private record Move(Path from,Path to) {}

    ClientFeatures(Map<String,Pin> pins) { this(pins,Map.of()); }

    private ClientFeatures(Map<String,Pin> pins, Map<String,List<String>> dependencies) {
        this.dependencies=Map.copyOf(dependencies);
        this.pins=Map.copyOf(pins);
        for(var entry:pins.entrySet()) {
            if(!entry.getKey().matches("[A-Za-z0-9_.+ \\[\\]-]+\\.jar") || !entry.getValue().sha512.matches("[0-9a-f]{128}"))
                throw new IllegalArgumentException("Invalid client file pin");
        }
    }

    static ClientFeatures catalog() throws IOException {
        var in=ClientFeatures.class.getResourceAsStream("/client-features.json");
        if(in==null) throw new IOException("Missing launcher feature catalog");
        var pins=new LinkedHashMap<String,Pin>();
        var expected=new HashSet<String>();
        for(var o:values()) if(o.rule==Rule.FEATURE) expected.add(o.key);
        expected.add("creativecore");
        var actual=new HashSet<String>();
        for(var entry:Release.parse(in,32768).entrySet()) {
            var data=entry.getValue().getAsJsonObject();
            String group=data.get("option").getAsString();
            pins.put(entry.getKey(),new Pin(group,data.get("sha512").getAsString()));
            actual.add(group);
        }
        if(!expected.equals(actual)) throw new IOException("Mismatched launcher feature catalog");
        var required=ClientFeatures.class.getResourceAsStream("/feature-dependencies.json");
        if(required==null) throw new IOException("Missing client dependency catalog");
        var deps=new LinkedHashMap<String,List<String>>();
        for(var entry:Release.parse(required,16384).entrySet()) {
            var files=new ArrayList<String>();
            for(var file:entry.getValue().getAsJsonArray()) {
                String name=file.getAsString();
                if(!name.endsWith(".jar") || name.contains("/") || name.contains("\\") || name.contains(":"))
                    throw new IOException("Invalid dependency name");
                files.add(name);
            }
            deps.put(entry.getKey(),List.copyOf(files));
        }
        return new ClientFeatures(pins,deps);
    }

    Set<String> names() { return pins.keySet(); }
    Set<String> required() {
        var all=new HashSet<String>();
        dependencies.values().forEach(all::addAll);
        return Set.copyOf(all);
    }
    static Path parked(Path game,String name) { return game.resolveSibling(".exilecraft-compact-"+name+".disabled"); }

    /** Resolve once, before registration, for both Prism and the official launcher. */
    record Plan(MemoryMode profile, Machine machine, Options options) {
        MemoryMode requested() { return profile.resolve(machine.ramMiB()); }
        boolean unknown() { return profile==MemoryMode.AUTO && machine.ramMiB()<=0; }
        HeapLimit limit(MemoryMode.Support support, int gib) {
            var selected=support.compact()?requested():MemoryMode.STANDARD;
            if (unknown() && gib==0) return new HeapLimit(selected,0);
            var flags=support.tuning()?options.resolve(profile,machine,support.features()):Flags.EMPTY;
            var heap=new HeapLimit(selected,selected==requested()?gib:0,flags);
            if (unknown() || !support.features()) return heap;
            return heap.benchmark(System.getProperty("exilecraft.trialHeapMiB"))
                    .diagnostics(System.getProperty("exilecraft.benchmarkNmt"));
        }
        boolean enabled(Optimization feature) { return options.enabled(feature,profile,machine); }
        boolean loaded(String key) {
            if(key.equals("creativecore")) return enabled(AMBIENCE) || enabled(ITEMS);
            for(var feature:values()) if(feature.key.equals(key)) return enabled(feature);
            throw new IllegalArgumentException(key);
        }

        JsonObject manifest(HeapLimit heap, boolean managed) throws IOException {
            return manifest(heap,managed,null);
        }
        JsonObject manifest(HeapLimit heap, boolean managed, Path game) throws IOException {
            var data=new JsonObject();
            data.addProperty("schema",1);
            if (game!=null) {
                Path receipt=game.resolveSibling(Instances.RECEIPT);
                if (Files.isRegularFile(receipt,NOFOLLOW_LINKS)) {
                    var build=Release.parse(Files.newInputStream(receipt),65536).get("sha256");
                    if (build!=null && build.isJsonPrimitive() && build.getAsString().matches("[a-f0-9]{64}"))
                        data.addProperty("buildSha256",build.getAsString());
                }
            }
            data.addProperty("profile",heap.mode().name());
            data.addProperty("heapMiB",heap.maxMiB());
            data.addProperty("managed",managed);
            data.addProperty("nativeMemoryTracking", heap.trackNative() ? "summary" : "off");
            data.addProperty("physicalMiB",machine.ramMiB());
            data.addProperty("threads",machine.threads());
            data.addProperty("gpuTier",machine.gpu().name());
            data.addProperty("dedicatedGpu",machine.dedicated());
            var states=new JsonObject();
            for(var o:values()) {
                var state=new JsonObject();
                state.addProperty("choice",options.choice(o).name());
                if (o.requires()!=null) state.addProperty("requires",o.requires().key);
                boolean active=enabled(o);
                if (o==HORIZONS && active && managed && game!=null) {
                    active=Files.isRegularFile(game.resolve("mods").resolve(CompactMod.pinned().name()),NOFOLLOW_LINKS);
                }
                state.addProperty("enabled",active);
                state.addProperty("kind",o.rule==Rule.FEATURE?"feature":"optimization");
                states.add(o.key,state);
            }
            data.add("options",states);
            return data;
        }
    }

    // Check the whole requested transaction before the first rename. On interruption the next
    // registration reconciles each pin from its actual location, including a partly moved group.
    Target.Registration configure(Target target, Path game, Plan plan, CompactMod.Register register) throws IOException {
        Path mods=game.resolve("mods");
        if(!Files.isDirectory(game,NOFOLLOW_LINKS) || !Files.isDirectory(mods,NOFOLLOW_LINKS))
            throw new IOException("Check the game and mods folders");
        for(var dep:dependencies.entrySet()) {
            if (!plan.loaded(dep.getKey())) continue;
            for(String name:dep.getValue()) if (!Files.isRegularFile(mods.resolve(name),NOFOLLOW_LINKS))
                throw new IOException("Missing dependency "+name+". Check this installation.");
        }
        var moves=new ArrayList<Move>();
        for(var entry:pins.entrySet()) {
            String name=entry.getKey();
            Pin pin=entry.getValue();
            Path active=mods.resolve(name), saved=parked(game,name);
            boolean want=plan.loaded(pin.option);
            Path here=want?active:saved, other=want?saved:active;
            if(Files.exists(here,NOFOLLOW_LINKS) && Files.exists(other,NOFOLLOW_LINKS))
                throw new IOException("Conflicting active and saved copies of "+name);
            if(Files.notExists(here,NOFOLLOW_LINKS) && Files.notExists(other,NOFOLLOW_LINKS)) {
                if(pin.option.equals("horizons") && plan.options.choice(HORIZONS)!=Choice.ON) continue; // optional even in a fresh .mrpack
                throw new IOException("Missing client feature "+name+". Check the installation.");
            }
            Path found=Files.exists(here,NOFOLLOW_LINKS)?here:other;
            if(!Files.isRegularFile(found,NOFOLLOW_LINKS) || !pin.sha512.equals(Release.sha(found,"SHA-512")))
                throw new IOException("Unexpected version of "+name+". No feature files were changed.");
            if(found.equals(other)) moves.add(new Move(other,here));
        }
        Deque<Move> moved=new ArrayDeque<>();
        try {
            if(!moves.isEmpty()) target.requireClosed();
            for(var move:moves) {
                Files.move(move.from,move.to);
                moved.push(move);
            }
            var outcome=register.run();
            if(outcome!=Target.Registration.MANAGED) {
                while(!moved.isEmpty()) {
                    var move=moved.pop();
                    Files.move(move.to,move.from);
                }
            }
            return outcome;
        } catch(IOException | RuntimeException failure) {
            for(var move:moved) {
                try { Files.move(move.to,move.from); }
                catch(IOException restore) { failure.addSuppressed(restore); }
            }
            throw failure;
        }
    }
}
