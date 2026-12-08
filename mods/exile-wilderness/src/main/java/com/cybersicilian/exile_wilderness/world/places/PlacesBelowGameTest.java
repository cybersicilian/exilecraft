package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.globe.GlobeLayers;
import com.cybersicilian.exile_wilderness.world.landmark.LandmarkDiscovery;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Places are found per dimension (#2760): a town found in the Undergarden is recorded with its dimension, under a key
 * of its own (never an overworld village's in the same chunk), at its hall with no depth, and only that dimension's
 * maps letter it. An overworld find writes no dimension, as before. A test server without the Undergarden skips.
 */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class PlacesBelowGameTest {
    private static final GameProfile FINDER =
            new GameProfile(UUID.fromString("4a7e0000-0000-4000-8000-000000002760"), "places_below_test");

    private PlacesBelowGameTest() {
    }

    @GameTest(template = "empty")
    public static void anUndergardenTownIsRecordedAndMappedInItsOwnDimension(GameTestHelper helper) {
        ServerLevel below = helper.getLevel().getServer().getLevel(GlobeLayers.UNDERGARDEN);
        if (below == null) {
            helper.succeed(); // no Undergarden on this server
            return;
        }
        ChunkPos chunk = new ChunkPos(12, -7);
        String key = LandmarkDiscovery.villageKey(GlobeLayers.UNDERGARDEN, chunk);
        if (key.equals(LandmarkDiscovery.villageKey(Level.OVERWORLD, chunk))) {
            helper.fail("An Undergarden town should not share an overworld village's key, got " + key);
            return;
        }
        ServerPlayer player = FakePlayerFactory.get(below, FINDER);
        player.getPersistentData().remove(LandmarkDiscovery.KEY);
        player.getPersistentData().remove(PlaceDiscovery.KEY);
        BlockPos hall = new BlockPos(200, 40, -110);
        CompoundTag all = player.getPersistentData().getCompound(LandmarkDiscovery.KEY);
        LandmarkDiscovery.record(player, all, key, "Deephollow", "village", hall);
        CompoundTag e = player.getPersistentData().getCompound(LandmarkDiscovery.KEY).getCompound(key);
        if (!LandmarkDiscovery.in(e, GlobeLayers.UNDERGARDEN) || LandmarkDiscovery.in(e, Level.OVERWORLD)) {
            helper.fail("The town should be recorded in the Undergarden, got " + e);
            return;
        }
        if (e.getInt("x") != hall.getX() || e.getInt("z") != hall.getZ() || e.contains("below")) {
            helper.fail("The town should be marked at its hall with no depth, got " + e);
            return;
        }
        List<PlaceMaps.Placed> mapped = PlaceMaps.found(player, GlobeLayers.UNDERGARDEN, 192, -128, 128);
        if (mapped.size() != 1 || mapped.get(0).label() != PlaceMaps.Label.VILLAGE || !mapped.get(0).name().equals("Deephollow")) {
            helper.fail("An Undergarden map should letter the town by name alone, got " + mapped);
            return;
        }
        if (!PlaceMaps.found(player, Level.OVERWORLD, 192, -128, 128).isEmpty()) {
            helper.fail("An overworld map over the same x and z should not letter an Undergarden town");
            return;
        }
        ServerPlayer above = FakePlayerFactory.get(helper.getLevel(), FINDER);
        CompoundTag mine = above.getPersistentData().getCompound(LandmarkDiscovery.KEY);
        LandmarkDiscovery.record(above, mine, LandmarkDiscovery.villageKey(Level.OVERWORLD, chunk), "Ashford", "village", hall);
        CompoundTag up = above.getPersistentData().getCompound(LandmarkDiscovery.KEY).getCompound(LandmarkDiscovery.villageKey(Level.OVERWORLD, chunk));
        above.getPersistentData().remove(LandmarkDiscovery.KEY);
        if (up.contains(LandmarkDiscovery.DIM) || !LandmarkDiscovery.in(up, Level.OVERWORLD)) {
            helper.fail("An overworld find should write no dimension, got " + up);
            return;
        }
        helper.succeed();
    }
}
