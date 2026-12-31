package com.cybersicilian.exile_core.power.digester;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_core.multiblock.form.*;
import com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.world.RoomClimates;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.*;

/** Sealed tank and dual-store work. All inventory and gas already present
 * come in through native capabilities before formation. After that, only
 * the installed fittings may change the stores from outside. */
@GameTestHolder("exile_vessel")
@PrefixGameTestTemplate(false)
public final class VesselLineTest {
    @GameTest(template="empty",batch="vessel",timeoutTicks=22000)
    public static void work(GameTestHelper h) {
        var base=new BlockPos(70,196,70);
        var at=base.subtract(h.absolutePos(BlockPos.ZERO));
        Arena.whenLoaded(h,at.offset(-3,-3,-3),at.offset(32,15,28),()->{
            var cases=List.of(new Vessel(h,base,1,true),new Vessel(h,base.east(12),2,true),
                    new Vessel(h,base.south(15),1,false),new Vessel(h,base.south(15).east(12),2,false));
            h.runAfterDelay(1,new Runnable(){
                int t;
                @Override public void run() {
                    t++;
                    for (var v:cases) {
                        if (t<=v.end) v.step(t);
                        if (t==v.end) v.finish();
                    }
                    if (t>=20800) h.succeed(); else h.runAfterDelay(1,this);
                }
            });
        });
    }

    private static final class Vessel {
        final GameTestHelper h;
        final ServerLevel level;
        final AtlasFixture rig;
        final FormedMasterBlockEntity m;
        final String label;
        final int end;
        final boolean latex;
        final long origin;
        final IItemHandler input,output;
        final IFluidHandler tank;
        final IEnergyStorage power;
        final Item sap,sheet;
        final int capacity;
        final StringBuilder trace=new StringBuilder(),air=new StringBuilder();
        int sentGas,sentSheets,sentBowls,retrieved;
        long last=-1;

