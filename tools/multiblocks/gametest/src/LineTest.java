package com.cybersicilian.exile_core.multiblock.form;
import com.cybersicilian.exile_core.multiblock.panel.FormedHost;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.wiring.PowerTransfer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Instrument real hosts through their outward NeoForge capabilities. The reference model has no access to this world. */
@GameTestHolder("exile_qa")
@PrefixGameTestTemplate(false)
public final class LineTest {
    private static final Direction OUT = Direction.SOUTH;
    @GameTest(template="empty", batch="c_two", timeoutTicks=80)
    public static void twoReceivers(GameTestHelper h) { test(h,"machine_shop",false,false); }
    @GameTest(template="empty", batch="d_saw", timeoutTicks=440)
    public static void saw(GameTestHelper h) { test(h,"lumber_factory",true,false); }
    @GameTest(template="empty", batch="e_full", timeoutTicks=440)
    public static void full(GameTestHelper h) { test(h,"lumber_factory",true,true); }
    private static void test(GameTestHelper h,String path,boolean feed,boolean full) {
        var id=ResourceLocation.parse("exile_core:"+path);
        var name=path+(full?"_full":"");
        var f=FormGameTest.build(h,id,FormGameTest.hammer());
        var c=f.controller();
        var level=h.getLevel();
        var frame=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("exile_core:steel_machine_frame"));
        var high=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("exile_core:cobalt_machine_frame"));
        for (int x:new int[]{-2,-1,1,2}) h.setBlock(c.offset(x,0,1),x==-1?high:frame);
        h.assertTrue(!h.getBlockState(c).isAir(),"missing controller for "+path);
        System.out.println("EXILE_MACHINE_START "+name+" hammer="+f.hammer()+" controller="+h.getBlockState(c));
        h.assertTrue(FormGameTest.strikeAt(h,c,f.hammer())==FormService.Outcome.FORMED,"formation failed: "+name);
        var m=(FormedMasterBlockEntity)h.getBlockEntity(c);
        BlockPos base=h.absolutePos(c),a=base.offset(-2,0,1),b=base.offset(-1,0,1),
                input=base.offset(1,0,1),output=base.offset(2,0,1);
        h.assertTrue(FrameSocket.mount(m,a,OUT,FacadeItem.stack(Role.RECEIVER,PanelGrade.BRASS))&&FrameSocket.mount(m,b,OUT,FacadeItem.stack(Role.RECEIVER,PanelGrade.COBALT))
                &&FrameSocket.mount(m,input,OUT,FacadeItem.stack(Role.INPUT,PanelGrade.PRIMITIVE))&&FrameSocket.mount(m,output,OUT,FacadeItem.stack(Role.OUTPUT,PanelGrade.PRIMITIVE)),"socket fitting");
        var cap=Capabilities.EnergyStorage.BLOCK;
        var sinkA=level.getCapability(cap,a,OUT);
        var sinkB=level.getCapability(cap,b,OUT);
        var incoming=level.getCapability(Capabilities.ItemHandler.BLOCK,input,OUT);
        var outgoing=level.getCapability(Capabilities.ItemHandler.BLOCK,output,OUT);
        h.assertTrue(sinkA!=null && sinkB!=null && incoming!=null && outgoing!=null,"missing hatch");
        int stackMax=new ItemStack(Items.OAK_PLANKS).getMaxStackSize();
        int limit=stackMax*12;
        if (full) {
            var initial=FormedStock.empty(12);
            for (int index=0;index<12;index++) h.assertTrue(initial.lay(new ItemStack(Items.OAK_PLANKS,stackMax))==0,"fill");
            h.assertTrue(initial.made()==limit && !initial.fits(java.util.List.of(new ItemStack(Items.OAK_PLANKS))),"spare room in full table");
            initial.write(m.data(),"mill",level.registryAccess());
            m.changed();
        }
        var sourceA=new EnergyStorage(20000,20000,20000,feed?1600:20000);
        var sourceB=new EnergyStorage(20000,20000,20000,feed?1600:20000);
        long first=level.getGameTime();
        System.out.println("M3845-CONFIG "+name+","+first+","+base.asLong()+","+m.data().getLong("next")+","+sinkA.getMaxEnergyStored()+","+stackMax);
        int[] moved={0,0};
        float[] latched={-1};
        int[] sent=new int[326];
        int[] covered={0,0,0};
        int end=feed?325:15;
        for (int t=1;t<=end;t++) {
            int tick=t;
            h.runAfterDelay(tick,()->{
                long delta=level.getGameTime()-first;
                h.assertTrue(delta==tick,"nonconsecutive tick "+delta+" expected "+tick);
                if (tick==3) h.assertTrue(FrameSocket.mount(m,b,OUT,FacadeItem.stack(Role.FRAME,PanelGrade.BRASS)),"isolate second");
                if (tick==7) h.assertTrue(FrameSocket.mount(m,b,OUT,FacadeItem.stack(Role.RECEIVER,PanelGrade.COBALT)),"resume second");
                if (tick>=3) h.assertTrue(sinkB.receiveEnergy(1,false)==0,"stale reference");
                if (feed && tick==85 && !full) MachineSettings.set(m,MachineSettings.RUN,1);
                if (feed && tick==132 && !full) MachineSettings.set(m,MachineSettings.RUN,0);
                int left=sourceA.getEnergyStored(), right=sourceB.getEnergyStored(), before=sinkA.getEnergyStored();
                var destB=level.getCapability(cap,b,OUT);
                int x=0,y=0;
                for (int i=0;i<5;i++) {
                    x+=PowerTransfer.pull(sourceA,sinkA,1200);
                    if (destB!=null) y+=PowerTransfer.pull(sourceB,destB,1200);
                }
                h.assertTrue(left-sourceA.getEnergyStored()==x && right-sourceB.getEnergyStored()==y
                        && sinkA.getEnergyStored()==before+x+y,"FE conservation at "+tick);
                if (feed && moved[0]<8) {
                    var offer=new ItemStack(Items.STRIPPED_OAK_LOG,8-moved[0]);
                    int could=offer.getCount()-incoming.insertItem(0,offer,true).getCount();
                    int n=offer.getCount()-incoming.insertItem(0,offer,false).getCount();
                    h.assertTrue(n==could && n==1,"invalid input quote/commit "+could+"/"+n+" tick "+tick);
                    moved[0]+=n;
                }
                if (feed && tick>=140) {
                    var out=outgoing.extractItem(0,64,false);
                    h.assertTrue(out.isEmpty()||out.is(Items.OAK_PLANKS),"wrong item out "+out);
                    sent[tick]=out.getCount();
                    moved[1]+=out.getCount();
                }
                var stock=FormedStock.read(m.data(),feed?"mill":"shop",12,level.registryAccess());
                var host=new FormedHost(m);
                int fe=sinkA.getEnergyStored();
                int processed=moved[0]-stock.count();
                if (feed) {
                    var registry=level.registryAccess();
                    var data=m.getUpdateTag(registry).getCompound("data");
                    long now=level.getGameTime();
                    var job=ProcessWork.Job.read(data,registry);
                    var working=m.body().state().name().equals("WORKING");
                    float pose=ProcessFeed.at(data,now,0,working);
                    if (!full && tick==85) {
                        h.assertTrue(pose>.1f && pose<1,"halt must latch real movement "+pose);
                        latched[0]=pose;
                    }
                    if (!full && tick>=85 && tick<=132) {
                        h.assertTrue(pose==latched[0],"drifted on stop/resume "+tick+" "+pose+" "+latched[0]);
                        covered[0]++;
                    }
                    if (!full && tick>132 && processed==0)
                        h.assertTrue(pose>=latched[0],"reversed before first paid cut "+tick);
                    int expected=0;
                    for (int j=Math.max(1,tick-9);j<=tick;j++) expected+=sent[j];
                    int passing=ProcessWork.Passage.all(data,registry,ProcessWork.DISPATCH).stream()
                            .filter(p->p.phase(now,0)<1).mapToInt(p->p.cargo().units()).sum();
                    h.assertTrue(expected==passing,"missing or repeated outgoing boards "+tick+" "+passing+" vs "+expected);
                    if (passing>1) covered[1]++;
                    if (job.period()>0) {
                        int made=job.outputs().stream().mapToInt(ProcessWork.Goods::units).sum();
                        int fresh=job.unshipped().stream().mapToInt(ProcessWork.Goods::units).sum();
                        h.assertTrue(fresh==Math.min(made,stock.made()),"wrong release at "+tick+" "+fresh+" vs "+stock.made());
                        if (full && stock.made()>made && sent[tick]>0 && fresh>0) covered[2]++;
                    }
                }
                if (full && tick<140) h.assertTrue(processed==0 && host.state().kind().name().equals("BLOCKED"),"blocked table processed or misreported");
                h.assertTrue((full?limit:0)+6*processed==stock.made()+moved[1],"material balance at "+tick);
                h.assertTrue((feed?3200:40000)==sourceA.getEnergyStored()+sourceB.getEnergyStored()+fe+400*processed,
                        "charge balance at "+tick);
                System.out.println("M3845-TICK "+name+","+tick+","+x+","+y+","+sourceA.getEnergyStored()+","
                    +sourceB.getEnergyStored()+","+fe+","+moved[0]+","+stock.count()+","+stock.made()+","+moved[1]+","
                    +host.state().kind().name()+","+(MachineSettings.running(m)?1:0)+","+m.data().getLong("next"));
                if (tick==end) {
                    h.assertTrue(feed?processed==8:fe==24000,"final balance "+name);
                    if (feed) {
                        h.assertTrue(covered[1]>10 && (full?covered[2]>10:covered[0]==48),"insufficient motion samples");
                        System.out.println("M3845-MOTION "+name+" "+java.util.Arrays.toString(covered));
                    }
                    FormGameTest.clear(h,f);
                    h.assertTrue(sinkA.receiveEnergy(1,false)==0,"unformed machine charged");
                    System.out.println("EXILE_MACHINE_END "+name);
                    h.succeed();
                }
            });
        }
    }
}
