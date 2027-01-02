package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PaverGameTest {
    @GameTest(template = "empty", templateNamespace = "exile_core")
    public static void aPaverPaysOnlyForClearTiles(GameTestHelper h) {
        var id = ResourceLocation.parse("createdieselgenerators:asphalt_block");
        var block = BuiltInRegistries.BLOCK.getOptional(id);
        if (block.isEmpty()) { h.succeed(); return; }
        var player = MockPlayers.join(h, "road_builder");
        var row = new BlockPos(3, 1, 3);
        var paver = new AsphaltPaver(CommonsRegistries.PAVER.get(), h.getLevel());
        try {
            for (int x = -1; x <= 1; x++) h.setBlock(row.offset(x, 0, 0), Blocks.DIRT);
            h.setBlock(row.west().above(), Blocks.STONE);
            player.moveTo(h.absolutePos(row.south(2)).getCenter());
            paver.moveTo(h.absolutePos(row.above()).getBottomCenter());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(block.get(), 3));
            paver.interact(player, InteractionHand.MAIN_HAND);
            h.assertTrue(paver.load() == 3 && player.getMainHandItem().isEmpty(), "Hopper loading");
            paver.pave(h.getLevel(), player, h.absolutePos(row), Direction.SOUTH);
            h.assertTrue(paver.load() == 1, "A blocked shoulder must not consume asphalt");
            h.assertBlockPresent(block.get(), row);
            h.assertBlockPresent(block.get(), row.east());
            h.assertBlockPresent(Blocks.DIRT, row.west());
            h.assertBlockPresent(Blocks.STONE, row.west().above());
            CompoundTag tag = paver.saveWithoutId(new CompoundTag());
            var restored = new AsphaltPaver(CommonsRegistries.PAVER.get(), h.getLevel());
            restored.load(tag);
            h.assertTrue(restored.load() == 1, "Hopper stock survives reload");
            h.setBlock(row.west().above(), Blocks.AIR);
            restored.pave(h.getLevel(), player, h.absolutePos(row), Direction.SOUTH);
            h.assertTrue(restored.load() == 0, "Existing asphalt should not be paid for twice");
            h.assertBlockPresent(block.get(), row.west());
        } finally {
            MockPlayers.leave(player);
        }
        h.succeed();
    }
}
