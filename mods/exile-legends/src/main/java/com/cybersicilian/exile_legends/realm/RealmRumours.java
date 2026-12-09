package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.ledger.LedgerPlaces;
import com.cybersicilian.exile_legends.chronicle.Chronicle;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Rumours (docs/realms.md R6): what the world turn told lately, off-screen and near a town, as its townsfolk tell it.
 * The nearest and newest a player hasn't heard come first, and hearing one pins its place among the player's places
 * (the record the Ledger, maps and the atlas read, {@link LedgerPlaces#KEY}), so the world turn sends players somewhere.
 */
public final class RealmRumours {
    /** How far word travels to a town, in blocks: a realm's lands are a few hundred across. */
    private static final int REACH = 3_000;
    /** How old news may be, in calendar days: two seasons. */
    private static final long FRESH = 84;
    /** Rumours a town knows of at once; each townsperson tells one of them. */
    private static final int KNOWN = 3;
    private static final String KIND = "rumour";

    private RealmRumours() {}

    /** A rumour for {@code player} from the townsperson {@code teller} of a town at {@code town}; empty when none is new. */
    public static Optional<Component> tell(ServerPlayer player, BlockPos town, long teller) {
        MinecraftServer server = player.getServer();
        if (server == null) return Optional.empty();
        long today = WorldCalendar.today(server);
        return heard(player, town, teller, e -> e.kind().startsWith("realm.") && e.dated() >= 0 && e.dated() >= today - FRESH
                && e.args().containsKey("line")).map(e -> {
            String place = e.args().getOrDefault("place", "");
            int n = place.isEmpty() ? 1 : 1 + (int) Math.floorMod(teller + e.id(), 3);
            return Component.translatable("exile_legends.talk.rumour." + n, e.args().get("line"), place);
        });
    }

    /**
     * An old story told round the town (#1658): what the world was fleshed out with near it, a site's dead, a figure's
     * secret, a survivor to ask after, an heirloom's name, as the Chronicle keeps it; empty when none is new to them.
     */
    public static Optional<Component> story(ServerPlayer player, BlockPos town, long teller) {
        return heard(player, town, teller, e -> e.kind().startsWith("story.") && !e.args().getOrDefault("rumour", "").isEmpty())
                .map(e -> Component.literal(e.args().get("rumour")));
    }

    /** The nearest unheard entries the filter keeps, one of them by the teller; hearing it pins its place. */
    private static Optional<Chronicle.Entry> heard(ServerPlayer player, BlockPos town, long teller, Predicate<Chronicle.Entry> about) {
        MinecraftServer server = player.getServer();
        if (server == null) return Optional.empty();
        CompoundTag places = player.getPersistentData().getCompound(LedgerPlaces.KEY);
        String dimension = player.serverLevel().dimension().location().toString();
        double reach = (double) REACH * REACH;
        List<Chronicle.Entry> fresh = ChronicleData.get(server).chronicle
                .page(e -> about.test(e) && !places.contains(key(e))
                        && e.distanceSq(dimension, town.getX(), town.getZ()) <= reach, 0, 64).stream()
                .sorted(Comparator.comparingDouble(e -> e.distanceSq(dimension, town.getX(), town.getZ())))
                .limit(KNOWN).toList();
        if (fresh.isEmpty()) return Optional.empty();
        Chronicle.Entry e = fresh.get((int) Math.floorMod(teller, fresh.size()));
        pin(player, places, e, e.args().getOrDefault("place", ""));
        return Optional.of(e);
    }

    private static String key(Chronicle.Entry e) {
        return KIND + ":" + e.id();
    }

    private static void pin(ServerPlayer player, CompoundTag places, Chronicle.Entry e, String place) {
        CompoundTag pin = new CompoundTag();
        pin.putString("name", place.isEmpty() ? "Rumoured place" : place);
        pin.putString("kind", KIND);
        pin.putInt("x", e.x());
        pin.putInt("y", e.y());
        pin.putInt("z", e.z());
        pin.putLong("day", player.level().getDayTime() / 24_000L);
        if (player.level().dimension() != net.minecraft.world.level.Level.OVERWORLD) { // heard in this dimension, its x and z (#2760)
            pin.putString(LedgerPlaces.DIM, player.level().dimension().location().toString());
        }
        places.put(key(e), pin);
        player.getPersistentData().put(LedgerPlaces.KEY, places);
    }
}
