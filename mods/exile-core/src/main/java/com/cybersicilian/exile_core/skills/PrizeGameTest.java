package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PrizeGameTest {
    private PrizeGameTest() {}

    @GameTest(template="empty",batch="perk_verbs")
    public static void jackpotBeforeWishAndOnlyOnce(GameTestHelper h) {
        var p=MockPlayers.join(h,"wish_order");
        try {
            MockPlayers.trained(p,p.blockPosition(),Skill.named("rummaging"),99,ChestFinds.JACKPOT);
            var data=PerkAction.state(p);
            StarWishes.earn(data,OddJobsWaveTenPerks.MAKE_A_WISH,1);
            var table=LootTable.lootTable().setParamSet(LootContextParamSets.CHEST)
                    .withPool(LootPool.lootPool().setRolls(UniformGenerator.between(1,2))
                            .add(LootItem.lootTableItem(Items.STICK).setWeight(10000))
                            .add(LootItem.lootTableItem(Items.STICK).apply(SetItemCountFunction.setCount(UniformGenerator.between(2,5)))))
                    .build();
            table.setLootTableId(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID,"chests/prize_test"));
            var params=new LootParams.Builder(h.getLevel()).withParameter(LootContextParams.THIS_ENTITY,p)
                    .withParameter(LootContextParams.ORIGIN,p.position()).create(LootContextParamSets.CHEST);
            for (int draw=0;draw<2;draw++) {
                var result=table.getRandomItems(params,123L);
                h.assertTrue(result.stream().filter(s->s.is(Items.STICK)).mapToInt(ItemStack::getCount).sum()>=10,
                        "eligible five-stick entry and two rolls expected");
                h.assertTrue(!ChestFinds.available(p) && StarWishes.available(p)==(draw==0),
                        "jackpot pays first, then a single wish");
            }
        } finally { MockPlayers.leave(p); }
        h.succeed();
    }

    @GameTest(template="empty",batch="perk_verbs")
    public static void grabBagLeavesTheRemainder(GameTestHelper h) {
        var p=MockPlayers.join(h,"bag_partial");
        try {
            MockPlayers.trained(p,p.blockPosition(),Skill.named("rummaging"),99,OddJobsWaveNinePerks.GRAB_BAG);
            var bag=p.getInventory();
            for (int i=0;i<36;i++) bag.setItem(i,new ItemStack(Items.APPLE,64));
            bag.setItem(0,new ItemStack(Items.APPLE,62));
            var box=new SimpleContainer(27);
            box.setItem(0,new ItemStack(Items.DIRT,4));
            box.setItem(1,new ItemStack(Items.APPLE,7));
            p.containerMenu=ChestMenu.threeRows(41,bag,box);
            p.containerMenu.clicked(0,0,ClickType.QUICK_MOVE,p);
            h.assertTrue(box.getItem(0).getCount()==4 && box.getItem(1).getCount()==5
                    && bag.getItem(0).getCount()==64,"Leave junk and every apple that did not fit");
        } finally {
            p.containerMenu=p.inventoryMenu;
            MockPlayers.leave(p);
        }
        h.succeed();
    }
}
