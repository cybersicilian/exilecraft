package exile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import static exile.MemoryMode.*;
import static exile.Optimization.*;

final class CheckGraphicsPolicy {
    static void run(Path root) throws Exception {
        var hint=root.resolve("graphics-hint");
        for (var tier:Gpu.values()) for (boolean dedicated:List.of(true,false)) {
            Files.writeString(hint,"8192\n"+tier+(dedicated?"\ndedicated":""));
            var pc=Machine.fromHint(hint,8192,12);
            assert pc.gpu()==tier && pc.dedicated()==dedicated;
            assert Machine.fromHint(hint,16384,12).gpu()==Gpu.UNKNOWN;
            boolean lift=dedicated && tier!=Gpu.UNKNOWN && tier!=Gpu.LOW;
            for(var mode:List.of(AUTO,COMPACT)) {
                assert MIPS.auto(mode,pc)!=lift;
                assert DISTANCE.auto(mode,pc) && TEXTURES.auto(mode,pc) && SHADERS.auto(mode,pc);
                assert !HORIZONS.auto(mode,pc) && WORKERS.auto(mode,pc);
                assert Options.AUTO.resolve(mode,pc).args().contains("optimize.mips=false")==lift;
                assert Options.AUTO.with(MIPS,Choice.ON).enabled(MIPS,mode,pc);
                assert !Options.AUTO.with(MIPS,Choice.OFF).enabled(MIPS,mode,pc);
            }
            for(var profile:List.of(COMPACT,STANDARD)) {
                var defaults=Options.AUTO.resolve(profile,pc);
                assert !defaults.flags().containsKey(CLOUD_VECTORS);
                for(var experiment:List.of(FLOCK_INSTANCES,GPU_TIMERS,LARGE_SPRITES)) {
                    assert !experiment.auto(profile,pc) && !defaults.flags().containsKey(experiment);
                    var options=Options.AUTO.with(experiment,Choice.ON).with(CLOUD_VECTORS,Choice.OFF);
                    var flags=options.resolve(profile,pc);
                    assert flags.flags().get(experiment) && !flags.flags().get(CLOUD_VECTORS);
                    assert !options.resolve(profile,pc,false).flags().containsKey(experiment);
                    assert !options.resolve(profile,pc,false).flags().containsKey(CLOUD_VECTORS);
                    var limit=new HeapLimit(profile,0,flags);
                    assert HeapLimit.generated(limit.official());
                    assert limit.equals(HeapLimit.managedPrism(limit.prismSettings()));
                    assert !HeapLimit.generated(limit.official().replace(experiment.key+"=true",experiment.key+"=false"));
                }
            }
        }
        Files.setLastModifiedTime(hint,FileTime.fromMillis(0));
        assert Machine.readGpu(hint,8192)==Gpu.UNKNOWN;
        Files.writeString(hint,"8192\nHIGH\nmaybe");
        assert Machine.readGpu(hint,8192)==Gpu.UNKNOWN;
    }
}
