package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.panel.QueueView.Status;
import com.cybersicilian.exile_core.stock.MachineShop;
import com.mojang.authlib.GameProfile;
import java.util.HashSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A two-storey workshop wall in its own test bounds. Every socket starts empty.
 * Route installation and dismantling use the same paid interactions as survival. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class AnnexGameTest {
    private static final Direction FRONT=Direction.NORTH;
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID,path); }
    private static Block block(String name) { return BuiltInRegistries.BLOCK.getOptional(id(name)).orElseThrow(); }
    private static ItemStack item(String name) {
        return new ItemStack(BuiltInRegistries.ITEM.getOptional(id("steel_mounted_"+name)).orElseThrow());
    }

    private static void fit(GameTestHelper h,ServerPlayer actor,BlockPos at,Direction side,ItemStack stock) {
        var world=h.getLevel();
        actor.setPos(at.getX()+.5+side.getStepX()*2,at.getY(),at.getZ()+.5+side.getStepZ()*2);
        actor.setItemInHand(InteractionHand.MAIN_HAND,stock);
        FrameAssembly.use(stock,world.getBlockState(at),world,at,actor,InteractionHand.MAIN_HAND,side);
        h.assertTrue(stock.isEmpty(),"Unpaid hardware "+at+" "+side);
    }

    @GameTest(template="annex20",batch="exile_machine_frame",timeoutTicks=160)
    public static void oneHundredPaidChambers(GameTestHelper h) {
        var world=h.getLevel();
        var actor=FakePlayerFactory.get(world,new GameProfile(UUID.randomUUID(),"AnnexFitter"));
        actor.getAbilities().mayBuild=true;
        actor.getAbilities().instabuild=false;
        var f=FormGameTest.build(h,MachineShop.ID,FormGameTest.hammer());
        var c=f.controller();
        var frame=block("steel_machine_frame");
        for (int x:new int[]{-2,-1,1,2}) h.setBlock(c.offset(x,0,1),frame);
        h.assertTrue(FormGameTest.strikeAt(h,c,f.hammer())==FormService.Outcome.FORMED,"Workshop");
        var m=(FormedMasterBlockEntity)h.getBlockEntity(c);
        var port=m.controllerPos().offset(1,0,1);
        var plug=item("upgrade_connector");
        h.assertTrue(FrameSocket.mount(m,port,Direction.SOUTH,plug),"Lead");
        FrameAssembly.pay(actor,port,plug,ItemStack.EMPTY,true);
        h.assertTrue(plug.isEmpty(),"Host panel payment");
        var start=port.south(4).east();
        var feed=port.south(2);
        var span=block("steel_mounted_upgrade_conduit");
        var elbow=block("steel_mounted_upgrade_distributor");
        // Brackets on the back, working tools facing the aisle, twelve more
        // connectors on the exposed edges. Keep every paid face serviceable.
        for (int i=0;i<100;i++) {
            var at=start.east(i%10).above(i/10);
            world.setBlockAndUpdate(at,frame.defaultBlockState());
            fit(h,actor,at,FRONT.getOpposite(),item("upgrade_rack"));
            fit(h,actor,at,FRONT,item("auxiliary_chamber"));
            if (i%10==9) fit(h,actor,at,Direction.EAST,item("upgrade_connector"));
            if (i==10 || i==20) fit(h,actor,at,Direction.WEST,item("upgrade_connector"));
        }
        world.setBlockAndUpdate(port.south(4),elbow.defaultBlockState());
        for (int i=1;i<=3;i++) world.setBlockAndUpdate(port.south(i),span.defaultBlockState());
        h.runAfterDelay(28,()->{
            var live=RackGrid.view(world,m.controllerPos());
            h.assertTrue(live.capacity()==104 && live.used()==100 && RackDispatch.heads(live)==100,
                    "One Steel lead plus twelve paid connectors "+live.capacity()+" / "+live.used());
            var end=start.east(9).above(9);
            var part=(FormedPartBlockEntity)world.getBlockEntity(end);
            var saved=part.saveWithId(world.registryAccess());
            part.loadWithComponents(saved,world.registryAccess());
            h.assertTrue(m.controllerPos().equals(part.rack().binding()),"Lost owner on restore");
            world.setBlockAndUpdate(feed,Blocks.AIR.defaultBlockState());
            var off=RackGrid.view(world,m.controllerPos());
            h.assertTrue(off.used()==0 && RackDispatch.heads(off)==0,"Slots survived severed trunk");
            h.runAfterDelay(5,()->{
                h.assertTrue(RackGrid.view(world,m.controllerPos()).used()==0,"Detached wall relit");
                world.setBlockAndUpdate(feed,span.defaultBlockState());
                h.runAfterDelay(22,()->{
                    h.assertTrue(RackGrid.view(world,m.controllerPos()).used()==100,"Reconnect");
                    drive(h,m);
                    h.assertTrue(part.rack().worked(FRONT)==1,"Last head was starved");
                    var after=part.saveWithId(world.registryAccess());
                    part.loadWithComponents(after,world.registryAccess());
                    h.assertTrue(part.rack().worked(FRONT)==1 && !part.rack().ready(FRONT,world.getGameTime()),
                            "Stroke or cooldown lost across reload");
                    recover(h,actor,end,f.hammer());
                    h.runAfterDelay(20,()->{
                        var retired=RackGrid.view(world,m.controllerPos());
                        h.assertTrue(retired.capacity()==104 && retired.used()==99,"Recovered tool still counted");
                        // The last rack has one paid Steel connector on its east face.
                        // Removing it must withdraw eight slots, not the entire wall or
                        // a second copy of the shared circuit.
                        recoverConnector(h,actor,end,f.hammer());
                        h.runAfterDelay(20,()->{
                            var limited=RackGrid.view(world,m.controllerPos());
                            h.assertTrue(limited.capacity()==96 && limited.used()==96
                                    && RackDispatch.heads(limited)==96,"Connector capacity not withdrawn");
                            fit(h,actor,end,Direction.EAST,item("upgrade_connector"));
                            h.runAfterDelay(20,()->{
                                var restored=RackGrid.view(world,m.controllerPos());
                                h.assertTrue(restored.capacity()==104 && restored.used()==99
                                        && RackDispatch.heads(restored)==99,"Connector capacity not restored");
                                h.succeed();
                            });
                        });
                    });
                });
            });
        });
    }

    private static void recover(GameTestHelper h,ServerPlayer actor,BlockPos at,ItemStack hammer) {
        var world=h.getLevel();
        var tool=item("auxiliary_chamber").getItem();
        int before=actor.getInventory().countItem(tool);
        actor.setPos(at.getX()+.5,at.getY(),at.getZ()-1.5);
        actor.setItemInHand(InteractionHand.MAIN_HAND,hammer);
        for (int hit=0;hit<2;hit++)
            FrameAssembly.use(hammer,world.getBlockState(at),world,at,actor,InteractionHand.MAIN_HAND,FRONT);
        h.assertTrue(actor.getInventory().countItem(tool)==before+1,"Recovery must return exactly one fitted assembly");
    }

    private static void recoverConnector(GameTestHelper h,ServerPlayer actor,BlockPos at,ItemStack hammer) {
        var world=h.getLevel();
        var tool=item("upgrade_connector").getItem();
        int before=actor.getInventory().countItem(tool);
        actor.setPos(at.getX()+1.5,at.getY(),at.getZ()+.5);
        actor.setItemInHand(InteractionHand.MAIN_HAND,hammer);
        for (int hit=0;hit<2;hit++)
            FrameAssembly.use(hammer,world.getBlockState(at),world,at,actor,InteractionHand.MAIN_HAND,Direction.EAST);
        h.assertTrue(actor.getInventory().countItem(tool)==before+1,"Connector recovery must return exactly one");
    }

    /** Isolate the annex stroke boundary. The stock, machining quote, charge and
     * output are real. Feed four ingots and their energy per dispatch window.
     * An unpaid quote cannot spend stock or pre-authorize another stroke. */
    private static void drive(GameTestHelper h,FormedMasterBlockEntity m) {
        m.data().putInt("period",100);
        var line=(StockLine)((QueuedProcessor)FormBehaviours.of(m.definition()).orElseThrow()).production(m);
        var sample=new ItemStack(Items.IRON_INGOT);
        var bill=line.quote().make(sample,0,1);
        h.assertTrue(bill!=null && bill.fe()>0 && bill.inputs()==1 && !bill.products().isEmpty(),"Plate bill");
        int output=bill.products().stream().mapToInt(ItemStack::getCount).sum();
        var stock=line.stock();
        var supply=new FormedEnergyFaces.Charge(m,line.charge(),24000,1200);
        h.assertTrue(supply.getEnergyStored()==0,"Workshop borrowed charge");
        var head=RackGrid.view(h.getLevel(),m.controllerPos()).worker(1,0);
        h.assertTrue(head!=null && head.tool().value()==item("auxiliary_chamber").getItem(),"Steel priority head");
        int perHead=head.tool().value().cost(bill.fe());
        h.assertTrue(perHead>bill.fe(),"Missing transmission load");
        var seen=new HashSet<BlockPos>();
        RackDispatch.start(m,line,2);
        for (int i=0;i<25;i++) {
            h.assertTrue(stock.load(new ItemStack(Items.IRON_INGOT,4),4)==4,"Input");
            var cold=line.pass(0,sample,1,0,true);
            h.assertTrue(cold.units()==0 && cold.status()==Status.POWER && stock.total()==4,"Unpaid cut");
            if (i==0) {
                h.assertTrue(supply.receiveEnergy(perHead-1,false)==perHead-1,"Partial supply");
                var shortfall=line.pass(0,sample,1,0,true,head);
                h.assertTrue(shortfall.status()==Status.POWER && shortfall.units()==0 && stock.total()==4
                        && supply.getEnergyStored()==perHead-1 && stock.made()==0,"Unpaid transmission");
                h.assertTrue(supply.receiveEnergy(1,false)==1,"Complete supply");
                int capacity=new ItemStack(Items.COBBLESTONE).getMaxStackSize();
                for (int slot=0;slot<stock.slots();slot++)
                    h.assertTrue(stock.lay(new ItemStack(Items.COBBLESTONE,capacity))==0,"Block output");
                var blocked=line.pass(0,sample,1,0,true,head);
                h.assertTrue(blocked.status()==Status.FULL && blocked.units()==0 && stock.total()==4
                        && supply.getEnergyStored()==perHead && stock.made()==capacity*stock.slots(),"Blocked cut debited");
                h.assertTrue(stock.lift(-1).size()==stock.slots(),"Empty bins before retry");
            }
            for (int j=i==0?1:0;j<4;j++)
                h.assertTrue(supply.receiveEnergy(perHead,false)==perHead,"Charge including transmission");
            boolean more=RackDispatch.work(m,(channel,row)->{
                var at=RackGrid.pos(row.face().at());
                h.assertTrue(seen.add(at),"Duplicate head "+at);
                var pass=line.pass(0,sample,1,0,true,row);
                h.assertTrue(pass.units()==1 && row.tool().value().cost(bill.fe())==perHead,
                        "Head "+at+" "+pass.status());
                return pass;
            },4);
            line.finish(4);
            h.assertTrue(more==(i<24) && supply.getEnergyStored()==0 && stock.total()==0
                    && stock.made()==4*(i+1)*output && seen.size()==4*(i+1),"Unbalanced window "+i);
        }
        var saved=FormedStock.read(m.data(),"shop",12,h.getLevel().registryAccess());
        h.assertTrue(saved.made()==100*output && saved.total()==0,"Controller output not saved");
        h.assertTrue(!RackDispatch.work(m,(channel,row)->{
            throw new AssertionError("Second stroke for "+row.face());
        },1),"Dispatch should have ended");
    }
}
