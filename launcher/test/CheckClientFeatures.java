package exile;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import static exile.Optimization.*;
import static exile.Target.Registration.*;

final class CheckClientFeatures {
    static void run(Path root) throws Exception {
        var catalog=ClientFeatures.catalog();
        assert catalog.names().contains(CompactMod.pinned().name());
        assert catalog.names().size()==23;
        var hardware=new Machine(7999,12,Gpu.MEDIUM);
        var normal=new ClientFeatures.Plan(MemoryMode.STANDARD,hardware,Options.AUTO);
        var compact=new ClientFeatures.Plan(MemoryMode.AUTO,hardware,Options.AUTO);
        assert !compact.loaded("horizons") && normal.loaded("horizons");
        assert compact.loaded("iris") && compact.enabled(SHADERS);
        var light=Options.AUTO.with(LIGHT,Choice.ON);
        var lean=new ClientFeatures.Plan(MemoryMode.AUTO,hardware,light);
        assert lean.enabled(PACING) && lean.enabled(LIGHT) && !normal.enabled(PACING);
        assert !light.enabled(LIGHT, MemoryMode.STANDARD, hardware);
        assert !light.resolve(MemoryMode.COMPACT,hardware,false).flags().containsKey(LIGHT);
        assert light.resolve(MemoryMode.COMPACT,hardware).args().contains("optimize.lightEffects=true");
        assert light.resolve(MemoryMode.COMPACT,hardware).args().contains("optimize.title=false");
        assert !lean.enabled(SCOPE_PROBE) && !lean.enabled(LOCATIONS);
        for (var o : Optimization.values()) if (o.rule==Rule.FEATURE) {
            boolean skipped=Set.of(TITLE,PHYSICS,RAIN,PARTICLES,EXPLOSIONS).contains(o);
            assert lean.enabled(o)==(!skipped && compact.enabled(o)) : o;
            assert light.enabled(o,MemoryMode.STANDARD,hardware)==normal.enabled(o);
            assert light.with(o,Choice.ON).enabled(o,MemoryMode.COMPACT,hardware);
            assert !light.with(o,Choice.OFF).enabled(o,MemoryMode.COMPACT,hardware);
        }
        assert lean.enabled(SKINS) && lean.enabled(LAYERS);
        assert light.with(LAYERS,Choice.OFF).enabled(SKINS,MemoryMode.COMPACT,hardware);
        assert light.with(SKINS,Choice.OFF).enabled(LAYERS,MemoryMode.COMPACT,hardware);
        assert lean.loaded("creativecore") && lean.loaded("iris");
        var snapshotOff=Options.AUTO.with(FIRST,Choice.OFF).with(SNAPSHOTS,Choice.ON);
        var graph=new ClientFeatures.Plan(MemoryMode.COMPACT,hardware,snapshotOff)
                .manifest(new HeapLimit(MemoryMode.COMPACT,0),true).getAsJsonObject("options");
        assert graph.getAsJsonObject("punchySnapshots").get("requires").getAsString().equals("punchy");
        assert graph.getAsJsonObject("punchy").get("requires").getAsString().equals("firstPerson");
        assert !graph.getAsJsonObject("punchySnapshots").get("enabled").getAsBoolean();
        assert graph.getAsJsonObject("punchySnapshots").get("choice").getAsString().equals("ON");
        assert !graph.getAsJsonObject("firstPerson").has("requires");
        assert compact.loaded("creativecore");
        var off=Options.AUTO.with(IRIS,Choice.OFF).with(AMBIENCE,Choice.OFF);
        assert new ClientFeatures.Plan(MemoryMode.AUTO,hardware,off).loaded("creativecore");
        var reduced=new ClientFeatures.Plan(MemoryMode.AUTO,hardware,off.with(ITEMS,Choice.OFF));
        assert !reduced.loaded("creativecore");
        var json=reduced.manifest(new HeapLimit(MemoryMode.COMPACT,0),true);
        assert json.get("profile").getAsString().equals("COMPACT");
        assert !json.getAsJsonObject("options").getAsJsonObject("iris").get("enabled").getAsBoolean();
        for(var profile:List.of(MemoryMode.COMPACT,MemoryMode.STANDARD)) {
            assert ATLAS_ROWS.rule==Rule.EXPERIMENTAL;
            for(var feature:Optimization.values()) {
                if(feature.rule!=Rule.EXPERIMENTAL) continue;
                assert !Options.AUTO.enabled(feature,profile,hardware);
                assert !Options.AUTO.resolve(profile,hardware).flags().containsKey(feature);
                var requested=Options.AUTO.with(feature,Choice.ON);
                if (feature==LIGHT && profile==MemoryMode.STANDARD)
                    assert !requested.resolve(profile,hardware).flags().containsKey(feature);
                else assert requested.resolve(profile,hardware).flags().get(feature);
                assert !requested.resolve(profile,hardware,false).flags().containsKey(feature);
            }
            var furniture=Options.AUTO.with(DECO,Choice.OFF).with(DECO_QUADS,Choice.ON);
            assert !furniture.enabled(DECO_FACES,profile,hardware);
            assert !furniture.enabled(DECO_QUADS,profile,hardware);
            assert furniture.with(DECO,Choice.AUTO).enabled(DECO_QUADS,profile,hardware);
        }
        var prism=Files.createDirectory(root.resolve("Feature Prism"));
        Files.writeString(prism.resolve("prismlauncher.cfg"),"");
        for(var t:List.of(Check.official(root.resolve("Feature MC")),new Target(prism,null,()->false))) {
            var dir=Files.createDirectories(t.root().resolve("build/.minecraft/mods"));
            var game=dir.getParent();
            var pins=new LinkedHashMap<String,ClientFeatures.Pin>();
            for(String name:List.of("iris.jar","bridge.jar","lunar-support.jar","creative.jar","ambient.jar","item.jar")) {
                String key=switch(name) {
                    case "creative.jar" -> "creativecore";
                    case "ambient.jar" -> "ambience";
                    case "item.jar" -> "items";
                    default -> "iris";
                };
                pins.put(name,new ClientFeatures.Pin(key,Release.sha(Files.writeString(dir.resolve(name),name),"SHA-512")));
            }
            Path unrelated=Files.writeString(dir.resolve("content.jar"),"unique gameplay");
            var group=new ClientFeatures(pins);
            var iris=dir.resolve("iris.jar");
            var saved=ClientFeatures.parked(game,"iris.jar");
            assert group.configure(t,game,reduced,()->CUSTOM)==CUSTOM;
            assert Files.exists(iris);
            try {
                group.configure(t,game,reduced,()->{throw new IOException("register failed");});
                throw new AssertionError();
            } catch(IOException expected) { assert expected.getMessage().equals("register failed"); }
            for(String name:pins.keySet()) assert Files.readString(dir.resolve(name)).equals(name);
            var busy=new Target(t.root(),t.profiles(),()->true);
            try { group.configure(busy,game,reduced,()->MANAGED); throw new AssertionError(); }
            catch(IOException expected) { assert expected.getMessage().contains("Close Minecraft"); }
            group.configure(t,game,reduced,()->MANAGED);
            group.configure(t,game,reduced,()->MANAGED);
            for(String name:pins.keySet()) {
                assert Files.notExists(dir.resolve(name));
                assert Files.readString(ClientFeatures.parked(game,name)).equals(name);
            }
            Files.writeString(iris,"player copy");
            try { group.configure(t,game,normal,()->MANAGED); throw new AssertionError(); }
            catch(IOException expected) { assert expected.getMessage().contains("Conflicting"); }
            assert Files.readString(iris).equals("player copy");
            Files.delete(iris);
            Files.writeString(saved,"edit");
            try { group.configure(t,game,normal,()->MANAGED); throw new AssertionError(); }
            catch(IOException expected) { assert expected.getMessage().contains("Unexpected"); }
            assert Files.notExists(dir.resolve("bridge.jar"));
            Files.writeString(saved,"iris.jar");
            group.configure(t,game,normal,()->MANAGED);
            for(String name:pins.keySet()) assert Files.readString(dir.resolve(name)).equals(name);
            assert Files.readString(unrelated).equals("unique gameplay");
        }
        String fixture=System.getenv("EXILE_TEST_FEATURE_GAME");
        if(fixture!=null) checkRelease(root,catalog,Path.of(fixture));
        System.out.println("PASS feature pins, shader group, dependency closure, failure rollback, idempotence and restore");
    }

