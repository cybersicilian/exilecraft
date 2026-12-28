import com.cybersicilian.exile_core.client.perf.ExactVariant;
import com.mojang.serialization.MapCodec;
import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

public final class CheckExactVariants {
    static final class State extends StateHolder<String, State> {
        State(String owner, Reference2ObjectArrayMap<Property<?>, Comparable<?>> row, MapCodec<State> codec) {
            super(owner, row, codec);
        }
    }

    static void replay(String name, int... widths) {
        var builder = new StateDefinition.Builder<String, State>(name);
        for (int i = 0; i < widths.length; i++) builder.add(widths[i] == 2
                ? BooleanProperty.create("p" + i) : IntegerProperty.create("p" + i, 0, widths[i] - 1));
        var definition = builder.create(s -> null, State::new);
        var states = definition.getPossibleStates();
        long matched = 0;
        for (var state : states) {
            var row = new HashMap<>(state.getValues());
            Predicate<State> test = other -> row.entrySet().stream().allMatch(entry ->
                    entry.getValue().equals(other.getValue(entry.getKey())));
            var fast = ExactVariant.select(definition, row, test);
            if (states.size() >= 64) {
                assert fast instanceof ExactVariant<State> exact && exact.states() == states && exact.selected() == state;
                matched++;
                assert ExactVariant.select(definition, row, s -> false).test(state) == false;
            } else assert fast == test;
            for (var other : states) assert test.test(other) == (state == other);
            row.remove(row.keySet().iterator().next());
            assert ExactVariant.select(definition, row, test) == test;
        }
        System.out.printf("%s %d exact, %d reference comparisons%n", name, matched, (long) states.size()*states.size());
    }

    public static void main(String[] args) throws Exception {
        var transformer = OfflineMixin.start("variants.json");
        String name = "net.minecraft.client.resources.model.BlockStateModelLoader";
        try (var raw = ClassLoader.getSystemResourceAsStream(name.replace('.', '/') + ".class")) {
            var node = new ClassNode();
            new ClassReader(transformer.transformClassBytes(name, name, raw.readAllBytes())).accept(node, 0);
            for (String hook : List.of("exile$select", "exile$single")) {
                boolean seen = false;
                for (var method : node.methods) for (var insn : method.instructions)
                    if (insn instanceof MethodInsnNode call && call.name.contains(hook)) seen = true;
                assert seen : hook;
            }
        }
        replay("bench", 17, 4, 8, 2);
        replay("couch", 16, 4, 8, 2);
        replay("lantern", 4, 6, 2, 16, 2);
        replay("small", 4, 2);
    }
}
