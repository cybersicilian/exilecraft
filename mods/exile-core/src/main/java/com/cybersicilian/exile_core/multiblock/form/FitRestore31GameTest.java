package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Run save and resume in separate JVMs using the restart fixture's copied test world. */
@GameTestHolder("exile_reboot")
@PrefixGameTestTemplate(false)
public final class FitRestore31GameTest {
    private static final BlockPos C = new BlockPos(88, 74, 88);
    private static final ResourceLocation ID = ResourceLocation.parse("exile_core:glazing_lehr");

    @GameTest(template="empty", batch="fit_restore31")
    public static void paidLehrTwoBoots(GameTestHelper h) {
        String phase = System.getProperty("exile.test.phase", "");
        boolean write = phase.equals("save");
        h.assertTrue(write || phase.equals("resume"), "expected a dedicated restart run");
        var level = h.getLevel();
        h.assertTrue(h.absolutePos(BlockPos.ZERO).distSqr(C) > 1024, "fixture intersects test structure");
        level.setChunkForced(5, 5, true);
        level.getChunkAt(C);
        if (write) {
            h.assertTrue(level.getBlockState(C).isAir(), "not a fresh test world");
            var f = FormGameTest.build(h, ID, FormGameTest.hammer());
            f.placed().forEach((pos, state) -> level.setBlock(C.offset(pos.subtract(f.controller())), state, FormService.QUIET));
            var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:brass_machine_frame")).orElseThrow();
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 0; z++)
                level.setBlock(C.offset(x, -1, z), frame.defaultBlockState(), FormService.QUIET);
            var actor = h.makeMockPlayer(GameType.SURVIVAL);
            h.assertTrue(FormService.strike(level, C, actor, f.hammer()) == FormService.Outcome.FORMED, "lehr formation");
            var m = (FormedMasterBlockEntity) level.getBlockEntity(C);
            h.assertTrue(m != null && !m.frameOffsets().isEmpty(), "framed lehr required");
            var stock = FormedStock.empty(1);
            stock.lay(new ItemStack(Items.GLASS_PANE, 16));
            stock.write(m.data(), "stroke_stock", level.registryAccess());
            var lehr = (GlazingLehr) FormTable.INSTANCE.process(ID).orElseThrow();
            lehr.serverTick(m);
            h.assertTrue(m.data().getInt("lehr_work") == 1 && m.data().getInt("lehr_period") >= 3,
                    "feed did not start paid work");
            MachineSettings.set(m, MachineSettings.RUN, 1);
            m.changed();
        }
        h.assertTrue(level.getBlockEntity(C) instanceof FormedMasterBlockEntity, "saved master missing");
        var m = (FormedMasterBlockEntity) level.getBlockEntity(C);
        h.assertTrue(m.definition().equals(ID) && m.controllerPos().equals(C) && !m.frameOffsets().isEmpty(), "owner changed");
        var memberPos = C.offset(m.frameOffsets().getFirst());
        h.assertTrue(level.getBlockEntity(memberPos) instanceof FormedPartBlockEntity, "frame member missing");
        var member = (FormedPartBlockEntity) level.getBlockEntity(memberPos);
        h.assertTrue(member.masterPos().equals(C), "member owner changed");
        var paid = ItemStack.parseOptional(level.registryAccess(), m.data().getCompound("lehr_paid"));
        h.assertTrue(paid.is(Items.GLASS_PANE) && paid.getCount() == 16 && m.data().getInt("lehr_work") == 1
                && m.data().getInt("lehr_period") >= 3 && !MachineSettings.running(m), "paid work changed");
        h.assertTrue(FormedStock.read(m.data(), "stroke_stock", 1, level.registryAccess())
                .onTable(new ItemStack(Items.GLASS_PANE)) == 0, "paid feed duplicated");
        if (!write) {
            var lehr = (GlazingLehr) FormTable.INSTANCE.process(ID).orElseThrow();
            int period = m.data().getInt("lehr_period");
            MachineSettings.set(m, MachineSettings.RUN, 0);
            for (int i = 0; i < period + 2; i++) lehr.serverTick(m);
            h.assertTrue(!m.data().contains("lehr_paid") && m.data().getInt("lehr_work") == 0
                    && FormedStock.read(m.data(), "stroke_stock", 1, level.registryAccess())
                    .onTable(new ItemStack(Items.GLASS)) == 4, "resumed batch not delivered exactly once");
            lehr.serverTick(m);
            h.assertTrue(FormedStock.read(m.data(), "stroke_stock", 1, level.registryAccess())
                    .onTable(new ItemStack(Items.GLASS)) == 4, "duplicate output after resume");
        }
        level.setChunkForced(5, 5, false);
        System.out.println("FIT31-BOOT " + phase + " OK");
        h.succeed();
    }
}
