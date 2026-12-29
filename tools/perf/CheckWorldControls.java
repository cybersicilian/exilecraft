package exile;

import static exile.Optimization.*;
import java.util.List;

public class CheckWorldControls {
    public static void main(String[] args) {
        var machine = new Machine(8192, 4);
        for (var mode : List.of(MemoryMode.COMPACT, MemoryMode.STANDARD)) {
            for (var option : List.of(INGREDIENT_CHECKS, TEMPLATE_POSITIONS, RECIPE_ROWS, LEDGER_ITEMS, RECIPE_TEXT, DISTANCE)) {
                boolean auto = Options.AUTO.enabled(option, mode, machine);
                assert auto == (option != DISTANCE || mode == MemoryMode.COMPACT);
                var flags = Options.AUTO.with(option, auto ? Choice.OFF : Choice.ON).resolve(mode, machine);
                assert flags.args().contains("-Dexilecraft.optimize." + option.key + "=" + !auto);
                assert Flags.parse(flags.args()).equals(flags);
                var limit = new HeapLimit(mode, 0, flags);
                assert HeapLimit.generated(limit.official());
                assert limit.equals(HeapLimit.managedPrism(limit.prismSettings()));
            }
            System.out.println(mode.name() + " world controls passed");
        }
    }
}
