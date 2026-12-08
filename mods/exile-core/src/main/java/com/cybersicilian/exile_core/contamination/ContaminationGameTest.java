package com.cybersicilian.exile_core.contamination;

import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile.rules.world.Contamination;
import com.cybersicilian.exile.rules.world.Contamination.Kind;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.AreaExposure;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.body.ExposureTable;
import com.cybersicilian.exile_core.body.ExposureTable.Source;
import com.cybersicilian.exile_core.body.SicknessSources;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #2524, land contamination: written to a chunk, it halves on its kind's half-life (fallout 8 days, a spill 40), a
 * player standing there takes dose by the pack's land row (exile/exposure/nuclear.json), scraping a column's topsoil
 * takes a share once and the soil carries it, scraping every column takes most of it, and rain washes it. The tests run
 * in their own batch and clear their chunk, so no other test's Geiger counter hears them.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ContaminationGameTest {
    private static final GameProfile STANDER =
            new GameProfile(UUID.fromString("f1e7c400-0000-4000-8000-000000002524"), "land_contamination_test");
    private static final BlockPos AT = new BlockPos(1, 2, 1);
    private static final long DAY = (long) Contamination.TICKS_PER_DAY;

    private ContaminationGameTest() {}

    @GameTest(template = "empty", batch = "contamination")
    public static void itHalvesOnItsKindsHalfLife(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long chunk = LandContamination.chunk(helper.absolutePos(AT));
        ContaminationData data = ContaminationData.get(level);
        long t0 = LandContamination.now(level);
        try {
            data.add(chunk, Kind.FALLOUT, 100, t0);
            close(helper, data.level(chunk, Kind.FALLOUT, t0 + 8 * DAY), 50, "fallout after 8 days");
            close(helper, data.level(chunk, Kind.FALLOUT, t0 + 24 * DAY), 12.5, "fallout after 24 days");
            data.add(chunk, Kind.SPILL, 100, t0);
            close(helper, data.level(chunk, Kind.SPILL, t0 + 40 * DAY), 50, "a spill after 40 days");
            close(helper, data.level(chunk, t0 + 40 * DAY), 100 / 32.0 + 50, "both together after 40 days");
            data.add(chunk, Kind.FALLOUT, 10, t0 + 8 * DAY);
            close(helper, data.level(chunk, Kind.FALLOUT, t0 + 8 * DAY), 60, "a write settles the decay first");
        } finally {
            data.clear(chunk);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "contamination")
    public static void standingOnItDosesAndScrapingLowersIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Source land = ExposureTable.INSTANCE.sources(ExposureTable.Trigger.AREA).stream()
                .filter(s -> s.where() != null && s.where().minContamination() > 0).findFirst().orElse(null);
        helper.assertTrue(land != null, "a land-contamination area source in the data");
        for (int y = 2; y <= 12; y++) helper.setBlock(new BlockPos(1, y, 1), Blocks.AIR);
        ServerPlayer player = FakePlayerFactory.get(level, STANDER);
        BlockPos at = helper.absolutePos(AT);
        player.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        long chunk = LandContamination.chunk(at);
        ContaminationData data = ContaminationData.get(level);
        try {
            helper.assertTrue(AreaExposure.bands(player, land) == 0, "clean ground doses nothing");
            LandContamination.add(level, at, Kind.SPILL, 10);
            int bands = AreaExposure.bands(player, land);
            helper.assertTrue(bands == 10, "ten units, ten bands; got " + bands);
            double before = ExileBody.data(player).sicknesses().exposure(land.sickness());
            SicknessSources.expose(player, land, land.amount() * bands);
            close(helper, ExileBody.data(player).sicknesses().exposure(land.sickness()) - before, land.amount() * 10,
                    "a second's dose on ten units");
            helper.assertTrue(AreaExposure.contaminationDose(player) > 0, "the Geiger counter hears the ground");

            double was = LandContamination.at(level, at);
            BlockPos soil = top(level, at);
            double taken = LandContamination.scrape(level, soil, Blocks.DIRT.defaultBlockState());
            close(helper, taken, was * Contamination.scrapeShare(), "one column's topsoil takes its share");
            close(helper, LandContamination.at(level, at), was - taken, "and the chunk keeps the rest");
            helper.assertTrue(LandContamination.scrape(level, soil, Blocks.DIRT.defaultBlockState()) == 0,
                    "a column is scraped once");
            helper.assertTrue(LandContamination.scrape(level, soil.below(8), Blocks.DIRT.defaultBlockState()) == 0,
                    "deep soil is not topsoil");
            helper.assertTrue(LandContamination.scrape(level, top(level, at.east()), Blocks.STONE.defaultBlockState()) == 0,
                    "stone is not topsoil");

            ItemStack dirt = new ItemStack(Items.DIRT);
            LandContamination.carry(dirt, taken);
            helper.assertTrue(LandContamination.load(dirt) > 0, "the scraped soil carries it off");

            double left = LandContamination.at(level, at);
            ChunkPos cp = new ChunkPos(chunk);
            for (int x = cp.getMinBlockX(); x <= cp.getMaxBlockX(); x++) {
                for (int z = cp.getMinBlockZ(); z <= cp.getMaxBlockZ(); z++) {
                    LandContamination.scrape(level, top(level, new BlockPos(x, 0, z)), Blocks.DIRT.defaultBlockState());
                }
            }
            double whole = 1 - Contamination.SCRAPED_WHOLE;
            close(helper, LandContamination.at(level, at), left * whole / (1 - Contamination.scrapeShare()),
                    "every column scraped leaves a fifth of the start");

            double wet = LandContamination.at(level, at);
            LandContamination.wash(level, chunk, Contamination.WASH_HALF_LIFE_DAYS * 1200);
            close(helper, LandContamination.at(level, at), wet / 2, "two days of rain halve it");
        } finally {
            data.clear(chunk);
        }
        helper.succeed();
    }

    /**
     * #2767, done when: wheat harvested on a contaminated chunk carries a load (its seed none), bread baked from it
     * keeps it, and eating either raises radiation exposure; a clean chunk's wheat carries none. Livestock there slow.
     */
    @GameTest(template = "empty", batch = "contamination")
    public static void hotWheatCarriesALoadAndEatingItDoses(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(AT);
        BlockState ripe = ((CropBlock) Blocks.WHEAT).getStateForAge(7);
        long chunk = LandContamination.chunk(at);
        ContaminationData data = ContaminationData.get(level);
        ServerPlayer eater = FakePlayerFactory.get(level, STANDER);
        try {
            data.clear(chunk);
            helper.assertTrue(loadOf(Block.getDrops(ripe, level, at, null), Items.WHEAT) == 0, "a clean chunk's wheat carries none");

            LandContamination.add(level, at, Kind.SPILL, 20);
            List<ItemStack> drops = Block.getDrops(ripe, level, at, null);
            double each = Contamination.foodLoad(LandContamination.at(level, at));
            close(helper, loadOf(drops, Items.WHEAT), each, "hot wheat carries a twentieth of the chunk");
            helper.assertTrue(loadOf(drops, Items.WHEAT_SEEDS) == 0, "its seed stays clean");

            ItemStack wheat = new ItemStack(Items.WHEAT);
            LandContamination.carry(wheat, each);
            double before = exposure(eater);
            LandContamination.eat(eater, wheat);
            close(helper, exposure(eater) - before, Contamination.eatenDose(each), "eating hot wheat doses");

            ItemStack bread = new ItemStack(Items.BREAD);
            LandContamination.carryFrom(bread, List.of(wheat, wheat, wheat));
            close(helper, LandContamination.load(bread), 3 * each, "bread keeps its wheat's load");
            before = exposure(eater);
            NeoForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Finish(eater, bread, 0, ItemStack.EMPTY));
            close(helper, exposure(eater) - before, Contamination.eatenDose(3 * each), "eating the bread doses through the event");

            Cow cow = helper.spawn(EntityType.COW, AT);
            LandContamination.graze(level, chunk, LandContamination.at(level, at), 100);
            helper.assertTrue(cow.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "a cow on hot land sickens");
        } finally {
            data.clear(chunk);
        }
        helper.succeed();
    }

    private static double loadOf(List<ItemStack> drops, Item item) {
        for (ItemStack s : drops) if (s.is(item)) return LandContamination.load(s);
        return 0;
    }

    private static double exposure(ServerPlayer p) {
        return ExileBody.data(p).sicknesses().exposure(Sickness.RADIATION_SICKNESS);
    }

    /** The top block of the column through {@code pos}. */
    private static BlockPos top(ServerLevel level, BlockPos pos) {
        return new BlockPos(pos.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()) - 1, pos.getZ());
    }

    private static void close(GameTestHelper helper, double got, double want, String what) {
        helper.assertTrue(Math.abs(got - want) < 1e-6 * Math.max(1, Math.abs(want)), what + ": want " + want + ", got " + got);
    }
}
