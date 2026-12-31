package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.units.RotaryDrive;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;

/** Form every active hand recipe. Use either the actual tool action or the
 * production feed/drive interface. Compare the job to what the player or tray
 * receives. No process record is injected. */
final class AtlasStroke {
    static void check(GameTestHelper h,FormedMasterBlockEntity machine,int layout) {
        if (!(FormBehaviours.of(machine.definition()).orElse(null) instanceof HandProcess job)) return;
        var level=h.getLevel();
        var at=machine.getBlockPos();
        var actor=h.makeMockPlayer(GameType.SURVIVAL);
        actor.setPos(at.getX()+.5,at.getY(),at.getZ()+1.6);
        var hand=InteractionHand.MAIN_HAND;
        var hit=new BlockHitResult(at.getCenter().relative(Direction.SOUTH,.5),Direction.SOUTH,at,false);
        var wrong=ItemStack.EMPTY;
        job.use(machine,"plate",actor,hand,wrong,hit);
        h.assertFalse(machine.data().contains(ProcessWork.JOB),"Failed use produced work");
        var input=new ItemStack(job.input(),job.cost());
        var plan=FramePlans.get(machine.definition(),machine.spec());
        boolean powered=layout>0 && plan.ports().containsKey("crank");
        boolean treatment=job.result() instanceof HandProcess.Treatment;
        String before=BuiltInRegistries.ITEM.getKey(job.input()).toString();
        int delivered;
        if (powered) {
            var feed=job.ports(machine).face("plate");
            var take=job.ports(machine).face("bed");
            h.assertTrue(feed.insertItem(0,input,true).isEmpty() && feed.getStackInSlot(0).isEmpty(),"Probed input changed the bed");
            h.assertTrue(feed.insertItem(0,input,false).isEmpty(),"No room on the empty bed");
            h.assertTrue(job.rotate(machine,level,RotaryDrive.REVOLUTION-1)==RotaryDrive.REVOLUTION-1,"Partial turn");
            h.assertFalse(machine.data().contains(ProcessWork.JOB) || !take.getStackInSlot(0).isEmpty(),"Unpaid output");
            h.assertTrue(job.rotate(machine,level,1)==1,"Paid turn");
            h.assertTrue(job.rotate(machine,level,1)==0,"Second turn during recovery");
            var stack=take.extractItem(0,64,false);
            h.assertTrue(ItemStack.isSameItemSameComponents(stack,job.result().display()),"Wrong tray product");
            delivered=stack.getCount();
        } else {
            actor.setItemInHand(hand,input);
            job.use(machine,"plate",actor,hand,input,hit);
            h.assertTrue(input.isEmpty(),"No paid stroke "+machine.definition());
            if (job.result() instanceof HandProcess.Treatment dose) {
                h.assertTrue(actor.hasEffect(dose.effect()),"No active treatment");
                delivered=0;
            } else {
                delivered=actor.getInventory().items.stream()
                    .filter(item->ItemStack.isSameItemSameComponents(item,job.result().display()))
                    .mapToInt(ItemStack::getCount).sum();
            }
            var retry=new ItemStack(job.input(),job.cost());
            actor.setItemInHand(hand,retry);
            job.use(machine,"plate",actor,hand,retry,hit);
            h.assertTrue(retry.getCount()==job.cost(),"Duplicate payment");
        }
        var recorded=ProcessWork.Job.read(machine.data(),level.registryAccess());
        h.assertTrue(recorded.start()==level.getGameTime() && recorded.period()>0,"No paid job");
        h.assertTrue(recorded.inputs().size()==1 && recorded.inputs().getFirst().sample().is(job.input())
                && recorded.inputs().getFirst().units()==job.cost(),"Incorrect input view");
        var actual=job.result().display();
        h.assertTrue(actual.getCount()==delivered && (treatment ? recorded.outputs().isEmpty()
            : recorded.outputs().size()==1 && recorded.outputs().getFirst().matches(actual)
            && recorded.outputs().getFirst().units()==delivered),"Incorrect product view");
        String recipient=powered?"TABLE":treatment?"EFFECT":"PLAYER";
        h.assertTrue(recorded.destination().equals(recipient),"Unexpected recipient");
        String product=treatment?"-":BuiltInRegistries.ITEM.getKey(actual.getItem()).toString();
        var synced=ProcessWork.Job.read(machine.getUpdateTag(level.registryAccess()).getCompound("data"),level.registryAccess());
        h.assertTrue(synced.start()==recorded.start() && synced.period()==recorded.period()
                && synced.outputs().size()==recorded.outputs().size() && synced.destination().equals(recipient),"Missing client work");
        h.assertFalse(ProcessWork.snapshot(machine.data(),recorded.start()+recorded.period(),true)
                .contains(ProcessWork.JOB),"Expired work in next update");
        System.out.println("M3845-PAID "+machine.definition()+","+layout+","+before+","+job.cost()+","+
                product+","+delivered+","+recorded.period()+","+recipient);
    }
}
