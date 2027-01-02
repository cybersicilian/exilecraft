package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.world.CleanRooms;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Exercises a real, deliberately unfiltered room and its paid external fittings. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CleanAirGameTest {
    private CleanAirGameTest() {}
    private static final String DESIGN = "exile_core:clean_room/service/link/0";

    private static void use(ServerPlayer player, BlockPos at, Direction face, ItemStack stack) {
        var level = player.serverLevel();
        player.setPos(at.relative(face, 2).getBottomCenter());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var hit = new BlockHitResult(at.getCenter().relative(face, .5), face, at, false);
        level.getBlockState(at).useItemOn(stack, level, player, InteractionHand.MAIN_HAND, hit);
    }

    // Root is the middle of the south wall; the room lies north of it.
    private static void room(GameTestHelper h, BlockPos root) {
        var level = h.getLevel();
        for (int x = -2; x <= 2; x++) for (int y = -1; y <= 2; y++) for (int z = -4; z <= 0; z++) {
            boolean shell = x == -2 || x == 2 || y == -1 || y == 2 || z == -4 || z == 0;
            level.setBlockAndUpdate(root.offset(x, y, z),
                    (shell ? Blocks.WHITE_CONCRETE : Blocks.AIR).defaultBlockState());
        }
    }

    @GameTest(template = "empty", batch = "clean_air")
    public static void boundaryAndPaidStation(GameTestHelper h) {
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(4, 2, 5));
        room(h, root);
        var layout = NativeFrames.get(DESIGN);
        h.assertTrue(layout != null && layout.service(), "clean room service drawing missing");
        h.assertTrue(ServicePosts.outward(layout) == Direction.SOUTH, "unexpected drawing rotation");
        h.assertTrue(FilterStation.valid(level, root, Direction.SOUTH), "wall probe rejected enclosed room");
        h.assertTrue(!FilterStation.valid(level, root, Direction.UP), "vertical probe accepted");
        var snapshot = FilterStation.sample(level, root, Direction.SOUTH);
        h.assertTrue(snapshot != null && snapshot.volume() > 0 && snapshot.filters() == 0 && !snapshot.ready(),
                "unfiltered room incorrectly ready");
        h.assertTrue(!CleanRooms.judge(level, root.north()).clean(), "native room accepted without a filter");
        h.assertTrue(StationPanel.valid(level, root, layout), "enclosed room cannot commission");
        var fan = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("create:encased_fan"))
                .orElseThrow(() -> new IllegalStateException("Pinned Create fan is not registered"));
        var filterPos = root.north(4);
        level.setBlockAndUpdate(filterPos, fan.defaultBlockState());
        var filtered = FilterStation.sample(level, root, Direction.SOUTH);
        h.assertTrue(filtered != null && filtered.filters() > 0 && filtered.ready(),
                "physical shell filter did not qualify the closed room");
        h.assertTrue(CleanRooms.judge(level, root.north()).clean(), "native room disagrees with station");
        level.setBlockAndUpdate(filterPos, Blocks.WHITE_CONCRETE.defaultBlockState());
        level.setBlockAndUpdate(root.north(), Blocks.STONE.defaultBlockState());
        h.assertTrue(!FilterStation.valid(level, root, Direction.SOUTH), "solid interior accepted");
        level.removeBlock(root.north(), false);
        level.setBlockAndUpdate(root, Blocks.STONE.defaultBlockState());
        h.assertTrue(!FilterStation.valid(level, root, Direction.SOUTH), "wrong wall accepted");
        level.setBlockAndUpdate(root, Blocks.WHITE_CONCRETE.defaultBlockState());

        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame"))
                .orElseThrow().defaultBlockState();
        for (var offset : layout.frames()) level.setBlockAndUpdate(root.offset(offset), frame);
        h.assertTrue(layout.fits(level, root), "steel post fixture does not fit");
        var missing = root.south(3).above();
        level.removeBlock(missing, false);
        h.assertTrue(!layout.fits(level, root), "missing crossbar accepted");
        level.setBlockAndUpdate(missing, frame);
        var panelPos = root.south(2).west();
        var receiverPos = root.south(2).east();
        h.runAfterDelay(3, () -> {
            var actor = MockPlayers.join(h, "CleanAirFitter");
            try {
                var rejected = FacadeItem.stack(Role.FLUID, PanelGrade.STEEL);
                use(actor, receiverPos, Direction.EAST, rejected);
                h.assertTrue(rejected.getCount() == 1 && !MachineFrame.staged(level.getBlockState(receiverPos)),
                        "unsupported fitting consumed");
                var panelItem = FacadeItem.stack(Role.PANEL, PanelGrade.STEEL);
                use(actor, panelPos, Direction.WEST, panelItem);
                h.assertTrue(panelItem.isEmpty(), "panel was not paid");
                var receiverItem = FacadeItem.stack(Role.RECEIVER, PanelGrade.STEEL);
                use(actor, receiverPos, Direction.EAST, receiverItem);
                h.assertTrue(receiverItem.isEmpty(), "power input was not paid");
                h.assertTrue(level.getBlockEntity(panelPos) instanceof FormedPartBlockEntity, "panel missing");
                var panel = (FormedPartBlockEntity) level.getBlockEntity(panelPos);
                var access = NativeAccess.link(panel, Direction.WEST);
                h.assertTrue(access != null, "panel link missing");
                actor.setPos(panelPos.west(2).getBottomCenter());
                h.assertTrue(StationPanel.open(actor, access) && panel.supply.sample == -1,
                        "unpowered inspection did not fault");
                var energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, receiverPos, Direction.EAST);
                h.assertTrue(energy != null && energy.receiveEnergy(100, true) > 0 && energy.getEnergyStored() == 0,
                        "power simulation changed supply");
                int accepted = energy.receiveEnergy(100, false);
                h.assertTrue(accepted >= 8, "power input did not accept inspection budget");
                h.assertTrue(StationPanel.open(actor, access), "powered inspection unavailable");
                h.assertTrue(energy.getEnergyStored() == accepted - 8 && panel.supply.sample == 0,
                        "inspection cost or unfiltered reading incorrect");
                h.assertTrue(panel.supply.getEnergyStored() == 0, "panel and receiver supply merged");
                int ticket=StationPanel.currentTicket(actor);
                h.assertTrue(StationPanel.apply(actor,ticket,"flush") && energy.getEnergyStored()==accepted-8
                        && !StationPanel.apply(actor,ticket,"flush"),"replay, cooldown or missing filter bypass");
                level.setBlockAndUpdate(filterPos,fan.defaultBlockState());
                int purge=StationPanel.currentTicket(actor);
                h.runAfterDelay(6,()->{
                    try {
                        h.assertTrue(StationPanel.apply(actor,purge,"flush") && panel.supply.pressure>0
                                && energy.getEnergyStored()==accepted-88,"paid filter did not pressurize");
                        h.assertTrue(CleanRooms.judge(level,root.north()).clean(),"purge changed room authority");
                        var isolator = ServicePosts.isolator(root, layout);
                        level.setBlockAndUpdate(isolator, Blocks.LEVER.defaultBlockState()
                                .setValue(LeverBlock.FACE, AttachFace.FLOOR).setValue(LeverBlock.POWERED, true));
                        h.assertTrue(NativeAccess.link(panel, Direction.WEST) == null && energy.receiveEnergy(1, false) == 0,
                                "isolated station remained live");
                        level.removeBlock(isolator, false);
                        h.assertTrue(NativeAccess.link(panel, Direction.WEST) != null, "station did not reconnect");
                        level.removeBlock(root.south(3).above(), false);
                        h.assertTrue(NativeAccess.link(panel, Direction.WEST) == null, "broken crossbar remained live");
                        h.succeed();
                    } finally { MockPlayers.leave(actor); }
                });
            } catch (RuntimeException | Error ex) {
                MockPlayers.leave(actor);
                throw ex;
            }
        });
    }
}
