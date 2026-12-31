package com.cybersicilian.exile_core.compat.ars.runes;

import com.cybersicilian.exile_core.ExileCore;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GatherGameTest {
    private GatherGameTest() {}

    @GameTest(template="empty", batch="rune_inputs")
    public static void partialDeliverySurvivesReload(GameTestHelper h) {
        var level=h.getLevel();
        var pos=h.absolutePos(new BlockPos(1,1,1));
        var dest=pos.north().above();
        var rune=new RuneEntity(pos,Runes.RUNE.get().defaultBlockState());
        rune.face=Direction.NORTH;
        level.setBlockAndUpdate(dest,Blocks.CHEST.defaultBlockState());
        var chest=(ChestBlockEntity)level.getBlockEntity(dest);
        for(int i=1;i<chest.getContainerSize();i++)chest.setItem(i,new ItemStack(Items.STONE,64));
        int cap=Math.min(chest.getMaxStackSize(),new ItemStack(Items.WHEAT).getMaxStackSize());
        chest.setItem(0,new ItemStack(Items.WHEAT,cap-1));
        var drop=new ItemEntity(level,pos.getX()+.5,pos.getY()+1,pos.getZ()+.5,new ItemStack(Items.WHEAT,3));
        drop.setNoPickUpDelay();
        level.addFreshEntity(drop);
        var first=new Gather();
        first.accept(rune,Set.of(drop.getUUID()),10);
        h.assertTrue(first.deliver(level,rune,10)&&drop.getItem().getCount()==2,"one item fits");
        h.assertTrue(!first.deliver(level,rune,11)&&chest.countItem(Items.WHEAT)==cap,"full chest preserves remainder");
        var saved=new CompoundTag();
        first.save(saved);
        var retry=new Gather();
        retry.load(saved);
        chest.removeItemNoUpdate(1);
        h.assertTrue(retry.deliver(level,rune,30)&&!drop.isAlive(),"remainder delivered after reload");
        h.assertTrue(!retry.deliver(level,rune,50)&&chest.countItem(Items.WHEAT)==cap+2,"no duplication");
        h.succeed();
    }
}
