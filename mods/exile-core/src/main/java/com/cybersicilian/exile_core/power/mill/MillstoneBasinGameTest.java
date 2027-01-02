package com.cybersicilian.exile_core.power.mill;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.FormedStress;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.power.wind.WindShafts;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.bearing.WindmillBearingBlockEntity;
import com.simibubi.create.content.contraptions.glue.SuperGlueEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class MillstoneBasinGameTest {
    private MillstoneBasinGameTest() {}

    private static FormedMasterBlockEntity form(GameTestHelper h,ResourceLocation id) {
        h.assertTrue(FormGameTest.placeable(id),"missing stock or Create provider");
        var frame=FormGameTest.build(h,id,FormGameTest.hammer());
        h.assertTrue(FormGameTest.strike(h,frame)==FormService.Outcome.FORMED,"bowl did not form");
        var m=(FormedMasterBlockEntity)h.getBlockEntity(frame.controller());
        h.assertTrue(m!=null && m.definition().equals(id),"wrong size");
        h.assertTrue(BasinDrive.obstruction(m)==null,"runner clearance");
        var at=BasinDrive.shaft(m);
        h.getLevel().setBlockAndUpdate(at,AllBlocks.SHAFT.getDefaultState()
                .setValue(BlockStateProperties.AXIS,Direction.Axis.Y));
        return m;
    }

    private static void feed(GameTestHelper h,FormedMasterBlockEntity m,ItemStack input) {
        var port=MillstoneBasin.INSTANCE.ports(m).face("hopper");
        h.assertTrue(port!=null,"missing feed path");
        var stock=MillstoneBasin.stock(m);
        var offered=input.copy();
        h.assertTrue(port.insertItem(0,offered,true).isEmpty() && MillstoneBasin.stock(m).total()==stock.total(),
                "input preview mutated stock");
        h.assertTrue(port.insertItem(0,offered,false).isEmpty(),"millable item rejected");
        h.assertTrue(port.extractItem(0,64,false).isEmpty(),"hopper let unpaid stock out");
    }

    private static void motor(GameTestHelper h,BlockPos shaft,int rpm) {
        var at=shaft.above();
        h.getLevel().setBlockAndUpdate(at,AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(BlockStateProperties.FACING, Direction.DOWN));
        ((CreativeMotorBlockEntity)h.getLevel().getBlockEntity(at)).generatedSpeed.setValue(rpm);
    }

    @GameTest(template="empty",templateNamespace=ExileCore.MODID,batch="exile_basin",timeoutTicks=500)
    public static void aWideBowlWaitsForEveryOutputAndPaysOneTurn(GameTestHelper h) {
        var m=form(h,MillstoneBasin.WIDE);
        var at=BasinDrive.shaft(m);
        var s=MillstoneBasin.stock(m);
        for (int i=0;i<s.slots();i++) s.lay(FormGameTest.fullStack(Items.STICK));
        MillstoneBasin.save(m,s);
        feed(h,m,new ItemStack(Items.COBBLESTONE,16));
        motor(h,at,64);
        h.startSequence().thenIdle(35).thenExecute(()->{
            h.assertTrue(MillstoneBasin.stock(m).total()==16 && FormedStress.at(m.level(),at,m.controllerPos())==0,
                    "blocked chute consumed input or engaged clutch");
            var freed=MillstoneBasin.stock(m);
            freed.lift(-1);
            MillstoneBasin.save(m,freed);
            FormedStress.set(m.level(),at,1_000_000);
        }).thenIdle(35).thenExecute(()->{
            h.assertTrue(MillstoneBasin.stock(m).total()==16 && BasinDrive.speed(m,true)==0,"overloaded network ran");
            h.assertTrue(FormedStress.at(m.level(),at,m.controllerPos())==16,"wide runner load");
            FormedStress.set(m.level(),at,0);
        }).thenWaitUntil(()->h.assertTrue(MillstoneBasin.stock(m).count()==0,"no discharge"))
          .thenIdle(20).thenExecute(()->{
            var end=MillstoneBasin.stock(m);
            h.assertTrue(end.onTable(new ItemStack(Items.GRAVEL))==16 && end.made()==16,"second debit or wrong mineral");
            h.assertTrue(FormedStress.at(m.level(),at)==0,"empty clutch loaded");
            h.getLevel().destroyBlock(m.controllerPos(),false);
            h.assertTrue(FormedStress.at(m.level(),at)==0,"stale load after unforming");
        }).thenSucceed();
    }

    @GameTest(template="empty",templateNamespace=ExileCore.MODID,batch="exile_basin",timeoutTicks=500)
    public static void powerLossReversalAndObstructionPreserveTheBatch(GameTestHelper h) {
        var m=form(h,MillstoneBasin.ID);
        var at=BasinDrive.shaft(m);
        var air=m.layout().requiredAir().getFirst();
        var gap=m.controllerPos().offset(air.dx(),air.dy(),air.dz());
        feed(h,m,new ItemStack(Items.WHEAT,8));
        motor(h,at,32);
        var held=new double[1];
        h.startSequence().thenWaitUntil(()->h.assertTrue(m.data().getDouble("runner_work")>0,"no shaft work"))
         .thenExecute(()->{
             h.getLevel().destroyBlock(at.above(),false);
             h.getLevel().setBlockAndUpdate(gap,Blocks.STONE.defaultBlockState());
             held[0]=m.data().getDouble("runner_work");
         }).thenIdle(20).thenExecute(()->{
             h.assertTrue(MillstoneBasin.stock(m).total()==8 && m.data().getDouble("runner_work")==held[0],"unpaid stroke");
             motor(h,at,-64);
         }).thenIdle(30).thenExecute(()->{
             h.assertTrue(MillstoneBasin.stock(m).total()==8 && BasinDrive.obstruction(m)!=null,"runner clipped an obstacle");
             h.getLevel().destroyBlock(gap,false);
         }).thenWaitUntil(()->h.assertTrue(MillstoneBasin.stock(m).total()==0,"reconnection failed"))
         .thenExecute(()->{
             var flour=BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:wheat_flour"));
             int count=MillstoneBasin.stock(m).onTable(new ItemStack(flour));
             h.assertTrue(count>=8 && count<=24,"unexpected flour result");
         }).thenSucceed();
    }

    @GameTest(template="empty",templateNamespace=ExileCore.MODID,batch="exile_basin",timeoutTicks=1800)
    public static void windBearingAloneTurnsTheShaftIntoTheBowl(GameTestHelper h) {
        var m=form(h,MillstoneBasin.ID);
        var at=BasinDrive.shaft(m).above();
        var level=h.getLevel();
        level.setBlockAndUpdate(at,AllBlocks.WINDMILL_BEARING.getDefaultState()
                .setValue(BlockStateProperties.FACING,Direction.UP));
        var hub=at.above();
        for (int x=-2;x<=2;x++) for(int z=-2;z<=2;z++)
            level.setBlockAndUpdate(hub.offset(x,0,z),(x==0 && z==0 ? Blocks.OAK_LOG : Blocks.WHITE_WOOL).defaultBlockState());
        level.addFreshEntity(new SuperGlueEntity(level,new AABB(hub.offset(-2,0,-2)).minmax(new AABB(hub.offset(2,0,2)))));
        var bearing=(WindmillBearingBlockEntity)level.getBlockEntity(at);
        feed(h,m,new ItemStack(Items.WHEAT,8));
        bearing.assemble();
        h.startSequence().thenWaitUntil(()->h.assertTrue(bearing.isRunning() && BasinDrive.speed(m,true)!=0,"no wind load"))
            .thenExecute(()->{
                h.assertTrue(!WindShafts.owned(bearing) && WindShafts.speed(level,at)==0,"tower supplied wind");
                h.assertTrue(FormedStress.at(level,BasinDrive.shaft(m))==8,"wrong two-runner load");
            }).thenWaitUntil(()->h.assertTrue(MillstoneBasin.stock(m).made()>=8,"wind did not mill"))
            .thenExecute(bearing::disassemble).thenIdle(10)
            .thenExecute(()->h.assertTrue(!bearing.isRunning() && BasinDrive.speed(m,false)==0,"orphaned windmill power"))
            .thenSucceed();
    }
}
