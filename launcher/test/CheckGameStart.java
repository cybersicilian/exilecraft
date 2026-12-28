package exile;

import com.cybersicilian.exile_earlywindow.GameStart;
import java.nio.file.*;
import java.util.zip.*;
import java.util.concurrent.*;
import static exile.Optimization.*;
import static exile.Target.Registration.*;

final class CheckGameStart {
    static void run(Path root) throws Exception {
        Path game=Files.createDirectories(root.resolve("Handoff demo/.minecraft/mods")).getParent();
        Path other=Files.createDirectories(root.resolve("Another build/.minecraft"));
        var compact=Check.official(root.resolve("Handoff MC")).withMemory(MemoryMode.COMPACT);
        var standard=compact.withMemory(MemoryMode.STANDARD);
        assert Launcher.prepareStart(compact,game,MANAGED)==null;
        try(var jar=new ZipOutputStream(Files.newOutputStream(game.resolve("mods/exile_core.jar")))) {
            for(String key:new String[]{MemoryMode.SUPPORT,Target.TUNING,ClientFeatures.SUPPORT}) {
                jar.putNextEntry(new ZipEntry(key));
                jar.closeEntry();
            }
        }
        for(var state:Target.Registration.values())
            if(state!=MANAGED) assert Launcher.prepareStart(compact,game,state)==null;
        assert Launcher.prepareStart(standard,game,MANAGED)==null;
        assert Launcher.prepareStart(compact.withOptions(Options.AUTO.with(CLOSE,Choice.OFF)),game,MANAGED)==null;
        GameStart.acknowledge(game);
        try(var request=Launcher.prepareStart(compact,game,MANAGED)) {
            assert request!=null && !request.received();
            GameStart.acknowledge(other);
            assert !request.received();
            var done=new FutureTask<Boolean>(request::await);
            Thread.startVirtualThread(done);
            GameStart.acknowledge(game);
            assert done.get(3,TimeUnit.SECONDS);
            GameStart.acknowledge(game);
            assert request.received();
        }
        var on=standard.withOptions(Options.AUTO.with(CLOSE,Choice.ON));
        var cancelled=Launcher.prepareStart(on,game,MANAGED);
        assert cancelled!=null && !cancelled.received();
        cancelled.close();
        GameStart.acknowledge(game);
        assert !cancelled.await();
        try(var dir=Files.list(game.getParent())) {
            assert dir.noneMatch(p->p.getFileName().toString().startsWith(".exilecraft-opening-"));
        }
        assert Launcher.canClose(true,false,false,true,false);
        assert !Launcher.canClose(false,false,false,true,false);
        assert !Launcher.canClose(true,true,false,true,false);
        assert !Launcher.canClose(true,false,true,true,false);
        assert !Launcher.canClose(true,false,false,false,false);
        assert !Launcher.canClose(true,false,false,true,true);
        System.out.println("PASS matching startup acknowledgement, cancellation, legacy, busy and custom guards");
    }
}
