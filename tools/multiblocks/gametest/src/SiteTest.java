package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.multiblock.MultiblockControllerBlockEntity;
import com.cybersicilian.exile_core.multiblock.factory.FactoryControllerBlockEntity;
import com.cybersicilian.exile_core.multiblock.factory.FactoryPlots;
import com.cybersicilian.exile_core.multiblock.factory.FactoryRegistry;
import com.cybersicilian.exile_core.storage.StorageRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import com.cybersicilian.exile_core.defense.TurretBlockEntity;
import com.cybersicilian.exile_core.gametest.Arena;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;
import static com.cybersicilian.exile_core.multiblock.form.SiteFixture.require;

@GameTestHolder("exile_sites")
@PrefixGameTestTemplate(false)
public final class SiteTest {
    @GameTest(template="empty",batch="sites",timeoutTicks=900)
    public static void structures(GameTestHelper h) {
        var level=h.getLevel();
        var base=new BlockPos(70,196,70);
        var at=base.subtract(h.absolutePos(BlockPos.ZERO));
        var ids=SiteFixture.designs();
        var failures=new ArrayList<String>();
        System.out.println("M3845-SITES-DESIGNS "+ids);
        h.assertTrue(ids.size()==15,"Missing native sites "+ids.size());
        Arena.whenLoaded(h,at.offset(-5,-2,-5),at.offset(38,30,38),()->{
            var actor=MockPlayers.join(h,"SiteBuilder");
            actor.getInventory().selected=8;
            var rig=new SiteFixture(level,actor);
            h.runAfterDelay(2,new Runnable(){
                int index,ok;
                public void run() {
                    if (index==ids.size()*3) {
                        MockPlayers.leave(actor);
                        System.out.println("M3845-ATLAS-TOTAL "+ok+" errors="+failures.size());
                        h.assertTrue(failures.isEmpty(),"Native errors "+failures.stream().limit(2).toList());
                        h.succeed();
                        return;
                    }
                    var id=ids.get(index/3);
                    int mode=index++%3;
                    try {
                        actor.getInventory().clearContent();
                        rig.build(id,mode,(index+1)%4,base);
                        if (mode>0) {
                            var sample=new AtlasTransfer(rig);
                            rig.negatives();
                            rig.remove();
                            rig.install(2-mode);
                            sample.finish(mode);
                            rig.configure();
                            transfers(rig);
                            rig.dismantle();
                            rig.remove();
                        }
                        System.out.println("M3845-ATLAS-OK "+id+" "+mode+" "+rig.turn);
                        ok++;
                    } catch (RuntimeException e) {
                        var detail=id+" "+mode+" "+e;
                        System.out.println("M3845-ATLAS-FAIL "+detail);
                        failures.add(detail);
                        if (failures.size()<4) e.printStackTrace();
                    } finally {
                        rig.clear();
                    }
                    h.runAfterDelay(1,this);
                }
            });
        });
    }

