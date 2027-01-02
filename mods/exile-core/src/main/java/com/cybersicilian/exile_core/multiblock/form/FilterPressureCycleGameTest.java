package com.cybersicilian.exile_core.multiblock.form;

import appeng.blockentity.misc.InscriberBlockEntity;
import appeng.blockentity.misc.InscriberRecipes;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile.rules.wiring.SignalValue;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.world.CleanRooms;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** A real AE2 processor host inside the room, alongside its paid external service. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FilterPressureCycleGameTest {
    private FilterPressureCycleGameTest() {}

    private static void load(InscriberBlockEntity host) {
        var inventory=host.getInternalInventory();
        inventory.setItemDirect(0,AEItems.LOGIC_PROCESSOR_PRINT.stack());
        inventory.setItemDirect(1,AEItems.SILICON_PRINT.stack());
        inventory.setItemDirect(2,new ItemStack(Items.REDSTONE));
    }

    private static ServiceReadings readings(GameTestHelper h, BlockPos root, NativeFrames.Layout layout) {
        var contact=ServicePosts.link(h.getLevel(),root,layout);
        if (contact==null) throw new IllegalStateException("service contact unavailable");
        return new ServiceReadings(h.getLevel(),contact,layout);
    }

    @GameTest(template="empty", batch="filter_pressure_cycle", timeoutTicks=250)
    public static void installedProcessorFilterPressureAndPower(GameTestHelper h) {
        var level=h.getLevel();
        var root=h.absolutePos(new BlockPos(4,2,5));
        for (int x=-2;x<=2;x++) for (int y=-1;y<=2;y++) for (int z=-4;z<=0;z++) {
            boolean shell=x==-2 || x==2 || y==-1 || y==2 || z==-4 || z==0;
            level.setBlockAndUpdate(root.offset(x,y,z),(shell?Blocks.WHITE_CONCRETE:Blocks.AIR).defaultBlockState());
        }
        var hostPos=root.north(2);
        level.setBlockAndUpdate(hostPos,AEBlocks.INSCRIBER.block().defaultBlockState());
        h.assertTrue(level.getBlockEntity(hostPos) instanceof InscriberBlockEntity,"installed inscriber missing");
        var host=(InscriberBlockEntity)level.getBlockEntity(hostPos);
        var top=AEItems.LOGIC_PROCESSOR_PRINT.stack();
        var bottom=AEItems.SILICON_PRINT.stack();
        h.assertTrue(InscriberRecipes.findRecipe(level,new ItemStack(Items.REDSTONE),top,bottom,true)!=null,
                "processor recipe missing");
        load(host);
        h.assertTrue(!CleanRooms.judge(level,hostPos).clean() && host.getTask()==null,"unfiltered host accepted processor");
        var room=FilterStation.sample(level,root,Direction.SOUTH);
        h.assertTrue(room!=null && room.filters()==0 && !room.ready(),"unfiltered survey");
        var layout=NativeFrames.get(StationPanel.CLEAN+ServicePosts.SUFFIX+"/0");
        h.assertTrue(layout!=null,"clean drawing missing");
        var frame=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame"))
                .orElseThrow().defaultBlockState();
        for (var offset:layout.frames()) level.setBlockAndUpdate(root.offset(offset),frame);
        var player=MockPlayers.join(h,"FilterCycleTender");
        try {
            var panelPos=root.south(2).west();
            var powerPos=root.south(2).east();
            var panel=ServicePostsGameTest.mount(h,player,panelPos,Direction.WEST,Role.PANEL);
            var receiver=ServicePostsGameTest.mount(h,player,powerPos,Direction.EAST,Role.RECEIVER);
            var energy=level.getCapability(Capabilities.EnergyStorage.BLOCK,powerPos,Direction.EAST);
            h.assertTrue(energy!=null && energy.getEnergyStored()==0,"receiver unavailable");
            player.setPos(panelPos.west(2).getBottomCenter());
            h.assertTrue(NativeAccess.panel(player,panel,Direction.WEST),"unpowered inspection not handled");
            h.assertTrue(!readings(h,root,layout).read("@service").ok(),"failed inspection reported a value");
            h.assertTrue(energy.receiveEnergy(100,false)==100,"receiver did not accept power");
            h.assertTrue(NativeAccess.panel(player,panel,Direction.WEST),"unfiltered inspection failed");
            var measured=readings(h,root,layout);
            h.assertTrue(measured.read("@service").equals(SignalValue.scalar(0))
                    && measured.read("@charge").equals(SignalValue.of(92L*EnergyUnits.JOULES_PER_FE,"J")),
                    "unfiltered reading or receiver charge wrong");
            int denied=StationPanel.currentTicket(player);
            h.runAfterDelay(6,()->{
                try {
                    h.assertTrue(StationPanel.apply(player,denied,"flush") && energy.getEnergyStored()==92
                            && !readings(h,root,layout).read("@service").ok(),"unfiltered purge spent or reported success");
                    var fan=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("create:encased_fan")).orElseThrow();
                    level.setBlockAndUpdate(root.north(4),fan.defaultBlockState());
                    var filtered=FilterStation.sample(level,root,Direction.SOUTH);
                    h.assertTrue(filtered!=null && filtered.filters()>0 && filtered.ready()
                            && CleanRooms.judge(level,hostPos).clean(),"installed room lacks a real filter");
                    int purge=StationPanel.currentTicket(player);
                    h.assertTrue(StationPanel.apply(player,purge,"flush") && energy.getEnergyStored()==12
                            && panel.supply.pressure>0 && readings(h,root,layout).read("@service").active(),
                            "filtered purge or paid reading failed");
                    int pressure=panel.supply.pressure;
                    receiver.supply.debit(receiver.supply.getEnergyStored(),0);
                    int powerless=StationPanel.currentTicket(player);
                    h.runAfterDelay(6,()->{
                        try {
                            h.assertTrue(StationPanel.apply(player,powerless,"flush") && energy.getEnergyStored()==0
                                    && panel.supply.pressure==pressure && !readings(h,root,layout).read("@service").ok(),
                                    "power failure altered pressure or left a successful reading");
                            h.assertTrue(energy.receiveEnergy(80,false)==80,"restore purge power");
                            int invalid=StationPanel.currentTicket(player);
                            level.setBlockAndUpdate(root.north(4),Blocks.WHITE_CONCRETE.defaultBlockState());
                            h.assertTrue(StationPanel.apply(player,invalid,"flush") && energy.getEnergyStored()==80
                                    && panel.supply.pressure==0 && !readings(h,root,layout).read("@service").ok(),
                                    "lost filter retained pressure, spent power or reported success");
                            level.setBlockAndUpdate(root.north(4),fan.defaultBlockState());
                            var isolator=ServicePosts.isolator(root,layout);
                            level.setBlockAndUpdate(isolator,Blocks.LEVER.defaultBlockState()
                                    .setValue(LeverBlock.FACE,AttachFace.FLOOR).setValue(LeverBlock.POWERED,true));
                            h.assertTrue(ServicePosts.link(level,root,layout)==null && !panel.supply.currentSample()
                                    && energy.receiveEnergy(1,false)==0,"disabled service remained live");
                            level.removeBlock(isolator,false);
                            h.runAfterDelay(100,()->{
                                try {
                                    load(host);
                                    h.assertTrue(host.getTask()!=null,"installed host still denied after clean verdict cache expiry");
                                    h.succeed();
                                } finally { MockPlayers.leave(player); }
                            });
                        } catch (RuntimeException | Error ex) { MockPlayers.leave(player); throw ex; }
                    });
                } catch (RuntimeException | Error ex) { MockPlayers.leave(player); throw ex; }
            });
        } catch (RuntimeException | Error ex) { MockPlayers.leave(player); throw ex; }
    }
}
