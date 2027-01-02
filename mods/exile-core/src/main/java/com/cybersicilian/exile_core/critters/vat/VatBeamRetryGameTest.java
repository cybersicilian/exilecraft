package com.cybersicilian.exile_core.critters.vat;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.gametest.TestMultiblocks;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Direct growth regression with a declared beam balance, not a laser-delivery test. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class VatBeamRetryGameTest {
    private VatBeamRetryGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "vat_beam_retry", timeoutTicks = 100)
    public static void occupiedFinalStepRetainsChargeForRetry(GameTestHelper h) {
        var level = h.getLevel();
        var pattern = MultiblockTable.INSTANCE.get(CloningVat.ID).orElseThrow().pattern();
        h.assertTrue(TestMultiblocks.canBuild(pattern), "missing vat construction stock");
        var bounds = pattern.bounds(0);
        var port = h.absolutePos(new BlockPos(1 - bounds.minX(), 1 - bounds.minY(), 1 - bounds.minZ()));
        var hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS).orElseThrow()
                .stream().findFirst().map(item -> new ItemStack(item.value())).orElseThrow();
        var feed = BuiltInRegistries.ITEM.getTag(CloningVat.FEED).orElseThrow()
                .stream().findFirst().orElseThrow().value();
        var player = MockPlayers.join(h, "vat_retry");
        try {
            TestMultiblocks.build(level, pattern, port);
            h.assertTrue(FormService.strike(level, port.east(), player, hammer) == FormService.Outcome.FORMED,
                    "vat did not form");
            if (!(level.getBlockEntity(port) instanceof FormedMasterBlockEntity master)) throw new AssertionError("missing vat master");
            Cow source = EntityType.COW.create(level);
            if (source == null) throw new AssertionError("missing cow");
            CloningVat.setSample(master, Genomes.sample(source));
            h.assertTrue(Genomes.genome(CloningVat.sample(master)).isPresent(), "invalid sample");
            var barrel = CloningVat.feeder(master, level);
            h.assertTrue(barrel != null, "missing feeder");
            h.assertTrue(ItemHandlerHelper.insertItemStacked(barrel,
                    new ItemStack(feed, CloningVat.FEED_PER_CLONE + 2), false).isEmpty(), "feed insertion failed");
            for (int i = 0; i < CloningVat.STEPS - 1; i++) {
                h.assertTrue(BeamCharge.fill(master, CloningVat.STEP_FE, CloningVat.CHARGE_FE) == CloningVat.STEP_FE,
                        "fixture charge failed");
                h.assertTrue(CloningVat.grow(master, level) == CloningVat.Step.GREW, "growth step failed: " + i);
            }
            h.assertTrue(CloningVat.feedCount(barrel) == 2 && master.data().getInt(CloningVat.GROWN) == CloningVat.STEPS - 1,
                    "initial feed or growth incorrect");
            var vat = CloningVat.vat(master).orElseThrow();
            h.assertTrue(!CloningVat.occupied(level, vat) && BeamCharge.get(master) == 0,
                    "unpowered baseline requires an empty vat and no charge");
            h.assertTrue(CloningVat.grow(master, level) == CloningVat.Step.NO_BEAM,
                    "unpowered final step did not refuse growth");
            h.assertTrue(BeamCharge.get(master) == 0
                    && master.data().getInt(CloningVat.GROWN) == CloningVat.STEPS - 1
                    && CloningVat.feedCount(barrel) == 2 && !CloningVat.occupied(level, vat),
                    "unpowered attempt changed charge, progress, feed or occupancy");
            h.assertTrue(BeamCharge.fill(master, CloningVat.STEP_FE, CloningVat.CHARGE_FE) == CloningVat.STEP_FE,
                    "final fixture charge failed");
            Cow blocker = EntityType.COW.create(level);
            if (blocker == null) throw new AssertionError("missing blocker");
            blocker.moveTo(vat.getX() + 0.5, vat.getY(), vat.getZ() + 0.5, 0, 0);
            h.assertTrue(level.addFreshEntity(blocker) && CloningVat.occupied(level, vat), "blocker not present");
            h.assertTrue(CloningVat.grow(master, level) == CloningVat.Step.VAT_FULL, "occupied vat did not block");
            h.assertTrue(BeamCharge.get(master) == CloningVat.STEP_FE
                    && master.data().getInt(CloningVat.GROWN) == CloningVat.STEPS - 1
                    && CloningVat.feedCount(barrel) == 2, "blocked attempt changed charge, progress or feed");
            blocker.discard();
            h.assertTrue(!CloningVat.occupied(level, vat), "blocker did not leave");
            h.assertTrue(CloningVat.grow(master, level) == CloningVat.Step.BORN, "retry did not bear a clone");
            var calves = level.getEntitiesOfClass(Cow.class, new AABB(vat).expandTowards(0, 1, 0));
            h.assertTrue(calves.size() == 1 && calves.get(0).isBaby(), "retry did not produce one calf");
            h.assertTrue(BeamCharge.get(master) == 0 && master.data().getInt(CloningVat.GROWN) == 0
                    && CloningVat.feedCount(barrel) == 2, "retry payment or progress incorrect");
            h.succeed();
        } finally {
            MockPlayers.leave(player);
        }
    }
}
