package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.nbt.CompoundTag;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Physical, read-only survey checks for the external grow-room station. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CropBedGameTest {
    private CropBedGameTest() {}

    private static void room(GameTestHelper h, BlockPos root) {
        var level = h.getLevel();
        // A sealed 5 x 5 x 3 interior north of the wall probe.
        for (int x = -3; x <= 3; x++) for (int z = -6; z <= 0; z++)
            for (int y = -1; y <= 3; y++) {
                boolean shell = x == -3 || x == 3 || z == -6 || z == 0 || y == -1 || y == 3;
                level.setBlockAndUpdate(root.offset(x, y, z),
                        shell ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
            }
        level.setBlockAndUpdate(root, Blocks.SEA_LANTERN.defaultBlockState());
    }

    @GameTest(template = "empty", batch = "crop_bed")
    public static void enclosedBedsAndBrokenBoundary(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(5, 4, 8));
        room(h, root);
        var nearLeft = root.offset(-1, -1, -1);
        var nearRight = root.offset(1, -1, -1);
        var farLeft = root.offset(-1, -1, -5);
        var farRight = root.offset(1, -1, -5);
        var beds = new BlockPos[] {nearLeft, nearRight, farLeft, farRight};
        for (var bed : beds) level.setBlockAndUpdate(bed, Blocks.FARMLAND.defaultBlockState()
                .setValue(FarmBlock.MOISTURE, 0));
        h.assertTrue(IrrigationStation.valid(level, root, Direction.SOUTH), "sealed room rejected");
        h.assertTrue(IrrigationStation.report(level,root,Direction.SOUTH,-1)==null
                && IrrigationStation.report(level,root,Direction.SOUTH,4)==null,"out-of-range zone");
        for (int zone = 0; zone < 4; zone++) {
            var report = IrrigationStation.report(level, root, Direction.SOUTH, zone);
            h.assertTrue(report != null && report.signal() == 15, "dry bed demand " + zone);
            h.assertTrue(beds[zone].equals(IrrigationStation.irrigationTarget(level, root, Direction.SOUTH, zone)),
                    "wrong bed " + zone);
        }
        h.assertTrue(IrrigationStation.irrigationTarget(level, root, Direction.SOUTH, -1) == null
                && IrrigationStation.irrigationTarget(level, root, Direction.SOUTH, 4) == null,
                "invalid zone selected a bed");
        level.setBlockAndUpdate(nearLeft, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7));
        h.assertTrue(IrrigationStation.irrigationTarget(level, root, Direction.SOUTH, 0) == null
                && IrrigationStation.irrigationTarget(level, root, Direction.SOUTH, 1).equals(nearRight),
                "wet bed or neighboring bed selected incorrectly");
        level.removeBlock(root.offset(0, 1, -6), false);
        h.assertTrue(!IrrigationStation.valid(level, root, Direction.SOUTH)
                && IrrigationStation.irrigationTarget(level, root, Direction.SOUTH, 1) == null,
                "broken boundary retained a live target");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "crop_bed")
    public static void paidStationRequiresRealGeometry(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(5, 4, 8));
        room(h, root);
        var layout = NativeFrames.get("exile_core:grow_room/service/link/0");
        h.assertTrue(layout != null && layout.service(), "grow-room service drawing not registered");
        h.assertTrue(ServicePosts.outward(layout) == Direction.SOUTH && StationPanel.valid(level, root, layout),
                "drawing does not face the surveyed room");
        var steel = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame"))
                .orElseThrow().defaultBlockState();
        for (var offset : layout.frames()) level.setBlockAndUpdate(root.offset(offset), steel);
        h.assertTrue(layout.fits(level, root) && ServicePosts.link(level, root, layout) != null,
                "paid frame geometry or service link failed");
        h.assertTrue(StationSupply.find(level, root, layout, FrameSocket.Role.RECEIVER) == null
                && StationSupply.find(level, root, layout, FrameSocket.Role.FLUID) == null,
                "unfitted frame supplied resources");
        var isolator = ServicePosts.isolator(root, layout);
        level.setBlockAndUpdate(isolator, Blocks.LEVER.defaultBlockState()
                .setValue(LeverBlock.FACE,net.minecraft.world.level.block.state.properties.AttachFace.FLOOR)
                .setValue(LeverBlock.POWERED, true));
        h.assertTrue(ServicePosts.link(level, root, layout) == null, "powered isolator remained linked");
        level.removeBlock(isolator, false);
        h.assertTrue(ServicePosts.link(level, root, layout) != null, "link did not resume");
        var frame = root.offset(layout.frames().iterator().next());
        level.removeBlock(frame, false);
        h.assertTrue(!layout.fits(level, root), "incomplete paid frame accepted");
        level.setBlockAndUpdate(root, Blocks.STONE.defaultBlockState());
        h.assertTrue(!StationPanel.valid(level, root, layout) && ServicePosts.link(level, root, layout) == null,
                "missing probe accepted");
        h.succeed();
    }

    @GameTest(template="empty",batch="crop_bed")
    public static void onePaidWatering(GameTestHelper h) {
        var level=h.getLevel();
        var root=h.absolutePos(new BlockPos(6,3,7));
        room(h,root);
        var layout=NativeFrames.get(StationPanel.GROW+ServicePosts.SUFFIX+"/0");
        var grade=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame"))
                .orElseThrow().defaultBlockState();
        for (var offset:layout.frames()) level.setBlockAndUpdate(root.offset(offset),grade);
        var bed=root.offset(-1,-1,-1);
        var other=root.offset(1,-1,-1);
        var panelPos=root.offset(-2,0,2);
        var waterPos=root.offset(-2,0,3);
        var powerPos=root.offset(2,0,2);
        var player=MockPlayers.join(h,"CropTender");
        try {
            var panel=ServicePostsGameTest.mount(h,player,panelPos,Direction.WEST,Role.PANEL);
            var pipe=ServicePostsGameTest.mount(h,player,waterPos,Direction.WEST,Role.FLUID);
            ServicePostsGameTest.mount(h,player,powerPos,Direction.EAST,Role.RECEIVER);
            var electric=level.getCapability(Capabilities.EnergyStorage.BLOCK,powerPos,Direction.EAST);
            var water=level.getCapability(Capabilities.FluidHandler.BLOCK,waterPos,Direction.WEST);
            var probe=IFluidHandler.FluidAction.SIMULATE;
            var supply=IFluidHandler.FluidAction.EXECUTE;
            h.assertTrue(water!=null && electric!=null && water.fill(new FluidStack(Fluids.LAVA,500),supply)==0,
                    "foreign fluid admitted");
            h.assertTrue(water.fill(new FluidStack(Fluids.WATER,500),probe)==500 && pipe.supply.water()==0,
                    "probe debited tank");
            h.assertTrue(water.fill(new FluidStack(Fluids.WATER,500),supply)==500 && electric.receiveEnergy(64,false)==64,
                    "could not supply stand");
            player.setPos(panelPos.west(2).getBottomCenter());
            var dry=Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE,0);
            level.setBlockAndUpdate(bed,dry);
            level.setBlockAndUpdate(other,dry);
            h.assertTrue(NativeAccess.panel(player,panel,Direction.WEST) && electric.getEnergyStored()==56,
                    "charge once for actual survey");
            int ticket=StationPanel.currentTicket(player);
            h.assertTrue(ticket!=0,"no interaction bound");
            h.runAfterDelay(6,()->{
                try {
                    // Random ticks may revert dry bare soil. Ensure the same dry input for the paid action.
                    level.setBlockAndUpdate(bed,dry);
                    level.setBlockAndUpdate(other,dry);
                    h.assertTrue(StationPanel.apply(player,ticket,"water") && !StationPanel.apply(player,ticket,"water"),
                            "ticket replay or watering failure");
                    h.assertTrue(level.getBlockState(bed).getValue(FarmBlock.MOISTURE)==7
                            && level.getBlockState(other).getValue(FarmBlock.MOISTURE)==0
                            && electric.getEnergyStored()==40 && pipe.supply.water()==250,"wrong bed or budget");
                    var tag=new CompoundTag();
                    pipe.supply.save(tag);
                    var restored=new StationSupply(pipe);
                    restored.load(tag);
                    h.assertTrue(restored.water()==250 && restored.sample==-1,"unavailable reading or restored tank");
                    int stale=StationPanel.currentTicket(player);
                    level.removeBlock(root.offset(0,2,3),false);
                    h.assertTrue(!StationPanel.apply(player,stale,"zone") && electric.receiveEnergy(8,false)==0
                            && water.fill(new FluidStack(Fluids.WATER,250),supply)==0,"cached disconnected link");
                    var fee=FacadeItem.stack(Role.FLUID,PanelGrade.STEEL).getItem();
                    int count=player.getInventory().countItem(fee);
                    ServicePostsGameTest.use(player,waterPos,Direction.WEST,FormGameTest.hammer());
                    h.assertTrue(player.getInventory().countItem(fee)==count+1
                            && !MachineFrame.staged(level.getBlockState(waterPos)),"disconnected recovery");
                    h.succeed();
                } finally { MockPlayers.leave(player); }
            });
        } catch (RuntimeException | Error ex) {
            MockPlayers.leave(player);
            throw ex;
        }
    }

    @GameTest(template="empty",batch="crop_bed")
    public static void waterZonesSpendOnce(GameTestHelper h) {
        var level=h.getLevel();
        var root=h.absolutePos(new BlockPos(6,3,7));
        room(h,root);
        var layout=NativeFrames.get(StationPanel.GROW+ServicePosts.SUFFIX+"/0");
        var grade=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame"))
                .orElseThrow().defaultBlockState();
        for (var offset:layout.frames()) level.setBlockAndUpdate(root.offset(offset),grade);
        var bed=root.offset(-1,-1,-1);
        var other=root.offset(1,-1,-1);
        var panelPos=root.offset(-2,0,2);
        var waterPos=root.offset(-2,0,3);
        var powerPos=root.offset(2,0,2);
        var player=MockPlayers.join(h,"ZoneTender");
        try {
            var panel=ServicePostsGameTest.mount(h,player,panelPos,Direction.WEST,Role.PANEL);
            var pipe=ServicePostsGameTest.mount(h,player,waterPos,Direction.WEST,Role.FLUID);
            ServicePostsGameTest.mount(h,player,powerPos,Direction.EAST,Role.RECEIVER);
            var electric=level.getCapability(Capabilities.EnergyStorage.BLOCK,powerPos,Direction.EAST);
            var water=level.getCapability(Capabilities.FluidHandler.BLOCK,waterPos,Direction.WEST);
            var vesselPos=root.offset(2,0,3);
            var outlet=Direction.EAST;
            var vessel=FrameTool.stack("pressure_vessel",PanelGrade.STEEL);
            h.assertTrue(!vessel.isEmpty(),"missing fixture");
            ServicePostsGameTest.use(player,vesselPos,outlet,vessel);
            h.assertTrue(vessel.isEmpty(),"vessel was not purchased");
            h.assertTrue(water.fill(new FluidStack(Fluids.WATER,500),IFluidHandler.FluidAction.EXECUTE)==500
                    && electric.receiveEnergy(64,false)==64,"service stock");
            player.setPos(panelPos.west(2).getBottomCenter());
            var link=NativeAccess.link(panel,Direction.WEST);
            h.assertTrue(link!=null && StationTools.pick(link,DockInterlock.FUEL)!=null,"no live vessel");
            h.assertTrue(NativeAccess.panel(player,panel,Direction.WEST),"station failed to open");
            int ticket=StationPanel.currentTicket(player);
            h.runAfterDelay(6,()->{
                try {
                    var dry=Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE,0);
                    var third=root.offset(-1,-1,-5);
                    for (var target:java.util.List.of(bed,other,third)) level.setBlockAndUpdate(target,dry);
                    h.assertTrue(StationPanel.apply(player,ticket,"zones") && !StationPanel.apply(player,ticket,"zones"),
                            "water zones receipt failed or replayed");
                    h.assertTrue(level.getBlockState(bed).getValue(FarmBlock.MOISTURE)==7
                            && level.getBlockState(other).getValue(FarmBlock.MOISTURE)==7
                            && level.getBlockState(third).getValue(FarmBlock.MOISTURE)==0
                            && pipe.supply.water()==0 && electric.getEnergyStored()==24,"partial supply was not respected");
                    var meter=RackGrid.meter(level,RackGrid.address(vesselPos,outlet));
                    h.assertTrue(meter!=null && meter.watts(level.getGameTime())==
                            32.0*com.cybersicilian.exile.rules.units.EnergyUnits.JOULES_PER_FE,"wrong coupling draw");
                    level.removeBlock(vesselPos,false);
                    h.assertTrue(!link.open() && StationTools.pick(link,DockInterlock.FUEL)==null,
                            "broken frame retained accessory");
                    h.succeed();
                } finally { MockPlayers.leave(player); }
            });
        } catch (RuntimeException | Error e) { MockPlayers.leave(player); throw e; }
    }

    @GameTest(template="empty",batch="crop_bed")
    public static void serviceDiscountFollowsTheMeter(GameTestHelper h) {
        for (var grade:PanelGrade.values()) {
            var drive=(FrameTool)FrameTool.stack("efficiency_regulator",grade).getItem();
            var fan=(FrameTool)FrameTool.stack("air_handler",grade).getItem();
            var vessel=(FrameTool)FrameTool.stack("pressure_vessel",grade).getItem();
            for (var monitor:java.util.List.of(StationPanel.ORBIT,StationPanel.REACTOR,StationPanel.RBMK))
                h.assertTrue(StationTools.accepts(monitor,drive) && !StationTools.accepts(monitor,vessel)
                        && !StationTools.accepts(monitor,fan),"monitor took working hardware");
            h.assertTrue(StationTools.accepts(StationPanel.CLEAN,fan) && StationTools.accepts(StationPanel.GROW,vessel)
                    && StationTools.accepts(StationPanel.GREENHOUSE,vessel),"wrong service fitting");
            var bed=(FrameTool)FrameTool.stack("yard_greenhouse",grade).getItem();
            var bank=(FrameTool)FrameTool.stack("yard_rbmk",grade).getItem();
            for (var station:java.util.List.of(StationPanel.CLEAN,StationPanel.GROW,StationPanel.GREENHOUSE,
                    StationPanel.ORBIT,StationPanel.REACTOR,StationPanel.RBMK)) {
                h.assertTrue(StationTools.accepts(station,bed)==station.equals(StationPanel.GREENHOUSE)
                        && StationTools.accepts(station,bank)==station.equals(StationPanel.RBMK),
                        "A condenser or thermal bed crossed station boundaries");
            }
            for (int charge=1;charge<=24;charge++) {
                int age=grade.ordinal();
                int bedCut=StationHeat.relief(charge,age,2,false,false,0);
                int bankCut=StationHeat.relief(charge,age,2,true,true,3);
                h.assertTrue(StationHeat.relief(charge,age,2,true,true,2)==0
                        && bedCut<charge && bankCut<charge && (charge==1 || bedCut>0 && bankCut>=bedCut),
                        "Free reading or idle pump discount");
            }
            long nominal=0,charged=0;
            for (int i=0;i<1000;i++) {
                int need=i%2==0?8:24;
                int used=StationTools.bill(need,nominal,drive.rating.efficiency());
                h.assertTrue(used>0 && used<=need,"free sample or extra cost");
                nominal+=need;
                charged+=used;
            }
            h.assertTrue(charged==nominal-Math.round(nominal*drive.rating.efficiency()),"per-pulse rounding leak");
        }
        h.succeed();
    }
}
