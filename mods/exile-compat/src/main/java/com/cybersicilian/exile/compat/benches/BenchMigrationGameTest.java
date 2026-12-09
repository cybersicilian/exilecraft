package com.cybersicilian.exile.compat.benches;

import com.cybersicilian.exile.compat.ExileCompat;
import earth.terrarium.handcrafted.common.blocks.BenchBlock;
import earth.terrarium.handcrafted.common.blocks.base.properties.OptionalColorProperty;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class BenchMigrationGameTest {
    private BenchMigrationGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID, batch = "compact_benches")
    public static void migratesEveryCushionAcrossPackedSection(GameTestHelper helper) {
        Block bench = BuiltInRegistries.BLOCK.stream().filter(CompactBench.class::isInstance).findFirst().orElseThrow();
        helper.assertTrue(bench.getStateDefinition().getPossibleStates().size() == 128, "compact state count");
        helper.assertTrue(!bench.defaultBlockState().hasBlockEntity(), "a bare bench does not have a block entity");
        helper.assertTrue(!bench.defaultBlockState().hasProperty(BenchBlock.COLOR), "the palette has no legacy dye");

        var blockStates = new CompoundTag();
        var palette = new ListTag();
        var colors = OptionalColorProperty.values();
        SimpleBitStorage data = new SimpleBitStorage(5, 4096);
        for (int i = 0; i < colors.length; i++) {
            CompoundTag state = NbtUtils.writeBlockState(bench.defaultBlockState());
            CompoundTag properties = state.getCompound("Properties");
            properties.remove("cushioned");
            properties.putString("color", colors[i].getSerializedName());
            palette.add(state);
            data.set(4095 - i, i);
        }
        blockStates.put("palette", palette);
        blockStates.putLongArray("data", data.getRaw());
        var stains = new ListTag();
        ChunkPos chunk = new ChunkPos(-2, 3);
        helper.assertTrue(LegacyBenchColors.section(blockStates, chunk, -3, stains), "old palette was migrated");
        helper.assertTrue(stains.size() == 16, "only colored benches get sparse data");
        for (int i = 0; i < stains.size(); i++) {
            var stored = stains.getCompound(i);
            int index = 4095 - (16 - i);
            var pos = new BlockPos(chunk.getMinBlockX() + (index & 15), -48 + (index >> 8),
                    chunk.getMinBlockZ() + ((index >> 4) & 15));
            helper.assertTrue(stored.equals(LegacyBenchColors.cushion(pos, colors[16 - i])), "color/position mismatch");
        }
        helper.assertTrue(!LegacyBenchColors.section(blockStates, chunk, -3, new ListTag()), "migration is idempotent");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID, batch = "compact_benches")
    public static void templateRetainsDifferentDyesInAlternatePalettes(GameTestHelper helper) {
        Block bench = BuiltInRegistries.BLOCK.stream().filter(CompactBench.class::isInstance).findFirst().orElseThrow();
        var original = new CompoundTag();
        original.put("size", coords(2, 1, 1));
        var cells = new ListTag();
        for (int x = 0; x < 2; x++) {
            var cell = new CompoundTag();
            cell.putInt("state", x);
            cell.put("pos", coords(x, 0, 0));
            cells.add(cell);
        }
        original.put("blocks", cells);
        var palettes = new ListTag();
        for (String[] pair : new String[][]{{"none", "red"}, {"blue", "green"}}) {
            var palette = new ListTag();
            for (String dye : pair) {
                CompoundTag state = NbtUtils.writeBlockState(bench.defaultBlockState());
                CompoundTag properties = state.getCompound("Properties");
                properties.remove("cushioned");
                properties.putString("color", dye);
                palette.add(state);
            }
            palettes.add(palette);
        }
        original.put("palettes", palettes);

        var blocks = helper.getLevel().registryAccess().lookupOrThrow(Registries.BLOCK);
        var template = new StructureTemplate();
        template.load(blocks, original);
        CompoundTag saved = template.save(new CompoundTag());
        template.load(blocks, saved);
        saved = template.save(new CompoundTag());
        ListTag restored = saved.getList("palettes", Tag.TAG_LIST);
        for (int i = 0; i < 2; i++) {
            ListTag palette = restored.getList(i);
            ListTag blocksOut = saved.getList("blocks", Tag.TAG_COMPOUND);
            for (int j = 0; j < blocksOut.size(); j++) {
                CompoundTag row = blocksOut.getCompound(j);
                int x = row.getList("pos", Tag.TAG_INT).getInt(0);
                helper.assertTrue(palette.getCompound(row.getInt("state")).equals(palettes.getList(i).getCompound(x)),
                        "palette color and position were preserved");
            }
        }
        helper.succeed();
    }

    private static ListTag coords(int x, int y, int z) {
        var list = new ListTag();
        list.add(IntTag.valueOf(x));
        list.add(IntTag.valueOf(y));
        list.add(IntTag.valueOf(z));
        return list;
    }
}
