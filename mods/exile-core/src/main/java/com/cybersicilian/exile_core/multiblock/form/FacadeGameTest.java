package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FacadeGameTest {
    private static void use(ServerPlayer actor,BlockPos at,Direction side,ItemStack stack) {
        var hand=InteractionHand.MAIN_HAND;
        var level=actor.serverLevel();
        actor.setItemInHand(hand,stack);
        var hit=new BlockHitResult(Vec3.atCenterOf(at).relative(side,.5),side,at,false);
        level.getBlockState(at).useItemOn(stack,level,actor,hand,hit);
    }

    @GameTest(template="empty",batch="exile_preform")
    public static void fitBeforeFormation(GameTestHelper h) {
        var f=FormGameTest.build(h,ResourceLocation.parse("exile_core:machine_shop"),FormGameTest.hammer());
        var c=f.controller();
        var level=h.getLevel();
        var frame=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("exile_core:steel_machine_frame"));
        var cell=c.offset(-2,0,1);
        var at=h.absolutePos(cell);
        var actor=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"FrameBuilder"));
        actor.getInventory().clearContent();
        actor.getInventory().selected=8;
        actor.getAbilities().mayBuild=true;
        actor.getAbilities().instabuild=false;
        actor.setPos(Vec3.atCenterOf(at.south(2)));
        h.setBlock(cell,frame);
        var original=h.getBlockState(cell);
        var item=FacadeItem.stack(Role.RECEIVER,PanelGrade.BRONZE);
        var type=item.getItem();
        var face=Direction.SOUTH;
        use(actor,at,face,item);
        h.assertTrue(!item.isEmpty() && h.getBlockState(cell)==original,"incomplete frame took payment");
        for (int x:new int[]{-1,1,2}) h.setBlock(c.offset(x,0,1),frame);
        var wrong=FacadeItem.stack(Role.GENERATOR,PanelGrade.BRASS);
        use(actor,at,face,wrong);
        h.assertTrue(!wrong.isEmpty(),"unauthorized port");
        use(actor,at,Direction.NORTH,item);
        h.assertTrue(!item.isEmpty(),"buried face");
        actor.setShiftKeyDown(true);
        use(actor,at,face,item);
        actor.setShiftKeyDown(false);
        h.assertTrue(!item.isEmpty() && h.getBlockState(cell)==original,"preview charged the player");
        use(actor,at,face,item);
        h.assertTrue(item.isEmpty() && MachineFrame.staged(h.getBlockState(cell)) && h.getBlockState(cell).is(frame),"install before hammer");
        var part=(FormedPartBlockEntity)h.getBlockEntity(cell);
        var saved=part.saveWithId(level.registryAccess());
        part.loadWithComponents(saved,level.registryAccess());
        h.assertTrue(part.rack().module(face).grade()==PanelGrade.BRONZE && !FormedParts.isFormed(part.getBlockState())
                && level.getCapability(Capabilities.EnergyStorage.BLOCK,at,face)==null,"loose frame advertised power");
        h.assertTrue(FormGameTest.strikeAt(h,c,f.hammer())==FormService.Outcome.FORMED,"assembled frame refused to bind");
        var bound=(FormedPartBlockEntity)h.getBlockEntity(cell);
        h.assertTrue(bound.rack().module(face).grade()==PanelGrade.BRONZE && bound.originalData()==null && bound.original()==original,
                "bound a second copy or lost the original");
        var power=level.getCapability(Capabilities.EnergyStorage.BLOCK,at,face);
        h.assertTrue(power!=null && power.receiveEnergy(700,false)==700,"preinstalled receiver unavailable");
        h.setBlock(c,Blocks.AIR);
        h.assertTrue(h.getBlockState(cell)==original && level.getBlockEntity(at)==null,"left a hidden attachment");
        int drops=level.getEntitiesOfClass(ItemEntity.class,new AABB(at).inflate(2)).stream().map(ItemEntity::getItem)
                .filter(s->s.is(type)).mapToInt(ItemStack::getCount).sum();
        h.assertTrue(drops==1 && power.receiveEnergy(1,false)==0,"unform left a usable cable or duplicated an item");
        FormGameTest.clear(h,f);
        h.succeed();
    }

    @GameTest(template="empty",batch="exile_facade")
    public static void mountAndRecover(GameTestHelper h) {
        var f=FormGameTest.build(h,ResourceLocation.parse("exile_core:machine_shop"),FormGameTest.hammer());
        var c=f.controller();
        var level=h.getLevel();
        var frame=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("exile_core:steel_machine_frame"));
        for (int x:new int[]{-2,-1,1,2}) h.setBlock(c.offset(x,0,1),frame);
        var cell=c.offset(-2,0,1);
        var at=h.absolutePos(cell);
        var original=level.getBlockState(at);
        h.assertTrue(!FormedParts.isFormed(original) && original.is(frame),"loose frame bound itself");
        h.assertTrue(FormGameTest.strikeAt(h,c,f.hammer())==FormService.Outcome.FORMED,"form");
        var m=(FormedMasterBlockEntity)h.getBlockEntity(c);
        var bound=level.getBlockState(at);
        h.assertTrue(bound.is(frame) && FormedParts.isFormed(bound),"structure replaced");
        var part=(FormedPartBlockEntity)level.getBlockEntity(at);
        var player=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"ExileMechanic"));
        player.getInventory().clearContent();
        player.getInventory().selected=8;
        player.getAbilities().mayBuild=true;
        player.getAbilities().instabuild=false;
        var front=Direction.SOUTH;
        var edge=Direction.WEST;
        var panel=FacadeItem.stack(Role.RECEIVER,PanelGrade.COBALT);
        var type=panel.getItem();
        player.setPos(Vec3.atCenterOf(at.south(15)));
        use(player,at,front,panel);
        h.assertTrue(panel.getCount()==1 && part.rack().role(front)==Role.FRAME,"remote mounting");
        player.setPos(Vec3.atCenterOf(at.south(2)));
        h.setBlock(cell.south(),Blocks.GLASS);
        use(player,at,front,panel);
        h.assertTrue(panel.getCount()==1 && part.rack().role(front)==Role.FRAME,"buried interface");
        h.setBlock(cell.south(),Blocks.AIR);
        use(player,at,Direction.NORTH,panel);
        h.assertTrue(panel.getCount()==1 && part.rack().role(Direction.NORTH)==Role.FRAME,"interior interface");
        use(player,at,front,panel);
        h.assertTrue(panel.isEmpty() && part.rack().module(front).grade()==PanelGrade.COBALT && level.getBlockState(at)==bound,"unpaid or wrong tier");
        var power=Capabilities.EnergyStorage.BLOCK;
        var receiver=level.getCapability(power,at,front);
        h.assertTrue(receiver!=null && level.getCapability(power,at,edge)==null,"cross-face leak");
        int moved=0;
        for (int i=0;i<16;i++) moved+=receiver.receiveEnergy(1200,false);
        h.assertTrue(moved==16384,"steel frame throttled cobalt receiver "+moved);
        var hatch=FacadeItem.stack(Role.OUTPUT,PanelGrade.BRASS);
        var hatchType=hatch.getItem();
        player.setPos(Vec3.atCenterOf(at.west(2)));
        use(player,at,edge,hatch);
        var outgoing=level.getCapability(Capabilities.ItemHandler.BLOCK,at,edge);
        h.assertTrue(outgoing!=null && hatch.isEmpty() && receiver.getEnergyStored()==16384,"second face displaced first");
        var saved=part.saveWithId(level.registryAccess());
        saved.putBoolean("charge_request",true);
        part.loadWithComponents(saved,level.registryAccess());
        h.assertTrue(!FrameTelemetry.demand(level,at) && part.rack().role(edge)==Role.OUTPUT
                && part.rack().module(front).grade()==PanelGrade.COBALT,"bad restore");
        player.setPos(Vec3.atCenterOf(at.south(2)));
        var meter=FacadeItem.stack(Role.METER,PanelGrade.BRASS);
        var meterType=FacadeItem.stack(Role.PANEL,PanelGrade.BRASS).getItem();
        use(player,at,front,meter);
        h.assertTrue(meter.isEmpty() && player.getInventory().countItem(type)==1 && part.rack().role(edge)==Role.OUTPUT
                && level.getBlockState(at)==bound && receiver.receiveEnergy(10,false)==0,"swap did not return item exactly once");
        h.assertTrue(FrameTelemetry.sample(level,at,front).charge().joules()==1638400,"charge lost during swap");
        if (!f.hammer().isEmpty()) {
            use(player,at,front,f.hammer().copy());
            h.assertTrue(part.rack().role(front)==Role.FRAME && player.getInventory().countItem(meterType)==1
                    && level.getBlockState(at)==bound,"hammer removal");
        }
        h.setBlock(c,Blocks.AIR);
        h.assertTrue(level.getBlockState(at)==original && level.getBlockEntity(at)==null
                && level.getCapability(Capabilities.ItemHandler.BLOCK,at,edge)==null,"residual mount");
        var drops=level.getEntitiesOfClass(ItemEntity.class,new AABB(at).inflate(1));
        h.assertTrue(drops.stream().map(ItemEntity::getItem).filter(s->s.is(hatchType)).mapToInt(ItemStack::getCount).sum()==1,
                "lost or duplicated fitted hatch");
        h.assertTrue(drops.stream().map(ItemEntity::getItem).filter(s->s.is(meterType)).mapToInt(ItemStack::getCount).sum()
                +player.getInventory().countItem(meterType)==1,"lost or duplicated meter");
        FormGameTest.clear(h,f);
        h.succeed();
    }
}
