package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class OffMapGameTest {
    private OffMapGameTest() {}

    @GameTest(template = "room7", batch = "perk_verbs")
    public static void rationsNeedARealRollAndFeralNeedsADay(GameTestHelper h) {
        var p = MockPlayers.join(h,"off_map");
        var l = h.getLevel();
        try {
            var pos = h.absolutePos(new BlockPos(3,1,2));
            MockPlayers.trained(p,pos.west(),Skill.named("getting_lost"),99,OddJobsWaveSevenPerks.BUSHWHACK,
                    OddJobsWaveSevenPerks.LUCKY_FIND,OddJobsWaveSevenPerks.FERAL);
            var wolf = h.spawn(EntityType.WOLF,new BlockPos(4,1,3));
            var brush = Blocks.SWEET_BERRY_BUSH.defaultBlockState();
            h.assertTrue(!OffMap.freeStride(p,brush),"without any maps, travel is ordinary");
            p.getInventory().add(MapItem.create(l,pos.getX()+20000,pos.getZ(),(byte)0,false,false));
            h.assertTrue(OffMap.freeStride(p,brush) && OffMap.freeStride(p,Blocks.POWDER_SNOW.defaultBlockState())
                    && !OffMap.freeStride(p,Blocks.COBWEB.defaultBlockState()),"use drawn ground and only the named hazards");
            l.setBlockAndUpdate(pos,Blocks.CHEST.defaultBlockState());
            var chest = (ChestBlockEntity) l.getBlockEntity(pos);
            chest.unpackLootTable(p);
            h.assertTrue(chest.isEmpty(),"an empty homemade chest cannot produce bread");
            chest.setLootTable(BuiltInLootTables.EMPTY);
            chest.unpackLootTable(p);
            var meal = chest.removeItemNoUpdate(0);
            h.assertTrue(meal.is(Items.BREAD) && meal.getCount() == 2,"spare slot on a fresh treasure roll");
            chest.unpackLootTable(p);
            h.assertTrue(chest.isEmpty(),"reopening is not a new roll");
            PerkAction.state(p).putInt("offMapTicks",OffMap.DAY - 1);
            h.assertTrue(!OffMap.calm(p,wolf),"one tick short");
            OffMap.advance(p,ChartPerks.lost(p));
            h.assertTrue(OffMap.calm(p,wolf),"a day on blank ground");
            OffMap.advance(p,false);
            h.assertTrue(!OffMap.calm(p,wolf),"known ground breaks the streak");
        } finally {
            MockPlayers.leave(p);
        }
        h.succeed();
    }

    @GameTest(template = "room7", batch = "perk_verbs")
    public static void unlitSmokeCanBeatACloserSearchOrder(GameTestHelper h) {
        var l = h.getLevel();
        var at = h.absolutePos(new BlockPos(2,3,2));
        var smoke = at.offset(1,1,1);
        l.setBlockAndUpdate(smoke,Blocks.STONE.defaultBlockState());
        l.setBlockAndUpdate(at.east(2),Blocks.GLOWSTONE.defaultBlockState());
        var site = new CompoundTag();
        site.putString("kind","smoke");
        site.putString("block","stone");
        site.putLong("end",l.getGameTime()+20);
        var data = FieldMarks.get(l);
        data.sites.put(smoke.asLong(),site);
        try {
            h.assertTrue(smoke.equals(OffMap.beacon(l,at)),"nearer smoke wins even when more grid steps away");
            site.putLong("end",l.getGameTime());
            h.assertTrue(at.east(2).equals(OffMap.beacon(l,at)),"expired smoke no longer guides anyone");
        } finally {
            data.sites.remove(smoke.asLong());
        }
        h.succeed();
    }
}
