package com.cybersicilian.exile_core.smelting;

import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_core.multiblock.form.*;
import com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.pottery.KilnHatchBlockEntity;
import com.cybersicilian.exile_core.work.Worker;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/** Real, naturally ticked retained blocks. No forced heat, work or completion.
 * The actual progression coke tag and its registered fuel are mandatory.
 * The glass load is held and released, each shaft is interrupted between pumps. */
@GameTestHolder("exile_heat")
@PrefixGameTestTemplate(false)
public final class HearthLineTest {
    @GameTest(template="empty",batch="hearth",timeoutTicks=4850)
    public static void working(GameTestHelper h) {
        var base=new BlockPos(70,200,70);
        var at=base.subtract(h.absolutePos(BlockPos.ZERO));
        Arena.whenLoaded(h,at.offset(-2,-2,-2),at.offset(69,19,58),()->{
            var lines=new ArrayList<Line>();
            for (var id:AtlasFixture.designs()) {
                String name=id.getPath();
                if (!name.startsWith("kiln_") && !name.startsWith("bloomery_")) continue;
                for (int mode=0;mode<3;mode++) {
                    int i=lines.size();
                    var start=base.offset((i%7)*10,0,(i/7)*10);
                    lines.add(new Line(h,id,mode,start,i));
                }
            }
            h.assertTrue(lines.size()==39,"Expected seven kilns and six bloomeries in three layouts");
            h.runAfterDelay(1,new Runnable() {
                int t;
                @Override public void run() {
                    t++;
                    for (var line:lines) {
                        if (t<=line.end) line.tick(t);
                        if (t==line.end) line.finish();
                    }
                    if (t==4150) h.succeed(); else h.runAfterDelay(1,this);
                }
            });
        });
    }

    private static final class Line {
        final GameTestHelper h;
        final AtlasFixture rig;
        final ServerPlayer actor;
        final FormedMasterBlockEntity m;
        final String label;
        final long start;
        final int end,mode;
        final KilnHatchBlockEntity kiln;
        final BlastFurnaceBlockEntity furnace;
        final IItemHandler input,output;
        final BlockCapabilityCache<IItemHandler,Direction> feedCable;
        final StringBuilder rows=new StringBuilder();
        int claimed,completed;
        long last=-1;

