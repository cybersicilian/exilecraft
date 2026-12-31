package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.wiring.SignalProgram;
import com.cybersicilian.exile.rules.wiring.SignalProgram.Op;
import com.cybersicilian.exile.rules.wiring.SignalProgram.Target;
import com.cybersicilian.exile.rules.wiring.SignalValue;
import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.multiblock.panel.FormedHost;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.wiring.SignalCircuit;
import com.cybersicilian.exile_core.wiring.WireBundleBlockEntity;
import com.cybersicilian.exile_core.wiring.WireMode;
import com.cybersicilian.exile_core.wiring.Wiring;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;
import static com.cybersicilian.exile_core.multiblock.form.HatchPolicy.Mode;

/** All transfers use real sided capabilities. Two faces measure one shared sorting table. */
@GameTestHolder("exile_qa")
@PrefixGameTestTemplate(false)
public final class SignalLineTest {
    private static final Direction SIDE=Direction.SOUTH;
    private static final WireColour RED=WireColour.RED;
    private static final int END=550;

    private static ServerPlayer actor(GameTestHelper h,BlockPos block,String name) {
        var player=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),name));
        player.getInventory().clearContent();
        player.getAbilities().mayBuild=true;
        player.setPos(Vec3.atCenterOf(block.south(2)));
        return player;
    }

    private static FaceConsole.Edit edit(FaceConsole.Session session,Target target) {
        return new FaceConsole.Edit(session.id(),Op.HYSTERESIS,"stock","4","14","demand",target,Mode.OPEN,"",0,0,0);
    }

    private static void command(GameTestHelper h,FormedMasterBlockEntity m,FormedPartBlockEntity part) {
        var a=actor(h,part.getBlockPos(),"OperatorA");
        var b=actor(h,part.getBlockPos(),"OperatorB");
        var first=FaceConsole.session(a,m,part,SIDE);
        var concurrent=FaceConsole.session(b,m,part,SIDE);
        var view=first.view();
        h.assertTrue(view.permits(Target.RUN) && !view.permits(Target.GENERATOR)
                && !first.change(a,edit(first,Target.GENERATOR)),"unsupported command");
        h.assertTrue(first.change(a,edit(first,Target.RUN)),"server rejected on-site settings");
        h.assertTrue(!concurrent.change(b,edit(concurrent,Target.CHANNEL))
                && !first.change(a,edit(first,Target.CHANNEL)),"stale edit changed controller");
        var far=FaceConsole.session(b,m,part,SIDE);
        b.setPos(Vec3.atCenterOf(part.getBlockPos().south(16)));
        h.assertTrue(!far.change(b,edit(far,Target.CHANNEL)),"remote edit");
        h.assertTrue(!MachineSettings.running(m),"unsampled command enabled motor");
    }

    private static void checkLoad(GameTestHelper h,FormedPartBlockEntity contact,FormedPartBlockEntity hatch) {
        var registries=h.getLevel().registryAccess();
        var save=new CompoundTag();
        contact.rack().write(save,registries,false);
        var loaded=FaceRack.read(contact,save,registries).signal(SIDE);
        h.assertTrue(!loaded.invalid() && loaded.save().equals(contact.rack().signal(SIDE).save())
                && !loaded.value(h.getLevel().getGameTime()).active(),"reload published stale command");
        save.getCompound("signal_programs").getCompound("south").putString("op","broken");
        h.assertTrue(FaceRack.read(contact,save,registries).signal(SIDE).invalid(),"unknown op opened interlock");
        var policy=new CompoundTag();
        hatch.rack().write(policy,registries,false);
        h.assertTrue(FaceRack.read(hatch,policy,registries).rates(SIDE).policy()
                .equals(hatch.rack().rates(SIDE).policy()),"settings did not persist");
        policy.getCompound("hatch_settings").getCompound("south").putInt("rate",1000);
        h.assertTrue(!FaceRack.read(hatch,policy,registries).rates(SIDE).policy().enabled(),"corrupt policy opened hatch");
    }

    @GameTest(template="empty",batch="x_controls",timeoutTicks=675)
    public static void controls(GameTestHelper h) {
        var f=FormGameTest.build(h,ResourceLocation.parse("exile_core:lumber_factory"),FormGameTest.hammer());
        var c=f.controller();
        var level=h.getLevel();
        var frame=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("exile_core:steel_machine_frame"));
        for (int x:new int[]{-2,-1,1,2}) h.setBlock(c.offset(x,0,1),frame);
        if (h.getBlockState(c).isAir()) h.setBlock(c,Blocks.STONECUTTER);
        h.assertTrue(FormGameTest.strikeAt(h,c,f.hammer())==FormService.Outcome.FORMED,"form controlled mill");
        var m=(FormedMasterBlockEntity)h.getBlockEntity(c);
        BlockPos base=h.absolutePos(c),a=base.offset(-2,0,1),b=base.offset(-1,0,1),
                input=base.offset(1,0,1),output=base.offset(2,0,1);
        var sensor=(FormedPartBlockEntity)level.getBlockEntity(a);
        var control=(FormedPartBlockEntity)level.getBlockEntity(b);
        var feeder=(FormedPartBlockEntity)level.getBlockEntity(input);
        var ejector=(FormedPartBlockEntity)level.getBlockEntity(output);
        for (var face:List.of(SIDE,Direction.WEST)) {
            String name=face==SIDE?"@output/":"@stock/";
            h.assertTrue(FrameSocket.mount(m,a,face,FacadeItem.stack(Role.SIGNAL,PanelGrade.BRASS))
                    && sensor.rack().program(face,new SignalProgram(Op.READ,name+"minecraft:oak_planks","","","stock",Target.CHANNEL)),"stock sensor "+face);
        }
        h.assertTrue(FrameSocket.mount(m,b,SIDE,FacadeItem.stack(Role.SIGNAL,PanelGrade.BRASS)),"demand interlock");
        command(h,m,control);
        var cables=List.of(a.west(),a.west().south(),a.south(),b.south());
        for (var p:cables) {
            level.setBlockAndUpdate(p,Wiring.SIGNAL_BUNDLE.get().defaultBlockState());
            ((WireBundleBlockEntity)level.getBlockEntity(p)).add(RED);
        }
        for (var p:cables) ((WireBundleBlockEntity)level.getBlockEntity(p)).relink();
        var tap=(WireBundleBlockEntity)level.getBlockEntity(b.south());
        h.assertTrue(FrameSocket.mount(m,input,SIDE,FacadeItem.stack(Role.INPUT,PanelGrade.COBALT))
                && FrameSocket.mount(m,output,SIDE,FacadeItem.stack(Role.OUTPUT,PanelGrade.COBALT))
                && FrameSocket.mount(m,output,Direction.EAST,FacadeItem.stack(Role.RECEIVER,PanelGrade.COBALT)),"mill interfaces");
        var items=Capabilities.ItemHandler.BLOCK;
        var power=level.getCapability(Capabilities.EnergyStorage.BLOCK,output,Direction.EAST);
        var unfiltered=level.getCapability(items,input,SIDE);
        var logs=new ItemStack(Items.STRIPPED_OAK_LOG,12);
        var allowed=HatchPolicy.decode(Role.INPUT,PanelGrade.COBALT,Mode.ALLOW,"minecraft:stripped_oak_log",2,1,0);
        h.assertTrue(feeder.rack().configure(SIDE,HatchPolicy.decode(Role.INPUT,PanelGrade.COBALT,Mode.DENY,"#minecraft:logs",2,1,0))
                && unfiltered.insertItem(0,logs,false).getCount()==12
                && level.getCapability(items,input,SIDE).insertItem(0,logs,false).getCount()==12,"filter or stale handle accepted logs");
        h.assertTrue(feeder.rack().configure(SIDE,allowed) && ejector.rack().configure(SIDE,
                HatchPolicy.decode(Role.OUTPUT,PanelGrade.COBALT,Mode.ALLOW,"#minecraft:planks",2,1,1)),"settings refused");
        h.assertTrue(level.getCapability(items,input,SIDE).insertItem(0,new ItemStack(Items.STRIPPED_BIRCH_LOG),false)
                .getCount()==1,"wrong log accepted");
        var outgoing=level.getCapability(items,output,SIDE);
        long first=level.getGameTime();
        int[] moved={0,0,0};
        // Use the actual transition tick. Signal sampling is staggered by position.
        int[] needle={-1,-1,0};
        System.out.println("M3845-SIGNAL-CONFIG "+first+","+base.asLong()+","+m.data().getLong("next"));
        for (int t=1;t<=END;t++) {
            int tick=t;
            h.runAfterDelay(tick,()->{
                h.assertTrue(level.getGameTime()-first==tick,"skipped tick "+tick);
                if (tick==155 || tick==230) tap.setMode(RED,Direction.NORTH,tick==155?WireMode.OFF:WireMode.BOTH);
                if (tick==155) h.assertTrue(!MachineSettings.running(m),"disconnected wire retained run permission");
                if (tick==255 || tick==335) MachineSettings.set(m,MachineSettings.RUN,tick==255?1:0);
                if (tick==45) {
                    checkLoad(h,control,feeder);
                    var sync=control.getUpdateTag(level.registryAccess());
                    h.assertTrue(sync.getCompound("dials").getByte("south")==15 && !sync.contains("signal_programs")
                            && !feeder.getUpdateTag(level.registryAccess()).contains("hatch_settings"),"private settings leak or wrong high mark");
                }
                var published=control.getUpdateTag(level.registryAccess()).getCompound("dials");
                int mark=published.contains("south")?published.getByte("south"):-1;
                if (mark!=needle[1]) {
                    needle[0]=needle[1];
                    needle[1]=mark;
                    needle[2]=tick;
                }
                float fraction=Math.min(4,tick-needle[2])*.25f;
                float expected=needle[0]+fraction*(needle[1]-needle[0]);
                h.assertTrue(control.rack().pointer(SIDE,0)==expected,"wrong moving needle "+tick);
                if (tick==120 || tick==200 || tick==300)
                    h.assertTrue(mark==(tick==120?0:tick==200?-1:15),"wrong detent at "+tick);
                if (tick<=6) {
                    var incoming=level.getCapability(items,input,SIDE);
                    for (int k=0;k<3;k++) {
                        var quote=incoming.insertItem(0,logs,true);
                        var left=incoming.insertItem(0,logs,false);
                        h.assertTrue(quote.getCount()==left.getCount() && left.getCount()==(k<2?11:12),"input rate "+tick+" / "+k);
                        moved[0]+=12-left.getCount();
                    }
                    if (tick==2) {
                        feeder.rack().configure(SIDE,HatchPolicy.CLOSED);
                        feeder.rack().configure(SIDE,allowed);
                        h.assertTrue(incoming.getSlots()==0 && level.getCapability(items,input,SIDE)
                                .insertItem(0,logs,false).getCount()==12,"edit reset per-tick budget");
                    }
                    int quote=power.receiveEnergy(800,true), sent=power.receiveEnergy(800,false);
                    h.assertTrue(sent==800 && quote==sent,"FE quote");
                    moved[2]+=sent;
                }
                if (tick>=140) for (int k=0;k<3;k++) {
                    var quote=outgoing.extractItem(0,64,true);
                    var out=outgoing.extractItem(0,64,false);
                    h.assertTrue(out.getCount()==quote.getCount() && out.getCount()<=(k<2?1:0)
                            && (out.isEmpty()||out.is(Items.OAK_PLANKS)),"output batch "+tick);
                    moved[1]+=out.getCount();
                }
                var stock=FormedStock.read(m.data(),"mill",12,level.registryAccess());
                int fe=power.getEnergyStored(),processed=moved[0]-stock.count();
                h.assertTrue(6*processed==stock.made()+moved[1] && fe+400*processed==moved[2],"conservation "+tick);
                var reading=SignalCircuit.read(level,b,SIDE).read("stock");
                var demand=control.rack().signal(SIDE).value(level.getGameTime());
                boolean enabled=MachineSettings.running(m);
                if (tick>=20 && (tick<155 || tick>=230)) h.assertTrue(reading.sources()==1 && reading.value().ok(),
                        "shared table counted "+reading.sources()+" times "+reading.value()+" at "+tick);
                if (tick==120 || tick==200 || tick==300) h.assertTrue(!enabled,"missing stop "+tick);
                if (tick==200) h.assertTrue(demand.fault()==SignalValue.Fault.DISCONNECTED && processed==4,"open circuit operated");
                if (tick==300) h.assertTrue(demand.active() && processed==4,"Hold did not override demand");
                System.out.println("M3845-SIGNAL "+tick+","+moved[0]+","+stock.count()+","+stock.made()+","+moved[1]+","+fe+","
                        +reading.sources()+","+reading.value().fault()+","+reading.value().milli()+","+demand.fault()+","
                        +demand.milli()+","+(enabled?1:0)+","+new FormedHost(m).state().kind().name()+","+m.data().getLong("next"));
                if (tick==END) {
                    h.assertTrue(processed==12 && moved[1]==71 && stock.made()==1 && fe==0,"last reserve or recovery");
                    for (var p:cables) level.removeBlock(p,false);
                    FormGameTest.clear(h,f);
                    System.out.println("M3845-SIGNAL-END OK");
                    h.succeed();
                }
            });
        }
    }
}
