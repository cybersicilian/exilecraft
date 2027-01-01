package com.cybersicilian.exile_core.matter;

import com.cybersicilian.exile.rules.JudgeService;
import com.cybersicilian.exile.rules.matter.*;
import com.cybersicilian.exile.rules.matter.Laboratory.*;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.workshop.*;
import com.mojang.authlib.GameProfile;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import com.cybersicilian.exile_core.work.*;
import com.cybersicilian.exile_core.boost.MachineBoosts;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LabBenchGameTest {
    @GameTest(template="empty",batch="material_interactions")
    public static void specimenReplicationAndDisclosure(GameTestHelper h) {
        if (!MaterialBlocks.ENABLED) { h.succeed(); return; }
        var level=h.getLevel();
        var a=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"Chemist"));
        var b=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"Apprentice"));
        var first=Characters.id(a);
        var second=Characters.id(b);
        var pos=new BlockPos(1,1,1);
        h.setBlock(pos,Workshops.CHEMISTS_BENCH.get());
        var table=(WorkshopTableBlockEntity)h.getBlockEntity(pos);
        table.shelf().setItem(0,new ItemStack(Items.SPYGLASS));
        table.shelf().setItem(1,new ItemStack(Items.PISTON));
        var rig=LabApparatus.at(a,table);
        h.assertTrue(rig.lens() && rig.press(),"real shelf instruments");
        var run=new Run(LabApparatus.lot(level,new ItemStack(Items.IRON_INGOT)).orElseThrow(),1,
                LabApparatus.lot(level,new ItemStack(Items.BRICK)).orElseThrow(),2,rig.setup(Method.PRESS,1));
        var archive=new MaterialArchive(new CompoundTag());
        var trial=run.trial();
        JudgeService fixture=(q,s,m)->CompletableFuture.completedFuture(Optional.of(Map.of(
                "response","STABLE","finding","INVENTION")));
        archive.research().observe(trial,true,fixture,Runnable::run);
        h.assertTrue(archive.specimens.confirm(archive.research(),run,first,1).isEmpty(),"no premature manufacture");
        archive.research().observe(trial,true,fixture,Runnable::run);
        var id=archive.specimens.confirm(archive.research(),run,first,2).orElseThrow();
        archive.record(a,run.procedure());
        var edition=archive.publish(a,0).orElseThrow();
        var terms=archive.register.agreements;
        var offer=terms.offer(new ResearchAgreements.Member(first,"Chemist"),
                new ResearchAgreements.Member(second,"Apprentice"),3).orElseThrow();
        terms.sign(second,offer.id(),4).orElseThrow();
        archive.receive(second,"Agreed report");
        var saved=archive.save(new CompoundTag(),level.registryAccess());
        var copy=new MaterialArchive(saved.copy());
        h.assertTrue(copy.specimens.confirm(copy.research(),run,second,3).orElseThrow().equals(id),"one shared identity");
        h.assertTrue(copy.note(b,0).isEmpty() && copy.readEdition(edition).contains(run.procedure()),"opt-in disclosure");
        h.assertTrue(copy.report(b,0).equals("Agreed report") && copy.report(a,0).isEmpty(),"separate report inbox");
        h.assertTrue(copy.register.agreements.active(second,5).equals(Set.of(offer.id())),"contract restored");
        var corrupt=saved.copy();
        corrupt.getCompound("agreements").putInt("version",9);
        var protectedCopy=new MaterialArchive(corrupt);
        h.assertTrue(protectedCopy.register.agreements==null && protectedCopy.save(new CompoundTag(),level.registryAccess())
                .getCompound("agreements").getInt("version")==9,"invalid grants quarantined intact");
        var stack=SpecimenBlock.stack(id,Phase.BLOCK);
        var data=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        h.assertTrue(data.getAllKeys().equals(Set.of("sample","phase")),"no process, author or composition on stack");
        h.assertTrue(SpecimenBlock.read(level,stack).isEmpty(),"unrelated world register");
        h.assertTrue(copy.research().rollback() && copy.specimens.confirm(copy.research(),run,first,4).isEmpty(),
                "rollback withdraws manufacture");
        h.assertTrue(copy.specimens.find(id).orElseThrow().equals(run.proposal()),"old goods remain");
        h.succeed();
    }

    @GameTest(template="empty",batch="material_interactions")
    public static void sealedMachineChain(GameTestHelper h) {
        if (!MaterialBlocks.ENABLED) { h.succeed(); return; }
        var level=h.getLevel();
        var p=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"Operator"));
        var run=new Run(LabApparatus.lot(level,new ItemStack(Items.IRON_INGOT)).orElseThrow(),1,
                LabApparatus.lot(level,new ItemStack(Items.BRICK)).orElseThrow(),2,
                new Setup(Method.PRESS,21,40,1,"lab_test","open","none","none",1,1));
        var archive=MaterialArchive.get(level.getServer());
        JudgeService judge=(q,s,m)->CompletableFuture.completedFuture(Optional.of(Map.of(
                "response","STABLE","finding","INVENTION")));
        for (int i=0;i<2;i++) archive.research().observe(run.trial(),true,judge,Runnable::run);
        var id=archive.specimens.confirm(archive.research(),run,Characters.id(p),2).orElseThrow();
        MachineChecks.check(h,id);
        var solid=SpecimenBlock.stack(id,Phase.BLOCK);
        var powder=SpecimenMachines.grind(level,solid);
        h.assertTrue(SpecimenBlock.read(level,powder).orElseThrow().id().equals(id),"identity survives grinding");
        h.assertTrue(MachineBoosts.doubled(List.of(powder)).getFirst().getCount()==1,"no Echo duplication");
        h.assertTrue(SpecimenMachines.grind(level,powder).isEmpty(),"powder cannot grind again");
        var at=new BlockPos(1,1,1);
        h.setBlock(at,Workshops.LEACHING_TUB.get());
        var world=h.absolutePos(at);
        var pipe=level.getCapability(Capabilities.FluidHandler.BLOCK,world,Direction.UP);
        var funnel=level.getCapability(Capabilities.ItemHandler.BLOCK,world,Direction.UP);
        h.assertTrue(pipe!=null && funnel!=null,"tub item and water ports");
        h.assertTrue(!funnel.insertItem(0,powder,false).isEmpty(),"dry tub refuses sample");
        h.assertTrue(pipe.fill(new FluidStack(Fluids.WATER,1000),IFluidHandler.FluidAction.EXECUTE)==1000,"one bucket");
        h.assertTrue(funnel.insertItem(0,powder,true).isEmpty() && funnel.getStackInSlot(0).isEmpty()
                && pipe.getFluidInTank(0).getAmount()==1000,"simulation changes nothing");
        h.assertTrue(funnel.insertItem(0,powder.copyWithCount(2),false).getCount()==1
                && pipe.getFluidInTank(0).isEmpty(),"one sample and one solvent");
        h.assertTrue(!funnel.insertItem(0,powder,false).isEmpty(),"occupied tray refuses a second load");
        var result=SpecimenBlock.read(level,funnel.extractItem(0,1,false)).orElseThrow();
        h.assertTrue(result.id().equals(id) && result.product().phase()==Phase.SOLUTION,"same sample back");
        h.assertTrue(funnel.extractItem(0,1,false).isEmpty(),"pays only once");

        h.setBlock(at,Workshops.CHEMISTS_BENCH.get());
        h.setBlock(at.west(),WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK,WorkMark.IN));
        h.setBlock(at.east(),WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK,WorkMark.OUT));
        var table=(WorkshopTableBlockEntity)h.getBlockEntity(at);
        var feed=(WorkCrateBlockEntity)h.getBlockEntity(at.west());
        var tray=(WorkCrateBlockEntity)h.getBlockEntity(at.east());
        feed.setItem(0,new ItemStack(Items.IRON_INGOT,2));
        feed.setItem(1,new ItemStack(Items.BRICK,4));
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,feed.getItem(0).copy());
        p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,feed.getItem(1).copy());
        var series=CrateSeries.start(p,table,run).orElseThrow();
        tray.setItem(0,new ItemStack(Items.STONE));
        h.assertTrue(!series.ready(p,table,run) && feed.getItem(0).getCount()==2,"blocked tray retains stock");
        tray.setItem(0,ItemStack.EMPTY);
        h.assertTrue(series.ready(p,table,run),"recipe and stock still match");
        series.transfer(run);
        h.assertTrue(ItemStack.matches(tray.getItem(0),solid) && feed.getItem(0).getCount()==1
                && feed.getItem(1).getCount()==2,"one paid production cycle");
        h.assertTrue(archive.research().rollback() && CrateSeries.start(p,table,run).isEmpty(),"revoked run stops");
        h.succeed();
    }
}
