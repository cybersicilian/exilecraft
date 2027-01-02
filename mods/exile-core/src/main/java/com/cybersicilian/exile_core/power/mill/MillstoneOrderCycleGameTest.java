package com.cybersicilian.exile_core.power.mill;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.FormedStress;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FrameSocket;
import com.cybersicilian.exile_core.multiblock.form.OrderBook;
import com.cybersicilian.exile_core.multiblock.panel.FormedHost;
import com.mojang.authlib.GameProfile;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The bowl's payment belongs to the present feed and one completed queue pass. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class MillstoneOrderCycleGameTest {
    private MillstoneOrderCycleGameTest() {}

    private static FormedMasterBlockEntity form(GameTestHelper h, boolean modular) {
        var f=FormGameTest.build(h,MillstoneBasin.ID,FormGameTest.hammer());
        if (modular) {
            var frame=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:bronze_machine_frame")).orElseThrow();
            for (int n=-1;n<=1;n++) {
                h.setBlock(f.controller().offset(n,-2,-2),frame);
                h.setBlock(f.controller().offset(n,-2,2),frame);
                h.setBlock(f.controller().offset(-2,-2,n),frame);
                h.setBlock(f.controller().offset(2,-2,n),frame);
            }
        }
        h.assertTrue(FormGameTest.strike(h,f)==FormService.Outcome.FORMED,"bowl did not form");
        var m=(FormedMasterBlockEntity)h.getBlockEntity(f.controller());
        h.assertTrue(m!=null && BasinDrive.obstruction(m)==null,"bowl clearance");
        h.getLevel().setBlockAndUpdate(BasinDrive.shaft(m),AllBlocks.SHAFT.getDefaultState()
                .setValue(BlockStateProperties.AXIS,Direction.Axis.Y));
        return m;
    }

    private static void feed(GameTestHelper h,FormedMasterBlockEntity m,int count) {
        var port=MillstoneBasin.INSTANCE.ports(m).face("hopper");
        h.assertTrue(port!=null && port.insertItem(0,new ItemStack(Items.COBBLESTONE,count),false).isEmpty(),"feed rejected");
    }

    private static void motor(GameTestHelper h,BlockPos shaft) {
        var at=shaft.above();
        h.getLevel().setBlockAndUpdate(at,AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(BlockStateProperties.FACING,Direction.DOWN));
        ((CreativeMotorBlockEntity)h.getLevel().getBlockEntity(at)).generatedSpeed.setValue(16);
    }

    private static void order(GameTestHelper h,FormedMasterBlockEntity m) {
        var player=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"BasinOrder"));
        player.getAbilities().mayBuild=true;
        var item=BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("exile_core:bronze_operator_panel")).orElseThrow();
        boolean installed=false;
        for (var offset:m.frameOffsets()) {
            var at=m.controllerPos().offset(offset);
            for (var side:Direction.Plane.HORIZONTAL) {
                if (!FrameSocket.allows(m,at,FrameSocket.Role.PANEL,side) || !h.getLevel().isEmptyBlock(at.relative(side))) continue;
                var stack=new ItemStack(item);
                player.setPos(at.relative(side,2).getBottomCenter());
                player.setItemInHand(InteractionHand.MAIN_HAND,stack);
                var hit=new BlockHitResult(at.getCenter().relative(side,.5),side,at,false);
                h.getLevel().getBlockState(at).useItemOn(stack,h.getLevel(),player,InteractionHand.MAIN_HAND,hit);
                if (stack.isEmpty()) { installed=true; break; }
            }
            if (installed) break;
        }
        h.assertTrue(installed,"paid panel could not be mounted");
        player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        for (var command:new String[]{"add:0:0","amount:0:0","amount:0:0","amount:0:0"}) {
            int revision=new FormedHost(m).recipe().orders().revision();
            h.assertTrue(OrderBook.edit(m,player,command,revision),"order edit "+command);
        }
        h.assertTrue(OrderBook.enabled(m),"order disabled");
    }

    @GameTest(template="empty",templateNamespace=ExileCore.MODID,batch="exile_basin_order",timeoutTicks=700)
    public static void consumedFeedAndIdenticalRefillRequireAnotherTurn(GameTestHelper h) {
        var m=form(h,false);
        feed(h,m,8);
        motor(h,BasinDrive.shaft(m));
        h.startSequence().thenWaitUntil(()->h.assertTrue(MillstoneBasin.stock(m).count()==0,"first grind"))
            .thenExecute(()->{
                h.assertTrue(m.data().getDouble("runner_work")==0,"spent work retained");
                h.getLevel().destroyBlock(BasinDrive.shaft(m).above(),false);
                feed(h,m,8);
            }).thenIdle(25).thenExecute(()->{
                h.assertTrue(MillstoneBasin.stock(m).count()==8 && m.data().getDouble("runner_work")==0,"identical refill used spent work");
                motor(h,BasinDrive.shaft(m));
            }).thenWaitUntil(()->h.assertTrue(MillstoneBasin.stock(m).count()==0,"second grind"))
            .thenExecute(()->h.assertTrue(MillstoneBasin.stock(m).onTable(new ItemStack(Items.GRAVEL))==16,"refill output"))
            .thenSucceed();
    }

    @GameTest(template="empty",templateNamespace=ExileCore.MODID,batch="exile_basin_order",timeoutTicks=700)
    public static void reclaimedPartlyPaidFeedCannotPayIdenticalReplacement(GameTestHelper h) {
        var m=form(h,false);
        feed(h,m,8);
        motor(h,BasinDrive.shaft(m));
        h.startSequence().thenWaitUntil(()->h.assertTrue(m.data().getDouble("runner_work")>0,"no partial work"))
            .thenExecute(()->{
                h.getLevel().destroyBlock(BasinDrive.shaft(m).above(),false);
                var s=MillstoneBasin.stock(m);
                s.use(1);
                MillstoneBasin.save(m,s);
                h.assertTrue(m.data().getDouble("runner_work")>0,"remaining feed lost work");
                s=MillstoneBasin.stock(m);
                s.clearBed();
                MillstoneBasin.save(m,s);
                feed(h,m,8);
                h.assertTrue(m.data().getDouble("runner_work")==0,"replacement inherited work");
            }).thenIdle(25).thenExecute(()->h.assertTrue(MillstoneBasin.stock(m).count()==8,"unpowered replacement processed"))
            .thenSucceed();
    }

    @GameTest(template="empty",templateNamespace=ExileCore.MODID,batch="exile_basin_order",timeoutTicks=900)
    public static void blockedQueuedRetryWaitsForPowerAndCompletesOnce(GameTestHelper h) {
        var m=form(h,true);
        feed(h,m,8);
        order(h,m);
        var shaft=BasinDrive.shaft(m);
        motor(h,shaft);
        double[] held=new double[1];
        h.startSequence().thenWaitUntil(()->h.assertTrue(m.data().getDouble("runner_work")>0,"no queued work"))
            .thenExecute(()->{
                var s=MillstoneBasin.stock(m);
                for (int i=0;i<s.slots();i++) s.lay(FormGameTest.fullStack(Items.STICK));
                MillstoneBasin.save(m,s);
                held[0]=m.data().getDouble("runner_work");
                h.getLevel().destroyBlock(shaft.above(),false);
            }).thenIdle(25).thenExecute(()->{
                h.assertTrue(m.data().getDouble("runner_work")==held[0] && MillstoneBasin.stock(m).count()==8,"blocked outage changed batch");
                h.assertTrue(FormedStress.at(m.level(),shaft,m.controllerPos())==0,"blocked clutch retained load");
                var s=MillstoneBasin.stock(m);
                s.lift(-1);
                MillstoneBasin.save(m,s);
            }).thenIdle(25).thenExecute(()->{
                h.assertTrue(MillstoneBasin.stock(m).count()==8 && m.data().getDouble("runner_work")==held[0],"retry ran without power");
                motor(h,shaft);
            }).thenWaitUntil(()->h.assertTrue(MillstoneBasin.stock(m).count()==0,"queued retry did not finish"))
            .thenIdle(30).thenExecute(()->{
                var s=MillstoneBasin.stock(m);
                h.assertTrue(s.onTable(new ItemStack(Items.GRAVEL))==8 && s.made()==8,"queued retry lost or duplicated output");
                h.assertTrue(m.data().getCompound("production_orders").getList("orders",Tag.TAG_COMPOUND).isEmpty(),"completed order retained");
                h.assertTrue(FormedStress.at(m.level(),shaft,m.controllerPos())==0,"completed clutch retained load");
            }).thenSucceed();
    }
    @GameTest(template="empty",templateNamespace=ExileCore.MODID,batch="exile_basin_order",timeoutTicks=700)
    public static void fullyPaidBlockedOrderStillRequiresLivePower(GameTestHelper h) {
        var m=form(h,true);
        feed(h,m,8);
        order(h,m);
        var plan=BasinRecipes.get(m.level(),new ItemStack(Items.COBBLESTONE));
        h.assertTrue(plan!=null,"missing cobblestone recipe");
        // Establish an already-paid batch as a fixture; this is not evidence of real shaft work.
        m.data().putString("runner_recipe",plan.id().toString());
        m.data().put("runner_feed",new ItemStack(Items.COBBLESTONE).save(m.level().registryAccess()));
        m.data().putDouble("runner_work",plan.cost());
        var s=MillstoneBasin.stock(m);
        for (int i=0;i<s.slots();i++) s.lay(FormGameTest.fullStack(Items.STICK));
        MillstoneBasin.save(m,s);
        motor(h,BasinDrive.shaft(m));
        h.startSequence().thenIdle(25).thenExecute(()->{
            h.assertTrue(MillstoneBasin.stock(m).count()==8 && BasinDrive.progress(m,plan,new ItemStack(Items.COBBLESTONE))==plan.cost(),
                    "blocked paid batch changed");
            h.getLevel().destroyBlock(BasinDrive.shaft(m).above(),false);
            var space=MillstoneBasin.stock(m);
            space.lift(-1);
            MillstoneBasin.save(m,space);
        }).thenIdle(25).thenExecute(()->{
            h.assertTrue(MillstoneBasin.stock(m).count()==8 && !BasinDrive.charged(m,plan,new ItemStack(Items.COBBLESTONE)),
                    "paid order discharged without power");
            motor(h,BasinDrive.shaft(m));
        }).thenWaitUntil(()->h.assertTrue(MillstoneBasin.stock(m).count()==0,"paid order failed to retry"))
            .thenIdle(25).thenExecute(()->{
                h.assertTrue(MillstoneBasin.stock(m).onTable(new ItemStack(Items.GRAVEL))==8,"paid retry duplicated output");
                h.assertTrue(m.data().getCompound("production_orders").getList("orders",Tag.TAG_COMPOUND).isEmpty(),"paid order retained");
            }).thenSucceed();
    }

}