    // Run the actual registration code with fixed hardware. No dependence on the test host's RAM.
    private static void hardwareTransitions(Target target,Instances.Installed a,Path settings,
                                            Path report,Path dh) throws Exception {
        var small=new Machine(8192,12,Gpu.MEDIUM,true);
        var shared=new Machine(7904,2,Gpu.MEDIUM,false);
        var unknown=new Machine(0,0);
        var large=new Machine(32768,16,Gpu.HIGH,true);
        var t=target.withMemory(MemoryMode.AUTO);
        var game=a.game();
        assert t.register(game,a.id(),a.title(),null,small)==MANAGED;
        var data=Release.parse(Files.newInputStream(report),32768);
        assert data.get("managed").getAsBoolean() && data.get("profile").getAsString().equals("COMPACT");
        assert data.get("heapMiB").getAsInt()==4096 && data.get("physicalMiB").getAsInt()==8192;
        assert data.get("dedicatedGpu").getAsBoolean();
        var states=data.getAsJsonObject("options");
        assert !states.getAsJsonObject("mips").get("enabled").getAsBoolean();
        assert states.getAsJsonObject("textures").get("enabled").getAsBoolean();
        assert !states.getAsJsonObject("horizons").get("enabled").getAsBoolean() && Files.notExists(dh);
        String compact=Files.readString(settings);
        var cacheView=Check.official(Files.createTempDirectory(report.getParent().getParent(),"cache-view"));
        var previous=Files.readString(report);
        Check.reuseOnly(cacheView.withMemory(MemoryMode.STANDARD),game);
        assert Files.notExists(dh) && Files.readString(report).equals(previous);
        assert compact.contains(target.prism()?"MaxMemAlloc=4096":"-Xmx4G");
        assert compact.contains("exilecraft.compact=true") && compact.contains("optimize.mips=false");
        assert compact.contains("-XX:ActiveProcessorCount=4");
        assert t.register(game,a.id(),a.title(),null,unknown)==UNDETECTED;
        assert Files.readString(settings).equals(compact) && Files.notExists(dh);
        assert !Release.parse(Files.newInputStream(report),32768).get("managed").getAsBoolean();

        assert t.register(game,a.id(),a.title(),null,shared)==MANAGED;
        String slow=Files.readString(settings);
        assert slow.contains("exilecraft.compact=true") && !slow.contains("optimize.mips=false");
        assert !slow.contains("-XX:ActiveProcessorCount=4");
        data=Release.parse(Files.newInputStream(report),32768);
        assert !data.get("dedicatedGpu").getAsBoolean() && data.get("threads").getAsInt()==2;
        assert data.getAsJsonObject("options").getAsJsonObject("mips").get("enabled").getAsBoolean();

        var overrides=Options.AUTO.with(HORIZONS,Choice.ON).with(MIPS,Choice.ON).with(TEXTURES,Choice.OFF);
        var fixed=t.withOptions(overrides).withHeap(5);
        assert fixed.register(game,a.id(),a.title(),null,small)==MANAGED;
        String manual=Files.readString(settings);
        assert manual.contains(target.prism()?"MaxMemAlloc=5120":"-Xmx5G") && Files.exists(dh);
        assert !manual.contains("optimize.mips=false") && manual.contains("optimize.textures=false");
        data=Release.parse(Files.newInputStream(report),32768);
        assert data.get("heapMiB").getAsInt()==5120;
        states=data.getAsJsonObject("options");
        assert states.getAsJsonObject("horizons").get("enabled").getAsBoolean();
        assert states.getAsJsonObject("mips").get("choice").getAsString().equals("ON");
        assert !states.getAsJsonObject("textures").get("enabled").getAsBoolean();

        assert t.register(game,a.id(),a.title(),null,large)==MANAGED;
        String normal=Files.readString(settings);
        assert normal.contains(target.prism()?"MaxMemAlloc=8192":"-Xmx8G");
        assert !normal.contains("exilecraft.compact=true") && !normal.contains("optimize.textures=false");
        assert Files.exists(dh);
        assert Release.parse(Files.newInputStream(report),32768).get("profile").getAsString().equals("STANDARD");

        String custom=normal.replace("-XX:ReservedCodeCacheSize=512m","-Dplayer=true");
        assert !custom.equals(normal);
        Files.writeString(settings,custom);
        assert t.register(game,a.id(),a.title(),null,small)==CUSTOM;
        assert Files.exists(dh) && Files.readString(settings).equals(custom);
        assert !Release.parse(Files.newInputStream(report),32768).get("managed").getAsBoolean();
        Files.writeString(settings,normal);
    }

