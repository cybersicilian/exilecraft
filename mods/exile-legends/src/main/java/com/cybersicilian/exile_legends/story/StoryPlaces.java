package com.cybersicilian.exile_legends.story;

import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.realm.world.LandSurvey;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.StoryWorld;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.delve.DelvePlots;
import com.cybersicilian.exile_legends.realm.RealmData;
import com.cybersicilian.exile_legends.realm.RealmStory;
import com.cybersicilian.exile_legends.realm.RealmTrade;
import java.util.Comparator;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Where the ledger's things are on the map (docs/exile-ai.md § Places in the story, #1660): a land is the land itself
 * (a player is there while they stand anywhere in it); a site is where the survey put it, and its delve's inside; a
 * town, a house and a person are the court of their land (the town that stands there, else the seat the history left,
 * else the land's middle); an heirloom lies in the site it was lost in, else where it was lost, else with its holder;
 * a beast is at its lair. Every questline's places are pinned and tested through here, so the atlas, the Journal and
 * the objectives agree.
 */
public final class StoryPlaces {
    /** Blocks from a site's spot within which a player is at it. */
    static final double SITE = 48;
    /** Blocks from a court within which a player is in the town. */
    static final double COURT = 96;

    private StoryPlaces() {}

    /**
     * A place on the overworld's map.
     *
     * @param range blocks from the spot within which a player is there; 0 for a whole land
     * @param land  the land, when the place is the land itself or lies in one
     * @param site  the site, when the place is one: its delve's inside is the place too
     */
    public record Place(int x, int z, double range, Optional<LandId> land, OptionalInt site, String name) {
        public BlockPos pin(ServerLevel overworld) {
            return new BlockPos(x, overworld.getSeaLevel(), z);
        }

        /** The ground at the spot, for someone to stand on. */
        public BlockPos ground(ServerLevel overworld) {
            return new BlockPos(x, overworld.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        }

        public double distance(double px, double pz) {
            return Math.hypot(px - x, pz - z);
        }
    }

    /** Where a ref is; empty when the ledger no longer holds it or the map has no place for it. */
    public static Optional<Place> of(MinecraftServer server, StoryWorld w, Ref r) {
        return switch (r) {
            case Ref.LandRef l -> land(server, w, l.id());
            case Ref.SiteRef s -> w.site(s.id()).flatMap(x -> site(server, w, x));
            case Ref.ArtifactRef a -> w.artifact(a.id()).flatMap(x -> heirloom(server, w, x));
            case Ref.BeastRef b -> w.beast(b.id()).flatMap(x -> w.site(x.lair()).flatMap(l -> site(server, w, l))
                    .or(() -> land(server, w, x.land())));
            default -> w.landOf(r).flatMap(l -> court(server, w, l));
        };
    }

    /** A whole land, pinned at its middle. */
    public static Optional<Place> land(MinecraftServer server, StoryWorld w, LandId land) {
        return RealmStory.middle(server, land).map(m -> new Place(m.x(), m.z(), 0, Optional.of(land), OptionalInt.empty(),
                w.land(land).map(Land::name).orElse("")));
    }

    /** A site where the survey put it. */
    public static Optional<Place> site(MinecraftServer server, StoryWorld w, Site site) {
        Optional<LandSurvey.Spot> at = RealmData.spot(server, site);
        String name = RealmData.siteAccount(server, site.id().v()).map(a -> a.name()).filter(n -> !n.isBlank())
                .orElseGet(() -> w.land(site.land()).map(Land::name).orElse(""));
        return at.map(s -> new Place(s.x(), s.z(), SITE, Optional.of(site.land()), OptionalInt.of(site.id().v()), name));
    }

    /** The court of a land: the town that stands in it, else the seat the history left there, else its middle. */
    public static Optional<Place> court(MinecraftServer server, StoryWorld w, LandId land) {
        String name = w.land(land).map(Land::name).orElse("");
        Optional<SettlementData.Town> town = town(server, land);
        if (town.isPresent()) {
            BlockPos c = town.get().center;
            return Optional.of(new Place(c.getX(), c.getZ(), COURT, Optional.of(land), OptionalInt.empty(),
                    town.get().settlement.name));
        }
        Optional<Site> seat = RealmData.sites(server).stream()
                .filter(s -> s.land().equals(land) && s.fell().isEmpty()
                        && (s.kind() == Site.Kind.SEAT || s.kind() == Site.Kind.HAMLET))
                .min(Comparator.comparing((Site s) -> s.kind() != Site.Kind.SEAT).thenComparing(Site::id));
        Optional<LandSurvey.Spot> at = seat.flatMap(s -> RealmData.spot(server, s)).or(() -> RealmStory.middle(server, land));
        return at.map(s -> new Place(s.x(), s.z(), COURT, Optional.of(land), OptionalInt.empty(), name));
    }

    /** The town that stands in a land (the first founded, where there are several). */
    public static Optional<SettlementData.Town> town(MinecraftServer server, LandId land) {
        String overworld = Level.OVERWORLD.location().toString();
        return java.util.stream.StreamSupport.stream(SettlementData.get(server).towns().spliterator(), false)
                .filter(t -> t.dimension.equals(overworld))
                .filter(t -> RealmTrade.land(server, t.settlement.id).filter(land::equals).isPresent())
                .min(Comparator.comparing(t -> t.settlement.id));
    }

    /** An heirloom: the site it was lost in, else the land it was lost at, else its holder's court. */
    private static Optional<Place> heirloom(MinecraftServer server, StoryWorld w, Artifact a) {
        Optional<Place> in = a.lostIn().flatMap(w::site).flatMap(s -> site(server, w, s));
        if (in.isPresent()) return in;
        if (a.lostAt().isPresent()) {
            return RealmStory.middle(server, a.lostAt().get()).map(m -> new Place(m.x(), m.z(), SITE, a.lostAt(),
                    OptionalInt.empty(), w.land(a.lostAt().get()).map(Land::name).orElse("")));
        }
        return a.holder().map(w::home).flatMap(l -> court(server, w, l));
    }

    /** Whether a player is at a place: within its range, anywhere in its land, or inside its site's delve. */
    public static boolean at(ServerPlayer p, Place place) {
        ServerLevel level = p.serverLevel();
        if (place.site().isPresent() && DelvePlots.inside(level)) {
            OptionalInt in = DelvePlots.siteAt(level, p.blockPosition());
            return in.isPresent() && in.getAsInt() == place.site().getAsInt();
        }
        if (level.dimension() != Level.OVERWORLD) return false;
        if (place.range() > 0) return place.distance(p.getX(), p.getZ()) <= place.range();
        return place.land().isPresent() && RealmTrade.landAt(p.server, level, p.blockPosition())
                .filter(l -> l.id().equals(place.land().get())).isPresent();
    }

    /** How far a player is from a place's spot on the overworld; far beyond reckoning from any other dimension. */
    public static double away(ServerPlayer p, Place place) {
        return p.serverLevel().dimension() == Level.OVERWORLD ? place.distance(p.getX(), p.getZ()) : Double.MAX_VALUE;
    }
}
