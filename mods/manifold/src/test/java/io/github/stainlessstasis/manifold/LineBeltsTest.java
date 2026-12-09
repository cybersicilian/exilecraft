package io.github.stainlessstasis.manifold;

import com.google.gson.Gson;
import io.github.stainlessstasis.manifold.factory.FactoryNetwork;
import io.github.stainlessstasis.manifold.factory.LineBelts;
import io.github.stainlessstasis.manifold.factory.LineHandOff;
import io.github.stainlessstasis.manifold.rules.FactoryBelt;
import io.github.stainlessstasis.manifold.rules.FactoryLine;
import net.minecraft.core.GlobalPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Belts in a handed line (#2400): their JSON is the rules crate's {@code factory::Belt} (serde names, the drive tagged
 * by {@code kind}, a lumen's body left out), a gauge adds them as the line is handed, and they are restored only from a
 * line the keeper actually gives back.
 */
class LineBeltsTest {
    @BeforeAll
    static void fuels() {
        LineExportTest.fuels();
    }

    @AfterEach
    void clear() {
        LineHandOff.setKeeper(null);
        LineBelts.install(null);
    }

    @Test
    void beltsGoOutInTheRulesCratesShape() {
        FactoryLine line = new FactoryLine("l", 0);
        FactoryBelt plain = new FactoryBelt("a", 5, "kelp", FactoryBelt.Drive.shaft(64));
        FactoryBelt.Lane lane = new FactoryBelt.Lane(0, 1, 1);
        lane.carried.add(new FactoryBelt.Parcel(1, 2.5));
        plain.lanes.add(lane);
        line.belts.add(plain);
        line.belts.add(new FactoryBelt("b", 8, "steel_mesh", FactoryBelt.Drive.pulley(false, 2, 4.0, 15)));
        line.belts.add(new FactoryBelt("c", 20, null, FactoryBelt.Drive.lens(2, 8.0, 1, true)));
        String json = new Gson().toJson(line);
        assertTrue(json.contains("\"drive\":{\"kind\":\"shaft\",\"rpm\":64.0}"), json);
        assertTrue(json.contains("\"drive\":{\"kind\":\"wire\",\"power\":2,\"draw\":4.0,\"setpoint\":15}"), json);
        assertTrue(json.contains("\"drive\":{\"kind\":\"lens\",\"power\":2,\"draw\":8.0,\"hops\":1,\"reversed\":true}"), json);
        assertTrue(json.contains("\"lanes\":[{\"from\":0,\"to\":1,\"stack\":1,\"carried\":[{\"count\":1,\"at\":2.5}]}]"), json);
        assertFalse(json.contains("\"body\":null"), "a lumen's body is left out: " + json);
        assertEquals(1, plain.load());
    }

    /** Holds a line and gives it back as it was handed. */
    static final class Keeper implements LineHandOff.Keeper {
        final java.util.Map<String, FactoryLine> held = new java.util.HashMap<>();
        boolean absent;

        @Override
        public void hand(String lineId, long seq, GlobalPos at, FactoryLine line, java.util.function.Consumer<LineHandOff.Handed> done) {
            held.put(lineId, line);
            done.accept(LineHandOff.Handed.HELD);
        }

        @Override
        public void take(String lineId, long seq, java.util.function.Consumer<LineHandOff.Taken> done) {
            FactoryLine line = held.remove(lineId);
            done.accept(absent || line == null ? LineHandOff.Taken.ABSENT : new LineHandOff.Taken(line, false));
        }
    }

    /** Adds one belt between the line's first store and its second, and counts restores. */
    static final class Gauge implements LineBelts.Gauge {
        final List<String> restored = new ArrayList<>();

        @Override
        public void measure(String lineId, List<GlobalPos> places, FactoryLine line, LineBelts.Stores stores, Predicate<GlobalPos> loaded) {
            FactoryBelt b = new FactoryBelt("belt:" + lineId, 3, "kelp", FactoryBelt.Drive.shaft(32));
            b.lanes.add(new FactoryBelt.Lane(0, 1, 1));
            line.belts.add(b);
        }

        @Override
        public void restore(String lineId, FactoryLine taken) {
            taken.belts.forEach(b -> restored.add(b.id));
        }
    }

    @Test
    void aGaugeAddsBeltsAtHandOverAndRestoresThemOnlyFromALineGivenBack() {
        Keeper k = new Keeper();
        Gauge g = new Gauge();
        LineHandOff.setKeeper(k);
        LineBelts.install(g);
        FactoryNetwork n = FactoryNetwork.create();
        LineExportTest.build(n);
        n.tickHandOff(20, p -> false);
        assertFalse(k.held.isEmpty());
        assertTrue(k.held.values().stream().allMatch(l -> l.belts.size() == 1), "the gauge's belt goes with each line");
        n.tickHandOff(40, p -> true);
        assertFalse(g.restored.isEmpty(), "a line given back restores its belts");

        g.restored.clear();
        k.absent = true;
        n.tickHandOff(60, p -> false);
        n.tickHandOff(80, p -> true);
        assertTrue(g.restored.isEmpty(), "a line the keeper never had leaves its belts as they stood");
    }
}
