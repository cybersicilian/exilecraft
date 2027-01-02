package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CabinetAccessGameTest {
    @GameTest(template = "empty", batch = "exile_machine_frame")
    public static void paidLeaseCannotSurviveExchange(GameTestHelper h) {
        var f = FormGameTest.build(h, ResourceLocation.parse("exile_core:lumber_factory"), FormGameTest.hammer());
        var c = f.controller();
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame")).orElseThrow();
        for (int x : new int[]{-2, -1, 1, 2}) h.setBlock(c.offset(x, 0, 1), frame);
        h.assertTrue(FormGameTest.strikeAt(h, c, f.hammer()) == FormService.Outcome.FORMED, "mill failed to form");
        var m = (FormedMasterBlockEntity) h.getBlockEntity(c);
        var actor = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "FittedControl"));
        actor.getAbilities().mayBuild = true;
        var at = h.absolutePos(c.offset(-2, 0, 1));
        h.assertTrue(FrameSocket.mount(m, at, Direction.SOUTH, FacadeItem.stack(FrameSocket.Role.PANEL, PanelGrade.BRONZE)), "panel");
        var root=m.controllerPos();
        var face=Direction.SOUTH;
        actor.setPos(at.getX()+0.5,at.getY(),at.getZ()+2);
        var session=PanelGrip.at(actor,root,at,face);
        h.assertTrue(session!=null && session.valid(actor,root),"paid panel failed to open");
        h.assertTrue(PanelGrip.at(actor,root,at,face.getOpposite())==null,"accepted rear of paid face");
        h.assertTrue(PanelGrip.at(actor,root.above(),at,face)==null,"accepted wrong owner");
        actor.setPos(at.getX(),at.getY(),at.getZ()+10);
        h.assertTrue(!session.valid(actor,root),"lease remained live from outside reach");
        actor.setPos(at.getX()+0.5,at.getY(),at.getZ()+2);
        h.assertTrue(FrameSocket.mount(m,at,face,ItemStack.EMPTY) && !session.valid(actor,root),"access survived removal");
        h.assertTrue(FrameSocket.mount(m,at,face,FacadeItem.stack(FrameSocket.Role.PANEL,PanelGrade.BRONZE)),
                "new bronze panel refused");
        h.assertTrue(!session.valid(actor,root) && PanelGrip.at(actor,root,at,face)!=null,
                "old access followed an identical replacement");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "exile_machine_frame")
    public static void pageSelectionAndMeterWindow(GameTestHelper h) {
        var desk=new RackDesk();
        h.assertTrue(desk.begin(14) && !desk.begin(14) && desk.begin(15),"unbounded per-watch actions");
        for (int i=0;i<10;i++) h.assertTrue(RackDesk.slot("73/"+i,73,10)==i,"button "+i);
        for (String entry:new String[]{"73/00","74/1","73/10","73//","73/-1","/0","73/7","73/",""})
            h.assertTrue(RackDesk.slot(entry,73,7)<0,"stale or malformed address "+entry);
        var meter=new RackGrid.Meter();
        h.assertTrue(meter.watts(0)==-1 && !meter.working(0),"fictional resting draw");
        h.assertTrue(meter.paid(7,200) && !meter.paid(7,250) && !meter.paid(13,20),"animation throttle");
        h.assertTrue(meter.watts(26)==470 && meter.working(26),"overlapping energy lost");
        h.assertTrue(meter.watts(27)==20 && meter.working(27),"one-second rolling window");
        h.assertTrue(meter.watts(33)==0 && !meter.working(33),"stale power reading");
        h.succeed();
    }

    @GameTest(template="empty",batch="exile_machine_frame")
    public static void surveyRetiresExactlyTheAffectedRacks(GameTestHelper h) {
        var map=new RackFootprint();
        var home=h.absolutePos(net.minecraft.core.BlockPos.ZERO);
        var first=RackGrid.address(home,Direction.EAST);
        var second=RackGrid.address(home.north(),Direction.WEST);
        var close=home.east(4);
        var remote=home.east(49);
        var extended=home.east(53);
        var invalidated=new java.util.HashSet<com.cybersicilian.exile.rules.multiblock.upgrade.RackTree.Point>();
        map.replace(first,java.util.Set.of(close,remote));
        map.replace(second,java.util.Set.of(remote));
        map.touched(home,invalidated::add);
        h.assertTrue(invalidated.isEmpty(),"invalidated unrelated machine");
        map.touched(remote,invalidated::add);
        h.assertTrue(invalidated.equals(java.util.Set.of(first.at(),second.at())),"missed distant course");
        map.replace(second,java.util.Set.of(extended));
        invalidated.clear();
        map.touched(remote,invalidated::add);
        h.assertTrue(invalidated.equals(java.util.Set.of(first.at())),"old survey survived");
        map.remove(second);
        invalidated.clear();
        map.boundary(new net.minecraft.world.level.ChunkPos(remote),invalidated::add);
        h.assertTrue(invalidated.equals(java.util.Set.of(first.at())),"missing chunk withdrawal");
        map.remove(first);
        invalidated.clear();
        map.touched(close,invalidated::add);
        map.touched(remote,invalidated::add);
        map.boundary(new net.minecraft.world.level.ChunkPos(extended),invalidated::add);
        h.assertTrue(invalidated.isEmpty(),"removed hardware retained");
        h.succeed();
    }
}
