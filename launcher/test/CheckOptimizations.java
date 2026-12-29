package exile;

import java.nio.file.*;
import java.util.List;
import java.util.zip.*;
import javax.swing.*;
import static exile.Optimization.*;
import static exile.MemoryMode.*;

final class CheckOptimizations {
    private static JToggleButton button(java.awt.Container panel,String name) {
        for(var c:panel.getComponents()) {
            if(c instanceof JToggleButton button && name.equals(button.getAccessibleContext().getAccessibleName()))
                return button;
            if(c instanceof java.awt.Container child) {
                var match=button(child,name);
                if(match!=null) return match;
            }
        }
        return null;
    }

    static void run(Path root) throws Exception {
        CheckGraphicsPolicy.run(root);
        var small=new Machine(7900,12);
        var large=new Machine(32768,16);
        var hint=root.resolve("render-hint");
        Files.writeString(hint,"32768\nLOW");
        var integrated=new Machine(32768,8,Machine.readGpu(hint,32768));
        assert Machine.readGpu(hint,8192)==Gpu.UNKNOWN;
        assert MIPS.auto(AUTO,integrated) && !MIPS.auto(STANDARD,integrated);
        assert Options.AUTO.resolve(AUTO,integrated).args().contains("optimize.mips=true");
        var auto=Options.AUTO;
        for (var profile : List.of(COMPACT, STANDARD)) {
            assert auto.enabled(ATTACHMENT_NAMES, profile, small) && auto.enabled(ATTACHMENT_NAMES, profile, large);
            assert !auto.resolve(profile, small).args().contains("optimize.attachmentNames");
            var off = auto.with(ATTACHMENT_NAMES, Choice.OFF);
            assert off.resolve(profile, small).args().contains("-Dexilecraft.optimize.attachmentNames=false");
            assert off.with(ATTACHMENT_NAMES, Choice.ON).enabled(ATTACHMENT_NAMES, profile, small);
        }
        for (var key : List.of(TOOLTIPS, HULL_SETTINGS, LIGHT_SECTIONS, BIOME_COLORS)) {
            for (var profile : List.of(COMPACT, STANDARD, AUTO)) for (var machine : List.of(small, large)) {
                assert auto.enabled(key, profile, machine);
                String property = "optimize." + key.key;
                assert !auto.resolve(profile, machine).args().contains(property);
                var off = auto.with(key, Choice.OFF);
                assert off.resolve(profile, machine).args().contains("-Dexilecraft." + property + "=false");
                assert off.with(key, Choice.ON).enabled(key, profile, machine);
            }
        }
        assert auto.enabled(ENTRY_RULES,AUTO,small) && auto.enabled(ENTRY_RULES,AUTO,large);
        for(var mode:List.of(COMPACT,STANDARD)) {
            assert auto.enabled(ENTRY_RULES,mode,small);
            assert auto.with(ENTRY_RULES,Choice.OFF).resolve(mode,small).args().contains("optimize.entryRules=false");
        }
        for (var o:Optimization.values()) {
            for(var mode:List.of(STANDARD,COMPACT)) {
                for(var value:List.of(Choice.ON,Choice.OFF)) {
                    var prefs=auto.with(o,value);
                    assert prefs.enabled(o,mode,small)==(value==Choice.ON && (o!=LIGHT || mode==COMPACT)) : o;
                    var limit=new HeapLimit(mode,0,prefs.resolve(mode,small));
                    assert HeapLimit.generated(limit.official()) : o;
                    assert limit.equals(HeapLimit.managedPrism(limit.prismSettings())) : o;
                }
            }
        }
        for(var profile:List.of(COMPACT,STANDARD)) {
            var stock=new HeapLimit(profile,0);
            for(String size:List.of("3840","3584")) {
                var trial=stock.benchmark(size);
                assert trial.official().contains("-Xmx"+size+"M ");
                assert HeapLimit.generated(trial.official());
                assert trial.equals(HeapLimit.managedPrism(trial.prismSettings()));
                assert stock.updatePrism(trial.prismSettings()).equals(stock.prismSettings());
                assert !HeapLimit.generated(trial.official().replace("-Xmx"+size+"M","-Xmx2G"));
                assert new HeapLimit(profile,6).benchmark(size).maxMiB()==6144;
            }
            try { stock.benchmark("2048"); throw new AssertionError(); } catch(IllegalArgumentException expected) {}
        }
        var parts=auto.with(FURNITURE_INDEX,Choice.ON);
        assert !auto.enabled(FURNITURE_INDEX,COMPACT,small);
        assert parts.enabled(FURNITURE_INDEX,STANDARD,large);
        assert !parts.with(DECO,Choice.OFF).enabled(FURNITURE_INDEX,COMPACT,small);
        for (var profile : List.of(COMPACT, STANDARD)) {
            var off=auto.with(FURNITURE_PAGES,Choice.OFF);
            assert auto.enabled(FURNITURE_PAGES,profile,small) && auto.enabled(FURNITURE_PAGES,profile,large);
            assert !auto.resolve(profile,large).args().contains("optimize.furniturePages");
            assert off.resolve(profile,small).args().contains("-Dexilecraft.optimize.furniturePages=false");
            assert off.with(FURNITURE_COLUMNS,Choice.ON).enabled(FURNITURE_COLUMNS,profile,small);
            var on=off.with(FURNITURE_PAGES,Choice.ON);
            assert !on.with(DECO_QUADS,Choice.OFF).enabled(FURNITURE_PAGES,profile,large);
            assert !on.with(DECO,Choice.OFF).enabled(FURNITURE_PAGES,profile,large);
        }
        var furniture=auto.with(FURNITURE_COLUMNS,Choice.ON);
        for (var key:List.of(FURNITURE_COLUMNS,FURNITURE_TRANSFORMS)) {
            for (var mode:List.of(COMPACT,STANDARD,AUTO)) for (var machine:List.of(small,large)) {
                assert auto.enabled(key,mode,machine);
                String property="-Dexilecraft.optimize."+key.key;
                assert !auto.resolve(mode,machine).args().contains(property);
                var disabled=auto.with(key,Choice.OFF);
                assert !disabled.enabled(key,mode,machine);
                assert disabled.resolve(mode,machine).args().contains(property+"=false");
                assert !auto.with(key,Choice.ON).with(DECO,Choice.OFF).enabled(key,mode,machine);
            }
        }
        assert auto.with(DECO_QUADS,Choice.OFF).enabled(FURNITURE_TRANSFORMS,STANDARD,small);
        assert furniture.enabled(FURNITURE_COLUMNS,STANDARD,large);
        assert !furniture.with(DECO_QUADS,Choice.OFF).enabled(FURNITURE_COLUMNS,COMPACT,small);
        assert !furniture.with(DECO,Choice.OFF).enabled(FURNITURE_COLUMNS,STANDARD,large);
        assert auto.enabled(CLOSE,AUTO,small) && !auto.enabled(CLOSE,STANDARD,small);
        assert auto.with(CLOSE,Choice.OFF).resolve(COMPACT,small).args().equals(auto.resolve(COMPACT,small).args());
        var indexed=auto.with(POSE_KEYS,Choice.ON);
        assert !auto.enabled(POSE_KEYS,COMPACT,small);
        assert indexed.enabled(POSE_KEYS,STANDARD,large);
        assert !indexed.with(SNAPSHOTS,Choice.OFF).enabled(POSE_KEYS,COMPACT,small);
        var poses=auto.with(SNAPSHOTS,Choice.ON);
        assert poses.enabled(SNAPSHOTS,STANDARD,large);
        assert !poses.with(FIRST,Choice.OFF).enabled(SNAPSHOTS,COMPACT,small);
        assert !poses.with(PUNCHY,Choice.OFF).enabled(SNAPSHOTS,STANDARD,large);
        assert poses.with(FIRST,Choice.OFF).resolve(COMPACT,small).args().contains("optimize.punchySnapshots=false");
        for(var profile:List.of(COMPACT,STANDARD)) {
            var normal=new HeapLimit(profile,0,auto.with(ARCHIVES,Choice.OFF).resolve(profile,small));
            assert !normal.official().contains("NativeMemoryTracking");
            for(var base:List.of(normal,normal.benchmark("3840"),new HeapLimit(profile,6))) {
                var measured=base.diagnostics("summary");
                assert measured.official().endsWith("-XX:NativeMemoryTracking=summary");
                assert HeapLimit.generated(measured.official());
                assert !HeapLimit.generated(base.official()+" -XX:NativeMemoryTracking=summary");
                assert !HeapLimit.generated(measured.official().replace("Tracking=summary","Tracking=detail"));
                assert HeapLimit.managedPrism(measured.prismSettings()).equals(measured);
                assert base.updatePrism(measured.prismSettings()).equals(base.prismSettings());
            }
            try { normal.diagnostics("other"); throw new AssertionError(); } catch(IllegalArgumentException expected) {}
        }
        assert SelfUpdate.labOptions(null,null).isEmpty();
        assert SelfUpdate.labOptions("1024","detail").isEmpty();
        assert SelfUpdate.labOptions("3840","summary").equals(
                List.of("-Dexilecraft.trialHeapMiB=3840","-Dexilecraft.benchmarkNmt=summary"));
        assert !WORKERS.auto(COMPACT,new Machine(7900,2));
        var adjusted=auto.with(STRINGS,Choice.OFF).with(WORKERS,Choice.OFF).with(SOFT,Choice.OFF);
        var compactArgs=new HeapLimit(COMPACT,0,adjusted.resolve(COMPACT,small)).official();
        assert compactArgs.contains("-XX:-UseStringDeduplication") && !compactArgs.contains("ActiveProcessorCount=");
        assert compactArgs.contains("SoftRefLRUPolicyMSPerMB=100") && compactArgs.contains("-Dexilecraft.compact=true");
        assert !HeapLimit.generated(compactArgs.replace("MSPerMB=100","MSPerMB=10"));
        var standardArgs=new HeapLimit(STANDARD,0,auto.with(WORKERS,Choice.ON).resolve(STANDARD,large)).official();
        assert standardArgs.contains("-XX:ActiveProcessorCount=4") && !standardArgs.contains("-Dexilecraft.compact=true");
        assert auto.with(TEXTURES,Choice.OFF).resolve(STANDARD,small).args().contains("optimize.textures=false");
        assert !auto.with(TITLE,Choice.OFF).resolve(COMPACT,small,false).args().contains("optimize.title=false");
        for (var option : List.of(MENU_HEAP, SPARE_BUFFERS)) {
            assert option.auto(AUTO,small) && !option.auto(AUTO,large);
            assert option.auto(COMPACT,large) && !option.auto(STANDARD,small);
            for (var profile : List.of(COMPACT, STANDARD)) {
                var choice = profile==COMPACT ? Choice.OFF : Choice.ON;
                var value = auto.with(option,choice).resolve(profile,small);
                assert value.args().contains("-Dexilecraft.optimize."+option.key+"="+(choice==Choice.ON));
                assert new HeapLimit(profile,0,value).maxMiB()==profile.maxMiB();
            }
        }
        assert !CAVE_EFFECTS.auto(COMPACT,small) && !CAVE_EFFECTS.auto(STANDARD,large);
        assert DISTANCE.auto(AUTO,small) && !DISTANCE.auto(AUTO,large);
        assert !DISTANCE.auto(STANDARD,small) && DISTANCE.auto(COMPACT,large);
        assert !TEXTURES.auto(AUTO,new Machine(0,0));
        assert LOCATIONS.auto(AUTO,new Machine(16384,4)) && !LOCATIONS.auto(AUTO,large);
        assert ARCHIVES.auto(AUTO,large);
        Path file=root.resolve("opt/settings");
        assert Options.read(file).equals(auto);
        Files.createDirectories(file.getParent());
        Files.writeString(file,"future=on");
        try { auto.save(file); throw new AssertionError(); } catch(java.io.IOException expected) {}
        assert Files.readString(file).equals("future=on");
        Files.writeString(file,"iris=on\niris=off");
        assert !Options.valid(file);
        Files.delete(file);
        var choices=auto.with(ARCHIVES,Choice.OFF).with(EFFECTS,Choice.ON);
        choices.save(file);
        assert Options.read(file).equals(choices);
        assert !choices.enabled(ARCHIVES,COMPACT,small) && choices.enabled(EFFECTS,STANDARD,large);
        checkFlagCapacity();
        var all=auto;
        for(var o:Optimization.values()) all=all.with(o,Choice.OFF);
        for(var mode:List.of(STANDARD,COMPACT)) {
            for(var prefs:List.of(auto,choices,all)) for(int heap:List.of(0,6,32)) {
                var flags=prefs.resolve(mode,small);
                var limit=new HeapLimit(mode,heap,flags);
                assert HeapLimit.generated(limit.official()) : limit;
                assert limit.equals(HeapLimit.managedPrism(limit.prismSettings()));
                assert !HeapLimit.generated(limit.official()+" -Dcustom=true");
                assert HeapLimit.managedPrism(limit.prismSettings().replace("JvmArgs=","JvmArgs=-Dmine=1 "))==null;
                if(!flags.flags().isEmpty()) {
                    assert !HeapLimit.generated(limit.official().replace("optimize.","edited."));
                    assert !HeapLimit.generated(limit.official().replace("tuning=","tuning=+unknown,"));
                }
            }
        }
        var prism=Files.createDirectory(root.resolve("Optimize Prism"));
        Files.writeString(prism.resolve("prismlauncher.cfg"),"");
        var release=Check.sample(root,"tune","mods/tune.jar");
        var seed=Files.createDirectories(root.resolve("opt-seed/mods"));
        Files.writeString(seed.resolve("dependency.jar"),"mod");
        for(var target:List.of(Check.official(root.resolve("Optimize MC")),new Target(prism,null,()->false))) {
            var machine=target.withMemory(COMPACT).withHeap(6).withOptions(choices);
            var a=Instances.install(machine,release,seed.getParent(),false,s->{});
            var settings=target.prism()?a.dir().resolve("instance.cfg"):target.profiles();
            assert !Files.readString(settings).contains("exilecraft.optimize.");
            try(var jar=new ZipOutputStream(Files.newOutputStream(a.game().resolve("mods/exile_core.jar")))) {
                jar.putNextEntry(new ZipEntry(SUPPORT)); jar.closeEntry();
                jar.putNextEntry(new ZipEntry(Target.TUNING)); jar.closeEntry();
            }
            assert machine.register(a.game(),a.id(),a.title())==Target.Registration.MANAGED;
            var applied=Files.readString(settings);
            assert applied.contains("exilecraft.optimize.archives=false") && applied.contains("heapGiB=6");
            assert machine.withOptions(auto).register(a.game(),a.id(),a.title())==Target.Registration.MANAGED;
            assert !Files.readString(settings).contains("exilecraft.optimize.archives");
            Files.writeString(settings,applied.replace("archives=false","archives=true"));
            assert machine.register(a.game(),a.id(),a.title())==Target.Registration.CUSTOM;
            assert Files.readString(settings).contains("archives=true");
        }
        SwingUtilities.invokeAndWait(()->{
            var panel=new OptimizationPanel(small,AUTO,choices,file,v->{});
            try {
                if(System.getProperty("preview")!=null)
                    CheckPreview.paint(panel,795,540,Path.of(System.getProperty("preview")));
            } catch(Exception e) { throw new AssertionError(e); }
            assert button(panel,"Weapon attachments · Auto · On").isSelected();
            assert button(panel,"Furniture pages · Auto · On").isSelected();
            assert button(panel,"Shared furniture surfaces · Auto · On").isSelected();
            assert button(panel,"Furniture rotations · Auto · On").isSelected();
            var light=button(panel,"Light effects · On");
            assert light.getToolTipText().contains("Applies next launch");
            light.doClick();
            assert button(panel,"Animated menus · Auto · Off").isSelected();
            assert button(panel,"3D skin layers · Auto · On").isSelected();
            button(panel,"3D skin layers · Off").doClick();
            button(panel,"Animated menus · On").doClick();
            var saved=Options.read(file);
            assert saved.equals(choices.with(LIGHT,Choice.ON).with(SKINS,Choice.OFF).with(TITLE,Choice.ON));
            var reopened=new OptimizationPanel(small,COMPACT,saved,file,v->{});
            assert button(reopened,"3D skin layers · Off").isSelected();
            assert button(reopened,"Animated menus · On").isSelected();
            button(reopened,"Light effects · Off").doClick();
            assert button(reopened,"Sound physics · Auto · On").isSelected();
            assert Options.read(file).choice(SKINS)==Choice.OFF;
            var standard=new OptimizationPanel(small,STANDARD,saved,file,v->{});
            assert !button(standard,"Light effects · On").isEnabled();
            assert button(standard,"Sound physics · Auto · On").isSelected();
            var top=(JPanel) panel.getComponent(0);
            ((JButton)top.getComponent(1)).doClick();
            assert Options.read(file).equals(Options.AUTO);
        });
        System.out.println("PASS hardware Auto, optimization overrides, managed profile upgrades, reset and custom flags");
    }

    // Upper bound even when some combinations cannot coexist in a profile.
    static void checkFlagCapacity() {
        var keys=new java.util.EnumMap<Optimization,Boolean>(Optimization.class);
        for(var o:Optimization.values())
            if(o!=CLOSE && (o.rule!=Rule.FEATURE || o==TITLE)) keys.put(o,true);
        var full=new Flags(keys);
        assert Flags.parse(full.args()).equals(full);
        assert Flags.parse(Flags.MARKER+"+title,"+"x".repeat(4096)).equals(Flags.EMPTY);
        for(var mode:List.of(COMPACT,STANDARD)) {
            var limit=new HeapLimit(mode,0,full);
            assert HeapLimit.generated(limit.official());
            assert limit.equals(HeapLimit.managedPrism(limit.prismSettings()));
            assert !HeapLimit.generated(limit.official()+" -Dcustom=true");
        }
    }
}