    // Assert the entire pin layout independently of the launcher resolver, including both
    // title files, shared CreativeCore and all Iris bridges. The lab uses copied release JARs.
    private static void lightTransitions(Target target,Instances.Installed a,Path settings,Path receipt)
            throws Exception {
        var hardware=new Machine(8192,8,Gpu.MEDIUM);
        var light=Options.AUTO.with(LIGHT,Choice.ON);
        var ambience=Options.AUTO.with(AMBIENCE,Choice.OFF).with(FOOTSTEPS,Choice.OFF)
                .with(ANIMATIONS,Choice.OFF).with(ITEMS,Choice.OFF);
        var overrides=light.with(SKINS,Choice.OFF).with(TITLE,Choice.ON);
        var pins=Release.parse(CheckClientFeatures.class.getResourceAsStream("/client-features.json"),32768);
        for(var prefs:List.of(light,ambience,ambience.with(LIGHT,Choice.ON),overrides,
                overrides.with(LIGHT,Choice.OFF),Options.AUTO,light)) {
            var mode=prefs==light?MemoryMode.AUTO:MemoryMode.COMPACT;
            var t=target.withMemory(mode).withOptions(prefs).withHeap(prefs==light?5:0);
            assert t.register(a.game(),a.id(),a.title(),null,hardware)==MANAGED;
            var report=Release.parse(Files.newInputStream(receipt),32768);
            assert report.get("managed").getAsBoolean() && report.get("profile").getAsString().equals("COMPACT");
            assert report.get("heapMiB").getAsInt()==(prefs==light?5120:4096);
            var states=report.getAsJsonObject("options");
            boolean active=prefs.choice(LIGHT)==Choice.ON;
            var parked=new HashSet<>(Set.of("horizons"));
            if(active) parked.addAll(Set.of("title","rain","soundPhysics","particular","explosions"));
            if(prefs.choice(TITLE)==Choice.ON) parked.remove("title");
            if(prefs.choice(SKINS)==Choice.OFF) parked.add("skins");
            if(prefs.choice(AMBIENCE)==Choice.OFF)
                parked.addAll(Set.of("ambience","footsteps","animations","items","creativecore"));
            String args=Files.readString(settings);
            assert args.contains("optimize.lightEffects=true")==active;
            assert args.contains("optimize.title=false")==parked.contains("title");
            for(var o:Optimization.values()) {
                var state=states.getAsJsonObject(o.key);
                assert state.get("choice").getAsString().equals(prefs.choice(o).name());
                if(o.rule==Rule.FEATURE) assert state.get("enabled").getAsBoolean()!=parked.contains(o.key) : o;
            }
            for(var entry:pins.entrySet()) {
                String name=entry.getKey();
                var pin=entry.getValue().getAsJsonObject();
                boolean disabled=parked.contains(pin.get("option").getAsString());
                Path file=a.game().resolve("mods").resolve(name), saved=ClientFeatures.parked(a.game(),name);
                assert Files.notExists(disabled?file:saved) : name;
                assert Release.sha(disabled?saved:file,"SHA-512").equals(pin.get("sha512").getAsString()) : name;
            }
        }
        assert target.withOptions(light).withMemory(MemoryMode.STANDARD)
                .register(a.game(),a.id(),a.title(),null,hardware)==MANAGED;
        assert !Files.readString(settings).contains("optimize.lightEffects");
        for(var name:pins.keySet()) assert Files.exists(a.game().resolve("mods").resolve(name));
    }

