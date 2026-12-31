package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.CrewAccess;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedPartBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FrameSocket;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PanelRefreshGameTest {
    private PanelRefreshGameTest() {}

    @GameTest(template = "empty")
    public static void progressAndCrewRefreshSeparately(GameTestHelper h) {
        var access = h.getLevel().registryAccess();
        var input = new ItemStack(Items.IRON_INGOT, 3);
        var first = MachinePanelCodec.encode(access, panel(input, 0));
        var next = MachinePanelCodec.encode(access, panel(input.copy(), .5f));
        var changed = next.since(first);
        h.assertTrue(Integer.bitCount(changed.mask()) == 1, "progress resent unrelated fields");
        var hand = new CrewAccess.Hand(UUID.randomUUID(), Component.literal("Smith"), 1, true);
        var staffed = next.withCrew(MachinePanelCodec.crew(access, List.of(hand)));
        input.shrink(1);
        var opened = MachinePanelCodec.decode(access, staffed, true);
        h.assertTrue(opened.opens() && opened.crew().equals(List.of(hand)), "private crew lost");
        var cleared = MachinePanelCodec.decode(access, next.since(staffed).applyTo(staffed), false);
        h.assertTrue(!cleared.opens() && cleared.crew().isEmpty(), "stale private crew");
        var shown = MachinePanelCodec.decode(access, changed.applyTo(first), false);
        h.assertTrue(shown.flow().progress() == .5f && shown.flow().in().getFirst().stack().getCount() == 3,
                "progress or snapshot changed");
        var orders = shown.recipe().orders();
        h.assertTrue(orders != null && orders.revision() == 17 && orders.active() == 2 && orders.rows().size() == 1
                && orders.rows().getFirst().gate() == QueueView.Gate.NO_SIGNAL
                && orders.rows().getFirst().filter().getCount() == 1
                && orders.rows().getFirst().mode() == QueueView.Mode.MAINTAIN, "lost order during refresh");
        var buffer = shown.flow().in().getFirst();
        h.assertTrue(buffer.allows(MachinePanel.Buffer.PUT) && !buffer.allows(MachinePanel.Buffer.TAKE)
                && shown.recipe().selectable(), "lost slot permissions or recipe action");
        h.assertTrue(shown.ports().equals(List.of(new MachinePanel.Port(MachinePanel.Link.ITEM_IN, BlockPos.ZERO.east()))),
                "connection moved during refresh");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "exile_recovery")
    public static void reloadingAFrameEndsTheOldGrip(GameTestHelper h) {
        var shop = FormGameTest.build(h, ResourceLocation.parse("exile_core:machine_shop"), FormGameTest.hammer());
        var c = shop.controller();
        var frame = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("exile_core:steel_machine_frame"));
        for (int x : new int[]{-2, -1, 1, 2}) h.setBlock(c.offset(x, 0, 1), frame);
        h.assertTrue(FormGameTest.strikeAt(h, c, shop.hammer()) == FormService.Outcome.FORMED, "shop did not form");

        var level = h.getLevel();
        var offset = new BlockPos(-2, 0, 1);
        var at = h.absolutePos(c.offset(offset));
        var part = (FormedPartBlockEntity) level.getBlockEntity(at);
        var actor = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "PanelFitter"));
        actor.getAbilities().mayBuild = true;
        actor.getAbilities().instabuild = false;
        var face = Direction.SOUTH;
        installPanel(actor, at, face);
        h.assertTrue(part.rack().role(face) == FrameSocket.Role.PANEL, "front panel missing");
        var plate = new MachinePlates.Plate(offset, face, MachinePanel.Era.MILL, List.of(), MachinePlates.Mount.FULL);
        var held = PlateSight.Target.of(plate, part);
        installPanel(actor, at, Direction.WEST);
        h.assertTrue(part.rack().role(Direction.WEST) == FrameSocket.Role.PANEL, "side panel missing");
        h.assertTrue(held.equals(PlateSight.Target.of(plate, part)), "side installation dislodged front grip");

        // Both loads restart the front counter at zero on the same block entity.
        var registries = level.registryAccess();
        var save = part.saveWithId(registries);
        part.loadWithComponents(save, registries);
        var first = PlateSight.Target.of(plate, part);
        h.assertTrue(first.equals(PlateSight.Target.of(plate, part)), "unchanged grip expired");
        part.loadWithComponents(save, registries);
        var next = PlateSight.Target.of(plate, part);
        h.assertTrue(level.getBlockEntity(at) == part && part.rack().role(face) == FrameSocket.Role.PANEL
                && first.revision() == 0 && next.revision() == 0, "failed to restore the same panel twice");
        h.assertTrue(!first.equals(next), "old grip survived a replaced rack");
        h.succeed();
    }

    private static void installPanel(ServerPlayer actor, BlockPos pos, Direction face) {
        var stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("exile_core:operator_panel")));
        var hand = InteractionHand.MAIN_HAND;
        actor.setPos(Vec3.atCenterOf(pos.relative(face, 2)));
        actor.setItemInHand(hand, stack);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos).relative(face, .5), face, pos, false);
        var level = actor.serverLevel();
        level.getBlockState(pos).useItemOn(stack, level, actor, hand, hit);
    }

    private static MachinePanel panel(ItemStack stack, float progress) {
        var name = Component.literal("Mill");
        var in = new MachinePanel.Buffer(stack, .5f, 0, false, name, MachinePanel.Buffer.PUT);
        var row = new QueueView.Row(1, 0, name, stack.copyWithCount(1), 8, 8, QueueView.Mode.MAINTAIN, 1,
                QueueView.Gate.NO_SIGNAL, QueueView.Status.STOCKED);
        var orders = new QueueView(17, true, 8, 2, 4, true, true, false, true, 4, name, List.of(row));
        return new MachinePanel(BlockPos.ZERO, name, MachinePanel.Era.MILL,
                MachinePanel.State.of(MachinePanel.Kind.WORKING, name), List.of(),
                new MachinePanel.Flow(List.of(in), progress, List.of()), new MachinePanel.Recipe(List.of(stack), false, true, null, orders), List.of(),
                MachinePanel.Upgrades.NONE, List.of(), true, List.of(1, 2), List.of(),
                List.of(new MachinePanel.Port(MachinePanel.Link.ITEM_IN, BlockPos.ZERO.east())), false);
    }
}
