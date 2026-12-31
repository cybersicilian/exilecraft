package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.LivePorts;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FrameRecoveryGameTest {
    @GameTest(template="empty",batch="exile_recovery")
    public static void recover(GameTestHelper h) {
        var f=FormGameTest.build(h,ResourceLocation.parse("exile_core:machine_shop"),FormGameTest.hammer());
        var c=f.controller();
        var level=h.getLevel();
        var frame=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("exile_core:steel_machine_frame"));
        for (int x:new int[]{-2,-1,1,2}) h.setBlock(c.offset(x,0,1),frame);
        h.assertTrue(FormGameTest.strikeAt(h,c,f.hammer())==FormService.Outcome.FORMED,"formation");
        var m=(FormedMasterBlockEntity)h.getBlockEntity(c);
        var cell=c.offset(-2,0,1);
        var pos=h.absolutePos(cell);
        var side=Direction.SOUTH;
        var port=FacadeItem.stack(Role.RECEIVER,PanelGrade.BRASS);
        h.assertTrue(FrameSocket.mount(m,pos,side,port),"power mount");
        var at=m.worldPos(m.layout().cellsOf("power").getFirst());
        var cap=Capabilities.EnergyStorage.BLOCK;
        for (var face:Direction.values())
            h.assertTrue(level.getCapability(cap,at,face)==null,"free bypass at "+face);
        boolean[] invalid={false};
        var cache=BlockCapabilityCache.create(cap,level,pos,side,()->true,()->invalid[0]=true);
        var before=cache.getCapability();
        h.assertTrue(before!=null && before.canReceive() && !before.canExtract(),"no receiver");
        h.assertTrue(before.receiveEnergy(2000,false)+before.receiveEnergy(2000,false)
                +before.receiveEnergy(2000,false)==2500,"wrong allowance");
        var part=(FormedPartBlockEntity)level.getBlockEntity(pos);
        var regs=level.registryAccess();
        var save=part.saveWithId(regs);
        part.loadWithComponents(save,regs);
        h.assertTrue(invalid[0] && before.getMaxEnergyStored()==0,"old cable survived reload");
        var fresh=cache.getCapability();
        h.assertTrue(fresh!=null && fresh.getEnergyStored()==2500 && fresh.receiveEnergy(500,false)==0,
                "same-tick load spent allowance twice");
        var recovered=part.rack().item(side);
        var guard=new PendingUnforms();
        guard.defer(pos,m.controllerPos());
        var persisted=guard.save(new CompoundTag(),regs);
        var deferred=PendingUnforms.read(persisted,regs);
        // The master that provided the pending entry is gone. Repeated delivery is harmless.
        part.set(m.controllerPos(),part.original(),null);
        deferred.release(level,part);
        deferred.release(level,part);
        h.assertTrue(h.getBlockState(cell).is(frame) && !FormedParts.isFormed(h.getBlockState(cell))
                && level.getBlockEntity(pos)==null && fresh.receiveEnergy(1,false)==0,"frame not released");
        int count=level.getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(1)).stream()
                .map(ItemEntity::getItem).filter(item->item.is(recovered.getItem())).mapToInt(ItemStack::getCount).sum();
        h.assertTrue(count==1,"deferred duplicate "+count);
        var orphan=c.offset(2,0,1);
        var atOrphan=h.absolutePos(orphan);
        h.assertTrue(FrameSocket.mount(m,atOrphan,side,FacadeItem.stack(Role.INPUT,PanelGrade.BRASS)),"orphan mount");
        var end=(FormedPartBlockEntity)h.getBlockEntity(orphan);
        end.set(atOrphan.above(3),end.original(),null);
        h.setBlock(orphan,Blocks.AIR);
        int loose=level.getEntitiesOfClass(ItemEntity.class,new AABB(atOrphan).inflate(1)).stream()
                .map(ItemEntity::getItem).filter(item->item.is(FacadeItem.stack(Role.INPUT,PanelGrade.BRASS).getItem()))
                .mapToInt(ItemStack::getCount).sum();
        h.assertTrue(loose==1,"orphan release count "+loose);
        FormGameTest.clear(h,f);
        h.succeed();
    }

    @GameTest(template="empty",batch="exile_live_facade")
    public static void tankAndStack(GameTestHelper h) {
        var store=new ItemStackHandler(1);
        store.setStackInSlot(0,new ItemStack(Items.IRON_INGOT,7));
        var proxy=new LivePorts.Items(new LivePorts.Bound<>(store,()->true));
        proxy.getStackInSlot(0).shrink(6);
        h.assertTrue(store.getStackInSlot(0).getCount()==7,"returned live stack");
        var frame=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("exile_core:brass_machine_frame"));
        var cell=new net.minecraft.core.BlockPos(2,2,2);
        h.setBlock(cell,frame.defaultBlockState().setValue(MachineFrame.STAGED,true));
        var part=(FormedPartBlockEntity)h.getBlockEntity(cell);
        var side=Direction.EAST;
        part.rack().replace(side,FacadeItem.stack(Role.FLUID,PanelGrade.BRASS));
        var tank=new FluidTank(2000);
        var fluid=new LivePorts.Fluids(new LivePorts.Bound<>(tank,()->true),part.rack().rates(side));
        var water=new FluidStack(Fluids.WATER,900);
        tank.fill(water,FluidAction.EXECUTE);
        fluid.getFluidInTank(0).shrink(600);
        h.assertTrue(fluid.drain(600,FluidAction.SIMULATE).isEmpty()
                && fluid.drain(water,FluidAction.EXECUTE).isEmpty() && tank.getFluidAmount()==900,"inlet allowed extraction");
        part.rack().replace(side,FacadeItem.stack(Role.DRAIN,PanelGrade.BRASS));
        h.assertTrue(fluid.fill(water,FluidAction.EXECUTE)==0,"drain accepted fill");
        part.rack().configure(side,HatchPolicy.decode(Role.DRAIN,PanelGrade.BRASS,HatchPolicy.Mode.DENY,"minecraft:water",0,0,0));
        h.assertTrue(fluid.drain(water,FluidAction.SIMULATE).isEmpty()
                && fluid.drain(500,FluidAction.EXECUTE).isEmpty() && tank.getFluidAmount()==900,"fluid filter bypass");
        part.rack().configure(side,HatchPolicy.decode(Role.DRAIN,PanelGrade.BRASS,HatchPolicy.Mode.ALLOW,"#minecraft:water",0,0,650));
        h.assertTrue(fluid.drain(600,FluidAction.SIMULATE).getAmount()==250 && tank.getFluidAmount()==900,"drain quote");
        h.assertTrue(fluid.drain(new FluidStack(Fluids.LAVA,500),FluidAction.EXECUTE).isEmpty(),"mixed fluids");
        h.assertTrue(fluid.drain(water.copyWithAmount(122),FluidAction.EXECUTE).getAmount()==122,"typed drain");
        h.assertTrue(fluid.drain(800,FluidAction.EXECUTE).getAmount()==128,"untyped drain bypass");
        part.rack().replace(side,FacadeItem.stack(Role.FLUID,PanelGrade.BRASS));
        h.assertTrue(fluid.fill(water,FluidAction.EXECUTE)==0 && tank.getFluidAmount()==650,"cross-direction overrun");
        part.rack().replace(side,ItemStack.EMPTY);
        h.setBlock(cell,Blocks.AIR);
        h.succeed();
    }
}
