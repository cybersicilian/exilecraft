package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.role.PlanBook;
import java.util.HashMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class ConstructionSupplyGameTest {
    private ConstructionSupplyGameTest() {}

    @GameTest(template = "field", timeoutTicks = 20)
    public static void aPieceIsSpentOnlyWhenItStands(GameTestHelper h) {
        var stock = new ConstructionSupply();
        var stone = Items.COBBLESTONE;
        h.assertTrue(stock.accept(stone, 64, 130, true) == 64 && stock.count(stone) == 0, "reading made a sale");
        h.assertTrue(stock.accept(stone, 64, 130, false) == 64, "first trip");
        h.assertTrue(stock.accept(stone, 64, 66, false) == 64 && stock.accept(stone, 64, 2, false) == 2, "last two units");
        h.assertTrue(stock.accept(stone, 64, 0, false) == 0 && stock.count(stone) == 130, "resold a complete order");
        h.assertTrue(stock.accept(Items.BARRIER, 1, 1, false) == 0, "sentinel advertised");
        var level = h.getLevel();
        var key = BuiltInRegistries.ITEM.getKey(stone);
        UUID id = UUID.randomUUID();
        TownBuilds book = TownBuilds.get(level);
        TownBuilds.Town town = book.town(id);
        BlockPos at = h.absolutePos(new BlockPos(3, 3, 3));
        PlanBook plans = PlanBook.get(level);
        try {
            town.supply.read(stock.save());
            var forecast = new HashMap<ResourceLocation, Long>();
            forecast.put(key, 2L);
            town.supply.includeIn(forecast);
            h.assertTrue(forecast.get(key) == 132L, "construction stock was counted twice or never counted");
            forecast.put(key, 0L);
            h.assertTrue(town.supply.count(stone) == 130, "away forecast withdrew real goods");
            h.assertTrue(plans.at(at).isEmpty() && plans.planPiece(level, at, Blocks.COBBLESTONE.defaultBlockState()),
                    "fixture plan not accepted");
            var gap = plans.at(at).orElseThrow();
            var w = new TownBuilds.Work("kit", 0);
            w.outstanding.add(at.asLong());
            town.cutting = w;
            h.assertTrue(!ConstructionSupply.available(level, gap)
                    && ConstructionSupply.outside(plans, town).getOrDefault(stone, 0) == 1, "unowned plan was payable");
            w.issued.put(at.asLong(), gap.time());
            town.cutting = TownBuilds.loadWork(TownBuilds.saveWork(w));
            h.assertTrue(ConstructionSupply.available(level, gap) && ConstructionSupply.outside(plans, town).isEmpty(),
                    "ownership disappeared on reload");
            h.assertTrue(!ConstructionSupply.build(level, gap, () -> false) && town.supply.count(stone) == 130,
                    "a blocked placement consumed the unit");
            h.assertTrue(ConstructionSupply.build(level, gap, () -> level.setBlock(at, gap.state(), 3)), "piece refused");
            plans.clear(at);
            h.assertTrue(!ConstructionSupply.build(level, gap, () -> true) && town.supply.count(stone) == 129,
                    "charged again after a robot or mender cleared the plan");
            h.succeed();
        } finally {
            if (town.cutting != null) plans.clear(at);
            book.towns().remove(id);
            book.setDirty();
        }
    }
}
