package exile;

import static exile.Optimization.*;
import java.util.List;

public final class CheckControls {
    public static void main(String[] args) {
        var machine = new Machine(8192, 4);
        for (var mode : List.of(MemoryMode.COMPACT, MemoryMode.STANDARD)) {
            for (var option : List.of(TERRAIN_START, SOUND_SIZES, SOUND_CACHE, STREAM_LONG, CAVE_EFFECTS, CAVE_SWAP, VEIL_BUFFERS)) {
                boolean shared = option == SOUND_SIZES || option == SOUND_CACHE || option == CAVE_SWAP || option == VEIL_BUFFERS;
                assert Options.AUTO.enabled(option, mode, machine) == shared;
                var flags = Options.AUTO.with(option, Choice.ON).resolve(mode, machine);
                assert flags.args().contains("-Dexilecraft.optimize." + option.key + "=true") == !shared;
                assert Flags.parse(flags.args()).equals(flags);
                var limit = new HeapLimit(mode, 0, flags);
                assert HeapLimit.generated(limit.official());
                assert limit.equals(HeapLimit.managedPrism(limit.prismSettings()));
                var disabled = Options.AUTO.with(option, Choice.OFF);
                assert !disabled.enabled(option, mode, machine);
                var off = disabled.resolve(mode, machine);
                assert off.args().contains("-Dexilecraft.optimize." + option.key + "=false") == shared;
                assert Flags.parse(off.args()).equals(off);
            }
            System.out.println(mode.name() + " launcher controls passed");
        }
    }
}
