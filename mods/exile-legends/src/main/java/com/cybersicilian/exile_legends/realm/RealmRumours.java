package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.cue.Words;
import com.cybersicilian.exile_core.ledger.LedgerPlaces;
import com.cybersicilian.exile_legends.chronicle.Chronicle;
import com.cybersicilian.exile_legends.factions.CoreFactionHooks;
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
 *
 * <p>Core faction powers (#3306): Friends of the Watch ({@code great_glass}) hear archive stories from twice the reach;
 * Keepers of the Charts ({@code rumour_letters}) and the Provost's Voice ({@code provost_voice}) receive unheard realm
 * news by sealed letter; Vigil Kneelers ({@code cells_open}), Keepers ({@code cell_letters}), Bells
 * ({@code ringer_books}) and the Ringer ({@code ringer}) receive hidden stories and archive pages by letter.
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
        return heard(player, town, teller, REACH, e -> e.kind().startsWith("realm.") && e.dated() >= 0
                && e.dated() >= today - FRESH && e.args().containsKey("line")).map(e -> {
            String place = e.args().getOrDefault("place", "");
            int n = place.isEmpty() ? 1 : 1 + (int) Math.floorMod(teller + e.id(), 3);
            return Component.translatable("exile_legends.talk.rumour." + n, e.args().get("line"), place);
        });
    }

    /**
     * An old story told round the town (#1658): what the world was fleshed out with near it, a site's dead, a figure's
     * secret, a survivor to ask after, an heirloom's name, as the Chronicle keeps it; empty when none is new to them.
     * Friends of the Watch ({@code great_glass}) draw from twice the reach; Vigil Kneelers ({@code cells_open}) hear
     * figure and site secrets first.
     */
    public static Optional<Component> story(ServerPlayer player, BlockPos town, long teller) {
        double reach = CoreFactionHooks.has(player, CoreFactionHooks.GREAT_GLASS) ? 2.0 * REACH : REACH;
        if (CoreFactionHooks.has(player, CoreFactionHooks.CELLS_OPEN)) {
            Optional<Chronicle.Entry> secret = heard(player, town, teller, reach,
                    e -> (e.kind().equals("story.figure") || e.kind().equals("story.site"))
                            && !e.args().getOrDefault("rumour", "").isEmpty());
            if (secret.isPresent()) return secret.map(e -> Component.literal(e.args().get("rumour")));
        }
        return heard(player, town, teller, reach, e -> e.kind().startsWith("story.")
                && !e.args().getOrDefault("rumour", "").isEmpty())
                .map(e -> Component.literal(e.args().get("rumour")));
    }

    /**
     * Starwatch Keeper of the Charts ({@code rumour_letters}) / Provost's Voice ({@code provost_voice}): sends one
     * unheard realm rumour as a sealed letter into the player's pack and pins its place. Returns true when sent.
     */
    public static boolean mail(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null || !CoreFactionHooks.has(player, CoreFactionHooks.RUMOUR_LETTERS)) return false;
        boolean provost = CoreFactionHooks.has(player, CoreFactionHooks.PROVOST_VOICE);
        double reach = provost ? Double.POSITIVE_INFINITY : 2.0 * REACH;
        long today = WorldCalendar.today(server);
        BlockPos from = player.blockPosition();
        Optional<Chronicle.Entry> entry = heard(player, from, today, reach, e -> e.kind().startsWith("realm.")
                && e.dated() >= 0 && e.dated() >= today - FRESH && e.args().containsKey("line"));
        if (entry.isEmpty() && provost) {
            entry = heard(player, from, today, reach,
                    e -> e.kind().startsWith("story.") && !e.args().getOrDefault("line", "").isEmpty());
        }
        if (entry.isEmpty()) return false;
        Chronicle.Entry e = entry.get();
        String place = e.args().getOrDefault("place", "");
        String line = e.args().getOrDefault("line", e.args().getOrDefault("rumour", ""));
        Component body = place.isEmpty() ? Component.literal(line)
                : Component.translatable("exile_legends.core_faction.letter.rumour.body", place, line);
        Words.letter(player, Component.translatable("exile_legends.core_faction.letter.rumour.title").getString(),
                Component.translatable("exile_legends.core_faction.letter.rumour.from").getString(), body);
        return true;
    }

    /**
     * Vigil Keeper of a Cell ({@code cell_letters}) / Ringer ({@code ringer}): sends one unheard figure or site secret
     * as a sealed cell dispatch and pins its place. Returns true when sent.
     */
    public static boolean mailCell(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null || !CoreFactionHooks.has(player, CoreFactionHooks.CELL_LETTERS)) return false;
        double reach = CoreFactionHooks.has(player, CoreFactionHooks.RINGER) ? Double.POSITIVE_INFINITY : 2.0 * REACH;
        long today = WorldCalendar.today(server);
        Optional<Chronicle.Entry> entry = heard(player, player.blockPosition(), today, reach,
                e -> e.kind().startsWith("story.") && !e.args().getOrDefault("rumour", "").isEmpty());
        if (entry.isEmpty()) return false;
        Chronicle.Entry e = entry.get();
        String place = e.args().getOrDefault("place", "");
        String rumour = e.args().getOrDefault("rumour", "");
        Component body = place.isEmpty() ? Component.literal(rumour)
                : Component.translatable("exile_legends.core_faction.letter.cell.body", place, rumour);
        Words.letter(player, Component.translatable("exile_legends.core_faction.letter.cell.title").getString(),
                Component.translatable("exile_legends.core_faction.letter.cell.from").getString(), body);
        return true;
    }

    /**
     * Vigil Bell of the Vigil ({@code ringer_books}): sends one unheard archive page ({@code story.page}) as a sealed
     * copy from the Ringer's books and pins its place. Returns true when sent.
     */
    public static boolean mailRingerBook(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null || !CoreFactionHooks.has(player, CoreFactionHooks.RINGER_BOOKS)) return false;
        long today = WorldCalendar.today(server);
        Optional<Chronicle.Entry> entry = heard(player, player.blockPosition(), today, Double.POSITIVE_INFINITY,
                e -> e.kind().equals("story.page") && !e.args().getOrDefault("line", "").isEmpty());
        if (entry.isEmpty()) return false;
        Chronicle.Entry e = entry.get();
        String place = e.args().getOrDefault("place", "");
        String text = e.args().getOrDefault("line", "");
        Component body = place.isEmpty() ? Component.literal(text)
                : Component.translatable("exile_legends.core_faction.letter.ringer.body", place, text);
        Words.letter(player, Component.translatable("exile_legends.core_faction.letter.ringer.title").getString(),
                Component.translatable("exile_legends.core_faction.letter.ringer.from").getString(), body);
        return true;
    }

    /** The nearest unheard entries the filter keeps, one of them by the teller; hearing it pins its place. */
    private static Optional<Chronicle.Entry> heard(ServerPlayer player, BlockPos town, long teller, double maxReach,
                                                   Predicate<Chronicle.Entry> about) {
        MinecraftServer server = player.getServer();
        if (server == null) return Optional.empty();
        CompoundTag places = player.getPersistentData().getCompound(LedgerPlaces.KEY);
        String dimension = player.serverLevel().dimension().location().toString();
        double reachSq = Double.isInfinite(maxReach) ? Double.POSITIVE_INFINITY : maxReach * maxReach;
        List<Chronicle.Entry> fresh = ChronicleData.get(server).chronicle
                .page(e -> about.test(e) && !places.contains(key(e))
                        && (Double.isInfinite(reachSq) || e.distanceSq(dimension, town.getX(), town.getZ()) <= reachSq), 0, 64).stream()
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