    private static void transfers(SiteFixture rig) {
        if (!rig.plan.ports().containsKey("input")) return;
        var input=rig.first(Role.INPUT);
        var port=rig.items(input);
        var level=rig.level;
        var origin=rig.controller;
        require(level.getCapability(Capabilities.ItemHandler.BLOCK,input.at(),null)==null,"Unsided bypass");
        if (level.getBlockEntity(origin) instanceof TurretBlockEntity post) {
            var magazine=level.getCapability(Capabilities.ItemHandler.BLOCK,origin.below(),Direction.UP);
            require(port.getSlots()>0 && port.getSlots()==magazine.getSlots(),"Magazine unavailable");
            var invalid=new ItemStack(Items.DIRT);
            require(!port.isItemValid(0,invalid) && port.insertItem(0,invalid,false).getCount()==1,"Foreign supply");
            var item=BuiltInRegistries.ITEM.stream().filter(i->post.acceptsSupply(new ItemStack(i)))
                    .filter(i->!StorageRules.isPlaceable(new ItemStack(i)) && magazine.isItemValid(0,new ItemStack(i))).findFirst()
                    .orElseThrow(()->new IllegalStateException("No registered supply"));
            var supply=new ItemStack(item,1);
            var settings=post.settings();
            post.configure(new TurretBlockEntity.Settings(settings.priority(),true,settings.fed()));
            require(port.getSlots()==0 && port.insertItem(0,supply,false).getCount()==1,"Supplied a disabled post");
            post.configure(settings);
            var quoted=port.insertItem(0,supply,true);
            require(magazine.getStackInSlot(0).isEmpty(),"Quote modified magazine");
            require(quoted.isEmpty(),"No offer for "+item+" direct="+magazine.insertItem(0,supply,true)
                    +" live="+post.supplyOpen()+" valid="+post.acceptsSupply(supply)+" slots="+port.getSlots());
            require(port.insertItem(0,supply,false).isEmpty() && magazine.getStackInSlot(0).is(item)
                    && magazine.getStackInSlot(0).getCount()==1 && port.extractItem(0,1,false).isEmpty(),"Incorrect supply");
            require(magazine.extractItem(0,1,false).is(item),"Controller did not receive supply");
            System.out.println("M3845-DELIVERY "+rig.id+" "+BuiltInRegistries.ITEM.getKey(item)+" 1");
        } else {
            var out=rig.items(rig.first(Role.OUTPUT));
            require(level.getCapability(Capabilities.ItemHandler.BLOCK,origin,null)==null
                    && level.getCapability(Capabilities.ItemHandler.BLOCK,origin,Direction.NORTH)==null,"Direct controller bypass");
            var store=((SiteFrames.Owner)level.getBlockEntity(origin)).siteInventory();
            require(store!=null && port.getSlots()==store.getSlots() && out.getSlots()==store.getSlots(),"Wrong shared counter");
            var sample=new ItemStack(Items.STICK);
            require(out.insertItem(0,sample,false).getCount()==1 && port.extractItem(0,1,false).isEmpty(),"Reversed flow");
            var outside=(MultiblockControllerBlockEntity)level.getBlockEntity(origin);
            if (outside instanceof FactoryControllerBlockEntity factory) {
                var room=level.getServer().getLevel(FactoryRegistry.FACTORY_DIM);
                var plot=FactoryPlots.get(level.getServer()).plot(factory.plotNumber()).orElseThrow();
                var chest=plot.interiorMin().offset(2,0,2);
                require(room!=null && room.getBlockState(chest).isAir(),"No available room");
                room.setBlock(chest,Blocks.CHEST.defaultBlockState(),Block.UPDATE_ALL);
                try {
                    var contents=room.getCapability(Capabilities.ItemHandler.BLOCK,chest,null);
                    var piece=new ItemStack(Items.IRON_INGOT);
                    require(port.insertItem(0,piece,true).isEmpty() && contents.getStackInSlot(0).isEmpty(),"Factory offer");
                    require(port.insertItem(0,piece,false).isEmpty() && contents.getStackInSlot(0).getCount()==1,"Factory deposit");
                    require(out.extractItem(0,1,true).is(Items.IRON_INGOT) && contents.getStackInSlot(0).getCount()==1
                            && out.extractItem(0,1,false).is(Items.IRON_INGOT) && contents.getStackInSlot(0).isEmpty(),"Factory refund");
                } finally { room.setBlock(chest,Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL); }
            } else {
                require(port.insertItem(0,sample,false).getCount()==1,"Unstaffed counter accepted an item");
                var state=level.getBlockState(origin.above());
                try {
                    level.setBlock(origin.above(),SiteFixture.block("exile_core:storehouse_rack").defaultBlockState(),FormService.QUIET);
                    outside.recheck();
                    var piece=new ItemStack(Items.COBBLESTONE);
                    var offer=rig.items(input);
                    var get=rig.items(rig.first(Role.OUTPUT));
                    require(offer.insertItem(0,piece,true).isEmpty() && get.getStackInSlot(0).isEmpty(),"Public order quote");
                    require(offer.insertItem(0,piece,false).isEmpty() && get.getStackInSlot(0).getCount()==1,"Public order deposit");
                    require(get.extractItem(0,1,true).is(Items.COBBLESTONE) && get.getStackInSlot(0).getCount()==1
                            && get.extractItem(0,1,false).is(Items.COBBLESTONE) && get.getStackInSlot(0).isEmpty(),"Public order refund");
                } finally {
                    level.setBlock(origin.above(),state,FormService.QUIET);
                    outside.recheck();
                }
            }
            System.out.println("M3845-STORE "+rig.id+" 1 1");
        }
    }
}