        Line(GameTestHelper h,ResourceLocation id,int mode,BlockPos base,int index) {
            this.h=h;
            this.mode=mode;
            label=id.getPath()+"-"+mode;
            var level=h.getLevel();
            actor=FakePlayerFactory.get(level,new GameProfile(new UUID(3845,100+index),"Artisan"+index));
            actor.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            actor.setPos(base.getX()+1.5,base.getY(),base.getZ()+3.5);
            rig=new AtlasFixture(level);
            rig.prepare(id,mode,base);
            BlockPos before=rig.storedCell(id.getPath().startsWith("kiln_")?
                    KilnHatchBlockEntity.class:BlastFurnaceBlockEntity.class);
            feedCable=BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK,level,before,Direction.DOWN);
            var prior=feedCable.getCapability();
            check(prior!=null && prior.getSlots()==1,"no native feed before assembly");
            rig.form(actor);
            m=rig.machine();
            start=level.getGameTime();
            var work=level.getBlockEntity(m.worldPos(m.layout().kept().getFirst()));
            check(work!=null && KeptUse.owner(work).orElse(null)==m,"unbound working cell");
            kiln=work instanceof KilnHatchBlockEntity k?k:null;
            furnace=work instanceof BlastFurnaceBlockEntity f?f:null;
            end=kiln==null?1450:4150;
            var cap=Capabilities.ItemHandler.BLOCK;
            check(before.equals(work.getBlockPos()),"store moved");
            for (var side:Direction.values()) check((level.getCapability(cap,before,side)==null)==(mode!=0),
                    "native bypass or legacy regression "+side);
            check((level.getCapability(cap,before,null)==null)==(mode!=0),"unsided bypass or legacy regression");
            check((feedCable.getCapability()==null)==(mode!=0),"stale cable");
            check(prior.getSlots()==(mode==0?1:0),"stale native handle");
            input=mode==0?level.getCapability(cap,work.getBlockPos(),null):MachineAccess.handler(m,Role.INPUT,cap);
            output=mode==0?input:MachineAccess.handler(m,Role.OUTPUT,cap);
            check(input!=null && output!=null && input.getSlots()==1,"cold ports");
            var offer=new ItemStack(kiln==null?Items.RAW_IRON:Items.SAND);
            if (mode>0) {
                check(prior.insertItem(0,offer,false).getCount()==1 && stock()==0,"stale handle bypass");
                check(output.insertItem(0,offer,false).getCount()==1,"reversed output");
                MachineSettings.set(m,MachineSettings.FEED,1);
                check(input.insertItem(0,offer,false).getCount()==1,"closed input");
                MachineSettings.set(m,MachineSettings.FEED,0);
            }
            check(input.insertItem(0,offer,true).isEmpty(),"load rejected on probe");
            check(stock()==0 && !m.data().contains(ProcessWork.JOB),"probe changed stock");
            check(input.insertItem(0,offer,false).isEmpty() && stock()==1,"actual feed");
            String fuel="charcoal";
            if (kiln!=null) {
                int side=Integer.parseInt(id.getPath().split("_")[1]);
                check(kiln.box()!=null && kiln.box().volume()==side*side*side,"wrong chamber");
                check(kiln.addFuel(actor,new ItemStack(Items.CHARCOAL,64)),"fuel");
                check(kiln.addFuel(actor,new ItemStack(Items.WHEAT,8)),"kindling");
                check(kiln.ignite(Worker.of(actor),new ItemStack(Items.FLINT_AND_STEEL)),"ignite");
                check(kiln.burnLeft()==4000,"wrong initial duration "+kiln.burnLeft());
            } else {
                check(furnace.height()==Integer.parseInt(id.getPath().split("_")[1]),"shaft height");
                fuel="tfmg:coal_coke";
                var coke=new ItemStack(BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(fuel)).orElseThrow(),2);
                check(coke.is(SmeltingRegistry.BLAST_FUELS),"progression coke missing");
                check(furnace.offer(Worker.of(actor),coke) && coke.isEmpty()
                        && furnace.fuel()==6400,"real two-coke payment "+furnace.fuel());
            }
            System.out.println("M3845-HEAT-CONFIG "+label+","+start+","+m.getBlockPos().asLong()+","+fuel+","+
                    (kiln==null?furnace.fuel():kiln.burnLeft()));
        }

        void check(boolean ok,String msg) { h.assertTrue(ok,label+" "+msg); }
        int stock() { return kiln==null?furnace.chargeCount():kiln.fired()?0:kiln.pieceCount(); }
        int product() { return kiln==null?furnace.metal().stream().mapToInt(ItemStack::getCount).sum():kiln.fired()?kiln.pieceCount():0; }

        void tick(int t) {
            check(m.level().getGameTime()==start+t,"tick skipped "+t);
            if (kiln!=null && (t==70 || t==130)) MachineSettings.set(m,MachineSettings.RUN,t==70?1:0);
            int boost=0;
            if (furnace!=null && t%50==1 && (t<280 || t>435) && t<1350) {
                int before=furnace.blast();
                check(furnace.pump(Worker.of(actor)),"bellows refused");
                boost=furnace.blast()-before;
            }
            var event=m.data().getCompound(ProcessWork.JOB);
            if (!event.isEmpty() && event.getLong("start")>last) {
                var registry=m.level().registryAccess();
                var copy=ProcessWork.Job.read(m.getUpdateTag(registry).getCompound("data"),registry);
                last=event.getLong("start");
                check(copy.start()==last && copy.inputs().size()==1 && copy.outputs().size()==1,"missing client operation");
                var pair=copy.inputs().getFirst();
                var result=copy.outputs().getFirst();
                check(pair.units()==1 && result.units()==1 && pair.sample().is(kiln==null?Items.RAW_IRON:Items.SAND)
                        && result.sample().is(kiln==null?Items.IRON_INGOT:Items.GLASS),"wrong operation");
                completed++;
                System.out.println("M3845-HEAT-PAID "+label+","+t+","+last+","+copy.period());
            }
            if (product()>0 && t>(last-start)+40) {
                if (mode>0) {
                    check(input.extractItem(1,1,false).isEmpty(),"input released goods");
                    MachineSettings.set(m,MachineSettings.EJECT,1);
                    check(output.extractItem(1,1,false).isEmpty(),"stopped output");
                    MachineSettings.set(m,MachineSettings.EJECT,0);
                }
                check(output.extractItem(1,1,true).getCount()==1 && product()==1,"output probe");
                var taken=output.extractItem(1,1,false);
                check(taken.is(kiln==null?Items.IRON_INGOT:Items.GLASS),"wrong product");
                claimed+=taken.getCount();
            }
            check(claimed+product()+stock()==1 && completed==claimed+product(),"lost item at "+t);
            rows.append(t).append(',').append(boost).append(',').append(stock()).append(',').append(product())
                    .append(',').append(claimed).append(',');
            if (kiln!=null) rows.append(kiln.burnLeft()).append(',').append(kiln.lit()?1:0).append(',').append(kiln.damped()?1:0);
            else rows.append((int)furnace.celsius()).append(',').append(furnace.blast()).append(',').append(furnace.fuel());
            rows.append('\n');
        }
        void finish() {
            try {
                java.nio.file.Files.writeString(java.nio.file.Path.of("heat-"+label+".csv"),rows.toString(),
                        java.nio.file.StandardOpenOption.CREATE_NEW);
            } catch (java.io.IOException ex) { throw new java.io.UncheckedIOException(ex); }
            check(claimed==1 && completed==1,"no completion "+rows.substring(Math.max(0,rows.length()-100)));
            rig.verify();
            rig.disassemble();
            check(feedCable.getCapability()!=null && feedCable.getCapability().getSlots()==1,
                    "native feed not restored");
            rig.clear(true);
            if (mode>0) check(input.getSlots()==0 && output.getSlots()==0,"stale handlers");
            System.out.println("M3845-HEAT-END "+label);
        }
    }
}
