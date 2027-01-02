package com.cybersicilian.exile_core.power.mill;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.FormedStress;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A single paid batch across a live shaft reversal and a real network overload. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class MillstoneStressTransitionGameTest {
    private MillstoneStressTransitionGameTest() {}

    @GameTest(template="empty", templateNamespace=ExileCore.MODID, batch="exile_basin_stress", timeoutTicks=1200)
    public static void paidBatchSurvivesReversalAndOverload(GameTestHelper h) {
        var frame=FormGameTest.build(h,MillstoneBasin.ID,FormGameTest.hammer());
        h.assertTrue(FormGameTest.strike(h,frame)==FormService.Outcome.FORMED,"basin did not form");
        var m=(FormedMasterBlockEntity)h.getBlockEntity(frame.controller());
        h.assertTrue(m!=null && BasinDrive.obstruction(m)==null,"basin clearance");
        var shaft=BasinDrive.shaft(m);
        var level=h.getLevel();
        level.setBlockAndUpdate(shaft,AllBlocks.SHAFT.getDefaultState()
                .setValue(BlockStateProperties.AXIS,Direction.Axis.Y));
        level.setBlockAndUpdate(shaft.above(),AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(BlockStateProperties.FACING,Direction.DOWN));
        var motor=(CreativeMotorBlockEntity)level.getBlockEntity(shaft.above());
        motor.generatedSpeed.setValue(4);
        var feed=new ItemStack(Items.COBBLESTONE);
        var plan=BasinRecipes.get(level,feed);
        h.assertTrue(plan!=null,"missing milling recipe");
        var port=MillstoneBasin.INSTANCE.ports(m).face("hopper");
        h.assertTrue(port!=null && port.insertItem(0,new ItemStack(Items.COBBLESTONE,8),false).isEmpty(),"feed rejected");
        var foreign=shaft.relative(Direction.EAST);
        var paid=new double[2];
        var direction=new float[1];
        var stress=new float[1];
        h.startSequence()
            .thenWaitUntil(()->h.assertTrue(BasinDrive.speed(m,true)!=0 && BasinDrive.progress(m,plan,feed)>0,"initial paid drive absent"))
            .thenExecute(()->{
                var k=(KineticBlockEntity)level.getBlockEntity(shaft);
                var net=k.getOrCreateNetwork();
                float member=net.members.getOrDefault(k,0f);
                h.assertTrue(FormedStress.at(level,shaft,m.controllerPos())==BasinDrive.load(m),"basin load absent");
                h.assertTrue(member>=BasinDrive.load(m),"shaft member does not include the basin load");
                h.assertTrue(Math.abs(net.getActualStressOf(k)-member*Math.abs(k.getTheoreticalSpeed()))<0.001f,
                        "native shaft stress does not match its speed and member impact");
                stress[0]=net.getActualStressOf(k);
                direction[0]=Math.signum(BasinDrive.speed(m,true));
                paid[0]=BasinDrive.progress(m,plan,feed);
                h.assertTrue(paid[0]<plan.cost(),"batch completed before reversal");
                motor.generatedSpeed.setValue(-4);
            })
            .thenWaitUntil(()->h.assertTrue(BasinDrive.speed(m,true)*direction[0]<0,"shaft did not reverse under load"))
            .thenWaitUntil(()->h.assertTrue(BasinDrive.progress(m,plan,feed)>paid[0],"reverse rotation did not pay work"))
            .thenExecute(()->{
                var k=(KineticBlockEntity)level.getBlockEntity(shaft);
                h.assertTrue(Math.abs(k.getOrCreateNetwork().getActualStressOf(k)-stress[0])<0.001f,
                        "reversal changed stress at equal speed");
                h.assertTrue(MillstoneBasin.stock(m).count()==8 && BasinDrive.progress(m,plan,feed)<plan.cost(),
                        "batch completed before overload");
                FormedStress.set(level,shaft,foreign,1_000_000);
            })
            .thenWaitUntil(()->h.assertTrue(BasinDrive.speed(m,true)==0 && ((KineticBlockEntity)level.getBlockEntity(shaft)).isOverStressed(),
                    "native network did not overload"))
            .thenExecute(()->paid[1]=BasinDrive.progress(m,plan,feed))
            .thenIdle(20)
            .thenExecute(()->{
                h.assertTrue(BasinDrive.progress(m,plan,feed)==paid[1] && MillstoneBasin.stock(m).count()==8,
                        "overloaded drive advanced or consumed feed");
                h.assertTrue(FormedStress.at(level,shaft,m.controllerPos())==BasinDrive.load(m),"stall dropped basin load");
                h.assertTrue(FormedStress.at(level,shaft,foreign)==1_000_000,"foreign load disappeared");
                FormedStress.set(level,shaft,foreign,0);
            })
            .thenWaitUntil(()->h.assertTrue(BasinDrive.speed(m,true)*direction[0]<0 && BasinDrive.progress(m,plan,feed)>paid[1],
                    "reverse drive did not resume paid work"))
            .thenWaitUntil(()->h.assertTrue(MillstoneBasin.stock(m).count()==0,"batch did not finish"))
            .thenIdle(20)
            .thenExecute(()->{
                var stock=MillstoneBasin.stock(m);
                h.assertTrue(stock.onTable(new ItemStack(Items.GRAVEL))==8 && stock.made()==8,"output lost or duplicated");
                h.assertTrue(FormedStress.at(level,shaft,m.controllerPos())==0,"completed basin retained its load");
            }).thenSucceed();
    }
}
