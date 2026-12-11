package com.cybersicilian.exile_command.post;

import com.cybersicilian.exile_command.compat.CommonsTownView;
import com.cybersicilian.exile_command.compat.CoreWork;
import com.cybersicilian.exile_command.net.TownView;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_command.role.Task;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/**
 * The town layer's readout (#2440): every work station round the post, with the hand working it and how it stands
 * (worked, short of inputs, idle), and from Commons the town's typed rooms and figures. Stations are found by a scan
 * round the post ({@link #REACH} across, {@link #HEIGHT} up and down), kept for {@link #KEEP} ticks per post; the hands
 * are the units near the post that a WORK order put on a station, or that work it for their own trade (#2467).
 */
public final class TownReadout {
    static final int REACH = 32, HEIGHT = 8, KEEP = 200;

    private record Key(ResourceKey<Level> dimension, BlockPos post) {}
    private record Scan(long tick, List<BlockPos> stations) {}

    private static final Map<Key, Scan> SCANS = new HashMap<>();

    private TownReadout() {}

    public static TownView view(ServerLevel level, Sessions.Session s, List<PathfinderMob> near) {
        return view(level, s.post(), Math.min(REACH, s.range()), near);
    }

    /** The readout round {@code post}, stations within {@code reach} across. */
    public static TownView view(ServerLevel level, BlockPos post, int reach, List<PathfinderMob> near) {
        Map<BlockPos, PathfinderMob> hands = new HashMap<>();
        for (PathfinderMob m : near) Roles.station(m).ifPresent(at -> hands.putIfAbsent(at, m));
        Map<java.util.UUID, PathfinderMob> byId = new HashMap<>();
        for (PathfinderMob m : near) byId.put(m.getUUID(), m);
        List<TownView.Station> stations = new ArrayList<>();
        for (BlockPos at : stations(level, post, reach)) {
            PathfinderMob hand = hands.get(at);   // a WORK order's hand, else a tradesperson at their own trade (#2467)
            if (hand == null) hand = com.cybersicilian.exile_command.role.work.TradeStations.holder(level, at).map(byId::get).orElse(null);
            TownView.State state = hand == null ? TownView.State.IDLE
                    : Roles.task(hand) == Task.WAITING_FOR_MATERIALS ? TownView.State.SHORT : TownView.State.WORKED;
            stations.add(new TownView.Station(at, hand == null ? -1 : hand.getId(), state));
        }
        Optional<CommonsTownView.Part> commons = ModList.get().isLoaded("exile_commons") ? CommonsTownView.of(level, post) : Optional.empty();
        return new TownView(List.copyOf(stations), commons.map(CommonsTownView.Part::rooms).orElse(List.of()),
                commons.map(CommonsTownView.Part::figures).orElse(TownView.Figures.NONE),
                commons.map(CommonsTownView.Part::goods).orElse(List.of()));
    }

    private static List<BlockPos> stations(ServerLevel level, BlockPos post, int reach) {
        if (!CoreWork.loaded()) return List.of();
        long now = level.getGameTime();
        Key key = new Key(level.dimension(), post.immutable());
        Scan scan = SCANS.get(key);
        if (scan != null && now >= scan.tick() && now - scan.tick() < KEEP) return scan.stations();
        List<BlockPos> out = new ArrayList<>();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = -reach; x <= reach; x++) {
            for (int z = -reach; z <= reach; z++) {
                m.set(post.getX() + x, post.getY(), post.getZ() + z);
                if (!level.hasChunkAt(m)) continue;
                for (int y = -HEIGHT; y <= HEIGHT; y++) {
                    m.setY(post.getY() + y);
                    if (CoreWork.isStation(level, m)) out.add(m.immutable());
                }
            }
        }
        SCANS.put(key, new Scan(now, List.copyOf(out)));
        return List.copyOf(out);
    }
}
