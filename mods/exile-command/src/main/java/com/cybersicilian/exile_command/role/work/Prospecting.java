package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile.rules.district.Districts.District;
import com.cybersicilian.exile.rules.district.SearchRing;
import com.cybersicilian.exile_command.compat.CommonsBuilding;
import com.cybersicilian.exile_command.compat.CommonsDistricts;
import com.cybersicilian.exile_command.compat.CommonsRoles.Home;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.compat.CoreRepairs;
import com.cybersicilian.exile_command.role.PlanBook;
import com.cybersicilian.exile_command.compat.CoreTrees;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/** Surveys continue between trips. Search only for unpaid orders, in loaded, unzoned ground of this town.
 * A discovered stand joins the visible woodlot. A loose pickup or exposed face never expands an open pit. */
final class Prospecting {
    private static final int RANGE = 80, COLUMNS = 384, RETRY = 2400;
    private static final Map<District, Prospecting> WORK = new WeakHashMap<>();
    private final Map<Long, Long> refused = new HashMap<>();
    private final SearchRing stands = new SearchRing(RANGE), loose = new SearchRing(RANGE);
    private long nextStand, nextLoose;

    private static Prospecting forLot(District d) { return WORK.computeIfAbsent(d, ignored -> new Prospecting()); }

    static void failed(ServerLevel level, District district, BlockPos p) {
        var dates = forLot(district).refused;
        long now = level.getGameTime();
        dates.values().removeIf(when -> when <= now || when > now + RETRY);
        if (dates.size() >= 128) dates.clear();
        dates.put(p.asLong(), now + RETRY);
    }

    static boolean skip(ServerLevel level, District district, BlockPos p) {
        var record = WORK.get(district);
        if (record == null) return false;
        long until = record.refused.getOrDefault(p.asLong(), 0L);
        return level.getGameTime() < until && until <= level.getGameTime() + RETRY;
    }

    static boolean looking(ServerLevel level, District district) {
        var record = WORK.get(district);
        if (record == null) return false;
        long delta = level.getGameTime() - Math.max(record.nextLoose, record.nextStand);
        return delta >= -20 && delta < 160;
    }

    static boolean detour(ServerLevel level, District district) {
        var record = WORK.get(district);
        if (record == null) return false;
        long now = level.getGameTime();
        return record.refused.values().stream().anyMatch(t -> t > now && t <= now + RETRY);
    }

    static boolean free(ServerLevel level, Home home, BlockPos p) {
        return ground(level, home, p, null);
    }

    private static boolean ground(ServerLevel level, Home home, BlockPos p, District attached) {
        int x = p.getX() - home.hall().getX(), z = p.getZ() - home.hall().getZ();
        if (Math.abs(x) > RANGE || Math.abs(z) > RANGE || x * x + z * z > RANGE * RANGE
                || x * x + z * z < 36 || !level.hasChunkAt(p) || !level.getWorldBorder().isWithinBounds(p)) return false;
        return CommonsRoles.townCenter(level, p).filter(home.hall()::equals).isPresent()
                && CommonsDistricts.at(level, p).filter(d -> d != attached).isEmpty()
                && !CommonsBuilding.protectedGround(level, p) && !CoreRepairs.claimed(level, p)
                && PlanBook.get(level).at(p).isEmpty() && !CoreStores.publicPile(level, p)
                && !level.getBlockState(p).hasBlockEntity();
    }

    static Optional<DistrictJob> nearby(ServerLevel level, Home home, District d, CrewSupply supply,
                                        BlockPos from, int skill, BlockPos stores, boolean loose) {
        if (!supply.camp().camp() || d.paused() || !CommonsBuilding.scouting(level, home.town())) return Optional.empty();
        boolean trees = d.kind == DistrictKind.WOODLOT;
        if (!trees && d.kind != DistrictKind.MINE) return Optional.empty();
        if (loose ? !supply.camp().gather() : trees ? supply.timber().missing() <= 0 || !supply.timber().room()
                : supply.stone().missing() <= 0 || !supply.stone().room() || supply.camp().pick()) return Optional.empty();
        var search = forLot(d);
        long time = level.getGameTime();
        if (time < (loose ? search.nextLoose : search.nextStand)) return Optional.empty();
        if (loose) search.nextLoose = time + 20;
        else search.nextStand = time + 20;
        var ring = loose ? search.loose : search.stands;
        int inspected = 0;
        for (int i = 0; i < COLUMNS; i++) {
            var delta = ring.next();
            var column = home.hall().offset(delta.x(), 0, delta.z());
            if (!level.hasChunkAt(column)) continue;
            var top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (Math.abs(top.getY() - home.hall().getY()) > 24) continue;
            if (loose) {
                var find = Windfall.outside(level, d, top, home, supply.camp());
                if (find.isPresent()) return find;
                continue;
            }
            var base = top.below();
            var state = level.getBlockState(base);
            if (!trees) {
                if (state.is(Blocks.STONE) && Windfall.face(level, d, base, home))
                    return Optional.of(Windfall.rock(level, d, base, home, supply.stone().missing()));
                continue;
            }
            if (!state.is(BlockTags.LOGS) && CoreTrees.radius(state) == 0) continue;
            while (base.getY() > level.getMinBuildHeight() && level.getBlockState(base.below()).is(state.getBlock()))
                base = base.below();
            if (skip(level, d, base) || !ground(level, home, base, d)) continue;
            // Check a small patch before adding any cells. Never annex roads, other zones or a player's construction.
            var patch = new Districts().paint(DistrictKind.WOODLOT, base.getX() - 3, base.getZ() - 3,
                    base.getX() + 3, base.getZ() + 3, (x, z) -> ground(level, home, new BlockPos(x, top.getY(), z), d),
                    home.hall().getX(), home.hall().getZ()).orElse(null);
            if (patch == null) continue;
            var job = Felling.next(level, patch, skill, from, stores, supply.species()).orElse(null);
            if (job instanceof Felling.Job cut && cut.stump.equals(base)) {
                int before = d.cells.size();
                patch.cells.forEach(d.cells::add);
                if (before == d.cells.size()) continue;
                CommonsDistricts.changed(level);
                var available = Felling.next(level, d, skill, from, stores, supply.species());
                if (available.isPresent()) return available;
            }
            if (++inspected >= 3) break;
        }
        return Optional.empty();
    }
}