        Vessel(GameTestHelper helper,BlockPos base,int mode,boolean latex) {
            h=helper;
            this.latex=latex;
            end=latex?1900:20800;
            level=h.getLevel();
            String key=latex?"latex_works":"biogas_digester";
            label=key+"-"+mode;
            sap=BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("exile_wilderness:latex")).orElseThrow();
            sheet=BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("oritech:plastic_sheet")).orElseThrow();
            rig=new AtlasFixture(level);
            rig.prepare(ResourceLocation.fromNamespaceAndPath("exile_core",key),mode,base);
            var reservoir=rig.preparedPart(latex?"water":"dome");
            var bare=level.getCapability(Capabilities.FluidHandler.BLOCK,reservoir,null);
            check(bare!=null && bare.getTanks()==1,"missing native tank");
            capacity=bare.getTankCapacity(0);
            if (latex) {
                var out=level.getCapability(Capabilities.ItemHandler.BLOCK,rig.preparedPart("output"),null);
                check(out!=null && out.getSlots()>1,"output storage");
                int remaining=0;
                for (int i=0;i<out.getSlots();i++) {
                    var tool=new ItemStack(Items.WOODEN_SHOVEL);
                    if (!out.insertItem(i,tool,true).isEmpty()) continue;
                    if (remaining++>0) check(out.insertItem(i,tool,false).isEmpty(),"block output");
                }
                check(remaining>=2,"too few accessible slots");
            } else {
                var fill=DigesterFeed.Spec.of(BiogasDigester.ID).gas(capacity).orElseThrow();
                check(capacity>=1000 && bare.fill(fill,EXECUTE)==capacity,"charge tank");
                check(DigesterFeed.value(new ItemStack(Items.WHEAT_SEEDS))==.3f,"seed recipe changed");
            }
            rig.form(h.makeMockPlayer(GameType.SURVIVAL));
            m=rig.machine();
            origin=level.getGameTime();
            input=MachineAccess.handler(m,Role.INPUT,Capabilities.ItemHandler.BLOCK);
            output=MachineAccess.handler(m,Role.OUTPUT,Capabilities.ItemHandler.BLOCK);
            tank=MachineAccess.handler(m,latex?Role.FLUID:Role.DRAIN,Capabilities.FluidHandler.BLOCK);
            power=latex?MachineAccess.handler(m,Role.RECEIVER,Capabilities.EnergyStorage.BLOCK):null;
            check(level.getCapability(Capabilities.FluidHandler.BLOCK,reservoir,null)==null,"native tank bypass");
            check(tank.getTankCapacity(0)==capacity && liquid()==(latex?0:capacity),"changed tank");
            check(input.insertItem(0,new ItemStack(Items.COBBLESTONE),false).getCount()==1,"foreign input");
            if (latex) {
                check(tank.fill(new FluidStack(Fluids.LAVA,250),EXECUTE)==0,"foreign fluid");
                check(tank.drain(1,EXECUTE).isEmpty(),"inlet withdrawal");
            } else check(tank.fill(new FluidStack(Fluids.WATER,1),EXECUTE)==0,"outlet fill");
            System.out.println("M3845-VESSEL-CONFIG "+label+","+origin+","+m.controllerPos().asLong()+","+capacity);
        }

        void check(boolean ok,String why) { h.assertTrue(ok,label+" "+why+" @ "+level.getGameTime()); }

        int liquid() { return tank.getFluidInTank(0).getAmount(); }

        int count(IItemHandler h,Item item) {
            int total=0;
            for (int slot=0;slot<h.getSlots();slot++) {
                var stack=h.getStackInSlot(slot);
                if (stack.is(item)) total+=stack.getCount();
            }
            return total;
        }
        void deliver(int slot,Item item) {
            var piece=new ItemStack(item);
            int before=count(input,item);
            check(input.insertItem(slot,piece,true).isEmpty() && count(input,item)==before,"offer probe "+item);
            check(input.insertItem(slot,piece,false).isEmpty() && count(input,item)==before+1,"feed "+item);
        }
        void withdraw(Item item) {
            for (int slot=0;slot<output.getSlots();slot++) if (output.getStackInSlot(slot).is(item)) {
                check(output.extractItem(slot,1,true).is(item),"extraction probe");
                check(output.extractItem(slot,1,false).is(item),"extraction "+item);
                return;
            }
            throw new IllegalStateException("No "+item+" at "+label);
        }

        void step(int t) {
            check(level.getGameTime()==origin+t,"skipped tick");
            if (latex) press(t); else digest(t);
            var tag=m.data().getCompound(ProcessWork.JOB);
            if (tag.isEmpty() || tag.getLong("start")==last) return;
            var registry=level.registryAccess();
            var view=ProcessWork.Job.read(m.getUpdateTag(registry).getCompound("data"),registry);
            check(view.start()==origin+t,"wrong effect time");
            last=view.start();
            StringBuilder event=new StringBuilder(label+","+t+","+view.period());
            for (var g:view.inputs()) event.append(",in:").append(BuiltInRegistries.ITEM.getKey(g.sample().getItem())).append(":").append(g.units());
            for (var g:view.outputs()) event.append(",out:").append(BuiltInRegistries.ITEM.getKey(g.sample().getItem())).append(":").append(g.units());
            for (var f:view.reagents()) {
                check(f.getFluid()==Fluids.WATER,"wrong liquid");
                event.append(",water:").append(f.getAmount());
            }
            for (var f:view.products()) {
                check(f.getFluid()==DigesterFeed.Spec.of(BiogasDigester.ID).gas(1).orElseThrow().getFluid(),"wrong gas");
                event.append(",gas:").append(f.getAmount());
            }
            System.out.println("M3845-VESSEL-PAID "+event);
        }

        void press(int t) {
            if (t<=8) deliver(t-1,sap);
            if (t==150 || t==151) {
                var f=new FluidStack(Fluids.WATER,250);
                int before=liquid();
                var snapshot=m.data().getCompound(ProcessWork.INTAKE).copy();
                check(tank.fill(f,SIMULATE)==250 && liquid()==before && snapshot.equals(m.data().getCompound(ProcessWork.INTAKE)),
                        "probe changed water");
                check(tank.fill(f,EXECUTE)==250,"water");
                verifyFace(ProcessWork.INTAKE,Role.FLUID,f);
            }
            if (t==1450) {
                check(count(output,Items.BOWL)==8 && count(output,sheet)==0,"full output");
                withdraw(Items.WOODEN_SHOVEL);
                retrieved++;
            }
            if (t==1550 || t==1630) {
                check(power.receiveEnergy(1000,true)==1000 && power.receiveEnergy(1000,false)==1000,"charge");
            }
            if (t==1630 || t==1750) MachineSettings.set(m,MachineSettings.RUN,t==1630?1:0);
            if (t>=1850 && t<1858) { withdraw(Items.BOWL); sentBowls++; }
            if (t==1860 || t==1861) { withdraw(sheet); sentSheets++; }
            int waiting=m.data().getInt("hanging");
            int dry=waiting==0?0:(int)Math.max(0,m.data().getLong("dry_at")-level.getGameTime());
            trace.append(t).append(',').append(count(input,sap)).append(',').append(liquid()).append(',')
                    .append(count(output,Items.BOWL)).append(',').append(waiting).append(',').append(dry).append(',')
                    .append(power.getEnergyStored()).append(',').append(count(output,sheet)).append(',')
                    .append(sentBowls).append(',').append(sentSheets).append(',').append(retrieved).append('\n');
        }

        void verifyFace(String key,Role role,FluidStack sample) {
            var event=ProcessWork.Passage.read(m.data(),key,level.registryAccess());
            var face=MachineAccess.find(m,role);
            check(event.offset().equals(face.at().subtract(m.controllerPos())) && event.side()==face.side()
                    && event.phase(level.getGameTime(),0)<1 && event.liquid().getAmount()==sample.getAmount()
                    && FluidStack.isSameFluidSameComponents(event.liquid(),sample),"disconnected liquid path");
        }

        void digest(int t) {
            if (t<=63) deliver(0,Items.ROTTEN_FLESH);
            if (t>63 && t<=67) deliver(1,Items.WHEAT_SEEDS);
            if (t==430) {
                var spare=new ItemStack(Items.WHEAT_SEEDS);
                check(BiogasDigester.feed(m,spare)==0 && spare.getCount()==1 && count(input,Items.WHEAT_SEEDS)==1,
                        "indivisible seed lost at nearly full capacity");
            }
            if (t>=501 && t<=504) {
                int before=liquid();
                var snapshot=m.data().getCompound(ProcessWork.OUTFLOW).copy();
                var quote=tank.drain(250,SIMULATE);
                check(snapshot.equals(m.data().getCompound(ProcessWork.OUTFLOW)),"probe changed outflow");
                check(quote.getAmount()==250 && before==liquid(),"gas quote");
                var take=tank.drain(quote,EXECUTE);
                check(FluidStack.isSameFluidSameComponents(quote,take) && take.getAmount()==250,"gas draw");
                verifyFace(ProcessWork.OUTFLOW,Role.DRAIN,take);
                sentGas+=take.getAmount();
            }
            // Ambient input for every possible wake, independent of the observed controller clock.
            {
                var cell=m.controllerPos();
                double temp=RoomClimates.nearby(level,cell,level.canSeeSky(cell.above())).tempC();
                air.append(t).append(',').append(temp).append('\n');
            }
            if (t==20700) { withdraw(Items.BONE_MEAL); retrieved++; }
            float load=BiogasDigester.load(m);
            check(Math.abs(load*10-Math.round(load*10))<.0001,"lost substrate");
            trace.append(t).append(',').append(count(input,Items.ROTTEN_FLESH)).append(',')
                    .append(count(input,Items.WHEAT_SEEDS)).append(',').append(Math.round(load*10)).append(',')
                    .append(liquid()).append(',').append(sentGas).append(',').append(Math.round(m.data().getFloat("sludge")))
                    .append(',').append(count(output,Items.BONE_MEAL)).append(',').append(retrieved).append(',')
                    .append(m.data().getInt("period")).append(',').append(m.data().getLong("next")-origin).append('\n');
        }

        void finish() {
            check(latex?sentBowls==8 && sentSheets==2 && power.getEnergyStored()==0:
                    retrieved==1 && sentGas==1000 && liquid()==capacity,"incomplete run");
            rig.verify();
            rig.clear(true);
            check(input.getSlots()==0 && output.getSlots()==0 && tank.getTanks()==0,"orphaned view");
            try {
                Files.writeString(Path.of("vessel-"+label+".csv"),trace,StandardOpenOption.CREATE_NEW);
                if (!latex) Files.writeString(Path.of("air-"+label+".csv"),air,StandardOpenOption.CREATE_NEW);
            } catch(IOException ex) { throw new UncheckedIOException(ex); }
            System.out.println("M3845-VESSEL-END "+label);
        }
    }
}
