package com.cybersicilian.exile_core.survey;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.survey.InstrumentReadings.Meter;
import com.cybersicilian.exile_core.survey.InstrumentReadings.Snapshot;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #2949 in a dev world: carrying any of the nine second-wave instruments in the bag populates its server-side
 * {@link InstrumentReadings.Snapshot} with a live reading (DPS, kill tally, ore sense, climate, weather, moon,
 * fishing power, stopwatch, life forms).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class InstrumentReadingsGameTest {
    private InstrumentReadingsGameTest() {}

    private static ServerPlayer player(GameTestHelper helper) {
        return FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "exile_test_2949"));
    }

    private static void giveIfPresent(ServerPlayer player, String id) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
        if (item != Items.AIR) player.getInventory().add(new ItemStack(item));
    }

    @GameTest(template = "empty")
    public static void emptyBagHasNoSecondWaveReadings(GameTestHelper helper) {
        ServerPlayer p = player(helper);
        Snapshot snap = InstrumentReadings.sample(p);
        helper.assertTrue(snap.carriedMask() == 0, "empty bag should carry no second-wave meters");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void carriedInstrumentsProduceServerReadings(GameTestHelper helper) {
        ServerPlayer p = player(helper);
        BlockPos abs = helper.absolutePos(new BlockPos(2, 2, 2));
        p.setPos(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5);
        helper.getLevel().setBlockAndUpdate(abs.east(2), Blocks.DIAMOND_ORE.defaultBlockState());

        giveIfPresent(p, "tide:fish_finder");
        giveIfPresent(p, "terra_curio:stopwatch");
        giveIfPresent(p, "terra_curio:metal_detector");
        giveIfPresent(p, "terra_curio:dps_meter");
        giveIfPresent(p, "terra_curio:life_form_analyzer");
        giveIfPresent(p, "terra_curio:tally_counter");

        InstrumentReadings.recordHit(p, 12f);
        InstrumentReadings.recordKill(p, EntityType.ZOMBIE);

        Snapshot snap = InstrumentReadings.sample(p);
        if (BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse("tide:fish_finder"))) {
            helper.assertTrue(snap.has(Meter.FISH_FINDER), "fish_finder should enable FISH_FINDER");
            helper.assertTrue(snap.has(Meter.CLIMATE_GAUGE), "fish_finder should also enable CLIMATE_GAUGE");
            helper.assertTrue(snap.has(Meter.WEATHER_RADIO), "fish_finder should also enable WEATHER_RADIO");
            helper.assertTrue(snap.has(Meter.LUNAR_CALENDAR), "fish_finder should also enable LUNAR_CALENDAR");
            helper.assertTrue(!snap.of(Meter.CLIMATE_GAUGE).detail().isEmpty(), "climate gauge needs a reading");
        }
        if (BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse("terra_curio:metal_detector"))) {
            helper.assertTrue(snap.has(Meter.METAL_DETECTOR), "metal_detector should enable METAL_DETECTOR");
            helper.assertTrue(snap.of(Meter.METAL_DETECTOR).fraction() > 0f, "metal detector should spot placed diamond ore");
        }
        if (BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse("terra_curio:dps_meter"))) {
            helper.assertTrue(snap.has(Meter.DPS_METER), "dps_meter should enable DPS_METER");
            helper.assertTrue(snap.of(Meter.DPS_METER).fraction() > 0f, "dps meter should reflect recorded hit");
        }
        if (BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse("terra_curio:tally_counter"))) {
            helper.assertTrue(snap.has(Meter.TALLY_COUNTER), "tally_counter should enable TALLY_COUNTER");
            helper.assertTrue(snap.of(Meter.TALLY_COUNTER).detail().contains("x1"), "tally counter should count zombie kill");
            InstrumentReadings.recordKill(p, EntityType.ZOMBIE);
            InstrumentReadings.recordKill(p, EntityType.SKELETON);
            helper.assertTrue(InstrumentReadings.sample(p).of(Meter.TALLY_COUNTER).detail().contains("x1"),
                    "a different creature must start with its own tally");
        }
        helper.succeed();
    }
}
