package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.Toxins;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.pollution.PollutionData;
import com.cybersicilian.exile_core.pollution.PollutionService;
import com.cybersicilian.exile_core.pollution.PollutionTable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Grow clean (#2385): the same ripe potatoes in an open field come out stamped with a toxin load under heavy smog and
 * clean in clean air. The drops are rolled through the crop's loot table, as every harvester does. The level's air map
 * is saved before and put back after. The sealed, filtered room's side is covered by {@code ToxinsTest} (rules).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GrownWhereGameTest {
    private GrownWhereGameTest() {}

    @GameTest(template = "empty")
    public static void smogTaintsTheOpenFieldsHarvest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos rel = new BlockPos(1, 2, 1);
        BlockPos crop = helper.absolutePos(rel);
        helper.setBlock(rel.below(), Blocks.FARMLAND.defaultBlockState());
        BlockState ripe = Blocks.POTATOES.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE);
        helper.setBlock(rel, ripe);

        PollutionData data = PollutionData.get(level);
        Map<Long, Double> saved = new HashMap<>(data.air());
        PollutionService.INSTANCE.addAir(level, crop, PollutionTable.INSTANCE.effects().heavy() * 2 + 1);
        Toxins.Load smog = load(Block.getDrops(ripe, level, crop, null));
        Map<Long, Double> clear = new HashMap<>(saved);
        clear.remove(ChunkPos.asLong(crop.getX() >> 4, crop.getZ() >> 4));
        data.set(clear);
        Toxins.Load clean = load(Block.getDrops(ripe, level, crop, null));
        data.set(saved);
        helper.setBlock(rel, Blocks.AIR.defaultBlockState());
        helper.setBlock(rel.below(), Blocks.AIR.defaultBlockState());

        if (smog.clean()) {
            helper.fail("Potatoes harvested under heavy smog carried no toxin load");
            return;
        }
        if (!clean.clean()) {
            helper.fail("Potatoes harvested in clean air carried " + clean);
            return;
        }
        helper.succeed();
    }

    /** The worst load on any potato dropped; none when no potato drops or none carries one. */
    private static Toxins.Load load(List<ItemStack> drops) {
        Toxins.Load worst = Toxins.Load.NONE;
        for (ItemStack s : drops) if (s.is(Items.POTATO)) worst = Toxins.Load.worse(worst, GrownWhere.load(s));
        return worst;
    }
}
