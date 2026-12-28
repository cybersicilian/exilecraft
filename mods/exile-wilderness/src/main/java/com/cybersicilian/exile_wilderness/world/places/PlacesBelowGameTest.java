package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.globe.GlobeLayers;
import com.cybersicilian.exile_wilderness.world.landmark.LandmarkDiscovery;
import com.cybersicilian.exile_wilderness.world.landmark.RecordDims;
import com.mojang.authlib.GameProfile;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Places are found per dimension (#2760): a town found in the Undergarden is recorded with its dimension, under a key
 * of its own (never an overworld village's in the same chunk), at its hall with no depth, and only that dimension's
 * maps letter it. An overworld find writes no dimension, as before. A test server without the Undergarden skips.
 * Loose ends (#2766): a map under a ceiling reads the floor of the highest open space, and an adopted structure found
 * out of the overworld before #2760 is given its dimension.
 */
@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class PlacesBelowGameTest {
    private static final GameProfile FINDER =
            new GameProfile(UUID.fromString("4a7e0000-0000-4000-8000-000000002760"), "places_below_test");

    private PlacesBelowGameTest() {
    }

    @GameTest(template = "empty")
    public static void globeVisitsRoundTripWithoutMergingLayers(GameTestHelper helper) {
        var registry = helper.getLevel().registryAccess();
        CompoundTag legacy = new CompoundTag();
        legacy.putLongArray("visited", new long[]{ChunkPos.asLong(-17, 5)});
        Discoveries log = Discoveries.load(legacy, registry);
        var area = new ChunkTrackingView.Positioned(new ChunkPos(5, -2), 2);
        log.recordView(Level.NETHER.location(), true, area);
        log.recordView(GlobeLayers.HIVE.location(), false, area);
        Discoveries again = Discoveries.load(log.save(new CompoundTag(), registry), registry);
        again.recordView(Level.NETHER.location(), true, new ChunkTrackingView.Positioned(new ChunkPos(6, -2), 2));
        CompoundTag saved = again.save(new CompoundTag(), registry);
        CompoundTag layers = saved.getCompound("visitedLayers");
        CompoundTag nether = layers.getCompound(Level.NETHER.location().toString());
        CompoundTag hive = layers.getCompound(GlobeLayers.HIVE.location().toString());
        if (!java.util.Arrays.equals(legacy.getLongArray("visited"), saved.getLongArray("visited"))
                || nether.getLongArray("chunks").length != 30 || !nether.getBoolean("ceiling")
                || hive.getLongArray("chunks").length != 25 || hive.getBoolean("ceiling")) {
            helper.fail("Same coordinates on separate layers must retain independent views and roof rules");
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void publicMapUnionsInnerViewsAndLeavesTheLoadingRingHidden(GameTestHelper helper) {
        LongOpenHashSet seen = new LongOpenHashSet();
        var near = new ChunkTrackingView.Positioned(new ChunkPos(-4, 5), 2);
        var far = new ChunkTrackingView.Positioned(new ChunkPos(40, 0), 8);
        if (!Discoveries.reveal(near, seen) || seen.size() != 25 || Discoveries.reveal(near, seen)
                || !Discoveries.reveal(far, seen) || !seen.contains(ChunkPos.asLong(-6, 3))
                || !seen.contains(ChunkPos.asLong(48, 0)) || seen.contains(ChunkPos.asLong(48, 8))
                || seen.contains(ChunkPos.asLong(49, 0)) || seen.contains(ChunkPos.asLong(15, 0))) {
            helper.fail("Map must retain both view distances without revealing corners, preload ring or gaps");
            return;
        }
        int before = seen.size();
        var step = new ChunkTrackingView.Positioned(new ChunkPos(-3, 5), 2);
        if (!Discoveries.reveal(step, seen) || seen.size() != before + 5) {
            helper.fail("Stepping east should add one column to the shared view");
            return;
        }
        helper.succeed();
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

    /** #2766: under a roof, a held map's ground is the floor of the open space below it, in the floor's colour. */
    @GameTest(template = "empty")
    public static void aMapUnderARoofReadsTheFloor(GameTestHelper helper) {
        for (int y = 2; y <= 5; y++) helper.setBlock(1, y, 1, Blocks.AIR);
        helper.setBlock(1, 6, 1, Blocks.STONE);        // the roof
        helper.setBlock(1, 1, 1, Blocks.MOSS_BLOCK);   // the floor
        BlockPos floor = helper.absolutePos(new BlockPos(1, 1, 1));
        CaveFloor.Floor f = CaveFloor.at(helper.getLevel(), floor.getX(), floor.getZ());
        if (f == null || f.rock() || f.y() != floor.getY() || f.colour() != Blocks.MOSS_BLOCK.defaultBlockState().getMapColor(helper.getLevel(), floor)) {
            helper.fail("The map should read the moss floor at y " + floor.getY() + " under the roof, got " + f);
            return;
        }
        helper.succeed();
    }

    /** #2766: a Nether fortress found before #2760 (no dim) moves to the Nether; overworld finds and villages stay. */
    @GameTest(template = "empty")
    public static void oldRecordsOutOfTheOverworldGetTheirDimension(GameTestHelper helper) {
        net.minecraft.server.MinecraftServer server = helper.getLevel().getServer();
        boolean nether = server.getLevel(Level.NETHER) != null;
        CompoundTag all = new CompoundTag();
        for (String key : List.of("minecraft:fortress@42", "village@42", "12345")) {
            CompoundTag e = new CompoundTag();
            e.putString("name", key);
            e.putInt("x", 10);
            e.putInt("z", 10);
            all.put(key, e);
        }
        int moved = RecordDims.place(server, all);
        boolean fortress = Level.NETHER.location().toString().equals(all.getCompound("minecraft:fortress@42").getString(LandmarkDiscovery.DIM));
        if (nether && (moved != 1 || !fortress)) {
            helper.fail("A fortress found before #2760 should move to the Nether, got " + all);
            return;
        }
        if (all.getCompound("village@42").contains(LandmarkDiscovery.DIM) || all.getCompound("12345").contains(LandmarkDiscovery.DIM)) {
            helper.fail("Overworld finds should keep no dimension, got " + all);
            return;
        }
        if (RecordDims.place(server, all) != 0) {
            helper.fail("A second pass should change nothing");
            return;
        }
        helper.succeed();
    }
}
