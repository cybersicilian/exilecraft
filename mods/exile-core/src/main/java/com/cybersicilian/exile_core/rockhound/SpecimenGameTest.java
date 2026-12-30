package com.cybersicilian.exile_core.rockhound;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.bestiary.GemStacks;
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

/**
 * Rockhounding (#315): a forced roll in a specimen's band finds it, the find pays once, and it is decor. Gem finds
 * (#1512): a gem row finds its gem uncut at no less than its floor, and Heartstone on an iron vein's heart gives one
 * hematite more, only to the perk's holder.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SpecimenGameTest {
    private SpecimenGameTest() {}

    @GameTest(template = "empty", batch = "rockhound")
    public static void forcedRollFindsPaysOnceAndIsDecor(GameTestHelper helper) {
        BlockPos rel = new BlockPos(1, 1, 1);
        BlockPos at = helper.absolutePos(rel);
        SpecimenTable.Row row = SpecimenTable.rows().stream()
                .filter(r -> at.getY() >= r.minY() && at.getY() <= r.maxY() && r.everywhere() && r.gem() == null && r.heart() == 0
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

    @GameTest(template = "empty", batch = "rockhound")
    public static void gemRowFindsItsGemUncut(GameTestHelper helper) {
        BlockPos rel = new BlockPos(1, 1, 1);
        BlockPos at = helper.absolutePos(rel);
        SpecimenTable.Row row = SpecimenTable.rows().stream()
                .filter(r -> r.gem() != null && r.heart() == 0 && r.everywhere() && at.getY() >= r.minY() && at.getY() <= r.maxY()
                        && r.dugWith(new ItemStack(Items.IRON_PICKAXE))).findFirst().orElse(null);
        if (row == null) { helper.fail("no gem row without a biome or ring covers y " + at.getY()); return; }
        if (GemStacks.stack(row.gem()).isEmpty()) {
            ExileCore.LOGGER.warn("Gem find GameTest skipped: Apotheosis's gems are missing");
            helper.succeed();
            return;
        }
        helper.setBlock(rel, host(row));
        ServerPlayer player = MockPlayers.join(helper, "gem_rockhound");
        Specimens.forceRoll(true);
        try {
            List<ItemStack> drops = dig(helper, player, at);
            ItemStack gem = drops.stream().filter(s -> GemStacks.gem(s).map(row.gem()::equals).orElse(false)).findFirst().orElse(ItemStack.EMPTY);
            if (gem.isEmpty()) { helper.fail("no " + row.gem() + " in " + drops); return; }
            int purity = GemStacks.purity(gem).map(GemStacks.PURITIES::indexOf).orElse(-1);
            if (purity < row.minPurity()) { helper.fail(row.gem() + " came cut at purity " + purity + ", under its floor " + row.minPurity()); return; }
            helper.succeed();
        } finally {
            Specimens.forceRoll(false);
            MockPlayers.leave(player);
        }
    }

    @GameTest(template = "empty", batch = "rockhound")
    public static void heartstoneOnAnIronHeartGivesHematite(GameTestHelper helper) {
        SpecimenTable.Row heart = SpecimenTable.rows().stream()
                .filter(r -> r.heart() > 0 && r.gem() != null && r.in().location().toString().equals("c:ores/iron")).findFirst().orElse(null);
        if (heart == null) { helper.fail("no Heartstone row for iron ore"); return; }
        if (GemStacks.stack(heart.gem()).isEmpty()) {
            ExileCore.LOGGER.warn("Heartstone GameTest skipped: Apotheosis's gems are missing");
            helper.succeed();
            return;
        }
        BlockPos rel = new BlockPos(2, 2, 2);
        BlockPos at = helper.absolutePos(rel);
        helper.setBlock(rel, Blocks.IRON_ORE);
        net.minecraft.core.Direction[] faces = net.minecraft.core.Direction.values();
        for (int i = 0; i < heart.heart(); i++) helper.setBlock(rel.relative(faces[i]), Blocks.IRON_ORE);
        ServerPlayer player = MockPlayers.join(helper, "heartstone");
        Specimens.forceRoll(true);
        try {
            helper.assertValueEqual(heart.heart(), GemFinds.touching(helper.getLevel(), at, heart),
                    "Streak Test finds the qualifying faces before the first hit");
            long without = dig(helper, player, at).stream().filter(s -> GemStacks.gem(s).map(heart.gem()::equals).orElse(false)).count();
            ExileXp.of(player).progress().restorePerk(GemFinds.HEARTSTONE);
            long with = dig(helper, player, at).stream().filter(s -> GemStacks.gem(s).map(heart.gem()::equals).orElse(false)).count();
            if (with != without + 1) { helper.fail("Heartstone gave " + (with - without) + " more " + heart.gem() + ", not one"); return; }
            helper.setBlock(rel.relative(faces[0]), Blocks.STONE);
            helper.assertValueEqual(heart.heart()-1, GemFinds.touching(helper.getLevel(), at, heart),
                    "Streak Test loses the exposed face before the next hit");
            if (heart.heart() > 0 && dig(helper, player, at).stream().filter(s -> GemStacks.gem(s).map(heart.gem()::equals).orElse(false)).count()
                    != without) { helper.fail("a block touching too little ore counted as the heart"); return; }
            helper.succeed();
        } finally {
            Specimens.forceRoll(false);
            MockPlayers.leave(player);
        }
    }

    private static Block host(SpecimenTable.Row row) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getTag(row.in())
                .flatMap(t -> t.stream().findFirst()).map(h -> h.value()).orElse(Blocks.STONE);
    }

    /** The drops of the block at {@code at} broken by the player with an iron pick. */
    private static List<ItemStack> dig(GameTestHelper helper, ServerPlayer player, BlockPos at) {
        ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, pick);
        return Block.getDrops(helper.getLevel().getBlockState(at), helper.getLevel(), at, null, player, pick);
    }
}
