package com.cybersicilian.exile_core.ledger;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Places page reads Exile Wilderness' landmark and land records by their keys alone (#348): buildings and land
 * together, newest first, the same through the page packet, and each new discovery noted once (none for the places already known when the Ledger first looks);
 * each keeps the dimension it lies in (#2760).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LedgerPlacesGameTest {
    private static final GameProfile READER =
            new GameProfile(UUID.fromString("4a7e0000-0000-4000-8000-000000000348"), "ledger_places_test");

    private LedgerPlacesGameTest() {}

    @GameTest(template = "empty")
    public static void placesNewestFirstAndNotedOnce(GameTestHelper helper) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), READER);
        CompoundTag data = player.getPersistentData();
        data.remove(LedgerPlaces.KEY);
        data.remove(LedgerPlaces.LAND);
        data.remove(LedgerPlaces.KNOWN);
        put(player, LedgerPlaces.KEY, "a", "Harrow Observatory", "observatory", 2);
        put(player, LedgerPlaces.KEY, "b", "Ancient city of Vel", "minecraft:ancient_city", 9);
        put(player, LedgerPlaces.LAND, "region:0,0,0", "Hazelwynd Fell", "region/fells", 5);

        List<LedgerPlaces.Place> places = LedgerPlaces.of(player);
        if (places.size() != 3 || !places.get(0).name().equals("Ancient city of Vel")
                || !places.get(1).kind().equals("region/fells") || places.get(2).day() != 2) {
            helper.fail("Buildings and land should list together, newest first, got " + places);
            return;
        }
        if (!LedgerPlaces.read(LedgerPlaces.write(player)).equals(places)) {
            helper.fail("The page packet should carry the places unchanged");
            return;
        }
        if (LedgerPlaces.watch(player)) {
            helper.fail("Places known before the Ledger first looked should not be noted");
            return;
        }
        put(player, LedgerPlaces.LAND, "site:96,-32", "Hazel Tor", "site/tor", 11);
        if (!LedgerPlaces.watch(player)) {
            helper.fail("A newly discovered place should be noted in the Ledger");
            return;
        }
        if (LedgerPlaces.watch(player)) {
            helper.fail("A place should be noted only once");
            return;
        }
        // A place below keeps its dimension (#2760): the record's "dim", through the page packet; none means the overworld.
        put(player, LedgerPlaces.KEY, "village@undergarden:undergarden@1", "Deephollow", "village", 12);
        player.getPersistentData().getCompound(LedgerPlaces.KEY).getCompound("village@undergarden:undergarden@1")
                .putString(LedgerPlaces.DIM, "undergarden:undergarden");
        List<LedgerPlaces.Place> now = LedgerPlaces.of(player);
        LedgerPlaces.Place below = now.get(0);
        if (!below.name().equals("Deephollow") || below.isIn(Level.OVERWORLD)
                || !below.level().location().toString().equals("undergarden:undergarden") || !now.get(1).isIn(Level.OVERWORLD)) {
            helper.fail("A place should keep its dimension, the overworld when it names none, got " + now);
            return;
        }
        // A region's recommended levels (#2843): the record's lo and hi, through the page packet.
        CompoundTag fell = player.getPersistentData().getCompound(LedgerPlaces.LAND).getCompound("region:0,0,0");
        fell.putInt("lo", 50);
        fell.putInt("hi", 200);
        now = LedgerPlaces.of(player);
        LedgerPlaces.Place region = now.stream().filter(p -> p.kind().equals("region/fells")).findFirst().orElseThrow();
        if (!region.hasLevels() || region.lo() != 50 || region.hi() != 200 || !region.levels().equals("50\u2013200")) {
            helper.fail("A region should carry its recommended levels, got " + region);
            return;
        }
        if (now.stream().anyMatch(p -> p.kind().equals("observatory") && p.hasLevels())) {
            helper.fail("An overworld place with no levels on its record should show none");
            return;
        }
        if (!LedgerPlaces.read(LedgerPlaces.write(player)).equals(now)) helper.fail("The page packet should carry each place's dimension");
        else helper.succeed();
    }

    /** #2766: a dimension named inside a line is not a title: "Village in the Undergarden", never "in The Undergarden". */
    @GameTest(template = "empty")
    public static void aDimensionInALineIsLowered(GameTestHelper helper) {
        for (String dim : List.of("undergarden:undergarden", "minecraft:the_nether", "exile_scp:the_quiet")) {
            String in = com.cybersicilian.exile_core.geo.GeoText.dimensionInLine(dim).getString();
            helper.assertFalse(in.isEmpty() || in.startsWith("The "), "a dimension reads as a title mid-line: " + dim + " -> " + in);
        }
        helper.assertTrue(com.cybersicilian.exile_core.geo.GeoText.dimensionInLine("exile_scp:the_quiet").getString().equals("the Quiet"),
                "a dimension's path in words does not lower its \"The\"");
        helper.succeed();
    }

    /** The shape LandmarkDiscovery.record and PlaceDiscovery write. */
    private static void put(ServerPlayer player, String record, String key, String name, String kind, long day) {
        CompoundTag all = player.getPersistentData().getCompound(record);
        CompoundTag e = new CompoundTag();
        e.putString("name", name);
        e.putString("kind", kind);
        e.putInt("x", 100);
        e.putInt("y", 70);
        e.putInt("z", -40);
        e.putLong("day", day);
        all.put(key, e);
        player.getPersistentData().put(record, all);
    }
}
