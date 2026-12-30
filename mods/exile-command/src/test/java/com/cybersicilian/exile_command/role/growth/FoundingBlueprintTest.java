package com.cybersicilian.exile_command.role.growth;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Read the shipped resource pair as data, without booting a server or assuming a generated fixture is current. */
class FoundingBlueprintTest {
    private static InputStream asset(String path) {
        var stream = FoundingBlueprintTest.class.getResourceAsStream("/data/exile_command/" + path);
        assertNotNull(stream, path);
        return stream;
    }

    private static Blueprint blueprint(String name) throws IOException {
        try (var in = new InputStreamReader(asset("command_blueprints/stamp/" + name + ".json"), StandardCharsets.UTF_8)) {
            return Blueprint.parse(ResourceLocation.parse("exile_command:stamp/" + name),
                    JsonParser.parseReader(in).getAsJsonObject());
        }
    }

    @Test void theSameEarlySiteHasTwoLocalWoodsThenEightAndKeepsItsFootprint() throws IOException {
        for (String name : Set.of("builders_shed", "crew_lodge")) {
            var bp = blueprint(name);
            assertTrue(Stamps.stampable(bp));
            var oak = bp.variants().getFirst();
            var start = new Stamps.Template(bp, oak, oak.stage(0).orElseThrow());
            var all = Stamps.choices(start, 1);
            assertEquals(Set.of("oak", "birch"), Stamps.choices(start, 0).stream()
                    .map(t -> t.variant().name()).collect(java.util.stream.Collectors.toSet()));
            assertTrue(Stamps.choices(start, -1).isEmpty());
            assertEquals(8, all.size());
            for (var t : all) {
                for (int turn = 0; turn < 4; turn++) assertArrayEquals(start.footprint(turn), t.footprint(turn));
                assertEquals(name.equals("crew_lodge") ? 4 : 0, t.first().beds());
            }
        }
    }

    @Test void theStructureContainsTheQuotedLogStoneAndFittingBill() throws IOException {
        for (String name : Set.of("builders_shed", "crew_lodge")) {
            boolean lodge = name.equals("crew_lodge");
            for (var v : blueprint(name).variants()) {
                var stage = v.stage(0).orElseThrow();
                Map<String, Integer> bill = new HashMap<>();
                try (var in = asset("structure/" + stage.structure().getPath() + ".nbt")) {
                    var root = NbtIo.readCompressed(in, NbtAccounter.create(512 * 1024));
                    var palette = root.getList("palette", Tag.TAG_COMPOUND);
                    var blocks = root.getList("blocks", Tag.TAG_COMPOUND);
                    int heads = 0, upper = 0;
                    for (int i = 0; i < blocks.size(); i++) {
                        var state = palette.getCompound(blocks.getCompound(i).getInt("state"));
                        var props = state.getCompound("Properties");
                        var id = state.getString("Name");
                        if (id.equals("minecraft:air")) continue;
                        if (props.getString("half").equals("upper")) { upper++; continue; }
                        if (props.getString("part").equals("head")) { heads++; continue; }
                        bill.merge(id, 1, Integer::sum);
                    }
                    assertEquals(lodge ? 4 : 0, heads);
                    assertEquals(1, upper);
                }
                String wood = "minecraft:" + v.name();
                assertEquals(Map.of(wood + "_log", lodge ? 72 : 49, "minecraft:cobblestone", lodge ? 76 : 47,
                        wood + "_door", 1, "minecraft:wall_torch", 1,
                        lodge ? "minecraft:white_bed" : "exile_core:workbench", lodge ? 4 : 1), bill);
            }
        }
    }
}
