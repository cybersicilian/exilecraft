package com.cybersicilian.exile_core.world.update;

import com.cybersicilian.exile_core.ExileCore;
import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A chunk saved with a cut mod's block reads as its replacement (#1569): a section stored the way chunk saving stores
 * it, with calcite's palette entry spelled as a block of a mod that is gone, is renamed by {@link BlockRenames} and
 * decoded with the chunk serialiser's own palette codec; the block comes back as the replacement, not air.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BlockRenamesGameTest {
    private static final String GONE = "gone_mod:marble";

    private BlockRenamesGameTest() {}

    @GameTest(template = "empty")
    public static void cutBlocksLoadAsTheirReplacements(GameTestHelper helper) {
        var codec = PalettedContainer.codecRW(Block.BLOCK_STATE_REGISTRY, BlockState.CODEC,
                PalettedContainer.Strategy.SECTION_STATES, Blocks.AIR.defaultBlockState());
        PalettedContainer<BlockState> saved = new PalettedContainer<>(Block.BLOCK_STATE_REGISTRY,
                Blocks.AIR.defaultBlockState(), PalettedContainer.Strategy.SECTION_STATES);
        saved.set(1, 2, 3, Blocks.CALCITE.defaultBlockState());
        CompoundTag states = (CompoundTag) codec.encodeStart(NbtOps.INSTANCE, saved).getOrThrow();
        ListTag palette = states.getList("palette", Tag.TAG_COMPOUND);
        for (int i = 0; i < palette.size(); i++) {
            CompoundTag entry = palette.getCompound(i);
            if (entry.getString("Name").equals("minecraft:calcite")) entry.putString("Name", GONE);
        }
        CompoundTag section = new CompoundTag();
        section.put("block_states", states);
        ListTag sections = new ListTag();
        sections.add(section);
        CompoundTag entity = new CompoundTag();
        entity.putString("id", GONE);
        ListTag entities = new ListTag();
        entities.add(entity);
        CompoundTag chunk = new CompoundTag();
        chunk.put("sections", sections);
        chunk.put("block_entities", entities);

        int changed = BlockRenames.apply(chunk, Map.of(GONE, "minecraft:tuff"));
        helper.assertTrue(changed == 2, "the palette entry and the block entity are renamed, not " + changed);
        PalettedContainer<BlockState> loaded = codec.parse(NbtOps.INSTANCE, states).getOrThrow();
        helper.assertTrue(loaded.get(1, 2, 3).is(Blocks.TUFF), "the cut block loads as its replacement");
        helper.assertTrue(loaded.get(0, 0, 0).isAir(), "the rest of the section is untouched");
        helper.assertTrue(entity.getString("id").equals("minecraft:tuff"), "the block entity's id follows");
        helper.assertTrue(BlockRenames.apply(chunk, Map.of(GONE, "minecraft:tuff")) == 0, "a second pass changes nothing");
        helper.succeed();
    }
}
