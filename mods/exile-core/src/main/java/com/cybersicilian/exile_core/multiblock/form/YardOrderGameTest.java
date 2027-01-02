package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.panel.FormedHost;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.QueueView;
import com.cybersicilian.exile_core.stoneworks.StoneYard;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class YardOrderGameTest {
    @GameTest(template="empty",batch="exile_machine_frame")
    public static void mixedRubbleAndIndependentTables(GameTestHelper h) {
        var f=FormGameTest.build(h,StoneYard.ID,FormGameTest.hammer());
        var c=f.controller();
        var level=h.getLevel();
        var frame=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:bronze_machine_frame")).orElseThrow();
        for (int x:new int[]{-2,-1,1,2}) h.setBlock(c.offset(x,0,1),frame);
        h.assertTrue(FormGameTest.strikeAt(h,c,f.hammer())==FormService.Outcome.FORMED,"yard formation");
        var m=(FormedMasterBlockEntity)h.getBlockEntity(c);
        var at=h.absolutePos(c.offset(-1,0,1));
        var reg=level.registryAccess();
        var actor=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"YardTester"));
        actor.getAbilities().mayBuild=true;
        class Desk {
            QueueView view() { return new FormedHost(m).recipe().orders(); }
            void edit(String action) { h.assertTrue(OrderBook.edit(m,actor,action,view().revision()),action); }
            int remaining() {
                var data=m.data().getCompound("yard");
                int count=data.getInt("count");
                for (var item:data.getList("reserves",10)) count+=((net.minecraft.nbt.CompoundTag)item).getInt("count");
                return count;
            }
        }
        var desk=new Desk();
        h.assertTrue(FrameSocket.mount(m,at,Direction.SOUTH,FacadeItem.stack(FrameSocket.Role.PANEL,PanelGrade.DURATIUM)),
                "fitted controller");
        actor.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.COBBLESTONE));
        desk.edit("add:0:0");
        actor.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.DIORITE));
        desk.edit("add:1:0");
        desk.edit("plan:1:0");
        h.assertTrue(desk.view().lanes()==2 && desk.view().active()==1,"panel supplied cutters");
        var bed=FormedItemFaces.at(level,h.absolutePos(c.west()));
        var tables=FormedItemFaces.at(level,h.absolutePos(c.east()));
        h.assertTrue(bed!=null && tables!=null,"no physical stock ports");
        h.assertTrue(bed.insertItem(0,new ItemStack(Items.COBBLESTONE,2),true).isEmpty() && desk.remaining()==0,
                "probe consumed rubble");
        h.assertTrue(bed.insertItem(0,new ItemStack(Items.COBBLESTONE,2),false).isEmpty()
                && bed.insertItem(0,new ItemStack(Items.DIORITE,2),false).isEmpty(),"mixed bed refused valid stone");
        var chamber=c.offset(1,0,2);
        h.setBlock(chamber,BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:brass_processing_upgrade")).orElseThrow());
        h.assertTrue(desk.view().active()==2 && OrderBook.demand(m)==2,"second cutting head absent");
        MachineSettings.set(m,MachineSettings.RUN,1);
        OrderBook.run(m,2);
        MachineSettings.set(m,MachineSettings.RUN,0);
        OrderBook.run(m,0);
        h.assertTrue(desk.remaining()==4 && !m.data().contains(ProcessWork.JOB),"unpowered or held order executed");
        OrderBook.run(m,1);
        h.assertTrue(desk.remaining()==3 && desk.view().rows().size()==1,"one stroke ran two orders");
        var save=m.saveWithId(reg);
        m.loadWithComponents(save,reg);
        h.assertTrue(desk.remaining()==3 && m.data().getCompound("yard").getList("tables",10).size()==1,"stock migration");
        h.setBlock(chamber,Blocks.AIR);
        OrderBook.run(m,2);
        h.assertTrue(desk.remaining()==3 && desk.view().active()==1,"lost chamber produced work");
        h.setBlock(chamber,BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:brass_processing_upgrade")).orElseThrow());
        actor.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.COBBLESTONE));
        desk.edit("add:0:0");
        OrderBook.run(m,2);
        var paid=ProcessWork.Job.read(m.data(),reg);
        h.assertTrue(desk.remaining()==1 && paid.inputs().size()==2 && paid.outputs().size()==2,"cut two finishes");
        var after=FormedItemFaces.at(level,h.absolutePos(c.east()));
        h.assertTrue(after!=null && after.getStackInSlot(0).is(Items.STONE_BRICKS)
                && after.getStackInSlot(0).getCount()==2 && !after.getStackInSlot(1).isEmpty(),"missing table products");
        h.setBlock(chamber,Blocks.AIR);
        FormGameTest.clear(h,f);
        h.succeed();
    }
}
