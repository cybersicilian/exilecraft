package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.compat.FormedStress;
import com.cybersicilian.exile_core.compat.KineticSpeed;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

@GameTestHolder("exile_qa")
@PrefixGameTestTemplate(false)
public final class DriveLineTest {
    private static final Direction FACE=Direction.SOUTH;
    private static final int END=242;
    private static Block block(String key) { return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(key)); }
    private static void install(GameTestHelper h, BlockPos cell, boolean wrong, int speed) {
        h.setBlock(cell.south(),block("create:shaft").defaultBlockState().setValue(BlockStateProperties.AXIS,
                wrong?Direction.Axis.X:Direction.Axis.Z));
        h.setBlock(cell.south(2),block("create:creative_motor").defaultBlockState().setValue(BlockStateProperties.FACING,Direction.NORTH));
        ((CreativeMotorBlockEntity)h.getBlockEntity(cell.south(2))).generatedSpeed.setValue(speed);
    }
    private static void remove(GameTestHelper h,BlockPos cell) {
        h.setBlock(cell.south(2),Blocks.AIR);
        h.setBlock(cell.south(),Blocks.AIR);
    }

    @GameTest(template="empty",batch="x_rotor",timeoutTicks=330)
    public static void load(GameTestHelper h) {
        var f=FormGameTest.build(h,ResourceLocation.parse("exile_core:gravel_riddle"),FormGameTest.hammer());
        var c=f.controller();
        var level=h.getLevel();
        for (var p:new BlockPos[]{c.west(),c.east()}) h.setBlock(p,block("exile_core:primitive_machine_frame"));
        h.assertTrue(FormGameTest.strikeAt(h,c,f.hammer())==FormService.Outcome.FORMED,"form riddle");
        var m=(FormedMasterBlockEntity)h.getBlockEntity(c);
        var job=(HandProcess)FormBehaviours.of(m.definition()).orElseThrow();
        var left=h.absolutePos(c.west());
        var right=h.absolutePos(c.east());
        var shaft=right.south();
        h.assertTrue(FrameSocket.mount(m,left,Direction.WEST,FacadeItem.stack(Role.INPUT,PanelGrade.COBALT))
                && FrameSocket.mount(m,right,Direction.EAST,FacadeItem.stack(Role.OUTPUT,PanelGrade.BRASS))
                && !FrameSocket.mount(m,right,FACE,FacadeItem.stack(Role.DYNAMO,PanelGrade.BRASS))
                && FrameSocket.mount(m,right,FACE,FacadeItem.stack(Role.SHAFT,PanelGrade.BRASS)),"drive admission");
        var inlet=level.getCapability(Capabilities.ItemHandler.BLOCK,left,Direction.WEST);
        install(h,c.east(),true,64);
        int[] fed={0};
        long start=level.getGameTime();
        System.out.println("M3845-ROTOR-CONFIG "+start+",64,2,1200");
        for (int t=1;t<=END;t++) {
            int tick=t;
            h.runAfterDelay(tick,()->{
                h.assertTrue(level.getGameTime()==start+tick,"missed rotor tick");
                var sample=FrameDrives.read(level,right,FACE);
                int applied=Math.round(FormedStress.at(level,shaft));
                if (tick<=2) {
                    var surplus=inlet.insertItem(0,new ItemStack(Items.GRAVEL,3),false);
                    fed[0]+=3-surplus.getCount();
                }
                if (tick==16) {
                    h.assertTrue(m.data().getInt("shaft_rpm_ticks")==0 && sample.watts()==0,"sideways shaft worked");
                    remove(h,c.east());
                    install(h,c.east(),false,64);
                }
                if (tick==26) FormedStress.set(level,shaft,1_000_000);
                if (tick==38) FormedStress.set(level,shaft,0);
                if (tick==48 || tick==96) MachineSettings.set(m,MachineSettings.RUN,tick==48?1:0);
                if (tick==113) {
                    h.assertTrue(FrameSocket.mount(m,right,FACE,ItemStack.EMPTY),"detach");
                    h.assertTrue(FormedStress.at(level,shaft)==0,"stuck load");
                }
                if (tick==123) {
                    remove(h,c.east());
                    h.assertTrue(FrameSocket.mount(m,right,FACE,FacadeItem.stack(Role.SHAFT,PanelGrade.BRASS)),"refit");
                    install(h,c.east(),false,64);
                }
                var stock=job.ports(m).read().get();
                long leftTicks=Math.max(0,m.data().getLong("stroke_ready")-level.getGameTime());
                System.out.println("M3845-ROTOR "+tick+","+fed[0]+","+stock.count()+","+stock.made()+","
                        +sample.rpm()+","+sample.watts()+","+sample.accepted()+","+applied+","
                        +m.data().getInt("shaft_rpm_ticks")+","+leftTicks+","+(MachineSettings.running(m)?1:0)+","
                        +job.state(m).kind().name());
                if (tick==36) h.assertTrue(sample.rpm()==0 && applied==1_000_002,"overload missed or second load erased");
                if (tick==END) {
                    h.assertTrue(stock.count()==0 && stock.made()==2 && leftTicks==0 && applied==0,"drive did not settle");
                    remove(h,c.east());
                    FormGameTest.clear(h,f);
                    System.out.println("M3845-ROTOR-END OK");
                    h.succeed();
                }
            });
        }
    }

    @GameTest(template="empty",batch="x_alternator",timeoutTicks=320)
    public static void convert(GameTestHelper h) {
        var f=FormGameTest.build(h,ResourceLocation.parse("exile_core:lumber_factory"),FormGameTest.hammer());
        var c=f.controller();
        var level=h.getLevel();
        var frame=block("exile_core:steel_machine_frame");
        for (int x:new int[]{-2,-1,1,2}) h.setBlock(c.offset(x,0,1),frame);
        if (h.getBlockState(c).isAir()) h.setBlock(c,Blocks.STONECUTTER);
        h.assertTrue(FormGameTest.strikeAt(h,c,f.hammer())==FormService.Outcome.FORMED,"form alternator mill");
        var m=(FormedMasterBlockEntity)h.getBlockEntity(c);
        var cell=c.offset(2,0,1);
        var other=c.offset(-2,0,1);
        BlockPos a=h.absolutePos(cell),b=h.absolutePos(other);
        h.assertTrue(!FrameSocket.mount(m,a,FACE,FacadeItem.stack(Role.SHAFT,PanelGrade.BRASS))
                && FrameSocket.mount(m,a,FACE,FacadeItem.stack(Role.DYNAMO,PanelGrade.BRASS))
                && FrameSocket.mount(m,b,FACE,FacadeItem.stack(Role.DYNAMO,PanelGrade.BRASS))
                && FrameSocket.mount(m,a,Direction.EAST,FacadeItem.stack(Role.RECEIVER,PanelGrade.BRASS)),"alternators");
        h.assertTrue(level.getCapability(Capabilities.EnergyStorage.BLOCK,a,FACE)==null,"external FE shortcut");
        var charge=level.getCapability(Capabilities.EnergyStorage.BLOCK,a,Direction.EAST);
        h.assertTrue(charge!=null && charge.getEnergyStored()==0,"initial balance");
        // Bring both real shafts to speed under Hold. The trace starts after spin-up.
        MachineSettings.set(m,MachineSettings.RUN,1);
        install(h,cell,false,256);
        install(h,other,false,16);
        long start=level.getGameTime();
        h.runAfterDelay(16,()->{
            h.assertTrue(KineticSpeed.at(level,a.south())==256 && KineticSpeed.at(level,b.south())==16,
                    "spin-up "+KineticSpeed.at(level,a.south())+" / "+KineticSpeed.at(level,b.south()));
            System.out.println("M3845-DYNAMO-CONFIG "+(start+16)+",256,16,"+charge.getMaxEnergyStored());
            MachineSettings.set(m,MachineSettings.RUN,0);
        });
        for (int t=1;t<=END;t++) {
            int tick=t;
            h.runAfterDelay(tick+16,()->{
                h.assertTrue(level.getGameTime()==start+16+tick,"missed electric tick");
                var one=FrameDrives.read(level,a,FACE);
                var two=FrameDrives.read(level,b,FACE);
                int stored=charge.getEnergyStored();
                System.out.println("M3845-DYNAMO "+tick+","+one.rpm()+","+one.watts()+","+one.accepted()+","
                        +two.rpm()+","+two.watts()+","+two.accepted()+","+stored+","
                        +Math.round(FormedStress.at(level,a.south()))+","+Math.round(FormedStress.at(level,b.south())));
                h.assertTrue(stored==m.data().getInt("charge"),"non-shared FE buffer");
                if (tick==40 || tick==60) MachineSettings.set(m,MachineSettings.RUN,tick==40?1:0);
                if (tick==END) {
                    h.assertTrue(stored==charge.getMaxEnergyStored() && one.watts()==0 && two.watts()==0,"charge governor");
                    remove(h,cell);
                    remove(h,other);
                    FormGameTest.clear(h,f);
                    System.out.println("M3845-DYNAMO-END OK");
                    h.succeed();
                }
            });
        }
    }
}