    // Optional read-only source. All writes, moves and registrations target independent copies.
    private static void checkRelease(Path root,ClientFeatures catalog,Path source) throws Exception {
        var prism=Files.createDirectory(root.resolve("Real Prism"));
        Files.writeString(prism.resolve("prismlauncher.cfg"),"");
        var release=Check.sample(root,"feature","mods/fixture.jar");
        var seed=Files.createDirectories(root.resolve("feature-seed/mods"));
        Files.writeString(seed.resolve("dependency.jar"),"mod");
        Options off=Options.AUTO, on=Options.AUTO;
        for(var o:Optimization.values()) if(o.rule==Rule.FEATURE) {
            off=off.with(o,Choice.OFF);
            on=on.with(o,Choice.ON);
        }
        for(var t:List.of(Check.official(root.resolve("Real MC")),new Target(prism,null,()->false))) {
            var a=Instances.install(t,release,seed.getParent(),false,s->{});
            Path game=a.game(), mods=game.resolve("mods");
            for(String name:catalog.names()) {
                Path file=source.resolve("mods").resolve(name);
                Files.copy(Files.exists(file)?file:ClientFeatures.parked(source,name),mods.resolve(name));
            }
            for(String name:catalog.required())
                Files.copy(source.resolve("mods").resolve(name),mods.resolve(name));
            try(var jar=new ZipOutputStream(Files.newOutputStream(mods.resolve("exile_core.jar")))) {
                for(String marker:List.of(MemoryMode.SUPPORT,Target.TUNING,ClientFeatures.SUPPORT)) {
                    jar.putNextEntry(new ZipEntry(marker)); jar.closeEntry();
                }
            }
            var settings=t.prism()?a.dir().resolve("instance.cfg"):t.profiles();
            var receipt=game.resolveSibling(".exilecraft-optimizations.json");
            var dh=mods.resolve(CompactMod.pinned().name());
            hardwareTransitions(t,a,settings,receipt,dh);
            lightTransitions(t,a,settings,receipt);
            for(var prefs:List.of(off,on,Options.AUTO)) {
                assert t.withMemory(MemoryMode.COMPACT).withOptions(prefs).register(game,a.id(),a.title())==MANAGED;
                assert Files.readString(settings).contains("optimize.title=false")==(prefs==off);
                assert Files.exists(dh)==(prefs==on);
                for(String name:catalog.names()) {
                    Path file=mods.resolve(name);
                    assert Files.exists(file)==(prefs!=off && (!file.equals(dh) || prefs==on));
                    assert Files.exists(file)!=Files.exists(ClientFeatures.parked(game,name));
                }
                var data=Release.parse(Files.newInputStream(receipt),32768);
                assert data.get("managed").getAsBoolean();
                assert data.get("buildSha256").getAsString().equals(a.hash());
                var states=data.getAsJsonObject("options");
                assert states.getAsJsonObject("iris").get("enabled").getAsBoolean()==(prefs!=off);
                assert states.getAsJsonObject("shaders").get("enabled").getAsBoolean()==(prefs!=off);
            }
            var standard=t.withMemory(MemoryMode.STANDARD);
            assert standard.register(game,a.id(),a.title())==MANAGED;
            for(String name:catalog.names()) {
                Path file=source.resolve("mods").resolve(name);
                assert Files.mismatch(Files.exists(file)?file:ClientFeatures.parked(source,name),mods.resolve(name))==-1;
            }
            String old=System.setProperty("exilecraft.benchmarkNmt","summary");
            try {
                assert standard.register(game,a.id(),a.title())==MANAGED;
                assert Files.readString(settings).contains("-XX:NativeMemoryTracking=summary");
                assert Release.parse(Files.newInputStream(receipt),32768).get("nativeMemoryTracking").getAsString().equals("summary");
            } finally {
                if(old==null) System.clearProperty("exilecraft.benchmarkNmt");
                else System.setProperty("exilecraft.benchmarkNmt",old);
            }
            assert standard.register(game,a.id(),a.title())==MANAGED;
            assert !Files.readString(settings).contains("NativeMemoryTracking");
            assert Release.parse(Files.newInputStream(receipt),32768).get("nativeMemoryTracking").getAsString().equals("off");
            Files.delete(dh);
            assert standard.register(game,a.id(),a.title())==MANAGED;
            assert !Release.parse(Files.newInputStream(receipt),32768).getAsJsonObject("options")
                    .getAsJsonObject("horizons").get("enabled").getAsBoolean();
            try { standard.withOptions(on).register(game,a.id(),a.title()); throw new AssertionError(); }
            catch(IOException expected) { assert expected.getMessage().contains("Missing client feature"); }
        }
        System.out.println("PASS Auto registration on 8 GiB discrete, 7904 MiB shared, unknown and 32 GiB. Manual settings and custom rollback on both targets");
        System.out.println("PASS both launchers, 23 real pins, dependencies, managed reports, optional absence and byte equality");
    }
}
