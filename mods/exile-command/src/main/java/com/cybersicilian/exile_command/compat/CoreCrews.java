package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_command.order.Orders;
import com.cybersicilian.exile_command.order.Sight;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_core.api.CrewAccess;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/**
 * A machine panel's Crew band (#2583) through the post's own path: the hands working a formed machine's work cell are
 * the workers whose station it is; a free hand is a townsperson the player could order, standing near it with no
 * station of their own. Assign is the WORK order's {@link Orders#workStation} (hired for the player's character, paid
 * from the station's in crates with Commons), release the RELEASE order's {@link Orders#release}. A worker put on a
 * machine works its verbs as {@link com.cybersicilian.exile_command.role.work.StationHand} does at any station.
 * Registered only once {@link CoreWork#loaded} says Core is there.
 */
public final class CoreCrews implements CrewAccess.Source {
    /** How far from the work cell its crew is looked for (they walk home off shift), and free hands. */
    static final double CREW_RANGE = 48, FREE_RANGE = 16;
    /** At most this many free hands are offered, nearest first: the band holds a handful of chips. */
    static final int MAX_FREE = 6;

    private CoreCrews() {}

    public static void register() {
        com.cybersicilian.exile_core.skills.OrderDrills.register(
                (m, p) -> com.cybersicilian.exile_command.skill.Commanding.giver(m) == p);
        CrewAccess.register(new CoreCrews());
    }

    @Override
    public List<CrewAccess.Hand> hands(ServerPlayer viewer, BlockPos station) {
        ServerLevel level = viewer.serverLevel();
        Vec3 at = Vec3.atCenterOf(station);
        List<PathfinderMob> near = new ArrayList<>(level.getEntitiesOfClass(PathfinderMob.class,
                AABB.ofSize(at, CREW_RANGE * 2, CREW_RANGE * 2, CREW_RANGE * 2), m -> m.isAlive() && Roles.unit(m)));
        near.sort(Comparator.comparingDouble(m -> m.distanceToSqr(at)));
        List<CrewAccess.Hand> on = new ArrayList<>(), free = new ArrayList<>();
        for (PathfinderMob m : near) {
            Optional<BlockPos> works = Roles.station(m);
            if (works.filter(station::equals).isPresent()) on.add(hand(level, m, station, true));
            else if (free.size() < MAX_FREE && free(viewer, m, at, works)) free.add(hand(level, m, station, false));
        }
        on.addAll(free);
        return on;
    }

    @Override
    public boolean assign(ServerPlayer viewer, BlockPos station, UUID who) {
        ServerLevel level = viewer.serverLevel();
        if (!(level.getEntity(who) instanceof PathfinderMob m)) return false;
        if (!free(viewer, m, Vec3.atCenterOf(station), Roles.station(m))) return false;
        return Orders.workStation(level, viewer, List.of(m), station) > 0;
    }

    @Override
    public boolean release(ServerPlayer viewer, BlockPos station, UUID who) {
        Entity e = viewer.serverLevel().getEntity(who);
        if (!(e instanceof PathfinderMob m) || !Sight.commandable(m, viewer) || Roles.station(m).filter(station::equals).isEmpty()) {
            return false;
        }
        Orders.release(m);
        return true;
    }

    /** A townsperson the viewer may order, near the cell, with no station or district of their own yet. */
    private static boolean free(ServerPlayer viewer, PathfinderMob m, Vec3 at, Optional<BlockPos> works) {
        return works.isEmpty() && m.distanceToSqr(at) <= FREE_RANGE * FREE_RANGE && Sight.commandable(m, viewer) && Orders.canWork(m);
    }

    /** Their level in the station's skill, else their trade's, else 1 (as Commons' books keep them). */
    private static CrewAccess.Hand hand(ServerLevel level, PathfinderMob m, BlockPos station, boolean on) {
        Optional<String> skill = CoreWork.stationSkill(level, station);
        boolean commons = ModList.get().isLoaded("exile_commons");
        if (skill.isEmpty() && commons) skill = CommonsRoles.tradeSkill(m);
        int lvl = skill.isPresent() && commons ? CommonsRoles.level(level, m, skill.get()) : 1;
        return new CrewAccess.Hand(m.getUUID(), m.getDisplayName(), lvl, on);
    }
}
