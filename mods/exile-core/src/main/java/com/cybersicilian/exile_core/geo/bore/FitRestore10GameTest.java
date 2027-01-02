package com.cybersicilian.exile_core.geo.bore;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.gametest.TestMultiblocks;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Restores the real formed bore's outstanding beam balance on a fresh master. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitRestore10GameTest {
    private FitRestore10GameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "fitrestore10_bore", timeoutTicks = 100)
    public static void boreOutstandingChargeSurvivesLoad(GameTestHelper h) {
        var level = h.getLevel();
        var pattern = MultiblockTable.INSTANCE.get(DeepBore.ID).orElseThrow().pattern();
        h.assertTrue(TestMultiblocks.canBuild(pattern), "missing bore construction stock");
        var bounds = pattern.bounds(0);
        BlockPos port = h.absolutePos(new BlockPos(1 - bounds.minX(), 1 - bounds.minY(), 1 - bounds.minZ()));
        TestMultiblocks.build(level, pattern, port);
        var hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS).orElseThrow()
                .stream().findFirst().map(it -> new ItemStack(it.value())).orElseThrow();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "fitrestore10_bore"));
        h.assertTrue(FormService.strike(level, port.east(), player, hammer) == FormService.Outcome.FORMED, "formation");
        if (!(level.getBlockEntity(port) instanceof FormedMasterBlockEntity bore)) throw new AssertionError("missing bore");
        h.assertTrue(bore.definition().equals(DeepBore.ID), "wrong owner definition");
        h.assertTrue(BeamCharge.fill(bore, DeepBore.CUT_FE, DeepBore.CHARGE_FE) == DeepBore.CUT_FE, "fixture charge");
        var originals = java.util.Map.copyOf(bore.originals());
        h.assertTrue(!originals.isEmpty(), "missing formed construction");
        var saved = bore.saveWithId(level.registryAccess());
        var restored = new FormedMasterBlockEntity(port, bore.getBlockState());
        restored.loadWithComponents(saved.copy(), level.registryAccess());
        assertRestored(h, bore, restored, port, originals);
        restored.loadWithComponents(saved.copy(), level.registryAccess());
        assertRestored(h, bore, restored, port, originals);
        h.assertTrue(BeamCharge.drain(restored, DeepBore.CUT_FE) == DeepBore.CUT_FE, "restored charge unavailable");
        h.assertTrue(BeamCharge.drain(restored, DeepBore.CUT_FE) == 0 && BeamCharge.get(restored) == 0,
                "restored charge paid twice");
        h.assertTrue(BeamCharge.get(bore) == DeepBore.CUT_FE, "load changed source owner");
        h.succeed();
    }

    private static void assertRestored(GameTestHelper h, FormedMasterBlockEntity bore,
            FormedMasterBlockEntity restored, BlockPos port,
            java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> originals) {
        h.assertTrue(restored != bore && restored.getBlockPos().equals(port), "owner position changed");
        h.assertTrue(restored.definition().equals(DeepBore.ID) && restored.rotation() == bore.rotation(), "owner identity changed");
        h.assertTrue(restored.originals().equals(originals), "formed construction changed");
        h.assertTrue(BeamCharge.get(restored) == DeepBore.CUT_FE, "outstanding charge changed");
    }
}
