package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.growth.BloomStage;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.world.bloom.Blooms;
import com.cybersicilian.exile_core.world.bloom.GardenView;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GardenGameTest {
    private GardenGameTest() {}
    private static final BlockPos AT = new BlockPos(2,2,2);

    @GameTest(template = "room7", batch = "perk_verbs")
    public static void oneSeedHeadMakesOneSecondFlush(GameTestHelper h) {
        var l = h.getLevel();
        var pos = h.absolutePos(AT);
        l.setBlockAndUpdate(pos.below(),Blocks.DIRT.defaultBlockState());
        var flower = Blocks.POPPY.defaultBlockState();
        l.setBlockAndUpdate(pos,flower);
        var t = new CompoundTag();
        t.putLong("pos",pos.asLong());
        t.putString("kind",FlowerCare.CLIPPED);
        t.putString("block",PerkAction.name(flower));
        long now = l.getGameTime();
        t.putLong("end",now + GardenBeds.DAY + FlowerCare.OPEN);
        var data = FieldMarks.get(l);
        data.sites.put(pos.asLong(),t);
        try {
            var loaded = FieldMarks.load(data.save(new CompoundTag(),l.registryAccess()),l.registryAccess());
            var copy = loaded.sites.get(pos.asLong());
            h.assertTrue(FlowerCare.stage(copy,now+1199) == BloomStage.BUD && FlowerCare.stage(copy,now+1200) == BloomStage.BLOOM,
                    "the saved site must retain the actual opening boundary");
            h.assertTrue(FieldMarks.run(l,pos,copy) && GardenView.at(l,pos) == BloomStage.BUD,
                    "a clipped flower cannot yield the extra harvest early");
            copy.putLong("end",now + GardenBeds.DAY);
            data.sites.put(pos.asLong(),copy);
            h.assertTrue(FieldMarks.run(l,pos,copy) && Blooms.stage(l,pos,Blooms.window(Blocks.POPPY)) == BloomStage.BLOOM,
                    "visible and harvest stages must agree");
            var drop = new ItemEntity(l,pos.getX(),pos.getY(),pos.getZ(),new ItemStack(Items.POPPY));
            var drops = List.of(drop);
            h.assertTrue(FlowerCare.harvest(l,pos,flower,BloomStage.SEED,true,drops) == BloomStage.BLOOM
                    && drop.getItem().getCount() == 2, "one second flush");
            h.assertTrue(FlowerCare.harvest(l,pos,flower,BloomStage.SEED,true,drops) == BloomStage.SEED
                    && GardenView.at(l,pos) == null && drop.getItem().getCount() == 2, "no repeat harvest");
        } finally {
            data.sites.remove(pos.asLong());
            GardenView.show(l,pos,null);
        }
        h.succeed();
    }

    @GameTest(template = "room7", batch = "perk_verbs")
    public static void stakesAndCuttingsRequireLivingPlants(GameTestHelper h) {
        var l = h.getLevel();
        var pos = h.absolutePos(AT);
        var rose = Blocks.ROSE_BUSH.defaultBlockState();
        h.assertTrue(GardenBeds.cutting(l,pos,rose).is(Items.ROSE_BUSH)
                && GardenBeds.cutting(l,pos,rose.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF,DoubleBlockHalf.UPPER)).isEmpty(),
                "one cutting from a tall plant, never the upper half");
        var bush = Blocks.SWEET_BERRY_BUSH.defaultBlockState();
        h.assertTrue(GardenBeds.cutting(l,pos,bush).isEmpty()
                && GardenBeds.cutting(l,pos,bush.setValue(SweetBerryBushBlock.AGE,3)).is(Items.SWEET_BERRIES),
                "only a ripe bush yields a start");
        h.assertTrue(GardenBeds.cutting(l,pos,Blocks.WITHER_ROSE.defaultBlockState()).isEmpty(), "no rare rose copies");
        l.setBlockAndUpdate(pos.below(),Blocks.FARMLAND.defaultBlockState());
        l.setBlockAndUpdate(pos,Blocks.WHEAT.defaultBlockState());
        var stake = new CompoundTag();
        stake.putString("kind","stake");
        stake.putString("block","wheat");
        stake.putLong("end",l.getGameTime()+10);
        var data = FieldMarks.get(l);
        data.sites.put(pos.asLong(),stake);
        try {
            h.assertTrue(GardenBeds.staked(l,pos.north().east()) && !GardenBeds.staked(l,pos.east(2)), "one bed only");
            l.removeBlock(pos,false);
            h.assertTrue(!GardenBeds.staked(l,pos), "no stake left in an empty field");
        } finally {
            data.sites.remove(pos.asLong());
        }
        h.succeed();
    }

    @GameTest(template = "room7", batch = "perk_verbs")
    public static void hedgesNeedSupportAndARealPassage(GameTestHelper h) {
        var l = h.getLevel();
        var pos = h.absolutePos(AT);
        var p = MockPlayers.join(h,"garden_wall");
        try {
            p.moveTo(pos.south(2).getCenter());
            l.setBlockAndUpdate(pos,Blocks.OAK_FENCE.defaultBlockState());
            l.setBlockAndUpdate(pos.above(),Blocks.OAK_FENCE.defaultBlockState());
            l.setBlockAndUpdate(pos.above(2),Blocks.OAK_FENCE.defaultBlockState());
            l.setBlockAndUpdate(pos.above(2).east(),Blocks.GLASS.defaultBlockState());
            h.assertTrue(GardenBeds.grow(p,pos,Direction.EAST) == 2
                    && l.getBlockState(pos.above(2).east()).is(Blocks.GLASS) && GardenBeds.grow(p,pos,Direction.EAST) == 0,
                    "grow only against supports into empty space");
            var a = pos.east();
            var leaf = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
            h.assertTrue(!GardenBeds.lane(l,a,Direction.EAST), "one hedge is not a passage");
            for (int i = -1; i <= 1; ++i) {
                l.setBlockAndUpdate(a.south(i),leaf);
                l.setBlockAndUpdate(a.south(i).east(2),leaf);
            }
            h.assertTrue(GardenBeds.lane(l,a,Direction.EAST), "two planted rows make a path");
            l.setBlockAndUpdate(a.south(),leaf.setValue(LeavesBlock.PERSISTENT,false));
            h.assertTrue(!GardenBeds.lane(l,a,Direction.EAST), "wild leaves cannot stand in for a planted row");
        } finally {
            MockPlayers.leave(p);
        }
        h.succeed();
    }
}
