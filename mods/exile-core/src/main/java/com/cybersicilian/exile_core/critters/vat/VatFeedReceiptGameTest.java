package com.cybersicilian.exile_core.critters.vat;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.gametest.TestMultiblocks;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Initial feed retry and process receipt with declared charge, not a laser-delivery test. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class VatFeedReceiptGameTest {
    private VatFeedReceiptGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "vat_feed_receipt", timeoutTicks = 100)
    public static void shortFeedRetainsChargeAndRetryRecordsPayment(GameTestHelper h) {
        var level = h.getLevel();
        var pattern = MultiblockTable.INSTANCE.get(CloningVat.ID).orElseThrow().pattern();
        h.assertTrue(TestMultiblocks.canBuild(pattern), "missing vat construction stock");
        var bounds = pattern.bounds(0);
        var port = h.absolutePos(new BlockPos(1 - bounds.minX(), 1 - bounds.minY(), 1 - bounds.minZ()));
        var hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS).orElseThrow()
                .stream().findFirst().map(item -> new ItemStack(item.value())).orElseThrow();
        var feed = BuiltInRegistries.ITEM.getTag(CloningVat.FEED).orElseThrow()
                .stream().findFirst().orElseThrow().value();
        var player = MockPlayers.join(h, "vat_feed_retry");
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
            h.assertTrue(BeamCharge.fill(master, CloningVat.STEP_FE, CloningVat.CHARGE_FE) == CloningVat.STEP_FE,
                    "fixture charge failed");
            h.assertTrue(ItemHandlerHelper.insertItemStacked(barrel,
                    new ItemStack(feed, CloningVat.FEED_PER_CLONE - 1), false).isEmpty(), "feed insertion failed");
            h.assertTrue(CloningVat.grow(master, level) == CloningVat.Step.NO_FEED, "short feed accepted");
            h.assertTrue(CloningVat.feedCount(barrel) == CloningVat.FEED_PER_CLONE - 1
                    && BeamCharge.get(master) == CloningVat.STEP_FE && master.data().getInt(CloningVat.GROWN) == 0,
                    "failed attempt consumed feed or charge or advanced growth");
            h.assertTrue(!master.data().contains(ProcessWork.JOB), "failed attempt recorded work");
            h.assertTrue(ItemHandlerHelper.insertItemStacked(barrel, new ItemStack(feed, 1), false).isEmpty(),
                    "retry feed insertion failed");
            h.assertTrue(CloningVat.grow(master, level) == CloningVat.Step.GREW, "funded retry failed");
            h.assertTrue(CloningVat.feedCount(barrel) == 0 && BeamCharge.get(master) == 0
                    && master.data().getInt(CloningVat.GROWN) == 1, "retry payment incorrect");
            var receipt = master.data().getCompound(ProcessWork.JOB);
            var inputs = receipt.getList("input", net.minecraft.nbt.Tag.TAG_COMPOUND);
            h.assertTrue("EFFECT".equals(receipt.getString("destination")) && inputs.size() == 1
                    && inputs.getCompound(0).getInt("count") == CloningVat.FEED_PER_CLONE
                    && ProcessWork.Goods.read(inputs.getCompound(0), level.registryAccess()).matches(new ItemStack(feed)),
                    "retry did not record the actual feed payment");
            h.succeed();
        } finally {
            MockPlayers.leave(player);
        }
    }
}
