package com.cybersicilian.exile_core.multiblock;

import com.cybersicilian.exile.rules.multiblock.BlockInfo;
import com.cybersicilian.exile.rules.multiblock.BlockLookup;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SavedMaterialsGameTest {
    private SavedMaterialsGameTest() {}

    private static MultiblockPattern pattern(String material) {
        return new MultiblockPattern(List.of(List.of("CBB", "B  ")), 'C',
                Map.of('B', List.of(BlockMatcher.parse(material))), Set.of(), List.of());
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "service_fittings")
    public static void retainOnlyTheExistingCells(GameTestHelper h) {
        var old = pattern("#minecraft:planks");
        var current = pattern("minecraft:iron_block");
        var def = new MultiblockDefinition(ResourceLocation.parse("exile_core:test"), current, 20, new JsonObject());
        var boards = BlockInfo.of("minecraft:oak_planks", "minecraft:planks");
        for (int turn = 0; turn < 4; turn++) {
            var cells = current.cells(turn);
            var stock = new HashMap<BlockPos, BlockInfo>();
            for (var c : cells) stock.put(new BlockPos(c.dx(), c.dy(), c.dz()), boards);
            BlockLookup at = (x,y,z) -> stock.getOrDefault(new BlockPos(x,y,z), BlockInfo.AIR);
            java.util.function.Function<MultiblockPattern.Cell,BlockInfo> read = c -> at.at(c.dx(),c.dy(),c.dz());
            var record = new SavedMaterials();
            var tag = new CompoundTag();
            record.load(tag, false);
            h.assertFalse(record.active(), "unformed controller inherited a permit");
            h.assertTrue(current.match(at, turn).isEmpty(), "new construction accepted old boards");
            record.save(tag);
            record.load(tag, true);
            h.assertFalse(record.active(), "new save became legacy on reload");
            tag = new CompoundTag();
            tag.putInt("stored", 37);
            record.load(tag, true);
            record.save(tag);
            record.load(tag, true);
            String site = "A/" + turn;
            h.assertTrue(record.survey(site, def, turn, read, old), "first complete survey did not commit");
            record.save(tag);
            h.assertTrue(tag.getInt("stored") == 37, "unrelated stock changed");
            var restored = new SavedMaterials();
            restored.load(tag, true);
            restored.survey(site, def, turn, read, old);
            h.assertTrue(current.match(at, turn, restored::allows).isPresent(), "lost existing build");
            h.assertTrue(current.match(at, turn+1, restored::allows).isEmpty(), "permit followed a turn");
            var copied = new SavedMaterials();
            copied.load(tag, true);
            copied.survey("B", def, turn, read, old);
            h.assertFalse(copied.active(), "permit followed relocation");
            var first = cells.getFirst();
            var pos = new BlockPos(first.dx(), first.dy(), first.dz());
            stock.put(pos, BlockInfo.of("minecraft:spruce_planks", "minecraft:planks"));
            restored.survey(site, def, turn, read, old);
            h.assertTrue(current.match(at, turn, restored::allows).isEmpty(), "new weak replacement");
            var damaged = new CompoundTag();
            restored.save(damaged);
            restored.load(damaged, false);
            restored.survey(site, def, turn, read, old);
            stock.put(pos, boards);
            h.assertTrue(current.match(at, turn, restored::allows).isEmpty(), "retired permit revived");
            stock.put(pos, BlockInfo.of("minecraft:iron_block"));
            h.assertTrue(current.match(at, turn, restored::allows).isPresent(), "new material rejected");
        }
        h.succeed();
    }
}
