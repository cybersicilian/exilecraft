package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile_legends.ExileLegends;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The underground trader (#1181): a camp's trader stays for good, buys raw ore for coins, and sells for less to a
 * customer they regard.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DeepCampsGameTest {
    private DeepCampsGameTest() {}

    @GameTest(template = "empty")
    public static void aDeepCampKeepsALastingTrader(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(2, 2, 2));
        level.setBlockAndUpdate(at.below(), Blocks.STONE.defaultBlockState());
        WanderingTrader trader = DeepCamps.camp(level, at);
        DeepCamps data = DeepCamps.get(level.getServer());
        if (trader == null) { h.fail("a camp should have its trader"); return; }
        boolean lasting = trader.getDespawnDelay() == 0 && trader.isPersistenceRequired();
        boolean kept = data.campOf(trader).isPresent();
        MerchantOffers cold = DeepCamps.offers(level, 0), warm = DeepCamps.offers(level, 30);
        boolean buysIron = cold.stream().anyMatch(o -> o.getItemCostA().item().value() == Items.RAW_IRON);
        // The cage holds a canary the mine air hears (#3279), when Naturalist is in the pack.
        boolean canary = !net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.containsKey(DeepCamps.CANARY)
                || cold.stream().map(MerchantOffer::getResult).filter(s -> s.is(net.minecraft.core.registries.BuiltInRegistries.ITEM
                        .get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("supplementaries", "cage"))))
                .anyMatch(s -> s.saveOptional(level.registryAccess()) instanceof net.minecraft.nbt.CompoundTag c
                        && com.cybersicilian.exile_core.critters.KeptCreatures.find(c,
                                t -> t.is(com.cybersicilian.exile_core.mine.DeepMine.CANARIES)).isPresent());
        boolean cheaper = false;
        for (int i = 0; i < cold.size(); i++) {
            MerchantOffer c = cold.get(i), w = warm.get(i);
            if (w.getItemCostA().count() < c.getItemCostA().count()) cheaper = true;
        }
        data.campOf(trader).ifPresent(data.camps::remove);
        trader.discard();
        if (!lasting) h.fail("the deep trader should never leave");
        else if (!kept) h.fail("the trader should be marked as its camp's");
        else if (!buysIron) h.fail("the trader should buy raw iron");
        else if (!cheaper) h.fail("regard should take something off a price");
        else if (!canary) h.fail("the cage for sale should hold a canary the mine air hears");
        else h.succeed();
    }
}
