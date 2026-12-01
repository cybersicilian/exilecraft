package com.cybersicilian.exile_core.ledger;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Places page reads Exile Wilderness' landmark and land records by their keys alone (#348): buildings and land
 * together, newest first, the same through the page packet, and each new discovery noted once (none for the places already known when the Ledger first looks).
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
        if (LedgerPlaces.watch(player)) helper.fail("A place should be noted only once");
        else helper.succeed();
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
