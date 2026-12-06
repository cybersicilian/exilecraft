package com.cybersicilian.exile_legends.realm.toll;

import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.trade.TollPost;
import com.cybersicilian.exile_commons.town.Route;
import com.cybersicilian.exile_commons.town.Transport;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.realm.RealmBorders;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The realms raise their toll posts (#1914): on each town road that crosses from one realm into another, a post
 * where it crosses ({@link TollPost#crossing}, read along the road's {@link Route} on the history's lands), its boom
 * across the road. Checked once a minute in the overworld; a post goes up when its place is loaded, and goes up again
 * a day after someone tears it down. Where a road crosses is read again each day, as realms win and lose land.
 */
final class RealmTollPosts {
    static final int EVERY = 1200;
    static final long DAY = 24_000;
    /** Per link: the route it was read on, when, and where its post stands (null: the road crosses no border). */
    private static final Map<String, Plan> PLANS = new HashMap<>();

    private record Plan(Route route, long read, @Nullable Site site) {}

    /** Where a post stands: the road's middle at the crossing, the way the boom runs, and the lands either side. */
    record Site(int x, int z, Direction facing, LandId behind, LandId ahead) {}

    private RealmTollPosts() {}

    static void onTick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (server.getTickCount() % EVERY != 0 || !RealmBorders.ready(server)) return;
        ServerLevel level = server.overworld();
        long now = level.getGameTime();
        SettlementData towns = SettlementData.get(server);
        Raised raised = Raised.get(server);
        String overworld = Level.OVERWORLD.location().toString();
        for (Transport.Link link : towns.links()) {
            if (link.route == null || towns.town(link.a).filter(t -> t.dimension.equals(overworld)).isEmpty()) continue;
            String key = link.a + "|" + link.b;
            Plan plan = PLANS.get(key);
            if (plan == null || plan.route != link.route || now - plan.read > DAY) {
                plan = new Plan(link.route, now, site(level, link.route));
                PLANS.put(key, plan);
            }
            if (plan.site != null) tend(level, raised, key, plan.site, now);
        }
    }

    static void onStopped(ServerStoppedEvent e) {
        PLANS.clear();
    }

    /** Where a road crosses into another realm, read on its points in walking order; null when it crosses none. */
    static @Nullable Site site(ServerLevel level, Route route) {
        List<LandId> lands = new ArrayList<>(route.size());
        List<String> realms = new ArrayList<>(route.size());
        for (int i = 0; i < route.size(); i++) {
            Optional<LandId> land = RealmBorders.landAt(level, new BlockPos(route.x(i), level.getSeaLevel(), route.z(i)));
            lands.add(land.orElse(null));
            realms.add(land.flatMap(l -> RealmBorders.realm(level.getServer(), l)).orElse(null));
        }
        int i = TollPost.crossing(realms);
        if (i < 1) return null;
        int j = i - 1;
        while (j > 0 && realms.get(j) == null) j--;
        int[] ax = TollPost.axis(route.x(i) - route.x(i - 1), route.z(i) - route.z(i - 1));
        Direction ahead = Direction.fromDelta(ax[0], 0, ax[1]);
        return new Site((route.x(i - 1) + route.x(i)) / 2, (route.z(i - 1) + route.z(i)) / 2, ahead.getClockWise(),
                lands.get(j), lands.get(i));
    }

    /** Keeps a link's post standing: raised once its place is loaded, and again a day after it was torn down. */
    private static void tend(ServerLevel level, Raised raised, String key, Site site, long now) {
        Raised.Post known = raised.posts.get(key);
        if (known != null) {
            if (!level.isLoaded(known.pos)) return;
            if (level.getBlockState(known.pos).getBlock() instanceof TollPostBlock || now - known.at < DAY) return;
        }
        BlockPos post = raise(level, site);
        if (post == null) return;
        raised.posts.put(key, new Raised.Post(post, now));
        raised.setDirty();
    }

    /**
     * Raises a post at a site, beside the road on whichever side has ground level with it, its boom across the road at
     * the road's height; null when the place isn't loaded or neither side will take it.
     */
    static @Nullable BlockPos raise(ServerLevel level, Site site) {
        Site use = site;
        BlockPos at = spot(level, use);
        if (at == null) {
            use = new Site(site.x(), site.z(), site.facing().getOpposite(), site.ahead(), site.behind());
            at = spot(level, use);
        }
        if (at == null) return null;
        BlockState state = TollInit.POST.get().defaultBlockState().setValue(TollPostBlock.FACING, use.facing());
        level.setBlock(at, state, Block.UPDATE_ALL);
        if (!(level.getBlockEntity(at) instanceof TollPostEntity post)) return null;
        post.raise(level, use.behind(), use.ahead());
        return at;
    }

    /** The post's cell for a site: at the road's height, free, on ground. */
    private static @Nullable BlockPos spot(ServerLevel level, Site site) {
        BlockPos mid = new BlockPos(site.x(), level.getSeaLevel(), site.z());
        BlockPos column = mid.relative(site.facing().getOpposite(), TollPost.HALF_BOOM + 1);
        if (!level.isLoaded(column)) return null;
        for (BlockPos p : TollPostEntity.boom(column, site.facing())) if (!level.isLoaded(p)) return null;
        BlockPos at = column.atY(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, mid.getX(), mid.getZ()));
        if (!level.getBlockState(at).canBeReplaced() || level.getBlockState(at.below()).canBeReplaced()) return null;
        return at;
    }

    /** The posts the realms raised, by link, and when: so a torn-down post waits a day to go up again. */
    static final class Raised extends SavedData {
        static final String NAME = "exile_legends_toll_posts";

        record Post(BlockPos pos, long at) {}

        final Map<String, Post> posts = new HashMap<>();

        static Raised get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(
                    new SavedData.Factory<>(Raised::new, Raised::load, null), NAME);
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            CompoundTag list = new CompoundTag();
            posts.forEach((k, p) -> {
                CompoundTag c = new CompoundTag();
                c.putLong("pos", p.pos.asLong());
                c.putLong("at", p.at);
                list.put(k, c);
            });
            tag.put("posts", list);
            return tag;
        }

        private static Raised load(CompoundTag tag, HolderLookup.Provider registries) {
            Raised r = new Raised();
            CompoundTag list = tag.getCompound("posts");
            for (String k : list.getAllKeys()) {
                CompoundTag c = list.getCompound(k);
                r.posts.put(k, new Post(BlockPos.of(c.getLong("pos")), c.getLong("at")));
            }
            return r;
        }
    }
}
