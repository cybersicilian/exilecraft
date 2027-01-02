package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitRefund01GameTest {
    private FitRefund01GameTest() {}

    private static int stock(ServerPlayer actor, Item item) {
        return actor.getInventory().items.stream().filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    @GameTest(template="empty", batch="fit_refund_01")
    public static void cleanRoomFittingsDismantleOnce(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(4, 2, 5));
        for (int x=-2; x<=2; x++) for (int y=-1; y<=2; y++) for (int z=-4; z<=0; z++) {
            boolean shell=x==-2 || x==2 || y==-1 || y==2 || z==-4 || z==0;
            level.setBlockAndUpdate(root.offset(x,y,z), (shell ? Blocks.WHITE_CONCRETE : Blocks.AIR).defaultBlockState());
        }
        var layout = NativeFrames.get(StationPanel.CLEAN+ServicePosts.SUFFIX+"/0");
        h.assertTrue(layout != null && layout.service(), "clean-room drawing missing");
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame")).orElseThrow();
        for (var offset : layout.frames()) level.setBlockAndUpdate(root.offset(offset), frame.defaultBlockState());
        h.assertTrue(layout.fits(level,root), "service frame does not fit");
        var actor = MockPlayers.join(h,"FitRefund01Fitter");
        actor.getAbilities().mayBuild = true;
        actor.getAbilities().instabuild = false;
        try {
            var panelPos = root.south(2).west();
            var receiverPos = root.south(2).east();
            var panelItem = FacadeItem.stack(Role.PANEL,PanelGrade.STEEL).getItem();
            var receiverItem = FacadeItem.stack(Role.RECEIVER,PanelGrade.STEEL).getItem();
            int panels = stock(actor,panelItem), receivers = stock(actor,receiverItem);
            var panel = ServicePostsGameTest.mount(h,actor,panelPos,Direction.WEST,Role.PANEL);
            ServicePostsGameTest.mount(h,actor,receiverPos,Direction.EAST,Role.RECEIVER);
            h.assertTrue(NativeAccess.link(panel,Direction.WEST)!=null, "paid service did not link");
            var hammer = FormGameTest.hammer();
            h.assertTrue(FormService.isTool(hammer), "recovery tool unavailable");
            ServicePostsGameTest.use(actor,receiverPos,Direction.EAST,hammer);
            h.assertTrue(stock(actor,receiverItem)==receivers+1, "receiver refund was not exactly one");
            h.assertTrue(!MachineFrame.staged(level.getBlockState(receiverPos))
                    && level.getBlockEntity(receiverPos)==null, "receiver state survived recovery");
            ServicePostsGameTest.use(actor,receiverPos,Direction.EAST,hammer);
            h.assertTrue(stock(actor,receiverItem)==receivers+1, "receiver refunded twice");
            ServicePostsGameTest.use(actor,panelPos,Direction.WEST,hammer);
            h.assertTrue(stock(actor,panelItem)==panels+1, "panel refund was not exactly one");
            h.assertTrue(!MachineFrame.staged(level.getBlockState(panelPos))
                    && level.getBlockEntity(panelPos)==null, "panel state survived recovery");
            ServicePostsGameTest.use(actor,panelPos,Direction.WEST,hammer);
            h.assertTrue(stock(actor,panelItem)==panels+1, "panel refunded twice");
            for (var offset : layout.frames()) level.removeBlock(root.offset(offset),false);
            for (var offset : layout.frames()) h.assertTrue(level.isEmptyBlock(root.offset(offset)), "frame remained");
            h.assertTrue(!layout.fits(level,root) && FilterStation.valid(level,root,Direction.SOUTH),
                    "dismantle left a service frame or damaged the room");
            h.succeed();
        } finally { MockPlayers.leave(actor); }
    }
}
