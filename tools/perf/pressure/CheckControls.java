package exile;

import static exile.Optimization.*;
import java.util.List;

public final class CheckControls {
    public static void main(String[] args) {
        var machine = new Machine(8192, 4);
        for (var mode : List.of(MemoryMode.COMPACT, MemoryMode.STANDARD)) {
            for (var option : List.of(TERRAIN_START, STREAM_LONG, CAVE_EFFECTS)) {
                assert !Options.AUTO.enabled(option, mode, machine);
                var flags = Options.AUTO.with(option, Choice.ON).resolve(mode, machine);
                assert flags.args().contains("-Dexilecraft.optimize." + option.key + "=true");
                assert Flags.parse(flags.args()).equals(flags);
                var limit = new HeapLimit(mode, 0, flags);
                assert HeapLimit.generated(limit.official());
                assert limit.equals(HeapLimit.managedPrism(limit.prismSettings()));
                assert !Options.AUTO.with(option, Choice.OFF).enabled(option, mode, machine);
            }
            System.out.println(mode.name() + " launcher controls passed");
        }
    }
}
