package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.XpMultiplier;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.PlayerData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The home bonus counts only while rested: two missed nights drop it to x1.0, a night at home restores it (#854). A
 * rented bed's spawn ends with its lease (#2765).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SleepGameTest {
    private SleepGameTest() {}

    @GameTest(template = "empty")
    public static void missedNightsDropTheHomeBonus(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.join(helper, "sleeper");
        try {
            PlayerData d = ExileXp.of(player);
            long today = Sleep.today(player);
            d.setHouseScore(40);
            helper.assertTrue(d.rested(), "a player seen for the first time is rested");
            double full = d.homeMultiplier();
            helper.assertTrue(full > XpMultiplier.NEUTRAL, "a scored home lifts the multiplier: " + full);
            d.refreshRest(today + 1);
            helper.assertTrue(d.homeMultiplier() == full, "one missed night keeps it");
            d.refreshRest(today + 2);
            helper.assertTrue(d.homeMultiplier() == XpMultiplier.NEUTRAL, "two missed nights: x1.0, " + d.homeMultiplier());
            helper.assertFalse(d.rested(), "unrested");
            d.restOn(today + 2);
            helper.assertTrue(d.homeMultiplier() == full, "a night slept at home restores it");
            helper.succeed();
        } finally {
            MockPlayers.leave(player);
        }
    }

    /** Sleeping beside the claimed bed is a common case when a party makes camp in town. */
    @GameTest(template = "empty")
    public static void fieldBedKeepsSpawnAndWarmsOnlyWhileOccupied(GameTestHelper helper) {
        if (!net.neoforged.fml.ModList.get().isLoaded("camping")) {
            helper.succeed();
            return;
        }
        ServerPlayer player = MockPlayers.join(helper, "camper");
        HouseData data = HouseData.get(player.server);
        var owner = com.cybersicilian.exile_core.character.Characters.id(player);
        var level = helper.getLevel();
        BlockPos home = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos field = home.east();
        var oldBlock = level.getBlockState(field);
        try {
            HouseData.House house = data.claim(owner);
            house.dimension = level.dimension().location().toString();
            house.bed = home;
            player.setRespawnPosition(level.dimension(), home, 0, true, false);
            for (String path : java.util.List.of("sleeping_bag_red", "tent_blue")) {
                var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("camping", path));
                level.setBlock(field, block.defaultBlockState(), 18);
                player.setRespawnPosition(level.dimension(), field, 0, false, false);
                helper.assertTrue(home.equals(player.getRespawnPosition()), "camp kept spawn for " + path);
                player.setSleepingPos(field);
                helper.assertTrue(Sleep.beddingLayers(player) == 1, "one layer for " + path);
                helper.assertFalse(Sleep.sleptAtHome(player, field), "camp counted as home for " + path);
                helper.assertFalse(Houses.isHomeBed(level, field), "camp granted Well Rested for " + path);
                player.clearSleepingPos();
                helper.assertTrue(Sleep.beddingLayers(player) == 0, "warmth stopped after leaving " + path);
            }
            helper.assertTrue(Sleep.sleptAtHome(player, home), "permanent home still works");
            com.cybersicilian.exile_core.data.ExileXp.of(player).progress().restorePerk("tailoring.bedroll");
            player.setSleepingPos(field);
            helper.assertTrue(Sleep.beddingLayers(player) == 2, "trained bedding keeps an extra layer of warmth");
            helper.assertFalse(Sleep.sleptAtHome(player, field), "extra warmth does not move home");
        } finally {
            player.clearSleepingPos();
            level.setBlock(field, oldBlock, 18);
            data.forget(owner);
            MockPlayers.leave(player);
        }
        helper.succeed();
    }

    /** #2765: a rented bed set as spawn stops being the spawn when the lease lapses; a running lease keeps it. */
    @GameTest(template = "empty")
    public static void aLapsedLeaseEndsItsBedsSpawn(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.join(helper, "lodger");
        try {
            HouseData data = HouseData.get(player.server);
            java.util.UUID tenant = com.cybersicilian.exile_core.character.Characters.id(player);
            String dim = helper.getLevel().dimension().location().toString();
            BlockPos bed = helper.absolutePos(new BlockPos(1, 1, 1));
            long today = OthersBeds.today(helper.getLevel());
            player.setRespawnPosition(helper.getLevel().dimension(), bed, 0, true, false);
            data.lease(tenant, new HouseData.Lease(dim, bed, today));
            helper.assertFalse(Leases.lapse(player), "a running lease cleared the spawn");
            helper.assertTrue(bed.equals(player.getRespawnPosition()), "a running lease lost its spawn");
            data.lease(tenant, new HouseData.Lease(dim, bed, today - 1));
            helper.assertTrue(Leases.lapse(player), "a lapsed lease kept the spawn");
            helper.assertTrue(player.getRespawnPosition() == null, "the spawn is still at the rented bed");
            helper.assertTrue(data.lease(tenant) == null, "the lapsed lease is still recorded");
            helper.assertFalse(Leases.lapse(player), "lapsing twice did something");
            helper.succeed();
        } finally {
            MockPlayers.leave(player);
        }
    }
}
