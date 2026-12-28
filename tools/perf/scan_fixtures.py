"""Isolate the installed mod methods from game startup. Only dependencies are stand-ins."""
from pathlib import Path
import sys

out = Path(sys.argv[1])
def stub(name, body, parent=''):
    package, cls = name.rsplit('.', 1)
    (out / (cls + '.java')).write_text(f'package {package}; public class {cls} {parent} {{ {body} }}\n')


stub('io.wispforest.accessories.AccessoriesLoaderInternals', """
    public static boolean dev;
    public static boolean isDevelopmentEnv() {return dev;}
""")
(out / 'SlotFixture.java').write_text("""
public class SlotFixture {
    public String name;
    public int size;
    public int getContainerSize() {return size;}
    public static String message;
    public static final org.slf4j.Logger LOGGER = (org.slf4j.Logger) java.lang.reflect.Proxy.newProxyInstance(
            SlotFixture.class.getClassLoader(), new Class<?>[]{org.slf4j.Logger.class}, (proxy, method, args) -> {
                message = ((Throwable) args[1]).getMessage();
                return null;
            });
}
""")
stub("glitchcore.config.Config", "")
stub('net.minecraft.world.level.block.entity.BlockEntity', '')
stub('net.minecraft.world.level.chunk.LevelChunk', """
    public java.util.Map<Integer, net.minecraft.world.level.block.entity.BlockEntity> blocks = new java.util.LinkedHashMap<>();
    public java.util.Map<Integer, net.minecraft.world.level.block.entity.BlockEntity> getBlockEntities() {return blocks;}
""")
stub('za.co.infernos.fairylights.server.block.entity.FastenerBlockEntity', """
    public java.util.Optional<za.co.infernos.fairylights.server.fastener.Fastener> value = java.util.Optional.empty();
    public java.util.Optional<za.co.infernos.fairylights.server.fastener.Fastener> getFastener() {return value;}
""", 'extends net.minecraft.world.level.block.entity.BlockEntity')
(out / 'Fastener.java').write_text("""package za.co.infernos.fairylights.server.fastener;
public interface Fastener<T> { net.minecraft.world.phys.Vec3 getConnectionPoint(); }
""")

# Compile the complete Survey separately. Replay its actual scan methods with countable slots.
survey = Path(sys.argv[2]).read_text()
methods = survey[survey.index('    private static boolean has('):survey.index('    /** Whether a player carries or wears an instrument')]
methods += survey[survey.index('    private static boolean scan('):survey.index('    /** Every instrument')]
methods += survey[survey.index('    private static final boolean SINGLE_PASS'):survey.index("    /**\n     * The client's answer")]
(out / 'SurveyProbe.java').write_text("""
import java.util.*;
import java.util.function.*;
import com.cybersicilian.exile.rules.survey.Readings.Instrument;

class SurveyProbe {
    record ItemStack(int mask, List<ItemStack> parts) {
        boolean isEmpty() {return mask == 0 && parts.isEmpty();}
    }
    static class Fused {
        static List<ItemStack> partsOf(ItemStack stack) {return stack.parts();}
    }
    static int visits;
    record Player(List<ItemStack> items, List<ItemStack> worn, boolean isClientSide) {
        Player getInventory() {return this;}
        Player level() {return this;}
        boolean hasAnyMatching(Predicate<ItemStack> test) {
            for (var stack : items) {visits++; if (test.test(stack)) return true;}
            return false;
        }
    }
    static BiPredicate<Player, Predicate<ItemStack>> worn = (player, test) -> {
        for (var stack : player.worn()) {visits++; if (test.test(stack)) return true;}
        return false;
    };
    static final Map<Instrument, Predicate<ItemStack>> INSTRUMENTS = new EnumMap<>(Instrument.class);
    static {
        for (var i : Instrument.values()) INSTRUMENTS.put(i, stack -> (stack.mask() & (1 << i.ordinal())) != 0);
    }
""" + methods + """
    static void check() {
        var none = new ItemStack(0, List.of());
        for (int i = 0; i < 128; i++) for (int j = 0; j < 128; j++) {
            var a = new ItemStack(i, List.of());
            var b = new ItemStack(0, List.of(new ItemStack(0, List.of(new ItemStack(j, List.of())))));
            var carried = List.of(none, a, none);
            var worn = List.of(none, b);
            var expected = scanAll(new Player(carried, worn, false));
            visits = 0;
            assert expected.equals(scanAll(new Player(carried, worn, true)));
            assert visits <= 5;
        }
        var empty = new Player(Collections.nCopies(41, none), Collections.nCopies(8, none), true);
        visits = 0;
        scanAll(new Player(empty.items, empty.worn, false));
        int before = visits;
        visits = 0;
        scanAll(empty);
        assert before == 343 && visits == 49;
        System.out.println("Survey 16,384 pairs, empty slot visits " + before + " -> " + visits);
    }
}
""")
