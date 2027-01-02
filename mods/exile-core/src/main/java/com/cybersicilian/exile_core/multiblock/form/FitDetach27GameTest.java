package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitDetach27GameTest {
    private FitDetach27GameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "fit_detach_27", timeoutTicks = 200)
    public static void millMemberLossRequiresFreshAccess(GameTestHelper h) {
        var id = ResourceLocation.parse("exile_core:escapement_mill_works");
        var job = (HandProcess) FormBehaviours.of(id).orElseThrow();
        var player = MockPlayers.join(h, "fit_detach_27");
        var frame = FormGameTest.build(h, id, FormGameTest.hammer());
        var level = h.getLevel();
        var controller = h.absolutePos(frame.controller());
        try {
            var outcome = frame.hammer().isEmpty() ? FormService.strike(level, controller, player, spec -> true)
                    : FormService.strike(level, controller, player, frame.hammer());
            h.assertTrue(outcome == FormService.Outcome.FORMED, "mill did not form");
            var owner = (FormedMasterBlockEntity) level.getBlockEntity(controller);
            h.assertTrue(owner != null && id.equals(owner.definition()), "wrong original owner");
            MachineSettings.set(owner, MachineSettings.RUN, 0);
            var inlet = owner.worldPos(owner.layout().cellsOf(job.ports(owner).inlet()).getFirst());
            h.assertTrue(!inlet.equals(controller), "inlet must be a separate required member");
            var member = (FormedPartBlockEntity) level.getBlockEntity(inlet);
            h.assertTrue(member != null && member.masterPos().equals(controller), "inlet has wrong owner");
            var original = member.original();
            var cached = level.getCapability(Capabilities.ItemHandler.BLOCK, inlet, Direction.UP);
            h.assertTrue(cached != null && cached.insertItem(0, new ItemStack(job.input(), 1), true).isEmpty(),
                    "original inlet did not accept input");
            h.assertTrue(level.destroyBlock(inlet, false), "required inlet member was not removed");
            h.assertTrue(cached.insertItem(0, new ItemStack(job.input(), 1), false).getCount() == 1,
                    "cached inlet accepted input after member loss");
            h.assertTrue(level.getCapability(Capabilities.ItemHandler.BLOCK, inlet, Direction.UP) == null,
                    "lost member still exposes inlet");
            level.setBlock(inlet, original, Block.UPDATE_ALL);
            outcome = frame.hammer().isEmpty() ? FormService.strike(level, controller, player, spec -> true)
                    : FormService.strike(level, controller, player, frame.hammer());
            h.assertTrue(outcome == FormService.Outcome.FORMED, "restored mill did not form");
            var restored = (FormedMasterBlockEntity) level.getBlockEntity(controller);
            h.assertTrue(restored != null && restored != owner && id.equals(restored.definition()), "owner not reacquired");
            MachineSettings.set(restored, MachineSettings.RUN, 0);
            h.assertTrue(cached.insertItem(0, new ItemStack(job.input(), 1), false).getCount() == 1,
                    "old inlet reopened after restoration");
            var fresh = level.getCapability(Capabilities.ItemHandler.BLOCK, inlet, Direction.UP);
            h.assertTrue(fresh != null && fresh.insertItem(0, new ItemStack(job.input(), 1), false).isEmpty(),
                    "fresh inlet did not accept input after restoration");
            h.succeed();
        } finally {
            FormGameTest.clear(h, frame);
            MockPlayers.leave(player);
        }
    }
}
