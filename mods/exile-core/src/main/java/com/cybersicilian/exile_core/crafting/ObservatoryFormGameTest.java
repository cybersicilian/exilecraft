package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.station.StationLadder;
import com.cybersicilian.exile.rules.sky.Sky;
import com.cybersicilian.exile.rules.sky.SkyForecast;
import com.cybersicilian.exile_core.sky.SkySight;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.tier.StationLadders;
import com.cybersicilian.exile_core.crafting.tier.StationTiers;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.sky.LocalSky;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The formed observatory's done criteria (#2303): built from its own file under the open sky and struck with a forming
 * hammer, it forms; the Arcana bench set against the plinth counts it as its tier 4 part
 * ({@code formed:exile_core:observatory}, arcana.json) with the open sky over it; by day the telescope refuses the night
 * working with the {@link Why#TIME} mark and the bench won't let the archmage book come off; a stone roof over the
 * telescope makes it {@link Why#MISSING}; breaking the plinth unforms it. The clock is put back after. Without a forming
 * hammer it strikes past the tool test, as {@link FormGameTest} does.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ObservatoryFormGameTest {
    private ObservatoryFormGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "observatory_form", timeoutTicks = 100)
    public static void anObservatoryFormsUnderTheSkyAndRefusesTheNightWorkByDay(GameTestHelper h) {
        if (!FormGameTest.placeable(Observatory.ID)) {
            ExileCore.LOGGER.warn("Observatory GameTest skipped: {} not placeable here", Observatory.ID);
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        FormGameTest.Frame f = FormGameTest.build(h, Observatory.ID, FormGameTest.hammer());
        BlockPos bench = f.controller().south(), scope = f.controller().above();
        long was = level.getDayTime();
        Runnable clean = () -> {
            level.setDayTime(was);
            h.setBlock(bench, Blocks.AIR);
            h.setBlock(scope.above(2), Blocks.AIR);
            FormGameTest.clear(h, f);
        };
        StationLadder arcana;
        String part = StationTiers.FORMED + Observatory.ID;
        FormedMasterBlockEntity master;
        try {
            h.setBlock(bench, CraftingRegistry.STATIONS.get(StationKind.ARCANA_BENCH).get());
            arcana = StationLadders.INSTANCE.family("arcana").orElseThrow(() -> new AssertionError("no arcana ladder"));
            h.assertTrue(arcana.tier(arcana.top()).parts().contains(part), "the arcana ladder's top tier names the observatory");
            h.assertTrue(FormGameTest.strike(h, f) == FormService.Outcome.FORMED, "the observatory didn't form");
            Set<String> kinds = StationTiers.kinds(level, h.absolutePos(bench), arcana);
            h.assertTrue(kinds.contains(part) && kinds.contains(StationTiers.OPEN_SKY), "the formed observatory under the sky is the bench's part: " + kinds);
            if (!(level.getBlockEntity(h.absolutePos(f.controller())) instanceof FormedMasterBlockEntity m))
                throw new AssertionError("no master at the plinth");
            master = m;
            var at = h.absolutePos(scope);
            var reading = SkyPlate.sight(SkySight.at(level, at), LocalSky.nightAt(level, at), level.getMoonPhase(), SkyPlate.Mode.SIGHT);
            var sheet = new ItemStack(Items.PAPER);
            h.assertTrue(SkyPlate.blank(sheet), "blank paper refused");
            for (var mode : SkyPlate.Mode.values()) {
                var note = SkyRecord.create(level, at, reading, mode, SkyPlate.rules());
                h.assertTrue(!SkyPlate.blank(note) && note.is(Items.PAPER) && note.has(DataComponents.LORE)
                        && note.has(DataComponents.ITEM_NAME) && note.getCount() == 1, "invalid observation for " + mode);
            }
            h.assertTrue(MachineActivity.events(master.data(), level.getGameTime()).isEmpty(), "writing a preview took a sheet");
            h.assertTrue(SkyPlate.sight(Sky.vanillaView(18000), true, 0, SkyPlate.Mode.SIGHT).target().equals("moon"),
                    "night sight aimed below horizon");
            h.assertTrue(SkyForecast.compass(Sky.vanillaView(0).pole()) == 0., "bearing reversed");

            if (LocalSky.nightAt(level, h.absolutePos(scope))) level.setDayTime(level.getDayTime() + 12000);   // to the bench's day
            if (!LocalSky.nightAt(level, h.absolutePos(scope))) {   // a polar night has no day to test
                h.assertTrue(Observatory.refusal(master).equals(Optional.of(Why.TIME)), "by day the telescope refuses the night work");
                h.assertFalse(SkyWorkings.INSTANCE.allows(level, h.absolutePos(bench), ResourceLocation.parse("ars_nouveau:archmage_book_upgrade")),
                        "by day the bench won't let the archmage book come off");
            }
            level.setDayTime(was);
            h.setBlock(scope.above(2), Blocks.STONE);
        } catch (RuntimeException | AssertionError e) {
            clean.run();
            throw e;
        }
        // The sky is read from sky light (canSeeSky), which the light engine works out a tick or more after a block is
        // set, off this thread: the roof shuts the sky once its shadow is in.
        StationLadder ladder = arcana;
        FormedMasterBlockEntity formed = master;
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(Observatory.refusal(formed).equals(Optional.of(Why.MISSING)), "a stone roof shuts the telescope's sky"))
                .thenExecute(() -> {
                    try {
                        SkyPlate.clear(formed);
                        formed.data().remove("mechanism");
                        SkyPlate.tick(formed);
                        var blocked = MachineActivity.state(formed.data());
                        h.assertTrue("blocked".equals(blocked.getString("status")) && !blocked.contains("target"),
                                "recording through a stone roof");
                        h.setBlock(scope.above(2), Blocks.AIR);
                        level.destroyBlock(h.absolutePos(f.controller().west()), true);
                        h.assertFalse(level.getBlockState(h.absolutePos(f.controller())).is(FormRegistry.MASTER.get()), "breaking the plinth unforms it");
                        StationTiers.forget(level, h.absolutePos(bench));
                        h.assertFalse(StationTiers.kinds(level, h.absolutePos(bench), ladder).contains(part), "unformed, it is no tier 4 part");
                    } finally {
                        clean.run();
                    }
                })
                .thenSucceed();
    }
}
