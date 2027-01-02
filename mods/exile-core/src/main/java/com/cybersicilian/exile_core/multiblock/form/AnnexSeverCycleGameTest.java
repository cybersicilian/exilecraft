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
public final class AnnexSeverCycleGameTest {
    private static final Direction FRONT=Direction.NORTH;
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID,path); }
    private static Block block(String name) { return BuiltInRegistries.BLOCK.getOptional(id(name)).orElseThrow(); }
    private static ItemStack item(String name) {
        return new ItemStack(BuiltInRegistries.ITEM.getOptional(id("steel_mounted_"+name)).orElseThrow());
    }

    private static ItemStack bronze(String name) {
        return new ItemStack(BuiltInRegistries.ITEM.getOptional(id("bronze_mounted_"+name)).orElseThrow());
    }

    private static void fit(GameTestHelper h,ServerPlayer actor,BlockPos at,Direction side,ItemStack stock) {
        var world=h.getLevel();
        actor.setPos(at.getX()+.5+side.getStepX()*2,at.getY(),at.getZ()+.5+side.getStepZ()*2);
        actor.setItemInHand(InteractionHand.MAIN_HAND,stock);
        FrameAssembly.use(stock,world.getBlockState(at),world,at,actor,InteractionHand.MAIN_HAND,side);
        h.assertTrue(stock.isEmpty(),"Unpaid hardware "+at+" "+side);
    }

    @GameTest(template="annex20",batch="exile_machine_frame",timeoutTicks=160)
    public static void mixedGradesSeverAndRestore(GameTestHelper h) {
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
            if (i%10==9) fit(h,actor,at,Direction.EAST,
                    i==99 ? bronze("upgrade_connector") : item("upgrade_connector"));
            if (i==10 || i==20) fit(h,actor,at,Direction.WEST,item("upgrade_connector"));
        }
        world.setBlockAndUpdate(port.south(4),elbow.defaultBlockState());
        for (int i=1;i<=3;i++) world.setBlockAndUpdate(port.south(i),span.defaultBlockState());
        h.runAfterDelay(28,()->{
            var live=RackGrid.view(world,m.controllerPos());
            h.assertTrue(live.capacity()==100 && live.used()==96 && RackDispatch.heads(live)==96,
                    "Four Bronze slots cannot admit Steel tools");
            var end=start.east(9).above(9);
            var part=(FormedPartBlockEntity)world.getBlockEntity(end);
            var saved=part.saveWithId(world.registryAccess());
            part.loadWithComponents(saved,world.registryAccess());
            h.assertTrue(m.controllerPos().equals(part.rack().binding()),"Lost owner on restore");
            world.setBlockAndUpdate(feed,Blocks.AIR.defaultBlockState());
            var severed=RackGrid.view(world,m.controllerPos());
            h.assertTrue(severed.used()==0 && RackDispatch.heads(severed)==0,"Severed trunk still active");
            h.runAfterDelay(5,()->{
                h.assertTrue(RackGrid.view(world,m.controllerPos()).used()==0,"Detached wall relit");
                world.setBlockAndUpdate(feed,span.defaultBlockState());
                h.runAfterDelay(22,()->{
                    var restored=RackGrid.view(world,m.controllerPos());
                    h.assertTrue(restored.capacity()==100 && restored.used()==96 && RackDispatch.heads(restored)==96,
                            "Mixed-grade allocation changed after reconnect");
                    h.succeed();
                });
            });
        });
    }
}
