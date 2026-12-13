package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.realm.calc.Arms;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.trade.TollPost;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Route;
import com.cybersicilian.exile_commons.town.Transport;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The holdings tree in the world (docs/realms.md R1, #1420): a boundary stone beside each town road where it passes
 * from one barony's land into the next, naming the lands either side, and the banner of the house that holds a seat
 * hung in the hall of the town that stands on it. Both are vanilla blocks: a stone of chiseled brick with a waxed
 * sign toward the road, and a wall banner in the house's arms ({@link Arms}, as the toll posts and the atlas wear them).
 *
 * <p>Tended once a minute in the overworld, as the toll posts are ({@code toll/RealmTollPosts}). A stone goes up when
 * its place is loaded and again a day after it is torn down. A banner is hung once; taken down, it stays down until
 * the seat changes hands, when the new house's arms go up. Nothing is placed without a history.
 */
final class RealmMarks {
    static final int EVERY = 1200;
    /** Offset from the toll posts' tick, so the two don't read the roads on the same tick. */
    static final int PHASE = 600;
    static final long DAY = 24_000;
    /** How far to the side of the road's middle a stone stands. */
    static final int ASIDE = TollPost.HALF_BOOM + 1;

    /** Per link: the route its stones were read on, when, and where they stand. */
    private static final Map<String, Plan> PLANS = new HashMap<>();

    private record Plan(Route route, long read, List<Stone> stones) {}

    /** Where a stone stands: the road's middle at the crossing, the way the road runs on, and the lands either side. */
    record Stone(int x, int z, Direction ahead, LandId behind, LandId next) {}

    private RealmMarks() {}

    static void onTick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (server.getTickCount() % EVERY != PHASE) return;
        Optional<Index> ix = RealmTrade.index(server);
        if (ix.isEmpty()) return;
        ServerLevel level = server.overworld();
        long now = level.getGameTime();
        SettlementData towns = SettlementData.get(server);
        Raised raised = Raised.get(server);
        String overworld = Level.OVERWORLD.location().toString();
        Map<LandId, String> names = new HashMap<>();
        for (Land l : ix.get().w.lands()) names.put(l.id(), l.name());
        for (Transport.Link link : towns.links()) {
            if (link.route == null || towns.town(link.a).filter(t -> t.dimension.equals(overworld)).isEmpty()) continue;
            String key = link.a + "|" + link.b;
            Plan plan = PLANS.get(key);
            if (plan == null || plan.route != link.route || now - plan.read > DAY) {
                plan = new Plan(link.route, now, stones(level, link.route));
                PLANS.put(key, plan);
            }
            for (Stone s : plan.stones) tend(level, raised, s, names, now);
        }
        banners(level, ix.get(), towns, raised, overworld);
    }

    static void onStopped(ServerStoppedEvent e) {
        PLANS.clear();
    }

    /** Where a road passes from one land into another, in walking order. */
    static List<Stone> stones(ServerLevel level, Route route) {
        List<LandId> lands = new ArrayList<>(route.size());
        for (int i = 0; i < route.size(); i++) {
            lands.add(RealmBorders.landAt(level, new BlockPos(route.x(i), level.getSeaLevel(), route.z(i))).orElse(null));
        }
        List<Stone> out = new ArrayList<>();
        for (int i : crossings(lands)) {
            int j = i - 1;
            while (j > 0 && lands.get(j) == null) j--;
            int[] ax = TollPost.axis(route.x(i) - route.x(i - 1), route.z(i) - route.z(i - 1));
            if (ax[0] == 0 && ax[1] == 0) continue;
            out.add(new Stone((route.x(i - 1) + route.x(i)) / 2, (route.z(i - 1) + route.z(i)) / 2,
                    Direction.fromDelta(ax[0], 0, ax[1]), lands.get(j), lands.get(i)));
        }
        return out;
    }

    /**
     * The points of a road at which it enters a new land: each index whose land is known and differs from the last
     * known land before it. Points on no surveyed land (water, the wilds between) are passed over. Pure.
     */
    static <T> List<Integer> crossings(List<T> lands) {
        List<Integer> out = new ArrayList<>();
        T last = null;
        for (int i = 0; i < lands.size(); i++) {
            T here = lands.get(i);
            if (here == null) continue;
            if (last != null && !last.equals(here) && i > 0) out.add(i);
            last = here;
        }
        return out;
    }

    private static void tend(ServerLevel level, Raised raised, Stone s, Map<LandId, String> names, long now) {
        String key = s.x() + "," + s.z();
        Raised.Mark known = raised.stones.get(key);
        if (known != null) {
            if (!level.isLoaded(known.pos)) return;
            if (level.getBlockState(known.pos).is(Blocks.CHISELED_STONE_BRICKS) || now - known.at < DAY) return;
        }
        BlockPos at = raise(level, s, names.getOrDefault(s.behind(), ""), names.getOrDefault(s.next(), ""));
        if (at == null) return;
        raised.stones.put(key, new Raised.Mark(at, now));
        raised.setDirty();
    }

    /**
     * Raises a stone beside the road at a crossing, on the right of the way on, else on the left two blocks back (clear
     * of a toll post, which stands on the left); null when the place isn't loaded or neither side has ground for it.
     */
    static @Nullable BlockPos raise(ServerLevel level, Stone s, String behind, String next) {
        BlockPos mid = new BlockPos(s.x(), level.getSeaLevel(), s.z());
        Direction right = s.ahead().getClockWise();
        BlockPos at = ground(level, mid.relative(right, ASIDE));
        Direction toRoad = right.getOpposite();
        if (at == null) {
            at = ground(level, mid.relative(right.getOpposite(), ASIDE).relative(s.ahead().getOpposite(), 2));
            toRoad = right;
        }
        if (at == null) return null;
        return stone(level, at, toRoad, behind, next);
    }

    /** Sets the stone itself: a chiseled block under a slab, its sign toward the road naming the lands. */
    static BlockPos stone(ServerLevel level, BlockPos at, Direction toRoad, String behind, String next) {
        level.setBlock(at, Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), Block.UPDATE_ALL);
        if (level.getBlockState(at.above()).canBeReplaced()) {
            level.setBlock(at.above(), Blocks.STONE_BRICK_SLAB.defaultBlockState(), Block.UPDATE_ALL);
        }
        BlockPos face = at.relative(toRoad);
        if (level.getBlockState(face).canBeReplaced() && level.getFluidState(face).isEmpty()) {
            level.setBlock(face, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, toRoad), Block.UPDATE_ALL);
            if (level.getBlockEntity(face) instanceof SignBlockEntity sign) {
                SignText text = new SignText()
                        .setMessage(0, Component.literal(behind))
                        .setMessage(1, Component.literal("—"))
                        .setMessage(2, Component.literal(next));
                sign.setText(text, true);
                sign.setWaxed(true);
                sign.setChanged();
                level.sendBlockUpdated(face, sign.getBlockState(), sign.getBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        return at;
    }

    /** The stone's cell in a column: on dry ground, free, with room above; null otherwise. */
    private static @Nullable BlockPos ground(ServerLevel level, BlockPos column) {
        if (!level.isLoaded(column)) return null;
        BlockPos at = column.atY(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ()));
        BlockState here = level.getBlockState(at), under = level.getBlockState(at.below());
        if (!here.canBeReplaced() || !level.getFluidState(at).isEmpty()) return null;
        if (under.canBeReplaced() || !level.getFluidState(at.below()).isEmpty()) return null;
        return at;
    }

    /** Hangs each seat's banner in the hall of the town that stands on it. */
    private static void banners(ServerLevel level, Index ix, SettlementData towns, Raised raised, String overworld) {
        Map<LandId, Holding> seated = new HashMap<>();   // the highest title seated on each land
        for (Holding h : ix.s.holdings()) {
            if (h.holder().isEmpty()) continue;
            seated.merge(ix.seat(h), h, (a, b) -> b.rank().compareTo(a.rank()) > 0 ? b : a);
        }
        Map<LandId, SettlementData.Town> halls = new HashMap<>();   // the most-peopled town on each seat's land
        for (SettlementData.Town t : towns.towns()) {
            if (!t.dimension.equals(overworld)) continue;
            Optional<LandId> land = RealmTrade.land(level.getServer(), t.settlement.id);
            if (land.isEmpty() || !seated.containsKey(land.get())) continue;
            halls.merge(land.get(), t, (a, b) -> b.settlement.people.size() > a.settlement.people.size() ? b : a);
        }
        for (Map.Entry<LandId, SettlementData.Town> e : halls.entrySet()) {
            Optional<HouseId> house = ix.houseOf(seated.get(e.getKey()));
            House h = house.map(ix::house).orElse(null);
            if (h == null) continue;
            Arms arms = Arms.of(h.bannerSeed());
            int code = code(arms);
            UUID town = e.getValue().settlement.id;
            Raised.Banner known = raised.banners.get(town);
            if (known != null && known.arms == code) continue;   // hung once; taken down, it stays down
            BlockPos at = known != null && level.isLoaded(known.pos)
                    && level.getBlockState(known.pos).getBlock() instanceof WallBannerBlock ? known.pos : null;
            Direction facing = at == null ? null : level.getBlockState(at).getValue(WallBannerBlock.FACING);
            if (at == null) {
                Spot spot = spot(level, e.getValue());
                if (spot == null) continue;
                at = spot.at;
                facing = spot.facing;
            }
            hang(level, at, facing, arms);
            raised.banners.put(town, new Raised.Banner(at, code));
            raised.setDirty();
        }
    }

    private record Spot(BlockPos at, Direction facing) {}

    /** A place on the hall's wall for a banner: a free cell with a free cell under it and a sturdy wall behind. */
    private static @Nullable Spot spot(ServerLevel level, SettlementData.Town town) {
        List<SettlementData.Town.PlacedRoom> halls = town.placedRooms.stream().filter(r -> {
            RoomType type = RoomType.byId(r.type());
            return type != null && type.is(RoomType.TOWN_HALL);
        }).sorted(Comparator.comparingDouble(r -> r.min().distSqr(town.center))).toList();
        for (SettlementData.Town.PlacedRoom room : halls) {
            if (!level.isLoaded(room.min()) || !level.isLoaded(room.max())) continue;
            int y = Math.min(room.max().getY(), room.min().getY() + 2);
            for (BlockPos p : BlockPos.betweenClosed(room.min().atY(y), room.max().atY(y))) {
                if (!level.getBlockState(p).isAir() || !level.getBlockState(p.below()).isAir()) continue;
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    BlockPos wall = p.relative(d);
                    if (level.getBlockState(wall).isFaceSturdy(level, wall, d.getOpposite())) {
                        return new Spot(p.immutable(), d.getOpposite());
                    }
                }
            }
        }
        return null;
    }

    /** Hangs a wall banner in a house's arms: the field its cloth, the charge its one or two patterns. */
    static void hang(ServerLevel level, BlockPos at, Direction facing, Arms arms) {
        DyeColor field = DyeColor.byId(arms.field()), charge = DyeColor.byId(arms.charge());
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.withDefaultNamespace(field.getName() + "_wall_banner"));
        if (!(block instanceof WallBannerBlock)) return;
        level.setBlock(at, block.defaultBlockState().setValue(WallBannerBlock.FACING, facing), Block.UPDATE_ALL);
        if (!(level.getBlockEntity(at) instanceof BannerBlockEntity banner)) return;
        HolderGetter<BannerPattern> patterns = level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN);
        BannerPatternLayers.Builder layers = new BannerPatternLayers.Builder();
        for (ResourceKey<BannerPattern> p : patterns(arms.division())) layers.addIfRegistered(patterns, p, charge);
        ItemStack cloth = new ItemStack(block);
        cloth.set(DataComponents.BANNER_PATTERNS, layers.build());
        banner.applyComponentsFromItemStack(cloth);
        banner.setChanged();
        level.sendBlockUpdated(at, banner.getBlockState(), banner.getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** The vanilla banner patterns that draw a division's charge. */
    static List<ResourceKey<BannerPattern>> patterns(Arms.Division d) {
        return switch (d) {
            case FESS -> List.of(BannerPatterns.STRIPE_MIDDLE);
            case PALE -> List.of(BannerPatterns.STRIPE_CENTER);
            case CHIEF -> List.of(BannerPatterns.STRIPE_TOP);
            case QUARTERLY -> List.of(BannerPatterns.SQUARE_TOP_LEFT, BannerPatterns.SQUARE_BOTTOM_RIGHT);
            case BORDURE -> List.of(BannerPatterns.BORDER);
            case CROSS -> List.of(BannerPatterns.STRAIGHT_CROSS);
        };
    }

    private static int code(Arms a) {
        return a.field() | a.charge() << 4 | a.division().ordinal() << 8;
    }

    /** The stones and banners the realms raised, and when: so what a player takes down is not put straight back. */
    static final class Raised extends SavedData {
        static final String NAME = "exile_legends_realm_marks";

        record Mark(BlockPos pos, long at) {}

        record Banner(BlockPos pos, int arms) {}

        final Map<String, Mark> stones = new HashMap<>();
        final Map<UUID, Banner> banners = new HashMap<>();

        static Raised get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(
                    new SavedData.Factory<>(Raised::new, Raised::load, null), NAME);
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            CompoundTag s = new CompoundTag();
            stones.forEach((k, m) -> {
                CompoundTag c = new CompoundTag();
                c.putLong("pos", m.pos.asLong());
                c.putLong("at", m.at);
                s.put(k, c);
            });
            tag.put("stones", s);
            CompoundTag b = new CompoundTag();
            banners.forEach((k, m) -> {
                CompoundTag c = new CompoundTag();
                c.putLong("pos", m.pos.asLong());
                c.putInt("arms", m.arms);
                b.put(k.toString(), c);
            });
            tag.put("banners", b);
            return tag;
        }

        private static Raised load(CompoundTag tag, HolderLookup.Provider registries) {
            Raised r = new Raised();
            CompoundTag s = tag.getCompound("stones");
            for (String k : s.getAllKeys()) {
                CompoundTag c = s.getCompound(k);
                r.stones.put(k, new Mark(BlockPos.of(c.getLong("pos")), c.getLong("at")));
            }
            CompoundTag b = tag.getCompound("banners");
            for (String k : b.getAllKeys()) {
                CompoundTag c = b.getCompound(k);
                try {
                    r.banners.put(UUID.fromString(k), new Banner(BlockPos.of(c.getLong("pos")), c.getInt("arms")));
                } catch (IllegalArgumentException ignored) {
                    // a key that is no town id: dropped
                }
            }
            return r;
        }
    }
}
