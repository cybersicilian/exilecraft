package com.cybersicilian.exile_core.rockhound;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.FurnitureTable;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Rockhounding (#315): a forced roll in a specimen's band finds it, the find pays once, and it is decor. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SpecimenGameTest {
    private SpecimenGameTest() {}

    @GameTest(template = "empty")
    public static void forcedRollFindsPaysOnceAndIsDecor(GameTestHelper helper) {
        BlockPos rel = new BlockPos(1, 1, 1);
        BlockPos at = helper.absolutePos(rel);
        SpecimenTable.Row row = SpecimenTable.rows().stream()
                .filter(r -> at.getY() >= r.minY() && at.getY() <= r.maxY() && r.biome() == null
                        && r.dugWith(new ItemStack(Items.IRON_PICKAXE))).findFirst().orElse(null);
        if (row == null) { helper.fail("no specimen row without a biome covers y " + at.getY()); return; }
        Block host = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getTag(row.in())
                .flatMap(t -> t.stream().findFirst()).map(h -> h.value()).orElse(Blocks.STONE);
        helper.setBlock(rel, host);
        ServerPlayer player = MockPlayers.join(helper, "rockhound");
        Specimens.forceRoll(true);
        try {
            ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, pick);
            List<ItemStack> drops = Block.getDrops(helper.getLevel().getBlockState(at), helper.getLevel(), at, null, player, pick);
            Block specimen = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(row.result());
            if (drops.stream().noneMatch(s -> s.is(specimen.asItem()))) { helper.fail("no " + row.result() + " in " + drops); return; }
            if (!ExileXp.of(player).progress().seen("specimen:" + row.result())) { helper.fail("the first find was not recorded"); return; }
            if (Specimens.found(player, row) != 0) { helper.fail("a second find paid XP again"); return; }
            var spec = FurnitureTable.INSTANCE.forBlock(specimen.defaultBlockState());
            if (spec == null || !"decor".equals(spec.category())) { helper.fail(row.result() + " is not decor in the furniture table"); return; }
            helper.succeed();
        } finally {
            Specimens.forceRoll(false);
            MockPlayers.leave(player);
        }
    }
}
