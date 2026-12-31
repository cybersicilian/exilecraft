package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile.rules.judge.Json;
import com.cybersicilian.exile.rules.realm.codec.Tree;
import com.cybersicilian.exile.rules.story.facts.SiteAccount;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.RealmSites;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * A landmark's single piece. It carries the landmark's identity (its name, and the account of the ledger site it stands
 * for, #1634) so the structure, its lore book, the discovery title and the map all agree. A landmark on no ledger site
 * has no account, and its book names no one (docs/lore-generation.md rule 4).
 */
public final class LandmarkPiece extends StructurePiece implements com.cybersicilian.exile_core.history.SiteHistory.Recorded {
    @Override public Optional<SiteAccount> siteAccount() { return account; }

    final LandmarkKind kind;
    final BlockPos origin;
    final long seed;
    final Direction facing;
    final String name;
    final Optional<SiteAccount> account;

    /**
     * Titles a landmark from where it stands (its region, peak or river; world/places), or returns null to keep its
     * kind's own titles. Given the kind's id, the origin, the landmark's own culture name and a seeded draw.
     */
    public interface Siting {
        String title(String kind, BlockPos origin, String ownName, long draw);
    }

    LandmarkPiece(LandmarkKind kind, BlockPos origin, long seed) {
        this(kind, origin, seed, null, null);
    }

    LandmarkPiece(LandmarkKind kind, BlockPos origin, long seed, Direction fixed) {
        this(kind, origin, seed, fixed, null);
    }

    /** With a fixed facing (the build command; null draws one from the seed, as generation does) and a siting. */
    LandmarkPiece(LandmarkKind kind, BlockPos origin, long seed, Direction fixed, Siting siting) {
        super(Landmarks.PIECE.get(), 0, kind.box(origin));
        this.kind = kind;
        this.origin = origin;
        this.seed = seed;
        RandomSource rnd = RandomSource.create(seed);
        Direction drawn = Direction.Plane.HORIZONTAL.getRandomDirection(rnd);
        this.facing = fixed == null ? drawn : fixed;
        Optional<RealmSites.Placed> site = HistorySeats.site(ExileServices.realmSites(), kind.culture.id(), kind.stands(),
                origin.getX(), origin.getZ());
        this.account = site.flatMap(RealmSites.Placed::account);
        String place = LandmarkNames.name(kind.culture, rnd);
        int title = rnd.nextInt(kind.titles.size());
        String own = String.format(kind.titles.get(title), place);
        // A landmark on a named ledger site bears the name its people gave it (#1634); else an announced landmark takes
        // its title from where it stands, when the world has named geography.
        String ledger = site.map(RealmSites.Placed::name).filter(n -> !n.isEmpty()).map(n -> String.format(kind.titles.get(title), n))
                .orElse(null);
        String sited = ledger != null || siting == null || !kind.announce ? null : siting.title(kind.id, origin, place, seed ^ 0x517EL);
        this.name = ledger != null ? ledger : sited != null ? sited
                : LandmarkNames.claim("landmark:" + kind.id + ":" + origin.getX() + "," + origin.getZ(), own, kind.culture, kind.titles, seed);
    }

    public LandmarkPiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super(Landmarks.PIECE.get(), tag);
        LandmarkKind k = LandmarkKind.byId(tag.getString("kind"));
        this.kind = k == null ? LandmarkKind.OBSERVATORY : k;
        this.origin = BlockPos.of(tag.getLong("origin"));
        this.seed = tag.getLong("seed");
        this.facing = Direction.from2DDataValue(tag.getInt("facing"));
        this.name = tag.getString("name");
        this.account = readAccount(tag.getString("account"));
    }

    private static Optional<SiteAccount> readAccount(String json) {
        if (json.isEmpty()) return Optional.empty();
        try {
            return Optional.of((SiteAccount) Tree.decode(Json.parse(json), SiteAccount.class));
        } catch (RuntimeException ex) {
            ExileWilderness.LOGGER.warn("A landmark's site account could not be read; its book is told without it", ex);
            return Optional.empty();
        }
    }

    /** A landmark's key in the material locality tables: this and its kind's id (#3630). */
    private static final String LOCALITY = "exile_wilderness:landmark/";

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putString("kind", kind.id);
        tag.putLong("origin", origin.asLong());
        tag.putLong("seed", seed);
        tag.putInt("facing", facing.get2DDataValue());
        tag.putString("name", name);
        account.ifPresent(a -> tag.putString("account", Json.write(Tree.encode(a))));
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        // A fresh random from the landmark's own seed: every chunk replays the same decisions and lays its share.
        kind.builder.build(this, new Placer(level, generator, chunkBox, origin, facing).localise(LOCALITY + kind.id),
                RandomSource.create(seed ^ 0x5EEDL));
    }

    /** Builds the whole landmark at once in a live world, on the ground that is really there (the build command). */
    void buildLive(WorldGenLevel level, ChunkGenerator generator) {
        BoundingBox box = getBoundingBox();
        kind.builder.build(this, new Placer(level, generator, Placer.Ground.live(level), box, origin, facing).localise(LOCALITY + kind.id),
                RandomSource.create(seed ^ 0x5EEDL));
    }

    public String name() {
        return name;
    }

    public LandmarkKind kind() {
        return kind;
    }

    public BlockPos origin() {
        return origin;
    }

    /** What its book is written from: its name, the way to the Foundry and how far, and its site's account. */
    LandmarkPages.Story story() {
        long paces = Math.round(Math.hypot(origin.getX(), origin.getZ()) / 100.0) * 100;
        return new LandmarkPages.Story(name, towardFoundry(), paces, account);
    }

    /** The compass direction from here to the Sunken Foundry at (0, 0), for lore that points the way. */
    public String towardFoundry() {
        // Angle of the vector to (0, 0): 0 = south (+z), 90 = east (+x).
        double a = Math.toDegrees(Math.atan2(-origin.getX(), -origin.getZ()));
        String[] dirs = {"south", "south-east", "east", "north-east", "north", "north-west", "west", "south-west"};
        return dirs[Math.floorMod((int) Math.round(a / 45.0), 8)];
    }
}
