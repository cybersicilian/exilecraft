package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class DriveAttachmentGameTest {
    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("exile_core", path);
    }

    @GameTest(template="empty", batch="exile_riddle", timeoutTicks=100)
    public static void oneRevolution(GameTestHelper h) {
        if (!ModList.get().isLoaded("create")) { h.succeed(); return; }
        var f = FormGameTest.build(h, id("gravel_riddle"), FormGameTest.hammer());
        var c = f.controller();
        var level = h.getLevel();
        var frame = BuiltInRegistries.BLOCK.getOptional(id("primitive_machine_frame")).orElseThrow();
        for (int x : new int[]{-1, 1}) h.setBlock(c.offset(x,0,0), frame);
        h.setBlock(c.below(), Blocks.BIRCH_LOG);
        h.assertTrue(FormGameTest.strikeAt(h,c,f.hammer()) == FormService.Outcome.FORMED, "assembly");
        var m = (FormedMasterBlockEntity) h.getBlockEntity(c);
        var east = h.absolutePos(c.east());
        var west = h.absolutePos(c.west());
        var face = Direction.SOUTH;
        BlockPos motor = east.relative(face);
        h.assertTrue(FrameSocket.mount(m, west, Direction.WEST, FacadeItem.stack(Role.INPUT, PanelGrade.COBALT)), "inlet");
        h.assertTrue(FrameSocket.mount(m, east, Direction.EAST, FacadeItem.stack(Role.OUTPUT, PanelGrade.BRASS)), "outlet");
        h.assertTrue(FrameSocket.mount(m, east, face, FacadeItem.stack(Role.CRANK, PanelGrade.PRIMITIVE)), "hand crank");
        var who = MockPlayers.join(h, "DriveOperator");
        try {
            who.setPos(east.south(3).getCenter());
            var hand = InteractionHand.MAIN_HAND;
            var hit = new BlockHitResult(east.getCenter().relative(face,.5),face,east,false);
            var part = new ItemStack(BuiltInRegistries.ITEM.getOptional(id("drive_pulley")).orElseThrow());
            who.setItemInHand(hand, part);
            part.useOn(new UseOnContext(who,hand,hit));
            h.assertTrue(part.getCount()==1 && level.isEmptyBlock(motor), "free shaft on crank");
            h.assertTrue(FrameSocket.mount(m, east, face, FacadeItem.stack(Role.SHAFT, PanelGrade.BRASS)), "mechanical input");
            part.useOn(new UseOnContext(who,hand,hit));
            h.assertTrue(part.isEmpty() && level.getBlockEntity(motor) instanceof DriveAttachments.Node, "mount did not charge one pulley");
            if (!DriveAttachments.opticalReady()) {
                var lens = new ItemStack(BuiltInRegistries.ITEM.getOptional(id("beam_face")).orElseThrow());
                who.setItemInHand(hand, lens);
                var beamHit = new BlockHitResult(motor.getCenter().relative(face,.5),face,motor,false);
                lens.useOn(new UseOnContext(who,hand,beamHit));
                h.assertTrue(lens.getCount()==1 && level.isEmptyBlock(motor.south()), "missing provider consumed the lens");
            }
        } finally {
            MockPlayers.leave(who);
        }
        var cap = Capabilities.EnergyStorage.BLOCK;
        var power = level.getCapability(cap, motor, face);
        h.assertTrue(power != null && !power.canExtract() && level.getCapability(cap, motor, null)==null
                && level.getCapability(cap, motor, Direction.NORTH)==null, "unsided or reverse feed");
        h.assertTrue(power.receiveEnergy(4,false)==0, "empty power draw");
        var in = level.getCapability(Capabilities.ItemHandler.BLOCK,west,Direction.WEST);
        var out = level.getCapability(Capabilities.ItemHandler.BLOCK,east,Direction.EAST);
        h.assertTrue(in != null && out != null && in.insertItem(0,new ItemStack(Items.GRAVEL,3),false).isEmpty(), "feed");
        h.assertTrue(power.receiveEnergy(100,true)==1 && !m.data().contains(HandProcess.ROTATION), "probe moved stock");
        for (int i=1;i<=15;i++) {
            int count = i;
            h.runAfterDelay(i,()->{
                int old = (count-1)*80;
                if (count==7) {
                    MachineSettings.set(m,MachineSettings.RUN,1);
                    h.assertTrue(power.receiveEnergy(1,false)==0 && m.data().getInt(HandProcess.ROTATION)==old, "hold");
                    MachineSettings.set(m,MachineSettings.RUN,0);
                }
                h.assertTrue(power.receiveEnergy(2,true)==1 && power.receiveEnergy(2,false)==1
                        && power.receiveEnergy(1,false)==0 && m.data().getInt(HandProcess.ROTATION)==old+80,
                        "pulse "+count);
                h.assertTrue(out.getStackInSlot(0).isEmpty() && in.getStackInSlot(0).getCount()==3, "callback made a product");
            });
        }
        h.runAfterDelay(17,()->{
            var trace = m.data().getCompound(ProcessWork.JOB);
            h.assertTrue("motor".equals(trace.getString("drive")) && trace.getLong("motor_fe")==15
                    && trace.getInt("shaft_rpm_ticks")==1200 && !m.data().contains(HandProcess.ROTATION), "settlement");
            h.assertTrue(in.getStackInSlot(0).isEmpty() && out.getStackInSlot(0).is(Items.FLINT)
                    && out.getStackInSlot(0).getCount()==1, "payment");
            level.removeBlock(motor,false);
            h.assertTrue(!power.canReceive() && power.receiveEnergy(1,false)==0, "stale wire");
            h.succeed();
        });
    }

    private DriveAttachmentGameTest() {}
}
