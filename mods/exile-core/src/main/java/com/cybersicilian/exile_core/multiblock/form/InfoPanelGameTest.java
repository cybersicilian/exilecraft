package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.panel.DisplayLinks;
import com.cybersicilian.exile_core.multiblock.panel.InfoPanelBlock;
import com.cybersicilian.exile_core.multiblock.panel.InfoPanelEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.multiblock.panel.PanelShape;
import com.cybersicilian.exile_core.multiblock.panel.PanelWall;
import com.cybersicilian.exile_core.wiring.WireBundleBlockEntity;
import com.cybersicilian.exile_core.wiring.WireMode;
import com.cybersicilian.exile_core.wiring.Wiring;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Against a real formed cell and paid rack. A remote display never becomes an additional operator. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class InfoPanelGameTest {
    private InfoPanelGameTest() {}
    private static final Direction FRONT=Direction.SOUTH;
    private static final WireColour BLUE=WireColour.BLUE;

    private static ServerPlayer actor(GameTestHelper h) {
        var actor=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"WireFitter"));
        actor.getAbilities().mayBuild=true;
        actor.getAbilities().instabuild=false;
        actor.setYRot(180);
        return actor;
    }
    private static BlockHitResult hit(BlockPos p,Direction side) {
        return new BlockHitResult(Vec3.atCenterOf(p).relative(side,.5),side,p,false);
    }

    private static InfoPanelEntity panel(GameTestHelper h,BlockPos at) {
        return (InfoPanelEntity)h.getBlockEntity(at);
    }
    private static void display(GameTestHelper h,BlockPos at) {
        h.setBlock(at,FormRegistry.INFO.get().defaultBlockState().setValue(InfoPanelBlock.FACING,FRONT));
    }
    private static WireBundleBlockEntity cable(GameTestHelper h,BlockPos at) {
        h.setBlock(at,Wiring.SIGNAL_BUNDLE.get());
        var wire=(WireBundleBlockEntity)h.getBlockEntity(at);
        wire.add(BLUE);
        wire.relink();
        return wire;
    }

    @GameTest(template="empty", batch="exile_machine_frame", timeoutTicks=100)
    public static void onePaidFaceFeedsASplittableWall(GameTestHelper h) {
        var f=FormGameTest.build(h,ResourceLocation.parse("exile_core:machine_shop"),FormGameTest.hammer());
        var frame=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("exile_core:steel_machine_frame"));
        var c=f.controller();
        for (int x:new int[]{-2,-1,1,2}) h.setBlock(c.offset(x,0,1),frame);
        h.assertTrue(FormGameTest.strikeAt(h,c,f.hammer())==FormService.Outcome.FORMED,"shop did not form");
        var m=(FormedMasterBlockEntity)h.getBlockEntity(c);
        var terminal=c.offset(-2,0,1);
        var source=h.absolutePos(terminal);
        var actor=actor(h);
        var level=h.getLevel();
        var fitting=FacadeItem.stack(FrameSocket.Role.PANEL,PanelGrade.BRASS);
        actor.setPos(Vec3.atCenterOf(source.south(2)));
        actor.setItemInHand(InteractionHand.MAIN_HAND,fitting);
        level.getBlockState(source).useItemOn(fitting,level,actor,InteractionHand.MAIN_HAND,hit(source,FRONT));
        h.assertTrue(fitting.isEmpty() && PanelWall.tiles(m).size()==1,"unpaid or lost fitting");
        MachinePlates.refresh(m);

        var inlet=terminal.south();
        var first=inlet.south(2);
        var bridge=first.east();
        var last=bridge.east();
        display(h,first);display(h,bridge);display(h,last);display(h,last.above());
        var near=cable(h,inlet);
        var far=cable(h,inlet.south());
        near.setMode(BLUE,Direction.NORTH,WireMode.EXTRACT);
        far.setMode(BLUE,FRONT,WireMode.INSERT);
        h.runAfterDelay(7,() -> {
            var v=panel(h,last).view();
            h.assertTrue(v.count()==4 && v.joins()==(PanelShape.LEFT|PanelShape.TOP),"false inner corner");
            h.assertTrue(v.link().status()==DisplayLinks.Status.LIVE && v.link().tuned()==DisplayLinks.Channel.BLUE,
                    "public plate not carried to the other end");
            h.assertTrue(!near.lit(BLUE) && !far.lit(BLUE),"data turned on the signal circuit");
            h.assertTrue(PanelWall.tiles(m).size()==1,"remote receiver became a machine control");
            h.setBlock(bridge,Blocks.AIR);
        });
        h.runAfterDelay(14,() -> {
            var detached=panel(h,last).view();
            h.assertTrue(detached.count()==2 && detached.link().status()==DisplayLinks.Status.NO_WIRE
                    && detached.link().reading()==null && detached.analog()==0,"split retained its machine");
            h.assertTrue(panel(h,first).view().link().reading()!=null,"split took the wire with it");
            display(h,bridge);
            near.setMode(BLUE,Direction.NORTH,WireMode.INSERT);
        });
        h.runAfterDelay(21,() -> {
            h.assertTrue(panel(h,last).view().link().status()==DisplayLinks.Status.NO_SOURCE,"read a supply-only arm");
            near.setMode(BLUE,Direction.NORTH,WireMode.EXTRACT);
            far.setMode(BLUE,FRONT,WireMode.EXTRACT);
        });
        h.runAfterDelay(28,() -> {
            h.assertTrue(panel(h,last).view().link().status()==DisplayLinks.Status.NO_WIRE,"received on an extract-only arm");
            far.setMode(BLUE,FRONT,WireMode.INSERT);
        });
        h.runAfterDelay(35,() -> {
            h.assertTrue(panel(h,last).view().link().reading()!=null,"reconnect failed");
            var part=panel(h,last);
            var before=m.data().copy();
            var pos=h.absolutePos(last);
            actor.setPos(Vec3.atCenterOf(pos.south(2)));
            actor.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            var saved=part.view().tuning();
            actor.getAbilities().mayBuild=false;
            actor.setShiftKeyDown(true);
            level.getBlockState(pos).useWithoutItem(level,actor,hit(pos,FRONT));
            h.assertTrue(saved.equals(part.view().tuning()),"visitor turned a detent");
            actor.getAbilities().mayBuild=true;
            level.getBlockState(pos).useWithoutItem(level,actor,hit(pos,FRONT));
            actor.setShiftKeyDown(false);
            h.assertTrue(part.view().tuning().channel()==DisplayLinks.Channel.BLUE,"colour not retained");
            h.assertTrue(before.equals(m.data()),"viewing a signal changed its source");
            var tag=part.saveWithId(level.registryAccess());
            h.assertTrue(!tag.contains("reading") && !tag.contains("seat"),"persisted a live source");
            part.loadWithComponents(tag,level.registryAccess());
            h.assertTrue(part.view().link().reading()==null && part.view().analog()==0,"saved stale signal");
        });
        h.runAfterDelay(42,() -> {
            var v=panel(h,last).view();
            h.assertTrue(v.tuning().channel()==DisplayLinks.Channel.BLUE && v.link().reading()!=null,"detent or feed lost");
            h.setBlock(inlet,Blocks.AIR);
        });
        h.runAfterDelay(49,() -> {
            h.assertTrue(panel(h,last).view().link().reading()==null,"cut cable left a live gauge");
            FormGameTest.clear(h,f);
            h.succeed();
        });
    }

    @GameTest(template="empty", batch="exile_recovery")
    public static void onePanelPlacedOnePanelBack(GameTestHelper h) {
        var actor=actor(h);
        var pos=new BlockPos(2,2,2);
        h.setBlock(pos.below(),Blocks.STONE);
        var at=h.absolutePos(pos);
        var level=h.getLevel();
        actor.setPos(Vec3.atCenterOf(at.south(2)));
        for (var grade:PanelGrade.values()) {
            var paid=FacadeItem.stack(FrameSocket.Role.PANEL,grade).getItem();
            var remote=FormRegistry.info(grade).get();
            h.assertTrue(paid instanceof net.minecraft.world.item.BlockItem placed && placed.getBlock()==remote
                    && paid==remote.asItem() && FormRegistry.INFO_BE.get().isValid(remote.defaultBlockState()),
                    "lost panel grade "+grade.id());
        }
        var stack=FacadeItem.stack(FrameSocket.Role.PANEL,PanelGrade.BRASS);
        var item=stack.getItem();
        actor.setItemInHand(InteractionHand.MAIN_HAND,stack);
        stack.useOn(new UseOnContext(actor,InteractionHand.MAIN_HAND,hit(at.below(),Direction.UP)));
        var state=level.getBlockState(at);
        h.assertTrue(stack.isEmpty() && state.is(FormRegistry.INFO.get()) && state.getValue(InfoPanelBlock.FACING)==FRONT,
                "one paid item must become one facing receiver");
        var drops=net.minecraft.world.level.block.Block.getDrops(state,level,at,level.getBlockEntity(at),actor,ItemStack.EMPTY);
        h.assertTrue(drops.size()==1 && drops.getFirst().is(item) && drops.getFirst().getCount()==1,"wrong recovery");
        h.succeed();
    }
}
