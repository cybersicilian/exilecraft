package exile;

import com.cybersicilian.exile_core.client.perf.PlayRequest;
import java.nio.file.*;
import java.util.zip.*;
import static exile.Target.Registration.*;

final class CheckPlayReports {
    static void run(Path root) throws Exception {
        var dir = Files.createDirectory(root.resolve("recording"));
        var item = new Instances.Installed(dir, "Private", "a".repeat(64));
        var game = item.game();
        var mods = Files.createDirectories(game.resolve("mods"));
        assert !PlayReports.supported(item) && !PlayReports.supported(null);
        try (var jar = new ZipOutputStream(Files.newOutputStream(mods.resolve("exile_core.jar")))) {
            jar.putNextEntry(new ZipEntry(PlayRequest.MARKER));
            jar.closeEntry();
        }
        assert PlayReports.supported(item);
        try { PlayReports.armTrial(item); throw new AssertionError("legacy client"); }
        catch (java.io.IOException expected) { }
        try (var jar = new ZipOutputStream(Files.newOutputStream(mods.resolve("exile_core.jar")))) {
            jar.putNextEntry(new ZipEntry(PlayRequest.TRIAL_MARKER));
            jar.closeEntry();
            jar.putNextEntry(new ZipEntry(PlayRequest.STARTUP_MARKER));
            jar.closeEntry();
        }
        String id=PlayReports.armTrial(item);
        var trial = PlayRequest.folder(game).resolve(".record-next-game");
        assert Files.readString(trial).equals(item.hash()+":windows-v2:"+id);
        var rootSignal=Files.createDirectory(trial.getParent().resolve(".startup-"+id));
        com.cybersicilian.exile_earlywindow.GameStart.acknowledge(game);
        assert Files.readString(rootSignal.resolve("early")).equals(Long.toString(ProcessHandle.current().pid()));
        var startup=new PlayRequest.Startup(game,id);
        startup.signal("core");
        startup.signal("joined");
        startup.signal("stopped");
        assert Files.exists(rootSignal.resolve("core")) && Files.exists(rootSignal.resolve("joined"))
                && !Files.exists(rootSignal.resolve("stopped"));
        PlayReports.clear(game);
        assert !Files.exists(trial);
        Files.writeString(dir.resolve(Instances.RECEIPT), "{\"sha256\":\""+item.hash()+"\"}");
        var plan = new ClientFeatures.Plan(MemoryMode.COMPACT, Optimization.Machine.detect(), Optimization.Options.AUTO);
        var data = plan.manifest(new HeapLimit(MemoryMode.COMPACT,0),true,game);
        var path = dir.resolve(".exilecraft-optimizations.json");
        Files.writeString(path, data.toString());
        String flags = PlayReports.flags(item,MANAGED);
        assert flags.length() == Optimization.values().length;
        assert PlayReports.flags(item,CUSTOM).isEmpty();
        data.addProperty("buildSha256","b".repeat(64));
        Files.writeString(path, data.toString());
        assert PlayReports.flags(item,MANAGED).isEmpty();
        var flag = PlayRequest.arm(game,item.hash(),flags);
        assert Files.readString(flag).equals(item.hash()+":"+flags);
        PlayRequest.cancel(game);
        assert !Files.exists(flag);
        System.out.println("PASS recording capability, matching settings, custom flags and cancellation");
    }
}
