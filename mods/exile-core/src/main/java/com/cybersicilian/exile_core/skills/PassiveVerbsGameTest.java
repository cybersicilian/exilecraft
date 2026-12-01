package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The passives #1266 rewrote as verbs: a crystal cluster's shards are Arcana's yield (never under silk touch), and a
 * chest's extra find only ever grows a stackable stack already in it.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PassiveVerbsGameTest {
    private PassiveVerbsGameTest() {}

    @GameTest(template = "empty")
    public static void aCrystalClusterIsArcanasYield(GameTestHelper h) {
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
        List<ItemEntity> shards = List.of(new ItemEntity(h.getLevel(), at.getX(), at.getY(), at.getZ(), new ItemStack(Items.AMETHYST_SHARD, 4)));
        List<ItemEntity> silk = List.of(new ItemEntity(h.getLevel(), at.getX(), at.getY(), at.getZ(), new ItemStack(Items.AMETHYST_CLUSTER)));
        h.assertValueEqual("arcana.crystal_yield", SkillPassives.dropStat(Blocks.AMETHYST_CLUSTER.defaultBlockState(), pick, shards), "shards");
        h.assertTrue(SkillPassives.dropStat(Blocks.AMETHYST_CLUSTER.defaultBlockState(), pick, silk) == null, "silk touch adds nothing");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aChestsExtraFindGrowsOnlyAStackableStack(GameTestHelper h) {
        List<ItemStack> loot = new ArrayList<>(List.of(new ItemStack(Items.IRON_SWORD), new ItemStack(Items.BREAD, 3)));
        h.assertTrue(ChestFinds.growOne(loot, h.getLevel().getRandom()), "a find grew");
        h.assertValueEqual(4, loot.get(1).getCount(), "bread");
        h.assertValueEqual(1, loot.get(0).getCount(), "the sword is never copied");
        h.assertTrue(!ChestFinds.growOne(new ArrayList<>(List.of(new ItemStack(Items.IRON_SWORD))), h.getLevel().getRandom()), "gear alone grows nothing");
        h.succeed();
    }
}
